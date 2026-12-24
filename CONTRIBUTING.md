# Contributing

> [<- Back to README](README.md)

Bug fixes, tests and documentation are welcome. For a new feature, open an issue first so we can agree on it.

The packet format is shared with [ufeel](https://github.com/UFeel-dev/ufeel/blob/main/docs/heart-rate.md), so a change there needs a change in both repositories.

## Test your change

```sh
./gradlew testDebugUnitTest lintDebug assembleRelease
```

It needs the Android SDK (its path in `ANDROID_HOME`) but no watch. The tests replace the sensor, the Wi-Fi and the game.

They cannot tell whether a real watch measures anything, so also run the app on one before you change how the exercise starts or stops.

Add a test for every bug you fix and every feature you add.

## Send it

1. Fork the repository and create a branch from `main`.
2. Keep each commit to one change, and follow [Conventional Commits](https://www.conventionalcommits.org/), such as `fix: stop when another app starts a workout`.
3. Update `Unreleased` in the [changelog](CHANGELOG.md) when users will notice the change.
4. Open a pull request that says what changed and why.

Your contribution is licensed under [Apache 2.0](LICENSE), like the rest of the app.
