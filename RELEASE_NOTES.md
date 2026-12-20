# SleepManager 0.9.0

SleepManager 0.9.0 adds a **7-day battery history**, makes the app **smoother**, and improves reliability.

## What's New

- **Battery history** in Stats: battery level over the last 24 hours or 7 days, with awake, charging, lid closed and external display shown as simple tracks. Slide your finger across the chart to inspect any moment: battery change, drain per hour and false wakes. The summary shows total standby time, average standby drain and false wakes blocked. History stays on your device.

## What's Improved

- Smoother Home scrolling: device and app checks no longer run while the screen is drawing, and live updates wait until a swipe has settled.
- The navigation drawer now opens from the menu button only, so diagonal swipes on Home always scroll.
- Faster, smaller release build (about a third of the previous size).
- More robust background service on stop and when closed-lid monitoring starts.

## What's Fixed

- Battery Saver during sleep no longer switches a light or automatic system theme to dark and back on wake. That switch could make the home screen crash ("Quickstep has stopped") behind a third-party launcher such as Cocoon.

## Contributors

- @gildor: behavior and battery history recording (#57)

## Compatibility

- SleepManager **0.9.0 / versionCode 572**
- SleepManager Helper **1.1.7 / versionCode 1121** (unchanged)
- Android **9 / API 28 or newer**
- Existing settings are retained when updating an official signed build.

## Installation and Updating

Install **SleepManager-0.9.0.apk** over your existing official version, or update through **About → Updates**. No Helper update is required if you already have 1.1.7.

> [!WARNING]
> **AYANEO / KONKR devices with DuraSpeed:** disable DuraSpeed in Android Settings. Battery usage set to Unrestricted does not override DuraSpeed's background restrictions.
