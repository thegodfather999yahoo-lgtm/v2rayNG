package datapath

import "testing"

func TestUDPBindingCapacityIsBounded(t *testing.T) {
	if !canCreateUDPBinding(maxUDPBindings - 1) {
		t.Fatal("last available UDP binding slot was rejected")
	}
	if canCreateUDPBinding(maxUDPBindings) {
		t.Fatal("UDP binding beyond the configured limit was accepted")
	}
}

func TestUDPFlowCapacityIsBounded(t *testing.T) {
	if !canCreateUDPFlow(maxUDPFlows - 1) {
		t.Fatal("last available UDP flow slot was rejected")
	}
	if canCreateUDPFlow(maxUDPFlows) {
		t.Fatal("UDP flow beyond the configured limit was accepted")
	}
}
