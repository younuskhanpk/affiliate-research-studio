# TALLTALE AI Studio — Android Companion

Android remote controller for the TALLTALE PC Studio. Heavy rendering runs on the PC; this app sends story prompts, reads storyboard output, and manages skill uploads over a trusted local Wi-Fi network.

## Build
GitHub Actions builds a debug APK on every push. Open the Actions tab and download the `TALLTALE-Android-Debug-APK` artifact from a successful run.

## Requirements
- Android 8.0 (API 26) or newer
- PC Studio running on the same trusted Wi-Fi network
- Enter the PC LAN URL in the app, e.g. `http://192.168.1.20:8765`

This is a companion controller, not a standalone 3D renderer. Do not expose the unauthenticated PC server to the public internet.
