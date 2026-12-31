// Package datapath terminates tethered client traffic in userspace.
//
// The tethering stack routes hotspot clients into a TUN owned by the shell
// process. Nothing in the kernel forwards those packets onward, so this package
// reads raw IP frames off the TUN fd, terminates TCP and UDP in a gVisor
// netstack instance, and proxies each flow onto an ordinary socket.
package datapath

import (
	"fmt"
	"net"

	"golang.org/x/sys/unix"
	"gvisor.dev/gvisor/pkg/tcpip"
	"gvisor.dev/gvisor/pkg/tcpip/header"
	"gvisor.dev/gvisor/pkg/tcpip/link/fdbased"
	"gvisor.dev/gvisor/pkg/tcpip/network/ipv4"
	"gvisor.dev/gvisor/pkg/tcpip/network/ipv6"
	"gvisor.dev/gvisor/pkg/tcpip/stack"
	"gvisor.dev/gvisor/pkg/tcpip/transport/icmp"
	"gvisor.dev/gvisor/pkg/tcpip/transport/tcp"
	"gvisor.dev/gvisor/pkg/tcpip/transport/udp"
)

// nicID identifies the single TUN-backed interface in the stack.
const nicID tcpip.NICID = 1

// Session owns a running netstack bound to one TUN file descriptor. Exposes no
// gVisor types: gomobile carries only a narrow set across JNI, so the Kotlin
// side sees a handle it can start and stop.
type Session struct {
	stack   *stack.Stack
	binding *networkBinding
	ping    *pingForwarder
	udp     *udpMapper
	tcp     *tcpFlowLimiter
}

// Start builds a netstack over tunFD, already open, and attaches it to the TUN.
// Ownership does not transfer -- SessionResources holds the TUN, the framework
// interface, and the network handle as one atomic group. mtu is the link MTU.
func Start(tunFD int, mtu int) (*Session, error) {
	netStack, err := newNetStack(tunFD, mtu)
	if err != nil {
		return nil, err
	}

	binding := &networkBinding{}
	tcpLimiter := newTCPFlowLimiter(maxActiveTCP)
	udp := installForwarders(netStack, &net.Dialer{
		Timeout: dialTimeout,
		Control: binding.control,
	}, binding.handle.Load, tcpLimiter)

	// Echo replies go straight onto the TUN: they are whole IPv4 packets, and
	// the kernel side routes them back through tethering's NAT like any reply.
	ping := newPingForwarder(binding.echo, func(packet []byte) error {
		_, err := unix.Write(tunFD, packet)
		return err
	})
	ping.install(netStack)

	return &Session{stack: netStack, binding: binding, ping: ping, udp: udp, tcp: tcpLimiter}, nil
}

// SetNetwork pins every subsequent dial to a handle from
// Network.getNetworkHandle. Zero clears the binding and deliberately makes all
// new TCP/UDP dials fail closed; this datapath has no direct-network mode.
//
// int64 because gomobile has no unsigned type. A handle packs a netid above a
// magic word, so it is routinely negative signed; the conversion reinterprets
// the bits without changing them.
func (s *Session) SetNetwork(handle int64) {
	if s.binding == nil {
		return
	}
	s.binding.set(uint64(handle))

	// UDP mappings stay pinned to the network they opened on.
	if s.udp != nil {
		s.udp.retireAll()
	}
}

// Stop tears the netstack down. It does not close the TUN fd.
func (s *Session) Stop() {
	if s.stack == nil {
		return
	}
	// Reject new TCP flows and cancel pending handshakes before the stack closes.
	if s.tcp != nil {
		s.tcp.close()
	}
	// Fence ping replies before the caller closes the raw TUN fd.
	if s.ping != nil {
		s.ping.close()
	}
	if s.udp != nil {
		s.udp.close()
	}
	s.stack.Close()
	if s.udp != nil {
		// Closing the stack unblocks UDP endpoints; wait for their workers and buffers.
		s.udp.wait()
	}
	if s.ping != nil {
		// Echo sockets have a bounded timeout; wait until they close before releasing TestNetwork.
		s.ping.wait()
	}
	if s.tcp != nil {
		// Closing the stack unblocks TCP relays; wait before returning to the TUN owner.
		s.tcp.wait()
	}
	s.stack = nil
}

// newNetStack builds the netstack over tunFD with a promiscuous NIC that
// routes every destination to it.
func newNetStack(tunFD int, mtu int) (*stack.Stack, error) {
	// Register both IP families so tethered clients retain dual-stack connectivity.
	netStack := newProtocolStack()

	endpoint, err := fdbased.New(&fdbased.Options{
		FDs: []int{tunFD},
		MTU: uint32(mtu),
	})
	if err != nil {
		netStack.Close()
		return nil, fmt.Errorf("datapath.Start: link endpoint over fd %d: %w", tunFD, err)
	}

	if tcpipErr := netStack.CreateNIC(nicID, endpoint); tcpipErr != nil {
		netStack.Close()
		return nil, fmt.Errorf("datapath.Start: create NIC on fd %d: %v", tunFD, tcpipErr)
	}

	// Accept traffic for every destination: these are forwarded flows, not
	// packets addressed to this host, so the stack must not filter by address.
	netStack.SetPromiscuousMode(nicID, true)
	netStack.SetSpoofing(nicID, true)

	netStack.SetRouteTable([]tcpip.Route{
		{Destination: header.IPv4EmptySubnet, NIC: nicID},
		{Destination: header.IPv6EmptySubnet, NIC: nicID},
	})
	return netStack, nil
}

// newProtocolStack keeps the production datapath and its protocol-family test
// on the same IPv4/IPv6 network and ICMP configuration.
func newProtocolStack() *stack.Stack {
	return stack.New(stack.Options{
		NetworkProtocols: []stack.NetworkProtocolFactory{
			ipv4.NewProtocol,
			ipv6.NewProtocol,
		},
		TransportProtocols: []stack.TransportProtocolFactory{
			tcp.NewProtocol,
			udp.NewProtocol,
			icmp.NewProtocol4,
			icmp.NewProtocol6,
		},
	})
}
