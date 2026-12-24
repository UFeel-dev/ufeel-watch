# Changelog

> [<- Back to README](README.md)

## Unreleased

### Added

- **Screen**: shows the heart rate sent, or what is missing (Wi-Fi, watch not worn, first measure).

### Changed

- **Pairing**: an incomplete code is refused.

### Fixed

- **Screen**: the button and the code follow the measure when it stops by itself.
- **Screen**: says why nothing is sent when the permission is refused, the sensor is unavailable or another app takes over the workout.
- **Service**: stops when the measure cannot start or another app ends it, instead of keeping the watch awake.
- **Wi-Fi**: the app keeps running when the Wi-Fi drops.

### Internal

- **Tests**: unit tests of the service, the screen and the packets, which CI runs on every pull request.
- **Build**: the unused Compose libraries are gone.

## 1.1 - 2026-12-03

### Added

- **Pairing**: the code of the game is sent with each heart rate.

### Changed

- **Service**: sends the heart rate every 5 seconds with the screen off, on watches that support it.

## 1.0 - 2026-10-31

### Added

- **App**: sends the heart rate of the watch to UFeel over Wi-Fi.
