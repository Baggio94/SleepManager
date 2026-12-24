package com.med.sleepmanager.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.med.sleepmanager.R
import com.med.sleepmanager.ui.AppSection
import com.med.sleepmanager.ui.controller.ControllerHint
import com.med.sleepmanager.ui.controller.LocalController
import com.med.sleepmanager.ui.controller.focusRing
import com.med.sleepmanager.ui.feedbackClick
import com.med.sleepmanager.ui.iconRes
import com.med.sleepmanager.ui.labelRes

private val ItemShape = RoundedCornerShape(16.dp)

@Composable
internal fun SideNavigation(
    current: AppSection,
    onSelect: (AppSection) -> Unit
) {
    Column(
        modifier = Modifier
            .width(84.dp)
            .fillMaxHeight()
            .testTag("side_navigation")
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .verticalScroll(rememberScrollState())
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AppSection.entries.forEach { section ->
            NavigationItem(
                section = section,
                selected = section == current,
                onSelect = onSelect,
                modifier = Modifier.width(70.dp).heightIn(min = 58.dp)
            )
        }
    }
}

@Composable
internal fun BottomNavigation(
    current: AppSection,
    onSelect: (AppSection) -> Unit
) {
    val controller = LocalController.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("bottom_navigation")
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (controller.active) ButtonBadge("L1")
        AppSection.entries.forEach { section ->
            NavigationItem(
                section = section,
                selected = section == current,
                onSelect = onSelect,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp)
            )
        }
        if (controller.active) ButtonBadge("R1")
    }
}

@Composable
private fun NavigationItem(
    section: AppSection,
    selected: Boolean,
    onSelect: (AppSection) -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val content = if (selected) colors.onPrimary else colors.onSurfaceVariant
    val action = feedbackClick { onSelect(section) }
    Column(
        modifier = modifier
            .testTag("nav_${section.name.lowercase()}")
            // The gap keeps the ring visible around the selected page.
            .focusRing(ItemShape)
            .padding(4.dp)
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) colors.primary else colors.surfaceContainerLow)
            .selectable(selected = selected, role = Role.Tab, onClick = action)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically)
    ) {
        Icon(
            painterResource(section.iconRes),
            contentDescription = null,
            modifier = Modifier.size(22.dp),
            tint = content
        )
        Text(
            stringResource(section.labelRes),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/** What the buttons do here. Only shown while a controller is in use. */
@Composable
internal fun ControllerHints(showPages: Boolean) {
    val controller = LocalController.current
    if (!controller.active) return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(32.dp)
            .testTag("controller_hints"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(18.dp, Alignment.End)
    ) {
        when (controller.hint) {
            ControllerHint.DEFAULT -> {
                Hint(stringResource(R.string.hint_select), "A")
                Hint(stringResource(R.string.hint_back), "B")
                if (showPages) Hint(stringResource(R.string.hint_change_page), "L1", "R1")
            }
            ControllerHint.ADJUST -> {
                Hint(stringResource(R.string.hint_change), "◀", "▶")
                Hint(stringResource(R.string.hint_back), "B")
                if (showPages) Hint(stringResource(R.string.hint_change_page), "L1", "R1")
            }
            ControllerHint.CHART -> {
                Hint(stringResource(R.string.hint_move_in_time), "◀", "▶")
                Hint(stringResource(R.string.hint_leave_chart), "B")
            }
        }
    }
}

@Composable
private fun RowScope.Hint(text: String, vararg buttons: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        buttons.forEach { ButtonBadge(it) }
        Text(
            text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ButtonBadge(text: String) {
    Text(
        text,
        modifier = Modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.onSurfaceVariant)
            .widthIn(min = 22.dp)
            .padding(horizontal = 6.dp, vertical = 3.dp),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.surface,
        textAlign = TextAlign.Center
    )
}
