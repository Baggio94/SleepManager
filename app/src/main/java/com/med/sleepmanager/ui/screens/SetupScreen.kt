package com.med.sleepmanager.ui.screens

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.med.sleepmanager.R
import com.med.sleepmanager.rules.DeviceNames
import com.med.sleepmanager.ui.components.ControllerHints
import com.med.sleepmanager.ui.components.HideStatusBar
import com.med.sleepmanager.ui.components.MainButton
import com.med.sleepmanager.ui.components.QuietButton
import com.med.sleepmanager.ui.controller.LocalController
import com.med.sleepmanager.ui.controller.controllerScroll
import kotlinx.coroutines.android.awaitFrame

internal val deviceName: String
    get() = DeviceNames.friendly("${Build.MANUFACTURER} ${Build.BRAND}", Build.MODEL)

@Composable
internal fun SetupScreen(
    options: List<RecommendedOption>,
    onUseRecommended: () -> Unit,
    onChooseMyself: () -> Unit,
    device: String = deviceName
) {
    HideStatusBar()
    BoxWithConstraints(Modifier.fillMaxSize().testTag("setup_screen")) {
        val sideBySide = maxWidth >= 640.dp
        val insets = WindowInsets.safeDrawing.asPaddingValues()
        val height = maxHeight - insets.calculateTopPadding() - insets.calculateBottomPadding()
        // On a low screen, the blue panel only has room for the essentials.
        val low = height < 480.dp
        val welcomeWidth = maxWidth * 0.43f
        if (sideBySide) {
            Row(Modifier.fillMaxSize()) {
                Welcome(
                    modifier = Modifier
                        .width(welcomeWidth)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    content = Modifier
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.Start + WindowInsetsSides.Vertical
                            )
                        )
                        .heightIn(min = height)
                        .padding(
                            horizontal = if (low) 24.dp else 32.dp,
                            vertical = if (low) 16.dp else 28.dp
                        )
                )
                val scroll = rememberScrollState()
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .controllerScroll(scroll)
                        .verticalScroll(scroll)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(
                                WindowInsetsSides.End + WindowInsetsSides.Vertical
                            )
                        )
                        .heightIn(min = height)
                        .padding(horizontal = 28.dp, vertical = if (low) 14.dp else 20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(
                        modifier = Modifier.padding(bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Recommended(options, device)
                        SaveHint()
                    }
                    Choices(onUseRecommended, onChooseMyself)
                }
            }
        } else {
            val scroll = rememberScrollState()
            val screen = maxHeight
            // Small square screens: closer together, so that both buttons show at once.
            val fontScale = LocalDensity.current.fontScale
            val tight = height < (440.dp + 56.dp * options.size) * fontScale
            // Leaves room for the button hints, which come with the first press.
            val smallTitles = height < (364.dp + 48.dp * options.size) * fontScale
            val narrow = maxWidth < 380.dp * fontScale
            val margin = if (tight) 12.dp else 20.dp
            // The options and buttons take what they need at the bottom, where
            // the thumbs are. The welcome fills the rest, so no room is empty.
            Layout(
                modifier = Modifier
                    .controllerScroll(scroll)
                    .verticalScroll(scroll),
                content = {
                    Welcome(
                        modifier = Modifier.fillMaxWidth(),
                        headline =
                            when {
                                !smallTitles -> 32.sp
                                narrow -> 21.sp
                                else -> 24.sp
                            },
                        spacing = if (smallTitles) 6.dp else 16.dp,
                        content = Modifier
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Horizontal + WindowInsetsSides.Top
                                )
                            )
                            .padding(horizontal = 24.dp, vertical = margin)
                    )
                    Column(
                        modifier = Modifier
                            .windowInsetsPadding(
                                WindowInsets.safeDrawing.only(
                                    WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                                )
                            )
                            .padding(horizontal = 24.dp, vertical = margin),
                        verticalArrangement = Arrangement.spacedBy(if (tight) 8.dp else 16.dp)
                    ) {
                        Recommended(
                            options,
                            device,
                            spacing = if (tight) 8.dp else 12.dp,
                            title =
                                if (smallTitles && narrow) {
                                    MaterialTheme.typography.titleMedium
                                } else {
                                    MaterialTheme.typography.titleLarge
                                }
                        )
                        SaveHint()
                        Choices(onUseRecommended, onChooseMyself)
                    }
                }
            ) { (welcome, choices), constraints ->
                val below = choices.measure(constraints.copy(minHeight = 0))
                val above =
                    welcome.measure(
                        constraints.copy(
                            minHeight = (screen.roundToPx() - below.height).coerceAtLeast(0)
                        )
                    )
                layout(constraints.maxWidth, above.height + below.height) {
                    above.place(0, 0)
                    below.place(0, above.height)
                }
            }
        }
    }
}

@Composable
private fun SaveHint() {
    Text(
        stringResource(R.string.setup_save_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun Welcome(
    modifier: Modifier,
    content: Modifier,
    headline: TextUnit = 32.sp,
    spacing: Dp = 16.dp
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.background(colors.primary).then(modifier),
        propagateMinConstraints = true
    ) {
        Column(
            modifier = content,
            verticalArrangement = Arrangement.spacedBy(spacing, Alignment.CenterVertically)
        ) {
            Text(
                stringResource(R.string.setup_headline),
                // On two lines, breaks between the two sentences.
                style = LocalTextStyle.current.copy(lineBreak = LineBreak.Heading),
                fontSize = headline,
                lineHeight = headline * 1.16f,
                letterSpacing = (-0.5).sp,
                fontWeight = FontWeight.Bold,
                color = colors.onPrimary
            )
            Text(
                stringResource(R.string.setup_description),
                style = MaterialTheme.typography.bodyLarge,
                color = colors.onPrimary
            )
        }
    }
}

@Composable
private fun Recommended(
    options: List<RecommendedOption>,
    device: String,
    spacing: Dp = 12.dp,
    title: TextStyle = MaterialTheme.typography.titleLarge
) {
    Column(verticalArrangement = Arrangement.spacedBy(spacing)) {
        Text(
            stringResource(R.string.setup_recommended_for, device),
            style = title,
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
    // With a controller, A works from the first screen on.
    val controller = LocalController.current
    val inputMode = LocalInputModeManager.current
    val recommended = remember { FocusRequester() }
    LaunchedEffect(controller.active) {
        if (controller.active) {
            awaitFrame()
            inputMode.requestInputMode(InputMode.Keyboard)
            runCatching { recommended.requestFocus() }
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        MainButton(
            stringResource(R.string.setup_use_recommended),
            onUseRecommended,
            Modifier.fillMaxWidth().focusRequester(recommended).testTag("use_recommended")
        )
        QuietButton(
            stringResource(R.string.setup_choose_myself),
            onChooseMyself,
            Modifier.testTag("choose_myself")
        )
        ControllerHints(showPages = false)
    }
}
