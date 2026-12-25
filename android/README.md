# GlassBridge Wi-Fi — Android

A native Java Android prototype combining Wi-Fi Direct group management with a manually configured HTTP proxy.

## Build locally

1. Install Android Studio and Android SDK 34.
2. Open the `android/` folder in Android Studio.
3. Use JDK 17 and allow Gradle sync to finish.
4. Select **Build > Build Bundle(s) / APK(s) > Build APK(s)**.

The GitHub Actions workflow builds a debug APK on pushes to `main` that change the `android/` project. The APK is published as the workflow artifact named `glassbridge-wifi-debug-apk`.

## Current implementation

- Wi-Fi Direct group creation and removal through Android's `WifiP2pManager`.
- Displays the group name and passphrase when Android exposes them.
- Foreground proxy service listening on TCP 8282.
- HTTP forwarding and HTTPS CONNECT tunnelling for clients configured with a manual proxy.
- Five dark colour themes and a panel opacity control.
- No AndroidX or third-party runtime dependencies.

## Important limitations

- Android/OEM support for maintaining an upstream Wi-Fi connection while hosting a Wi-Fi Direct group differs by device.
- This is **not** a transparent Wi-Fi repeater, hotspot NAT gateway, VPN, or system-wide traffic router.
- A client app must honour its Wi-Fi network's manual proxy configuration.
- The proxy currently accepts peers from the common Wi-Fi Direct subnet `192.168.49.0/24`; vendors may use a different subnet.
- HTTPS is passed through using CONNECT; the app does not decrypt TLS.
- This is an early prototype. Test only on devices and networks you own or are authorised to use.

## Project configuration

- Application ID: `com.glassbridge.wifi`
- Minimum SDK: 21
- Target / compile SDK: 34
- Java: 17
- Android Gradle Plugin: 8.2.2
- Gradle: 8.2
