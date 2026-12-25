# GlassBridge Wi-Fi

Native Android Wi-Fi Direct and manual HTTP proxy prototype.

## Project status

This repository is being built from scratch as a Java Android application. The initial implementation targets Android API 21–34 and uses platform Android APIs without AndroidX or third-party runtime libraries.

## Planned capabilities

- Create and remove a Wi-Fi Direct group.
- Display the group network details supplied by Android.
- Run a foreground HTTP proxy service on port 8282.
- Forward plain HTTP requests and HTTPS CONNECT tunnels for clients configured to use the manual proxy.
- Provide a glass-style interface with theme and opacity controls.

## Important limitations

Wi-Fi Direct group creation and simultaneous upstream Wi-Fi connectivity vary by device and Android vendor. This prototype is not a guaranteed transparent Wi-Fi repeater or NAT router. Clients must support and be configured for the manual proxy. No password or network details are hard-coded.

## Build

Open the `android` directory in Android Studio and build the `app` debug variant. The project uses Java 17 and Android Gradle Plugin 8.2.2.
