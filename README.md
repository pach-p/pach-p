YARIS MIRROR Android prototype 0.2.0

Android 10+ native prototype. Adds a foreground MediaProjection capture service and a small local HTTP MJPEG receiver page on port 8080. Connect the Pioneer head unit and phone to the same Wi-Fi/hotspot, start sharing, then open http://PHONE-IP:8080 in a browser on the head unit.

Important limitations:
- This is a best-effort prototype; actual compatibility and frame rate depend on the phone, network and Pioneer head unit browser.
- No Android Auto integration or certification is implemented.
- Protected video apps such as Netflix may show a black frame due to DRM / secure surfaces.
- Do not operate video playback while driving. Use only when safely parked.
- The local stream has no authentication; only use on a trusted private hotspot and stop sharing when finished.

Build: GitHub Actions workflow "Build YARIS MIRROR APK". Download the yaris-mirror-debug-apk artifact.
