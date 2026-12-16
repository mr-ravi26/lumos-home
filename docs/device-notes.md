# Device notes

What was learned on real hardware and emulators. Useful if you want to run this on an older or cheaper TV.

## Tested on

| Device | Android | Notes |
|---|---|---|
| Xiaomi Mi TV (MiTV-AXSO0) | 9 (API 28) | 32-bit, 1 GB RAM, 1280x720 app screen. The main test device. |
| Phone image emulator at 1920x1080 | 9 (API 28) | There was no Android TV image for API 28 on Apple silicon. |
| Android TV emulator | 14 (API 34) | |

On the Mi TV: cold start about 2.5 to 3 s, home about 10 ms a frame, screensaver about 5 ms. An earlier build used 41 to 72 MB of memory.
With the radio playing, home takes about 19 ms a frame but still draws 60 frames a second.

Not tested yet: a real USB stick (virtual drives work), and many hours of running.

## The Home button

On both Android TV 14 and the Mi TV, the Home button still opens Google's launcher. It registers its Home filter with
priority 2, and Android does not let sideloaded apps go above 0. Holding the HOME role does not change this.
The app does not disable the stock launcher, and you should think twice before doing so yourself.
Open The Common Room from the apps row instead.

## Screensaver

`GalleryDream` shows the gallery as the system screensaver. Reminders that come due are drawn inside it, because Android
draws a screensaver above all other windows. Many TVs hide the setting, so set it with adb:

    adb shell settings put secure screensaver_components home.lumos.commonroom/home.lumos.commonroom.feature.gallery.GalleryDream

    # back to Google's:
    adb shell settings put secure screensaver_components com.google.android.backdrop/com.google.android.backdrop.Backdrop

With music playing, OK pauses or plays, left and right change the song or station, and Back closes the screensaver.

## Reminders over other apps

This needs the "display over other apps" permission. If the TV has no page for it:

    adb shell appops set home.lumos.commonroom SYSTEM_ALERT_WINDOW allow

Adding a reminder from a phone uses a small page served by the TV, only while the QR code is on screen, and protected by a
secret in the code. It is plain HTTP, so use it on a home network you trust.

## Remote

The Mi TV remote has no Menu key, so everything can be reached with the D-pad, OK and Back.

## Design notes from the TV

- Dark red shows as pink on this TV. Chosen items are gold or bronze, and brown on parchment.
- A pressed item glows for about a third of a second. Screens open 170 ms after OK, so the glow is seen first.
