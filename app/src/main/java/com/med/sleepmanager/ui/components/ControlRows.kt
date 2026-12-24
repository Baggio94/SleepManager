package com.med.sleepmanager.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.med.sleepmanager.R
import com.med.sleepmanager.ui.controller.ControllerHint
import com.med.sleepmanager.ui.controller.LocalController
import com.med.sleepmanager.ui.controller.focusRing
import com.med.sleepmanager.ui.feedbackChange
import com.med.sleepmanager.ui.feedbackClick

private val RowShape = RoundedCornerShape(16.dp)
private val RowMargin = PaddingValues(horizontal = 6.dp, vertical = 2.dp)

/** One option: the whole row reacts to a finger and to the A button. */
@Composable
internal fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    enabled: Boolean = true
) {
    val description = stringResource(R.string.toggle_content_description, title)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(RowMargin)
            .focusRing(RowShape)
            .clip(RowShape)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = feedbackChange(onCheckedChange)
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (icon != null) RowIcon(icon, enabled)
        RowText(title, subtitle, enabled, Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            modifier = Modifier.semantics { contentDescription = description }
        )
    }
}

/** Opens another page or a list. */
@Composable
internal fun LinkRow(
    title: String,
    subtitle: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    emphasized: Boolean = false
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(RowMargin)
            .focusRing(RowShape)
            .clip(RowShape)
            .clickable(role = Role.Button, onClick = feedbackClick(onClick))
            .heightIn(min = 48.dp)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (icon != null) RowIcon(icon, true)
        if (emphasized) {
            Text(
                title,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary
            )
        } else {
            RowText(title, subtitle, true, Modifier.weight(1f))
        }
        Icon(
            painterResource(R.drawable.ic_chevron),
            contentDescription = null,
            modifier = Modifier.size(20.dp),
            tint = MaterialTheme.colorScheme.primary
        )
    }
}

/**
 * A value changed step by step: − and + for a finger, left and right for a
 * controller. The two buttons are not separate stops for the D-pad.
 */
@Composable
internal fun StepperRow(
    title: String,
    subtitle: String?,
    value: String,
    canDecrease: Boolean,
    canIncrease: Boolean,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    tag: String = "stepper"
) {
    val controller = LocalController.current
    val step = feedbackChange(onStep)
    DisposableEffect(controller) {
        onDispose {
            if (controller.hint == ControllerHint.ADJUST) controller.hint = ControllerHint.DEFAULT
        }
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(RowMargin)
            .focusRing(RowShape)
            .onFocusChanged {
                if (it.isFocused) {
                    controller.hint = ControllerHint.ADJUST
                } else if (controller.hint == ControllerHint.ADJUST) {
                    controller.hint = ControllerHint.DEFAULT
                }
            }
            .onPreviewKeyEvent { event ->
                val direction =
                    when (event.key) {
                        Key.DirectionLeft -> -1
                        Key.DirectionRight -> 1
                        else -> return@onPreviewKeyEvent false
                    }
                if (event.type == KeyEventType.KeyDown) {
                    if (if (direction < 0) canDecrease else canIncrease) step(direction)
                }
                true
            }
            .focusable()
            .heightIn(min = 56.dp)
            .padding(start = 12.dp, end = 6.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        RowText(title, subtitle, true, Modifier.weight(1f))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            StepButton(
                "−",
                stringResource(R.string.stepper_less, title),
                canDecrease,
                Modifier.testTag("${tag}_decrease")
            ) { step(-1) }
            Text(
                value,
                modifier = Modifier.widthIn(min = 72.dp).testTag("${tag}_value"),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            StepButton(
                "+",
                stringResource(R.string.stepper_more, title),
                canIncrease,
                Modifier.testTag("${tag}_increase")
            ) { step(1) }
        }
    }
}

@Composable
private fun StepButton(
    symbol: String,
    description: String,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .size(44.dp)
            .alpha(if (enabled) 1f else 0.4f)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
            .focusProperties { canFocus = false }
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            symbol,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun RowIcon(@DrawableRes icon: Int, enabled: Boolean) {
    Icon(
        painterResource(icon),
        contentDescription = null,
        modifier = Modifier.size(24.dp),
        tint = MaterialTheme.colorScheme.primary.copy(alpha = if (enabled) 1f else 0.5f)
    )
}

@Composable
private fun RowText(
    title: String,
    subtitle: String?,
    enabled: Boolean,
    modifier: Modifier
) {
    val alpha = if (enabled) 1f else 0.55f
    Column(modifier) {
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha)
        )
        if (subtitle != null) {
            Text(
                subtitle,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = alpha)
            )
        }
    }
}

/** The one action that matters most on a page. */
@Composable
internal fun MainButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    colors: ButtonColors = ButtonDefaults.buttonColors()
) {
    // The gap keeps the ring visible around a button of the same color.
    Box(modifier.focusRing(RoundedCornerShape(32.dp)).padding(6.dp)) {
        Button(
            onClick = feedbackClick(onClick),
            modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp),
            colors = colors
        ) {
            Text(
                text,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
internal fun QuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .focusRing(CircleShape)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = feedbackClick(onClick))
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
    }
}
