# Charnet — Amper + Compose Desktop

Charnet is a Kotlin/JVM desktop productivity-pet app built with Jetpack Compose for Desktop and Material 3. This version uses **JetBrains Amper** as its build/run tool; it does not use Gradle build scripts.

## Requirements

- IntelliJ IDEA with the Amper plugin enabled (use an IDE version compatible with your installed Amper plugin).
- Internet access for the first dependency and JDK provisioning download.
- macOS (Apple Silicon supported).

The Amper module requests Eclipse Temurin JDK 17 and can provision it automatically when it is not already installed.

## Open in IntelliJ IDEA

1. Extract the ZIP.
2. In IntelliJ IDEA, choose **File → Open** and select this `Charnet-Amper` folder (the folder containing `module.yaml`).
3. Accept the Amper project import/sync prompt and wait for dependencies to resolve.
4. Open `module.yaml` and use the Run gutter action, or open the Amper tool window and run the `run` task for this module.

Do not open or run the old Gradle configuration. This Amper project intentionally has no `build.gradle.kts` or `settings.gradle.kts`.

## Run from macOS Terminal

From this folder, install the Amper wrapper once:

```sh
./setup-amper-macos.sh
```

Then run the app:

```sh
./amper run
```

Or use the convenience script:

```sh
./run-macos.sh
```

Build without launching:

```sh
./amper build
```

## Source layout

The existing Kotlin files are preserved under `src/main/kotlin/charnet/`. `layout: maven-like` tells Amper to use this standard JVM source layout.

## Features in the current source

- Cozy room and customizable pet/room items
- Pomodoro focus timer and notebook/task tracking
- Wordle, Flag Guesser, Color Matcher, Pong and Cat Dash mini-games (each break game has a 5-minute limit)
- Shop, streak tracking, achievement badges, focus-time totals, task totals, and mini-game win-rate statistics
- Local save data

Note: this is a JVM Compose Desktop application running on macOS, not a native macOS/Swift app. Amper manages the JVM app and Compose dependencies.


## Artwork files

All artwork lives in `assets/` — see `assets/README.md` for what each file is used for.

- The shop sells the real files in `assets/shop/` (room decor) and `assets/shop/catacessories/` (cat outfits).
- Room decorations can be **moved** (drag), **resized** (drag the corner dot, scroll, or the − / + buttons)
  and sent to the front or back. The cat and its outfit are always drawn in front of decorations;
  wings and the back of capes are drawn behind the cat.
- Cat Dash and Pong use `cat.png` (Cat Dash also shows the outfit you are wearing, on your `background.png`).

## Flag Guesser

Put flag pictures in `assets/flags/` and the file names become the country names
(`south_korea.png` -> "South Korea"). See `assets/flags/README.md`. With no pictures there,
the built-in drawn flags are used.
