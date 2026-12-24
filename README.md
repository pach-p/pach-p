# YARIS MIRROR Universal

Universal Android companion app for compatible car displays. Compatibility is determined by the receiver capabilities, not by the vehicle badge.

## Operating modes

1. **SCREEN (parked use):** Android MediaProjection captures the phone display and serves a local receiver page at `http://PHONE-IP:8080`. The receiver page now uses periodic JPEG snapshots for broader browser compatibility; `/stream.mjpg` remains available for MJPEG-capable receivers. `/health` reports whether the local server is reachable.
2. **Android Auto media:** Uses Android media browsing APIs for supported audio experiences. It does not mirror the phone display. Android Auto parked-app support is category-limited; video and browser experiences are not a general-purpose route for phone screen mirroring.
3. **Future receiver adapters:** Add Miracast, HDMI, USB projection, or vendor-specific adapters only after confirming the head unit supports the protocol/input.

## Important compatibility limits

- No single protocol works on every factory head unit.
- SCREEN requires a receiver/browser on the display and phone-to-display network reachability. The app cannot install a browser on a closed head unit or create missing receiver hardware.
- The app lists all detected private IPv4 candidates because Android phones can expose multiple interfaces; use only an address reachable from the receiver on the same network.
- Protected apps (including many streaming services) may block screen capture because of DRM / secure surfaces.
- Video playback and screen mirroring are for safely parked use only.
- The local prototype server is unauthenticated. Use only a trusted private network and stop sharing when finished.

## Pioneer test notes

The Pioneer display tested by the project owner reports software identifiers `BZF12TZP09.09`, `APL 1.211700`, `SYS 8.04`, and `BT 3.04J0.20230810.00`. The photographed menus confirm Wi-Fi settings and Android Auto pairing, but no built-in browser or Miracast receiver has been identified yet. This is not enough information to claim native screen-receiver compatibility.

## Build

GitHub Actions workflow **Build YARIS MIRROR APK** builds the Android debug APK. Download the `yaris-mirror-debug-apk` artifact from a successful workflow run.

## Current status

Version 0.8.0 improves receiver diagnostics and adds a JPEG snapshot fallback. These changes improve compatibility with supported browser receivers; they do not make a head unit without a receiver/browser capable of displaying a phone stream. Real-world support must be verified against actual head units. Android Auto availability is subject to Google's app categories, quality rules, and distribution requirements.
