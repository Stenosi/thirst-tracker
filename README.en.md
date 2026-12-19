# Thirst Tracker 💧

<p align="center">
  <a href="README.md"><img src="https://img.shields.io/badge/Italiano-555555?style=for-the-badge" alt="Italiano"></a>
  <a href="README.en.md"><img src="https://img.shields.io/badge/English-0b7fc1?style=for-the-badge" alt="English"></a>
</p>

**The app that reminds you to drink, with real moving water on your screen.**

Every glass you log pours in from the top and raises the level. Tilt your phone and the water stays level, shake it and waves hit the edges and break into pieces, lay it on a table and you look at it from above. Reach your goal and the screen is full.

> The app itself is currently in Italian. English and other languages are planned.

<p align="center">
  <img src="docs/screenshots/principale.jpg" width="24%" alt="Main screen">
  <img src="docs/screenshots/inclinato.jpg" width="24%" alt="Water stays level when you tilt the phone">
  <img src="docs/screenshots/sul-tavolo.jpg" width="24%" alt="Top view with the phone on a table">
  <img src="docs/screenshots/aggiungi.jpg" width="24%" alt="Adding a bottle">
  <img src="docs/screenshots/widget.jpg" width="24%" alt="Widget with bottles">
</p>

## Features

**The water**
- Real-time physics: ripples, waves bouncing off the walls, splashes that break off and merge back.
- Follows the accelerometer and gyroscope. Side view when the phone is upright, top view when it lies flat.
- Touch it for ripples and bubbles. The level only changes when you drink.
- Dry screen at zero, completely full at your goal.

**The log**
- Add a glass with one tap, or a 500 ml, 1, 1.5 or 2 L bottle: a quarter, half, three quarters or all of it.
- 3D glass and bottles, to scale: the glass on the button empties as the water falls (can be turned off in Options).
- The more you drink, the more drops fall.
- Goal in glasses or by amount, in metric units (ml, litres) or imperial (US or UK fluid ounces and gallons).
- Day streak, best streak, monthly calendar and day-by-day history: tap a day to see what you drank and when.
- Export your history to a file and import it on another phone or after a reinstall.
- Undo the last drink; press and hold to remove several.

**Beyond the app**
- Reminders every 1, 2 or 3 hours, daytime only and only while you are short of your goal.
- Home screen widget showing what you drank in real glasses and bottles, picked to fit the widget size. A small bottle in the top left, the largest one that fits your goal, appears once you have finished it (with ×N for more), plus a check mark when you reach your goal; the centre starts over with the rest. Tap it to open the app.
- Today's water as your live wallpaper: it only moves while you can see it.
- The app is in Italian and English, defaulting to your phone's language, with a choice in Options.
- "Liquid glass" interface: glass buttons and sheets that bend the water behind them.
- After a few seconds the controls fade away and only the water remains.

**Your way** (in Options): language and units; smoothness Saver (30 fps), Balanced (60 fps) or Max (your screen's refresh rate, 120 Hz and up); automatic, always upright or always top view; motion sensors on or off (in Saver they stay off and the water sits upright and still); vibration; auto-hiding controls.

## Install

You need a phone running **Android 7 or later**.

1. On your phone, open the [latest release](https://github.com/Stenosi/thirst-tracker/releases/latest).
2. Download the `.apk` file and open it.
3. Allow the installation when Android asks.

**Updates:** in Options tap "Cerca aggiornamenti" (check for updates). The new version installs over the old one and keeps your data.

## Privacy

No account, no ads, no tracking. What you log stays on your phone (unless you export the file) (and in your Android backup, if you use it). The app goes online only when you check for updates, and only to GitHub.

## What's new

### 0.1.9
- Widget: the small corner bottle is now the one closest to your goal (rounded down), and a check mark shows once you reach it.

### 0.1.8
- The app is also in English, with a language choice in Options (default: your phone's language).
- Units: ml and litres, US ounces and gallons, UK ounces and gallons.
- Tap a day in the calendar to see that day's drinks.
- Export and import your data.
- With Saver smoothness the sensors stay off and the water sits upright and still. With the phone in battery saver the app uses Saver; if you pick another smoothness, your choice stays until the phone leaves battery saver.
- Widget: past 2 litres a small finished 2 L bottle appears with a count.

### 0.1.7
- 3D containers: emptying glass on the button, four bottles in the sheet (330 ml removed), option to turn them off.
- New widget: shows your water in containers and opens the app.
- When the phone is in battery saver the app starts in Saver smoothness; you can change it for that session.
- The history remembers which container you used.

### 0.1.6
- New "Fluidità" (smoothness) option: Saver, Balanced (default) or Max.

### 0.1.5
- Press and hold "Undo" to empty quickly.
- Live wallpaper only works while visible, at 30 fps, still in recent apps and in battery saver; gentler reaction to swiping.
- App capped at 60 fps to save battery.
- Slightly smaller drop in the icon.
- README in English too.

### 0.1.4
- Auto-hiding controls, goal in millilitres, bottles by quarters, reminders, widget, live wallpaper, monthly calendar.

### 0.1.3
- Waves that travel to the sides, splashes, liquid glass interface.

### 0.1.2
- History, streak, in-app updates.

### 0.1.1
- First version.

## Coming next
More liquids (tea, coffee with crema, cola, sparkling water), more containers, more languages and imperial units. See the [ideas](docs/idee.md) (in Italian).

## For developers
Kotlin, Jetpack Compose and OpenGL ES 3, with no external graphics libraries.

```bash
./gradlew testReleaseUnitTest assembleRelease
```

Requires JDK 17+ and Android SDK 36.
