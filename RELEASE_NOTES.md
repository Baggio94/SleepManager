# SleepManager 0.8.2

SleepManager 0.8.2 adds a **7-day battery history**, makes the app **smoother**, and improves reliability.

## What's New

- **Battery history** in Stats: see battery level alongside awake and standby periods, charging, lid and external display over the last 24 hours or 7 days. Tap the chart to inspect any period, including how much battery standby used per hour. History stays on your device. Thanks to @gildor for the recording work.

## What's Improved

- Smoother Home scrolling: device and app checks no longer run while the screen is drawing, and live updates wait until a swipe has settled.
- The navigation drawer now opens from the menu button only, so diagonal swipes on Home always scroll.
- Faster, smaller release build (about a third of the previous size).
- More robust background service on stop and when closed-lid monitoring starts.
- Fixed "Quickstep has stopped" on wake for some handhelds using a light theme with Battery Saver during sleep and a third-party home app.

## Compatibility

- SleepManager **0.8.2 / versionCode 572**
- SleepManager Helper **1.1.7 / versionCode 1121** (unchanged)
- Android **9 / API 28 or newer**
- Existing settings are retained when updating an official signed build.

## Installation and Updating

Install **SleepManager-0.8.2.apk** over your existing official version, or update through **About → Updates**. No Helper update is required if you already have 1.1.7.

> [!WARNING]
> **AYANEO / KONKR devices with DuraSpeed:** disable DuraSpeed in Android Settings. Battery usage set to Unrestricted does not override DuraSpeed's background restrictions.
