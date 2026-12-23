# YARIS MIRROR Universal

Universal Android companion app for compatible car displays. The project is designed for multiple vehicle brands and head-unit types; compatibility is determined by the receiver capabilities, not by the vehicle badge.

## Separate operating modes

1. **Screen mode (parked use):** Android MediaProjection captures the phone display and serves an MJPEG stream over a private local Wi-Fi/hotspot network. A compatible head-unit browser opens `http://PHONE-IP:8080`.
2. **Android Auto media mode:** Uses Android media browsing APIs for supported audio/media experiences. It does not mirror the phone display and does not display YouTube/Netflix video in Android Auto. Any Android Auto availability is subject to Google's app category, quality and distribution requirements.
3. **Future receiver adapters:** Add optional receiver paths only after confirming that a head unit supports the corresponding protocol or input (browser, Miracast, HDMI, USB projection, etc.).

## Compatibility principles

- No single protocol works on every factory head unit.
- Screen mode requires a browser or compatible receiver on the car display and a shared local network. It is best-effort and must be tested per head-unit model.
- If the head unit has no browser or supported receiver, an external compatible receiver may be required. The app cannot create missing hardware capabilities.
- Protected apps (including many streaming services) may block screen capture because of DRM / secure surfaces.
- Video playback is intended only while safely parked. Never operate or watch video while driving.
- The local prototype stream currently has no authentication. Use only a trusted private hotspot and stop sharing when finished.

## Build

GitHub Actions workflow **Build YARIS MIRROR APK** builds the Android debug APK. Download the `yaris-mirror-debug-apk` artifact from a successful workflow run.

## Current status

Universal branding and compatibility guidance are being introduced in v0.7.0. This is not a claim of universal runtime compatibility. Real-world support must be verified against actual head units and receiver protocols. Android Auto integration is not certified or guaranteed to appear on all vehicles.
