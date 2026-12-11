# Android VPN lockdown setup for V2RayNG Eco

## What this setting does

Android's **Always-on VPN** and **Block connections without VPN** (VPN lockdown) are the supported system mechanism for preventing apps from sending traffic outside the VPN. This is system-wide: it blocks traffic for all apps whenever the VPN is unavailable, including while the screen is on. It is not a screen-off-only switch.

V2RayNG Eco cannot silently enable or disable these Android-owned settings. The device owner must enable them in Android Settings and confirm the system prompt.

## Enable it

1. Install and open V2RayNG Eco.
2. Start a VPN connection once and approve Android's VPN permission prompt.
3. Open Android **Settings** → **Network & internet** (wording varies by manufacturer) → **VPN**.
4. Select **V2RayNG Eco** using the gear/settings icon.
5. Enable **Always-on VPN**.
6. Enable **Block connections without VPN** / **VPN lockdown**.
7. Return to V2RayNG Eco and confirm the tunnel connects successfully.

On Xiaomi/MIUI/HyperOS, menu names and placement can differ. Search Settings for “VPN” if the path above differs.

## Important behavior and recovery

- With lockdown enabled, all apps are blocked from network access whenever the VPN tunnel is stopped, disconnected, or cannot start. This is intentional fail-closed behavior.
- Do not enable lockdown unless you are comfortable losing all internet access when the VPN server is unavailable.
- If you need internet without the VPN, disable **Block connections without VPN** or disable **Always-on VPN** in Android Settings.
- Android may restart an Always-on VPN after reboot. The app must preserve Android's system-start path; this does not mean Wi-Fi availability alone starts a user-requested session in ordinary mode.
- Lockdown is system-wide and applies while the display is on as well as off. Android does not expose a supported way for an ordinary VPN app to toggle system lockdown only on screen-off and restore it safely on screen-on.
- This setting does not turn off Wi-Fi or mobile-data radios; it blocks app traffic outside the VPN.

## Verification required before release

Test on a physical device:
1. With Always-on and lockdown enabled and the VPN connected, verify normal traffic works.
2. Stop or disconnect the VPN and verify traffic from multiple apps is blocked.
3. Reconnect and verify traffic resumes.
4. Reboot and verify Android restores the Always-on VPN and traffic is not leaked before the tunnel is established.
5. Disable lockdown and verify normal non-VPN connectivity returns.

A successful APK build alone does not verify these system behaviors.
