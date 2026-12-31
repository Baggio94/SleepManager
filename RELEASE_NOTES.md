# SleepManager 1.0.0

**Quiet on sleep. Ready on wake.**

SleepManager 1.0.0 brings a **new interface**, full **controller support**, a **sleep report** after each long sleep, and options that let a device sleep deeply **with a game open**.

## What's New

- **New interface.** Home shows how well the device last slept. Every option is on the Sleep page, sorted by subject, and only what works on your device is shown.
- **Setup in one press.** First launch offers a recommended setup, and Device check lists what still needs attention, with a button for each item.
- **Controller support.** Every action works with a controller as well as with a finger, on wide, 4:3, square and vertical screens.
- **Sleep report.** After a sleep of at least 10 minutes, see how much of it was deep sleep, how much battery was used and which app kept the device awake.
- **Pause game sound.** Many emulators keep a silent sound output open, which stops the device from sleeping deeply. SleepManager pauses it during sleep and restarts it on wake. Games that play sound through AAudio cannot be paused this way.
- **Close apps during sleep.** Choose the apps to close each time the device sleeps. None is chosen by default.
- **Protect the open game** from the firmware's "Clean process when standby", and **Fix status bar on wake** on the Odin 3.
- **Battery Saver on more devices.** ANBERNIC devices with "Run Shell" and AYANEO and KONKR devices with "Root Script" can use it after a one-time setup, without a computer.
- **New icon** for SleepManager, the Helper and the Quick Settings tile, with themed icon support.

The game and app options need direct system control, which recent compatible AYN and Retroid devices have.

## What's Fixed

- Wi-Fi no longer stays on for the whole sleep when RAOfflineProxy cannot be controlled, is busy or does not answer.
- Wi-Fi and Bluetooth no longer stay on when the device goes back to sleep right after a wake.
- An app uninstalled during sleep no longer blocks the next sleeps.
- With **Only when unplugged**, unplugging the device while it sleeps now starts the sleep actions.

The [changelog](https://github.com/Baggio94/SleepManager/blob/main/CHANGELOG.md) lists every change.

## Compatibility

- SleepManager **1.0.0 / versionCode 577**
- SleepManager Helper **1.1.8 / versionCode 1122**
- Android **9 / API 28 or newer**
- Existing settings are retained when updating an official signed build.

## Installation and Updating

Install **SleepManager-1.0.0.apk** over your existing official version, or update through **About → Updates**. If your device uses the Helper, update it to 1.1.8 as well: it fixes Bluetooth staying on after a very short wake.

> [!NOTE]
> SleepManager now appears in recent apps. If swiping it away stops it on your device, turn on **About → Settings → Hide from recent apps**.

> [!WARNING]
> **AYANEO / KONKR devices with DuraSpeed:** disable DuraSpeed in Android Settings. Battery usage set to Unrestricted does not override DuraSpeed's background restrictions.
