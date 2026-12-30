# slot.

When the device goes to sleep, **slot.** may still be sending your save to RomM or downloading a game. SleepManager can let it finish before it turns Wi-Fi off.

This needs a version of slot. that can tell SleepManager what it is doing. With such a version installed, **Sleep → App integrations** shows a **slot.** card, and the wait is on from the start. Turn it off to have Wi-Fi turned off right away.

| slot. is busy with | SleepManager waits at most |
|---|---|
| A save on its way to RomM | 1 minute |
| Achievements on their way to RetroAchievements | 1 minute |
| Its RetroAchievements cache | 5 minutes |
| A game or texture pack download | 30 minutes on battery, 6 hours while plugged in |

- SleepManager waits before it changes anything. Bluetooth, Battery Saver, Tailscale and the sync apps also stay as they are until slot. has finished.
- When slot. is not busy, sleep starts about 3 seconds later than usual, in case a save is about to be sent.
- If you wake the device during the wait, nothing has changed.
- If slot. is closed before it has finished, sleep goes on a few seconds later.
- **Activity** says how long slot. took, or that it was still busy when the time was up.
- SleepManager never closes or controls slot., even when you use **Close apps during sleep**.

Developers can read the [slot. wait API contract](https://github.com/Baggio94/SleepManager/blob/main/docs/slot-wait-api.md).
