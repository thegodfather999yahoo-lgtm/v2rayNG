package datapath

import (
	"errors"
	"sync/atomic"
	"syscall"
)

const unbound = 0

var errVPNNetworkUnavailable = errors.New("VPN network is not bound; refusing default-network dial")

// networkBinding pins every new dial to the selected VPN network. A zero handle
// is deliberately fail-closed: this datapath is only used for VPN-required
// hotspot sessions, so it must never inherit the process default network.
type networkBinding struct {
	handle atomic.Uint64
}

// control pins each new socket before it connects. Dialer.Control is the only
// window where that takes effect: binding after connect(2) does nothing to a
// socket that has already chosen its route.
//
// An unbound handle is an error, not permission to use the physical default
// network. This also covers startup before the VPN is adopted and VPN loss.
func (b *networkBinding) control(network, address string, conn syscall.RawConn) error {
	handle := b.handle.Load()
	if handle == unbound {
		return errVPNNetworkUnavailable
	}

	var bindErr error
	if err := conn.Control(func(fd uintptr) {
		bindErr = bindToNetwork(handle, fd)
	}); err != nil {
		return err
	}
	return bindErr
}

func (b *networkBinding) set(handle uint64) {
	b.handle.Store(handle)
}
