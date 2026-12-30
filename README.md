<img src="screenshots/icon-512.png" width="96" alt="">

# Practice

A meditation timer and a habit tracker in one. For the [Mudita Kompakt](https://mudita.com/products/kompakt/) and other E Ink devices with Android 12 or later.

| | | | |
|---|---|---|---|
| ![The sitting timer](screenshots/1-sit.png) | ![Breathing](screenshots/2-breathe.png) | ![Today's habits](screenshots/3-today.png) | ![The log](screenshots/4-log.png) |

## Features

- **Sit:** any length, with a warm-up and interval bells if you want them.
- **Breathe:** follow a pattern by buzz, tone or screen.
- **Habits:** daily or a few times a week, with rest days.
- **History:** streaks, a month of days and totals.
- **Log:** every sitting is kept, with a note; add ones sat without the phone.
- **Quiet:** turn on Do Not Disturb for each sitting.
- **Backup:** save everything to one file and restore it.

Everything it does, in detail: [the guide](docs/GUIDE.md).

## Good to know

- On a Kompakt, switch Practice on in DuraSpeed to be sure of the bells. [How to](docs/GUIDE.md#one-step-on-a-kompakt).
- Android does not back the app up. Save a backup before you uninstall.

## Install

Download [nikka.apk](https://github.com/wanderwildwood/nikka/releases/latest/download/nikka.apk) and open it on the phone. For updates, use [InkWell](https://github.com/kongeskog/inkwell) or [Obtainium](https://github.com/ImranR98/Obtainium).

## Privacy

The app has no internet permission, so it sends nothing anywhere. What you record stays on the phone unless you save a backup. The full list is in the [privacy policy](PRIVACY.md).

## Building

```
./gradlew assembleRelease
```

Without a signing key of your own in `signing/`, the APK comes out unsigned.

## Credits and license

Written from scratch, with Mudita's [MMD](https://github.com/mudita/MMD). Icons from Material Symbols (Apache 2.0). The bowl sound is made by the app's own [script](tools/make-bowl.py) and is under its license.

[GPL-3.0-only](LICENSE). Questions and ideas: [Discord](https://discord.gg/UMW8yJg7dQ).
