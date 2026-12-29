# UFeel Watch

[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](./LICENSE)

Wear OS app that sends your heart rate over Wi-Fi to games using [UFeel](https://github.com/UFeel-dev/ufeel). It needs Wear OS 3 or later and was tested on a Samsung Galaxy Watch 7.

You may not need it. UFeel also reads many watches over Bluetooth, without installing anything from here. See [Bluetooth strap or watch](https://github.com/UFeel-dev/ufeel/blob/main/docs/heart-rate.md#bluetooth-strap-or-watch).

## Install

You need [Android Studio](https://developer.android.com/studio), on a computer connected to the same Wi-Fi as the watch.

### 1. Prepare the watch

1. Open Settings -> About watch -> Software and tap **Software version** 7 times.
2. In Settings -> Developer options, turn on **ADB debugging** and **Wireless debugging**.

### 2. Install the app

With Android Studio:

1. On the welcome screen, choose **Clone Repository** and paste this URL. The first loading takes a few minutes.

   ```text
   https://github.com/UFeel-dev/ufeel-watch.git
   ```

2. In Device Manager, choose **Pair Devices Using Wi-Fi**, then **Pair using pairing code**.
3. On the watch, open **Wireless debugging** -> **Pair new device**, and type its 6-digit code in Android Studio.
4. Select the watch at the top of the window and click **Run**.

Or in a terminal, on Linux, with Git and Java 17 or later:

1. Download the project:

   ```sh
   git clone https://github.com/UFeel-dev/ufeel-watch.git
   cd ufeel-watch
   export ANDROID_HOME="$HOME/Android/Sdk"
   export PATH="$ANDROID_HOME/platform-tools:$PATH"
   ```

   On macOS, `ANDROID_HOME` is `$HOME/Library/Android/sdk`.

2. On the watch, open **Wireless debugging** -> **Pair new device**. Replace the address and the code with the ones it shows:

   ```sh
   adb pair 192.168.1.20:37000 123456
   ```

3. Go back to the **Wireless debugging** screen. It shows another port. Replace the address again:

   ```sh
   adb connect 192.168.1.20:41000
   ./gradlew installDebug
   ```

**UFeelHeartRate** is now in the apps of the watch. Turn off **Wireless debugging** when you are done, it uses battery.

## Use

1. Connect the watch to the same Wi-Fi as the computer.
2. Enter the 4-digit code shown by the game. Each game has its own. In the UFeel game hubs, it is in the startup check and the F1 panel.
3. Tap **Start**, accept the permissions and keep the watch on your wrist. The first heart rate takes 10 to 20 seconds, then the watch shows it with **BPM sent**. The screen can turn off.
4. Tap **Stop** when you are done.

With the screen off, the heart rate is sent every 5 seconds on watches that support it, and less often on the others.

A watch runs one workout at a time. Starting UFeel ends the workout of another app, and starting a workout elsewhere stops UFeel.

## If nothing arrives

- **Allow the heart rate sensor in the watch settings**: the permission was refused. Allow it in Settings -> Apps -> Permissions, then tap **Start** again.
- **Heart rate sensor unavailable**: Health Services could not start the measure. Restart the watch.
- **Waiting for Wi-Fi**: turn on the Wi-Fi of the watch and connect it. Near its phone, a watch often stays on Bluetooth only.
- **Put the watch on your wrist**: tighten the strap, with the sensor flat on the skin.
- **Cannot send on this Wi-Fi**: try another network, or set `TARGET` below.

If the watch shows **BPM sent** and the game shows nothing:

1. Check that the code is the one of this game.
2. Allow UDP port `9999` in the firewall of the computer. On Fedora: `sudo firewall-cmd --add-port=9999/udp`, with `--permanent` to keep it.
3. Check that the watch and the computer are on the same network. Guest, school and company Wi-Fi often keep devices apart. A phone hotspot usually works.
4. Some routers block broadcast. Set `TARGET` below to the address of the computer.

## Network format

Each heart rate is one UDP packet, `CODE:BPM` such as `4821:72`. A game ignores packets with another code. Packets are not encrypted. For the receiving side, see [UFeel heart rate](https://github.com/UFeel-dev/ufeel/blob/main/docs/heart-rate.md).

Two constants in [HeartRateService.kt](app/src/main/java/com/ufeel/heartrate/HeartRateService.kt) set where they go:

| Constant | Default | Description |
| --- | --- | --- |
| `TARGET` | `255.255.255.255` | Every device of the local network, or the address of one computer. |
| `PORT` | `9999` | Must match the port UFeel listens to. |

## Privacy

The app only reads the heart rate, between **Start** and **Stop**, and sends it to the local network. It stores the code of the game and nothing else, and sends nothing to the internet. Anyone on the same network can read the packets.

## Contribute

See [Contributing](CONTRIBUTING.md) to run the tests and send a change, the [changelog](CHANGELOG.md), the [roadmap](ROADMAP.md), and [Security](SECURITY.md) to report a vulnerability.

## License

Apache 2.0, see [LICENSE](LICENSE).
