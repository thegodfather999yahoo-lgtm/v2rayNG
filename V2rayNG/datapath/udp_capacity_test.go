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

func TestUDPBufferBudgetStaysWithin32MiB(t *testing.T) {
	// Each live flow owns one max-sized send buffer and each binding owns
	// one receive buffer. Include both in the conservative upper bound.
	const budgetBytes = int64(32 << 20)
	allocatedBytes := int64(maxUDPFlows+maxUDPBindings) * int64(maxDatagramSize)
	if allocatedBytes > budgetBytes {
		t.Fatalf("UDP buffers may use %d bytes, over the %d-byte budget", allocatedBytes, budgetBytes)
	}
}
