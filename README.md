# Private DNS Switch

A small Android app that switches the system **Private DNS** setting according to the Wi-Fi network you are connected to:

| Where you are | Private DNS |
| --- | --- |
| Connected to your home Wi-Fi | **Off**, so the DNS server of the home network is used |
| Any other Wi-Fi, or mobile data | **On**, using the hostname you configured |

This is useful when a local DNS server (Pi-hole, AdGuard Home, a router with local records) handles DNS at home, and an encrypted provider should take over everywhere else.

The app is plain Java on the Android framework. It has no third-party dependencies and no Gradle project.

## Requirements

- Android 10 (API 29) or later
- A computer with `adb`, for installation and a one-time permission grant
- Docker, to build the APK

## Build

`build.sh` runs inside a JDK container. On the first run it downloads the Android SDK into the `android-sdk` volume, and later builds reuse it.

```bash
docker run --rm \
  -v "$PWD":/app \
  -v android-sdk:/sdk \
  eclipse-temurin:17-jdk bash /app/build.sh
```

On hosts with SELinux enforcing (Fedora, RHEL), add `--security-opt label=disable`.

A successful build prints `BUILD_OK` and writes `DnsSwitch.apk` to the project root.

### Signing key

If `release.keystore` does not exist, the build generates one. The file is ignored by Git, so **back it up yourself**: Android only accepts an update signed with the same key as the installed version. With a different key, the app has to be uninstalled first.

The keystore password in `build.sh` is a fixed value intended for personal builds. Use your own key and password if you distribute the app.

## Install and set up

1. Enable USB debugging on the phone, then install the APK:

   ```bash
   adb install -r DnsSwitch.apk
   ```

2. Grant the permission that allows changing the Private DNS setting. Android offers no on-screen prompt for it, so it must be granted once over `adb`:

   ```bash
   adb shell pm grant il.home.dnsswitch android.permission.WRITE_SECURE_SETTINGS
   ```

3. Open **DNS Switch** and, using the buttons in the app:
   - Allow location access, then set it to "Allow all the time".
   - Exempt the app from battery optimization.
   - Enter the home Wi-Fi name (SSID), or fill in the network you are connected to now.
   - Enter the Private DNS hostname to use away from home, for example `dns.adguard-dns.com`.
   - Save and start.

The top of the screen shows the state of each permission and the current Private DNS mode. The app's interface is in Hebrew.

## How it works

- `DnsService` is a foreground service that registers a network callback for Wi-Fi networks. Whenever a network changes or disappears, it compares the connected SSIDs with the configured home SSID.
- `Dns` writes the result to the global settings `private_dns_mode` and `private_dns_specifier`, only when the value actually needs to change.
- `BootReceiver` restarts the service after a reboot or an app update, if it was enabled.
- `MainActivity` is the settings and status screen.

### Permissions

| Permission | Why it is needed |
| --- | --- |
| `WRITE_SECURE_SETTINGS` | Change the Private DNS setting |
| Fine, coarse and background location | Android requires location access to read the Wi-Fi name |
| Network and Wi-Fi state | Detect network changes |
| Foreground service, notifications | Keep watching the network and show the current status |
| Boot completed | Start again after a reboot |
| Ignore battery optimizations | Prevent the system from stopping the service |

The app does not request the `INTERNET` permission. The SSID and hostname are stored only on the device.

## Limitations

- Home is recognized by network name only, so another network with the same SSID is treated as home.
- One home network is supported.
- If the hostname is left empty, Private DNS is not changed when you are away from home.
- Pressing Stop leaves Private DNS in its current mode.

## Project layout

```
AndroidManifest.xml          Permissions and app components
build.sh                     Containerized build: aapt2, javac, d8, zipalign, apksigner
src/il/home/dnsswitch/
  MainActivity.java          Settings and status screen
  DnsService.java            Wi-Fi monitoring service
  Dns.java                   Preferences and Private DNS access
  BootReceiver.java          Start on boot and after updates
```

## License

Released under the [MIT License](LICENSE).
