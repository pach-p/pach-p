# Universal compatibility matrix

YARIS MIRROR targets the broadest practical range of car displays, but vehicle brand alone does not determine compatibility. The decisive factor is the display's input and receiver capability.

| Head-unit capability | Planned support | Requirements / limits |
|---|---|---|
| Built-in web browser | Screen mode (current prototype) | Phone and display on same private Wi-Fi/hotspot; browser must support MJPEG |
| Android Auto | Separate media mode | Google-supported app category and policy compliance; no general screen mirroring or video |
| Apple CarPlay | Not in Android app scope | Requires Apple's CarPlay app and entitlement ecosystem; Android app cannot add arbitrary CarPlay apps |
| Miracast / Wi-Fi Display | Future adapter | Receiver must explicitly support Miracast; Android phone support varies |
| HDMI input | Future adapter | Requires compatible wired video output/adapter and display HDMI input |
| USB projection / proprietary systems | Case-by-case | Manufacturer protocol and head-unit support required |
| No browser or compatible receiver | Not directly supported | External receiver hardware may be necessary |

## Connection flow

1. Detect phone network state and show the phone's local IP address.
2. Ask the user to select a receiver path supported by the head unit.
3. Start MediaProjection only after explicit user consent.
4. Show a connection URL / QR code for browser-based receivers.
5. Provide a stop control and prominent parked-use warning.
6. Record only non-sensitive compatibility test results (head-unit make/model, receiver method, outcome) with user consent.

## Release gates

- [ ] Verify browser receiver on at least one non-Pioneer head unit.
- [ ] Test hotspot and shared Wi-Fi routing on multiple Android phone brands.
- [ ] Test rotation, aspect ratio, reconnect, background/foreground and service stop.
- [ ] Confirm DRM-protected apps are clearly documented as unsupported where capture is blocked.
- [ ] Validate Android Auto media browsing independently from screen mode.
- [ ] Do not advertise universal compatibility until the tested device matrix supports that claim.
