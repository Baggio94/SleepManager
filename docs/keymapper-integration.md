# Key Mapper integration

SleepManager supports optional **Key Mapper 4.7.0+** mapping control. This integration is off by default.

## Setup
1. Install Key Mapper **4.7.0 or newer** and enable its accessibility service.
2. Enable **Key Mapper** under SleepManager's **App Integrations**.

## Sleep and wake
- When mappings are active at sleep, SleepManager sends a pause request.
- On wake, SleepManager requests a resume only if it previously requested that pause.
- Mappings that were already paused remain paused after wake.
- When the mapping state is unknown, SleepManager leaves it unchanged instead of sending a blind pause request.
- These controls never stop Key Mapper's process, disable its accessibility service or remove mappings.

## State protocol
Key Mapper announces its current mapping state when it changes, its process starts or the accessibility service starts:

- Action: `io.github.sds100.keymapper.ACTION_MAPPINGS_STATE_CHANGED`
- Boolean extra: `io.github.sds100.keymapper.EXTRA_MAPPINGS_PAUSED`

SleepManager sends explicit `ACTION_PAUSE_MAPPINGS` and `ACTION_RESUME_MAPPINGS` requests to Key Mapper's public `PauseMappingsBroadcastReceiver`.

Key Mapper cannot be asked for its state. When it was already running before SleepManager was installed, the state is still unknown when the option is turned on. SleepManager then:
1. Sends `ACTION_TRIGGER_KEYMAP_BY_UID` without a key map id. It does nothing, but a stopped Key Mapper starts and announces its state.
2. If nothing was announced after two seconds, sends `ACTION_TOGGLE_MAPPINGS`, reads the announced state and puts mappings back as they were. This takes about half a second.

This happens only when the option is turned on, never during sleep. Without an answer, a second toggle undoes the first one and the state stays unknown.

Mapping-state observations are valid only for the current Android boot. SleepManager records when it owns a pause request and preserves that restore ownership through service recovery. An outgoing request does not itself confirm successful delivery.

## Troubleshooting
If the integration displays **Open Key Mapper once so it can be paused**, turn the integration off and on again. Verify the accessibility service is enabled and Key Mapper is version 4.7.0 or newer.

Use SleepManager's **Activity log** to inspect pause and restore requests. Confirm actual state changes using Key Mapper's own **Running / Paused** status.

Protocol reference: https://github.com/keymapperorg/KeyMapper/issues/2279
