# Network isolation (design, not applied yet)

> **Status (2026-12-27): design only.** This topology has not been set up or tested, and the current VM is
> bridged to the ordinary network. The scenarios are self-written simulations that make no network
> connections. Never run a real sample on this setup.

This directory describes how the training VM should be cut off from the real internet and the operator's
LAN (threat model boundary 4), with a fake-service host that answers connection attempts so network
behaviour can be observed without any real egress.

## Target topology

```
                 host-only / private vmnet (no NAT, no bridge)
   +----------------------------+        +-------------------------------+
   |   Detonation guest (Win)   |  --->  |   Fake-net host (Linux VM)    |
   |   gateway + DNS = fakenet  |        |   INetSim: dns/http/https/... |
   +----------------------------+        +-------------------------------+
                                                  (no uplink to internet)
```

- The guest's only network is a VMware **host-only / private** vmnet — no NAT, no bridged adapter.
- A small Linux VM on the same vmnet runs INetSim and acts as the guest's **default gateway and DNS**.
- INetSim answers every DNS query with its own address and emulates HTTP/HTTPS/SMTP/etc., so the
  guest's network behaviour is captured while real egress is impossible.

## Setup (one-time)

1. In VMware Fusion, set both VMs to the same custom **private** network (no "Share with my Mac" /
   NAT, no Bridged).
2. On the fake-net VM, install INetSim and use `inetsim.conf` here (set `service_bind_address` and
   `dns_default_ip` to that VM's address). Start it: `sudo inetsim --conf inetsim.conf`.
3. In the guest, set the static IP / gateway / DNS to the fake-net VM's address.
4. Verify isolation from inside the guest before capturing the `clean` snapshot:
   ```powershell
   .\vm_scripts\verify_isolation.ps1 -FakeNetIp 10.10.10.2
   ```
   All checks must pass (gateway+DNS point at the sink, real external IPs are unreachable).

## Before calling it isolated

All four setup steps have to be done, and `verify_isolation.ps1` has to pass inside the guest. Until then
the snapshot auto-revert and this design are plans, not protection.
