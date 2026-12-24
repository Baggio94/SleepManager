package com.med.sleepmanager.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.med.sleepmanager.R
import com.med.sleepmanager.ui.components.ControllerHints
import com.med.sleepmanager.ui.components.MainButton
import com.med.sleepmanager.ui.components.QuietButton
import com.med.sleepmanager.ui.controller.controllerScroll

/** "Odin 3", not "AYN Odin3 user": the marketing name when Android has one. */
internal val deviceName: String
    get() =
        Build.MODEL
            .replace(Regex("(?i)^(ayn|retroid|anbernic|ayaneo|mangmi)\\s+"), "")
            .replace(Regex("(?i)^odin(\\d)"), "Odin $1")
            .ifBlank { "handheld" }

@Composable
internal fun SetupScreen(
    options: List<RecommendedOption>,
    onUseRecommended: () -> Unit,
    onChooseMyself: () -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize().testTag("setup_screen")) {
        val sideBySide = maxWidth >= 640.dp
        val height = maxHeight
        val welcomeWidth = maxWidth * 0.43f
        if (sideBySide) {
            Row(Modifier.fillMaxSize()) {
                Box(Modifier.width(welcomeWidth).fillMaxHeight()) {
                    Welcome(Modifier.fillMaxSize().padding(horizontal = 32.dp, vertical = 28.dp))
                }
                val scroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .controllerScroll(scroll)
                        .verticalScroll(scroll)
                        .heightIn(min = height)
                        .padding(horizontal = 28.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Recommended(options)
                    Choices(onUseRecommended, onChooseMyself)
                }
            }
        } else {
            val scroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .controllerScroll(scroll)
                    .verticalScroll(scroll)
                    .heightIn(min = height),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Welcome(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 20.dp))
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Recommended(options)
                    Choices(onUseRecommended, onChooseMyself)
                }
            }
        }
    }
}

@Composable
private fun Welcome(content: Modifier) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.background(colors.primary)) {
        Column(
            modifier = content,
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
        ) {
            Text(
                stringResource(R.string.setup_headline),
                fontSize = 32.sp,
                lineHeight = 37.sp,
                letterSpacing = (-0.5).sp,
                fontWeight = FontWeight.Bold,
                color = colors.onPrimary
            )
            Text(
                stringResource(R.string.setup_description),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onPrimary
            )
            Text(
                stringResource(R.string.setup_save_hint),
                style = MaterialTheme.typography.bodySmall,
                color = colors.onPrimary.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun Recommended(options: List<RecommendedOption>) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            stringResource(R.string.setup_recommended_for, deviceName),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        options.forEach { option ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(
                    painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        stringResource(option.title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        stringResource(option.description),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun Choices(onUseRecommended: () -> Unit, onChooseMyself: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MainButton(
            stringResource(R.string.setup_use_recommended),
            onUseRecommended,
            Modifier.fillMaxWidth().testTag("use_recommended")
        )
        QuietButton(
            stringResource(R.string.setup_choose_myself),
            onChooseMyself,
            Modifier.testTag("choose_myself")
        )
        ControllerHints(showPages = false)
    }
}
