# The Common Room

[![License: MIT](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)
[![Android TV 9+](https://img.shields.io/badge/Android%20TV-9%2B-3ddc84.svg?logo=android&logoColor=white)](#install)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff.svg?logo=kotlin&logoColor=white)](#how-it-is-built)
[![Buy Me a Coffee](https://img.shields.io/badge/Buy%20me%20a-coffee-ffdd00.svg?logo=buy-me-a-coffee&logoColor=black)](https://www.paypal.com/ncp/payment/W8SPJFJ24J2TN)

A home screen and screensaver for Android TV that looks like a room in a magical school, instead of a wall of adverts.
No account, no ads, no tracking.

![The home screen](docs/screens/home.jpg)

## What it does

- **Home:** six framed pictures, ending with Goodnight, the time, and your family's name under the crest. The room changes with the time of day.
- **Gallery and screensaver:** your own photos from a USB stick or the TV, or nature and famous places from Wikimedia Commons, with the time and, if you like, the weather.
- **Music:** your own songs, internet radio (mostly Hindi and devotional stations), and fireplace, rain, storm and forest sounds. Controls also appear on the home screen and the screensaver.
- **Reminders:** once or repeating, shown with a soft chime, even over other apps. Add them with the remote, or from a phone by scanning a code on the TV.
- **All Apps:** every app on the TV, plus TV Settings and the HDMI inputs.

| | |
|---|---|
| ![Gallery](docs/screens/gallery.jpg) | ![Music](docs/screens/music.jpg) |
| ![Music controls on the home screen](docs/screens/home-with-music.jpg) | ![Reminders](docs/screens/reminders.jpg) |

It is made to be light: it is tested on a TV with 1 GB of memory.

## Install

There is no ready-made download yet, so you build it yourself. You need JDK 17, the Android SDK (API 36) and `adb`.

1. Get the code:

   ```sh
   git clone https://github.com/mr-ravi26/lumos-home.git
   cd lumos-home
   ```

2. Choose the name shown above "Common Room". Put it in a file called `local.properties` in the project folder, which git ignores:

   ```properties
   familyName=The Smiths'
   ```

   If the build cannot find the Android SDK, add `sdk.dir=/path/to/Android/sdk` to the same file.

3. Build it:

   ```sh
   ./gradlew :app:assembleTrial
   ```

4. Turn on developer options and network (or USB) debugging on the TV, then install, using your TV's address:

   ```sh
   adb connect <tv-address>:5555
   adb install -r app/build/outputs/apk/trial/app-trial.apk
   ```

5. Open **The Common Room** from the TV's apps.

**The Home button:** on the TVs tested so far, it still opens Google's launcher, because Android gives that launcher priority.
So that the TV still starts in the Common Room, the app opens itself when the TV has started, with a short opening of the crest and your family's name.
To use the gallery as your screensaver, see [device notes](docs/device-notes.md#screensaver).

**Goodnight:** the Goodnight shortcut puts out the light, then opens the TV's own power menu, where you turn the TV off. Android only lets an app open that menu through an accessibility service, so switch it on once in the TV's Settings, under Accessibility, as **Common Room Goodnight**. It reads nothing on the screen and can do nothing but open the power menu. (The app never turns the screen off itself: on a Xiaomi TV that left the TV unable to wake from the remote.) If your TV's settings leave Accessibility out, switch it on over adb:

```sh
adb shell settings put secure enabled_accessibility_services home.lumos.commonroom/home.lumos.commonroom.core.platform.SleepService
adb shell settings put secure accessibility_enabled 1
```

## Your own pictures

Put a folder called `Gallery` at the top of a USB stick, or in the TV's own `Pictures` folder:

```text
Gallery/
├── Family/
│   ├── Beach Trip/
│   └── Mountain Trip/
├── Space/
└── Places/
```

Open **Gallery** to see all your folders, next to the Common Room, Nature and Famous Places. Choose one to show it now, or to use it as the screensaver. With "All my folders", each time the screensaver starts it picks one album at random and shows only that one.
A picture with a real name, such as `Castle Grounds.jpg`, shows that name. Otherwise the album's name is shown.

[usb-stick/](usb-stick/) has a starter set, and [painting-prompts.md](docs/painting-prompts.md) has prompts for making oil paintings of India.

## Privacy

- Your photos, songs and reminders stay on the TV and your USB stick.
- The internet is used only for online pictures, radio, and weather if you choose a town. Only that town's position, or the name you search for, is sent to the weather service.
- The phone page for reminders runs on the TV itself, and only while its code is on screen.

## How it is built

Kotlin, Jetpack Compose for TV, Room, DataStore, Media3 and Coil, in one module:

| Folder in `app/src/main/java/home/lumos/commonroom` | What is in it |
|---|---|
| `app` | Start-up and moving between screens |
| `core` | Design, saved data, network, Android helpers |
| `engine` | Music, reminders, room effects |
| `feature` | One folder for each screen |

Run the tests with `./gradlew :app:testDebugUnitTest`.

More: [product requirements](docs/PRD-v1.0.txt) · [device notes](docs/device-notes.md) · [credits](docs/CREDITS.md)

**Planned:** playlists, routines, profiles, a settings screen and first-run setup.

## Support this project

If it makes your living room nicer, you can buy me a coffee ☕

[![Buy Me a Coffee via PayPal](https://img.shields.io/badge/Buy%20me%20a%20coffee-PayPal-ffdd00?logo=buy-me-a-coffee&logoColor=black&style=for-the-badge)](https://www.paypal.com/ncp/payment/W8SPJFJ24J2TN)

## Credits

The artwork was generated with Google Gemini. Fonts, sounds and online services are listed in [CREDITS.md](docs/CREDITS.md).

The family name and page titles are lettered in [Priestacy](https://www.1001fonts.com/priestacy-font.html) by Muhamad Yusron Billah of [Sronstudio](https://www.sronstudio.com). Many thanks. The font is not included in this repository: download it under its own licence and save it as `app/src/main/assets/fonts/family-name.otf` before building. Without it, the titles use Cinzel Decorative.

This is an unofficial fan project. It is not made, endorsed or supported by J.K. Rowling, Warner Bros. or anyone else who owns rights in Harry Potter.

## License

The code is under the [MIT License](LICENSE). The fonts and sounds keep their own licences, listed in [CREDITS.md](docs/CREDITS.md).
