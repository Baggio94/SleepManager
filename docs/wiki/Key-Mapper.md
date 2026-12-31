# Key Mapper

With **Key Mapper 4.7.0 or newer**, SleepManager can pause active key mappings during sleep and resume them on wake.

- Install or update Key Mapper, then enable **Key Mapper** in SleepManager, under **Sleep → App integrations**. The integration is **off by default**.
- SleepManager uses Key Mapper's mapping-state broadcasts to check whether mappings are **Running** or **Paused** before taking action.
- If mappings were already paused manually, SleepManager leaves them paused, including after wake.
- When you turn the integration on, SleepManager checks the mapping state by itself. Mappings may be interrupted for about half a second. If the state is still unknown, SleepManager makes **no automatic pause request**.
- SleepManager pauses/resumes mappings through Key Mapper's supported interface. It does **not** disable Key Mapper's accessibility service, stop its process or remove mappings.

Only Key Mapper **4.7.0+** exposes the state API needed for this integration. Older versions are not compatible.

See the [technical integration contract](https://github.com/Baggio94/SleepManager/blob/main/docs/keymapper-integration.md).
