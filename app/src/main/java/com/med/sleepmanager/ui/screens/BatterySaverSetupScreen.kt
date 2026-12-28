package com.med.sleepmanager.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.med.sleepmanager.R
import com.med.sleepmanager.device.BatterySaverSettings
import com.med.sleepmanager.device.BatterySaverSetup
import com.med.sleepmanager.ui.components.MainButton
import com.med.sleepmanager.ui.components.QuietButton
import com.med.sleepmanager.ui.components.SettingsCard
import com.med.sleepmanager.ui.controller.readable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Prepares the file and says what to do on the firmware's own page, which
 * SleepManager cannot change. It leaves on its own once the permission is there.
 */
@Composable
internal fun BatterySaverSetupPage(
    onOpenRunShell: () -> Unit,
    onReady: () -> Unit,
    onLater: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ready by rememberUpdatedState(onReady)
    var tried by rememberSaveable { mutableStateOf(false) }
    var preparing by remember { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }

    val notDone = stringResource(R.string.battery_saver_setup_not_done)
    val notSaved = stringResource(R.string.battery_saver_setup_not_saved)

    // Back from the firmware page, or already allowed from a computer.
    val windowFocused = LocalWindowInfo.current.isWindowFocused
    LaunchedEffect(windowFocused) {
        if (!windowFocused) return@LaunchedEffect
        when {
            BatterySaverSettings.permissionGranted(context) -> ready()
            tried && !preparing -> message = notDone
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SettingsCard {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    stringResource(R.string.battery_saver_setup_why, deviceName),
                    style = MaterialTheme.typography.bodyLarge
                )
                MainButton(
                    stringResource(R.string.battery_saver_setup_action),
                    onClick = {
                        if (!preparing) {
                            preparing = true
                            message = null
                            scope.launch {
                                val saved =
                                    withContext(Dispatchers.IO) { BatterySaverSetup.saveScript(context) }
                                if (saved) {
                                    tried = true
                                    onOpenRunShell()
                                } else {
                                    message = notSaved
                                }
                                preparing = false
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("open_run_shell")
                )
                QuietButton(
                    stringResource(R.string.helper_install_later),
                    onLater,
                    Modifier.align(Alignment.CenterHorizontally)
                )
                message?.let {
                    Text(
                        it,
                        modifier = Modifier.testTag("battery_saver_setup_status"),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }
        SettingsCard(Modifier.readable()) {
            Column(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    stringResource(R.string.battery_saver_setup_steps),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Step(1, R.string.battery_saver_setup_choose, R.string.battery_saver_setup_choose_text)
                Step(2, R.string.battery_saver_setup_run, R.string.battery_saver_setup_run_text)
                Text(
                    stringResource(R.string.battery_saver_setup_scope),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
