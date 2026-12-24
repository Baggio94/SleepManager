package com.med.sleepmanager.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.med.sleepmanager.R
import com.med.sleepmanager.ui.controller.focusRing
import com.med.sleepmanager.ui.feedbackClick
import com.med.sleepmanager.update.HelperUpdateInfo
import com.med.sleepmanager.update.UpdateInfo

@Composable
internal fun UpdateAvailableCard(
    update: UpdateInfo?,
    helperUpdate: HelperUpdateInfo?,
    onUpdate: () -> Unit,
    onReleaseNotes: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("update_available_card"),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            val compact = maxWidth < 520.dp

            if (compact) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    UpdateAvailableText(
                        update = update,
                        helperUpdate = helperUpdate
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        UpdateAvailableActions(
                            onUpdate = onUpdate,
                            onReleaseNotes = onReleaseNotes
                        )
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        UpdateAvailableText(
                            update = update,
                            helperUpdate = helperUpdate
                        )
                    }
                    UpdateAvailableActions(
                        onUpdate = onUpdate,
                        onReleaseNotes = onReleaseNotes
                    )
                }
            }
        }
    }
}

@Composable
private fun UpdateAvailableText(
    update: UpdateInfo?,
    helperUpdate: HelperUpdateInfo?
) {
    Text(
        stringResource(
            if (update != null && helperUpdate != null) {
                R.string.updates_available
            } else {
                R.string.update_available
            }
        ),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold
    )
    Text(
        when {
            update != null && helperUpdate != null ->
                stringResource(
                    R.string.update_main_and_helper_available,
                    update.versionName,
                    helperUpdate.versionName
                )
            update != null ->
                stringResource(
                    R.string.update_main_available,
                    update.versionName
                )
            helperUpdate != null ->
                stringResource(
                    R.string.update_helper_available,
                    helperUpdate.versionName
                )
            else -> stringResource(R.string.update_generic_available)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer
    )
}

@Composable
private fun UpdateAvailableActions(
    onUpdate: () -> Unit,
    onReleaseNotes: (() -> Unit)?
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        OutlinedButton(
            onClick = feedbackClick(onUpdate),
            modifier = Modifier.focusRing(CircleShape)
        ) {
            Text(
                stringResource(R.string.update_action),
                fontWeight = FontWeight.SemiBold
            )
        }
        if (onReleaseNotes != null) {
            TextButton(
                onClick = feedbackClick(onReleaseNotes),
                modifier = Modifier.focusRing(CircleShape)
            ) {
                Text(stringResource(R.string.release_notes))
            }
        }
    }
}
