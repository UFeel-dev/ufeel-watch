# UFeel Watch

[![License](https://img.shields.io/badge/License-Apache%202.0-blue.svg)](./LICENSE)

Wear OS app that sends your heart rate over Wi-Fi to games using [UFeel](https://github.com/UFeel-dev/ufeel). It needs Wear OS 3 or later and was tested on a Samsung Galaxy Watch 7.

You may not need it. UFeel also reads many watches over Bluetooth, without installing anything from here. See [Bluetooth strap or watch](https://github.com/UFeel-dev/ufeel/blob/main/docs/heart-rate.md#bluetooth-strap-or-watch).

## Install

1. On the watch, open Settings -> About watch -> Software and tap **Software version** 7 times.
2. In Settings -> Developer options, turn on **ADB debugging** and **Wireless debugging**.
3. Open this project in Android Studio.
4. In Device Manager -> Physical, choose **Pair using Wi-Fi**, then **Pair using pairing code**.
5. Select the watch and run the app.

## Use

1. Connect the watch to the same Wi-Fi as the computer.
2. Enter the code shown by the game (F1 panel or startup check).
3. Tap **Start**, accept the permissions and keep the watch on your wrist. The screen can turn off.
4. Tap **Stop** when you are done.

With the screen off, the heart rate is sent every 5 seconds on watches that support it, and less often on the others.

A watch runs one workout at a time. Starting UFeel ends the workout of another app, and starting a workout elsewhere stops UFeel.

## If nothing arrives

- **Allow the heart rate sensor in the watch settings**: the permission was refused. Allow it in Settings -> Apps -> Permissions, then tap **Start** again.
- **Heart rate sensor unavailable**: Health Services could not start the measure. Restart the watch.
- The watch says it is running but the game shows nothing. Check the code first, then the Wi-Fi. Some routers block broadcast, in which case set `TARGET` below to the address of the computer.

## Network format

Each heart rate is one UDP packet, `CODE:BPM` such as `4821:72`, or `72` when no code is entered. A game with a pairing code ignores packets without it. Packets are not encrypted. [UFeel heart rate](https://github.com/UFeel-dev/ufeel/blob/main/docs/heart-rate.md) documents the receiving side.

Two constants in [HeartRateService.kt](app/src/main/java/com/ufeel/heartrate/HeartRateService.kt) set where they go:

| Constant | Default | Description |
| --- | --- | --- |
| `TARGET` | `255.255.255.255` | Every device of the local network, or the address of one computer. |
| `PORT` | `9999` | Must match the port UFeel listens to. |

## Contribute

[Contributing](CONTRIBUTING.md) explains how to run the tests and send a change. See also the [changelog](CHANGELOG.md) and how to [report a security problem](SECURITY.md).

## License

Apache 2.0, see [LICENSE](LICENSE).
