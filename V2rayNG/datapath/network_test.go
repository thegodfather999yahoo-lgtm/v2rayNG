package datapath

import (
	"errors"
	"testing"
)

type rawConnSpy struct {
	controlCalls int
}

func (r *rawConnSpy) Control(fn func(fd uintptr) error) error {
	r.controlCalls++
	return fn(0)
}

func (r *rawConnSpy) Read(fn func(fd uintptr) bool) error  { return nil }
func (r *rawConnSpy) Write(fn func(fd uintptr) bool) error { return nil }

func TestNetworkBindingRejectsUnboundDefaultNetwork(t *testing.T) {
	binding := &networkBinding{}
	conn := &rawConnSpy{}

	err := binding.control("tcp", "example.invalid:443", conn)
	if !errors.Is(err, errVPNNetworkUnavailable) {
		t.Fatalf("control() error = %v, want %v", err, errVPNNetworkUnavailable)
	}
	if conn.controlCalls != 0 {
		t.Fatalf("RawConn.Control called %d times for an unbound VPN", conn.controlCalls)
	}
}

func TestNetworkBindingRejectsAfterVPNUnbind(t *testing.T) {
	binding := &networkBinding{}
	binding.set(12345)
	binding.set(unbound)
	conn := &rawConnSpy{}

	err := binding.control("tcp", "example.invalid:443", conn)
	if !errors.Is(err, errVPNNetworkUnavailable) {
		t.Fatalf("control() after unbind error = %v, want %v", err, errVPNNetworkUnavailable)
	}
	if conn.controlCalls != 0 {
		t.Fatalf("RawConn.Control called %d times after VPN unbind", conn.controlCalls)
	}
}
