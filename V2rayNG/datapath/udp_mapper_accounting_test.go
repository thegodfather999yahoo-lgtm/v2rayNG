package datapath

import (
	"io"
	"net"
	"net/netip"
	"testing"
	"time"
)

type accountingTestPacketConn struct {
	closeCalls int
}

func (c *accountingTestPacketConn) ReadFrom([]byte) (int, net.Addr, error) {
	return 0, nil, io.EOF
}

func (c *accountingTestPacketConn) WriteTo([]byte, net.Addr) (int, error) {
	return 0, io.ErrClosedPipe
}

func (c *accountingTestPacketConn) Close() error {
	c.closeCalls++
	return nil
}

func (c *accountingTestPacketConn) LocalAddr() net.Addr { return &net.UDPAddr{} }
func (c *accountingTestPacketConn) SetDeadline(time.Time) error { return nil }
func (c *accountingTestPacketConn) SetReadDeadline(time.Time) error { return nil }
func (c *accountingTestPacketConn) SetWriteDeadline(time.Time) error { return nil }

func TestStaleUDPFlowCleanupDoesNotDecrementReplacement(t *testing.T) {
	client := netip.MustParseAddrPort("192.0.2.10:12345")
	peer := netip.MustParseAddrPort("198.51.100.20:443")
	upstream := &accountingTestPacketConn{}
	mapper := &udpMapper{
		network:  func() uint64 { return 7 },
		idle:     time.Minute,
		bindings: make(map[netip.AddrPort]*udpBinding),
		flowCount: 2,
	}
	binding := &udpBinding{
		mapper:   mapper,
		client:   client,
		upstream: upstream,
		flows:    make(map[netip.AddrPort]*udpFlow),
	}
	mapper.bindings[client] = binding

	oldConn, oldPeer := net.Pipe()
	defer oldPeer.Close()
	newConn, newPeer := net.Pipe()
	defer newPeer.Close()

	oldFlow := &udpFlow{peer: peer, conn: oldConn, counted: true}
	newFlow := &udpFlow{peer: peer, conn: newConn, counted: true}
	binding.flows[peer] = newFlow

	// The old sender may finish after a replacement was installed for the
	// same peer. Both workers count against the cap until each has exited.
	binding.drop(oldFlow)
	if mapper.flowCount != 1 {
		t.Fatalf("flowCount after stale cleanup = %d, want 1", mapper.flowCount)
	}
	if binding.flows[peer] != newFlow {
		t.Fatal("stale cleanup removed the replacement flow")
	}

	binding.drop(newFlow)
	if mapper.flowCount != 0 {
		t.Fatalf("flowCount after replacement cleanup = %d, want 0", mapper.flowCount)
	}
	if len(mapper.bindings) != 0 {
		t.Fatalf("mapper retains %d idle bindings, want 0", len(mapper.bindings))
	}
	if upstream.closeCalls != 1 {
		t.Fatalf("upstream close calls = %d, want 1", upstream.closeCalls)
	}

	// Repeated cleanup is harmless and must not underflow the global count.
	binding.drop(oldFlow)
	if mapper.flowCount != 0 {
		t.Fatalf("flowCount after repeated stale cleanup = %d, want 0", mapper.flowCount)
	}
	if upstream.closeCalls != 1 {
		t.Fatalf("upstream closed %d times, want exactly once", upstream.closeCalls)
	}
}

func TestUDPWorkerWaitWaitsForSendAndReceiveCleanup(t *testing.T) {
	client := netip.MustParseAddrPort("192.0.2.11:23456")
	peer := netip.MustParseAddrPort("198.51.100.21:443")
	upstream := &accountingTestPacketConn{}
	mapper := &udpMapper{
		network:   func() uint64 { return 7 },
		idle:      time.Minute,
		bindings:  make(map[netip.AddrPort]*udpBinding),
		bindingCount: 1,
		flowCount: 1,
	}
	binding := &udpBinding{
		mapper:   mapper,
		client:   client,
		upstream: upstream,
		counted:  true,
		flows:    make(map[netip.AddrPort]*udpFlow),
	}
	mapper.bindings[client] = binding

	clientConn, peerConn := net.Pipe()
	flow := &udpFlow{peer: peer, conn: clientConn, counted: true}
	flow.touch()
	binding.flows[peer] = flow

	mapper.workers.Add(2)
	go binding.receive()
	go binding.send(flow, make([]byte, maxDatagramSize))
	mapper.close()

	// Closing the stack-side pipe endpoint unblocks the send worker.
	_ = peerConn.Close()
	mapper.wait()

	mapper.mu.Lock()
	defer mapper.mu.Unlock()
	if mapper.bindingCount != 0 {
		t.Fatalf("bindingCount after worker wait = %d, want 0", mapper.bindingCount)
	}
	if mapper.flowCount != 0 {
		t.Fatalf("flowCount after worker wait = %d, want 0", mapper.flowCount)
	}
	if len(mapper.bindings) != 0 {
		t.Fatalf("mapper retains %d bindings after wait, want 0", len(mapper.bindings))
	}
}
