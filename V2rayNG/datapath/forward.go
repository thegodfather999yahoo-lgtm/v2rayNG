package datapath

import (
	"context"
	"io"
	"net"
	"strconv"
	"sync"
	"time"

	"gvisor.dev/gvisor/pkg/tcpip"
	"gvisor.dev/gvisor/pkg/tcpip/adapters/gonet"
	"gvisor.dev/gvisor/pkg/tcpip/stack"
	"gvisor.dev/gvisor/pkg/tcpip/transport/tcp"
	"gvisor.dev/gvisor/pkg/tcpip/transport/udp"
	"gvisor.dev/gvisor/pkg/waiter"
)

const (
	// maxInFlightTCP bounds half-open connections the forwarder will track.
	// Tethered clients are few; this exists to cap memory under a SYN flood
	// from a misbehaving client, not to shape normal traffic.
	maxInFlightTCP = 512

	// maxActiveTCP bounds established upstream sockets and their relay goroutines.
	maxActiveTCP = 256

	// rcvWnd of 0 lets netstack pick its default receive window.
	defaultRcvWnd = 0

	// dialTimeout bounds how long a client waits for an unreachable host.
	dialTimeout = 10 * time.Second

	// udpFlowTimeout closes an idle UDP association. DNS exchanges finish in
	// milliseconds; QUIC keeps its own keepalives well inside this.
	udpFlowTimeout = 60 * time.Second
)

// installForwarders routes inbound flows to userspace handlers.
//
// Without these the stack silently drops every packet: nothing is listening on
// the addresses tethered clients dial, because those addresses belong to hosts
// out on the internet rather than to this stack.
//
// network reports the handle dials are pinned to. The returned mapper lets
// the session retire UDP mappings when that changes.
func installForwarders(
	netStack *stack.Stack,
	dialer *net.Dialer,
	network func() uint64,
	tcpLimiter *tcpFlowLimiter,
) *udpMapper {
	tcpForwarder := tcp.NewForwarder(netStack, defaultRcvWnd, maxInFlightTCP,
		func(request *tcp.ForwarderRequest) { forwardTCP(request, dialer, tcpLimiter) })
	netStack.SetTransportProtocolHandler(tcp.ProtocolNumber, tcpForwarder.HandlePacket)

	mapper := newUDPMapper(dialer, udpFlowTimeout, network)
	udpForwarder := udp.NewForwarder(netStack, mapper.forward)
	netStack.SetTransportProtocolHandler(udp.ProtocolNumber, udpForwarder.HandlePacket)
	return mapper
}

// forwardTCP proxies one client connection to its intended destination.
//
// The upstream socket is dialed before the client endpoint is created, so a
// refused or unreachable destination sends the client a RST rather than
// completing a handshake that then dies.
func forwardTCP(request *tcp.ForwarderRequest, dialer *net.Dialer, limiter *tcpFlowLimiter) {
	if !limiter.tryAcquire() {
		request.Complete(true)
		return
	}

	id := request.ID()

	upstream, err := dialer.DialContext(limiter.ctx, "tcp", destinationOf(id))
	if err != nil {
		limiter.release()
		request.Complete(true)
		return
	}

	var queue waiter.Queue
	endpoint, tcpipErr := request.CreateEndpoint(&queue)
	if tcpipErr != nil {
		upstream.Close()
		limiter.release()
		request.Complete(true)
		return
	}
	request.Complete(false)

	client := gonet.NewTCPConn(&queue, endpoint)
	go func() {
		defer limiter.release()
		relay(client, upstream)
	}()
}

// relay copies bytes both ways until either side finishes, then closes both.
//
// Half-close is deliberately not propagated: a client that shuts down its write
// side still expects to read the response, but tracking that per direction adds
// state this prototype does not need. Both sides close when either completes.
func relay(client, upstream net.Conn) {
	defer client.Close()
	defer upstream.Close()

	done := make(chan struct{}, 2)

	go func() {
		io.Copy(upstream, client)
		done <- struct{}{}
	}()
	go func() {
		io.Copy(client, upstream)
		done <- struct{}{}
	}()

	<-done
	// Closing both endpoints unblocks the other copy; wait for it too so the
	// flow limiter is not released while a relay goroutine still owns resources.
	client.Close()
	upstream.Close()
	<-done
}

// maxDatagramSize is large enough for any UDP payload a client can send
// through a 1500-byte-MTU link without fragmentation surprises.
const maxDatagramSize = 65535

// destinationOf renders the address a flow was actually addressed to.
//
// LocalAddress is the destination from the stack's perspective: the client
// dialed it, and this stack received it only because the NIC is promiscuous.
func destinationOf(id stack.TransportEndpointID) string {
	return net.JoinHostPort(
		addressString(id.LocalAddress),
		strconv.Itoa(int(id.LocalPort)),
	)
}

func addressString(address tcpip.Address) string {
	return net.IP(address.AsSlice()).String()
}


// tcpFlowLimiter bounds established connections, upstream sockets, and their
// relay goroutines for one datapath session.
type tcpFlowLimiter struct {
	mu      sync.Mutex
	slots   chan struct{}
	workers sync.WaitGroup
	ctx     context.Context
	cancel  context.CancelFunc
	closed  bool
}

func newTCPFlowLimiter(limit int) *tcpFlowLimiter {
	if limit <= 0 {
		panic("TCP flow limit must be positive")
	}
	ctx, cancel := context.WithCancel(context.Background())
	return &tcpFlowLimiter{
		slots:  make(chan struct{}, limit),
		ctx:    ctx,
		cancel: cancel,
	}
}

func (l *tcpFlowLimiter) tryAcquire() bool {
	l.mu.Lock()
	defer l.mu.Unlock()
	if l.closed {
		return false
	}
	select {
	case l.slots <- struct{}{}:
		// Add while holding mu: close() uses the same lock before Wait begins.
		l.workers.Add(1)
		return true
	default:
		return false
	}
}

// release must be called exactly once for each successful tryAcquire.
func (l *tcpFlowLimiter) release() {
	<-l.slots
	l.workers.Done()
}

// close rejects new TCP flows and cancels in-progress dials.
func (l *tcpFlowLimiter) close() {
	l.mu.Lock()
	if !l.closed {
		l.closed = true
		l.cancel()
	}
	l.mu.Unlock()
}

// wait returns only after every reserved TCP relay has closed both sockets
// and exited. Call close() and close the gVisor stack before waiting.
func (l *tcpFlowLimiter) wait() {
	l.workers.Wait()
}
