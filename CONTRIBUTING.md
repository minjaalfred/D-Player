# Contributing to D-Player

Thanks for your interest in D-Player, an offline music player for Android built with Kotlin and Jetpack Compose. Contributions of code, bug reports, design feedback, and documentation are all welcome.

By contributing, you agree to follow our [Code of Conduct](CODE_OF_CONDUCT.md). Your contributions are licensed under the project's GPL-3.0 license, the same as the rest of the code.

## Before you start

- For a bug, first search the existing issues. If none matches, open a new one with the steps to reproduce, your Android version, your phone model, and the app version.
- For a new feature or a large change, open an issue to discuss it first. This avoids wasted work if the change doesn't fit the project's direction.
- For small fixes (typos, obvious bugs), go ahead and open a pull request.

## Setting up the project

**Requirements**

- Android Studio (latest stable version)
- JDK 17 or newer (Android Studio's bundled JDK works)
- An Android device or emulator running Android 9 (API 28) or newer

**Steps**

1. Clone the repository.
2. Open the `D:\DPlayer` folder (or your clone's folder) in Android Studio.
3. Let Gradle sync finish.
4. Run the `app` configuration on a device or emulator.

Command-line build:

```
./gradlew assembleDebug
```

On Windows, use `gradlew.bat assembleDebug`.

## Running the tests

```
./gradlew test                  # unit tests (run on the JVM)
./gradlew connectedAndroidTest  # instrumentation tests (need a device or emulator)
```

Please run the unit tests before opening a pull request. If you change the database, run the instrumentation tests too.

## Code style

- Follow the [official Kotlin coding conventions](https://kotlinlang.org/docs/coding-conventions.html).
- Use Jetpack Compose for UI, and keep composables small and focused.
- Keep audio processing code free of allocations and UI calls. It runs on the audio thread.
- Add KDoc comments to public classes and to functions whose behaviour isn't obvious.
- Don't leave commented-out code or debug logging in a pull request.

## Database changes

If you change a Room entity or DAO, bump the database version, add a migration, and commit the updated schema file generated in `app/schemas`. Pull requests that change the schema without a migration will not be merged.

## Submitting a pull request

1. Fork the repository and create a branch from `main`, with a descriptive name such as `fix/crossfade-stall` or `feat/lrc-lyrics`.
2. Make your change in small, focused commits, with clear commit messages.
3. Make sure the project builds and the unit tests pass.
4. Open a pull request that describes:
   - what changed and why,
   - how you tested it (device, Android version, and the steps you followed),
   - screenshots or a short screen recording for any UI change.
5. Respond to review comments. A maintainer will merge the pull request once it is approved.

## Design and assets

Design references, such as the mockups in `stitch_compose_music_player`, are guides for the intended look. If your change departs from a design, say why in the pull request.

## Questions

If you're unsure about anything, open an issue or start a discussion. There are no silly questions.
