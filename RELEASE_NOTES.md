# SleepManager 0.9.1

SleepManager 0.9.1 fixes Battery Saver staying on after wake.

## What's Fixed

- Battery Saver no longer stays on after wake when the charger was connected and then removed during sleep. Android was turning it back on by itself after charging.

> [!NOTE]
> If Battery Saver is already stuck on, turn it off once in Quick Settings after updating.

## Compatibility

- SleepManager **0.9.1 / versionCode 573**
- SleepManager Helper **1.1.7 / versionCode 1121** (unchanged)
- Android **9 / API 28 or newer**
- Existing settings are retained when updating an official signed build.

## Installation and Updating

Install **SleepManager-0.9.1.apk** over your existing official version, or update through **About → Updates**. No Helper update is required if you already have 1.1.7.

> [!WARNING]
> **AYANEO / KONKR devices with DuraSpeed:** disable DuraSpeed in Android Settings. Battery usage set to Unrestricted does not override DuraSpeed's background restrictions.
