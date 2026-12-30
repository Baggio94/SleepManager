# slot. wait API v1

Available starting in SleepManager **1.0.0**.

slot. can tell SleepManager that it still needs the network. SleepManager then waits
before it starts the sleep actions, for a limited time. slot. never controls SleepManager,
and SleepManager never controls slot.

slot. provides this read-only `ContentProvider`:

| Item | Value |
|---|---|
| Authority | `<slot. package>.sleep`, for `fyi.slot.konkr` and `fyi.slot.konkr.beta` |
| Method | `status` |
| Returned Bundle key | `status` (JSON string) |
| Returned Bundle key | `alive` (`Binder`, the same one while slot. runs) |
| Notifications | `ContentResolver.notifyChange` on `content://<authority>` |
| API version | `1` |

```json
{"apiVersion":1,"busy":true,"work":["save"]}
```

- `busy` is true only while the work can make progress. Without Internet, or when a
  server's quota is used up, it is false.
- `work` lists what is in progress:

| `work` | Meaning | Longest wait |
|---|---|---|
| `save` | A save or state on its way to RomM | 1 min |
| `achievements` | Unlocks on their way to RetroAchievements | 1 min |
| `cache` | RetroAchievements cache | 5 min |
| `download` | A game or texture pack | 30 min on battery, 6 h plugged in |

With several, the longest wait applies. An unknown value waits 1 min. Other fields are
ignored. Never include a game title, a server address or an account.

`alive` is an empty `Binder()` that slot. creates once and keeps in a static field, added with
`Bundle.putBinder("alive", alive)`. It carries no data and accepts no command. Android tells
SleepManager when the process that owns it stops. Without it, SleepManager only notices at the
end of the longest wait that slot. was closed or crashed.

## What slot. does

1. Answers from memory, within a second. When the call starts slot.'s process, it starts
   nothing else and answers `"busy":false`.
2. Reports `save` as soon as it is paused, before the save is written, and until the upload
   ends. There is no gap between a save and its state.
3. Goes back to `"busy":false` after a failure too.
4. Calls `notifyChange` whenever `busy` or `work` changes.
5. Keeps its own wake lock during a `download`, and for 2 seconds after the last
   `notifyChange`. For the other kinds of work, SleepManager keeps the device awake.

## What SleepManager does

1. Asks when the screen turns off, after its delay and conditions, and before it changes
   anything: Wi-Fi, Bluetooth, Battery Saver, VPN and sync apps are still as they were.
2. When slot. is not busy, asks once more 3 seconds later, then goes on.
3. When slot. is busy, waits for `notifyChange`, for slot. to stop running, or for the longest
   wait. It does not poll. After slot. stopped, it asks again as in 1 and 2.
4. Goes on when slot. does not answer within 5 seconds, or answers with another
   `apiVersion`.
5. Stops waiting when the device wakes up. Nothing was changed, so nothing has to be put back.

The wait can be turned off in **Sleep → App integrations → slot.**, shown only when slot. has
this provider.
