/*
 * Copyright 2021, Lawnchair
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package app.lawnchair.ui.preferences.components.controls

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.preferences.rememberTransformAdapter
import app.lawnchair.ui.preferences.components.layout.PreferenceTemplate
import app.lawnchair.ui.theme.LawnchairTheme
import app.lawnchair.ui.util.preview.PreferenceGroupPreviewContainer
import app.lawnchair.ui.util.preview.PreviewLawnchair
import com.android.launcher3.R
import kotlin.math.roundToInt

@Composable
fun SliderPreference(
    label: String,
    adapter: PreferenceAdapter<Int>,
    valueRange: ClosedRange<Int>,
    step: Int,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    enabled: Boolean = true,
    description: String? = null,
) {
    val transformedAdapter = rememberTransformAdapter(
        adapter = adapter,
        transformGet = { it.toFloat() },
        transformSet = { it.roundToInt() },
    )
    val start = valueRange.start.toFloat()
    val endInclusive = valueRange.endInclusive.toFloat()
    SliderPreference(
        label = label,
        adapter = transformedAdapter,
        valueRange = start..endInclusive,
        step = step.toFloat(),
        showAsPercentage = showAsPercentage,
        showUnit = showUnit,
        enabled = enabled,
        description = description,
    )
}

@Composable
fun SliderPreference(
    label: String,
    adapter: PreferenceAdapter<Float>,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    modifier: Modifier = Modifier,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    enabled: Boolean = true,
    description: String? = null,
) {
    var adapterValue by adapter

    SliderPreference(
        label = label,
        value = adapterValue,
        onValueChangeFinished = { newValue ->
            if (enabled) adapterValue = newValue
        },
        valueRange = valueRange,
        step = step,
        modifier = modifier,
        showAsPercentage = showAsPercentage,
        showUnit = showUnit,
        enabled = enabled,
        description = description,
    )
}

@Composable
private fun SliderPreference(
    label: String,
    value: Float,
    onValueChangeFinished: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    step: Float,
    modifier: Modifier = Modifier,
    showAsPercentage: Boolean = false,
    showUnit: String = "",
    enabled: Boolean = true,
    description: String? = null,
) {
    var sliderValue by remember { mutableFloatStateOf(value) }
    var showDialog by remember(enabled) { mutableStateOf(false) }
    val currentlyEnabled by rememberUpdatedState(enabled)
    var textInput by remember { mutableStateOf("") }

    DisposableEffect(value) {
        sliderValue = value
        onDispose { }
    }

    if (showDialog && enabled) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text(text = label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val unitStr = if (showAsPercentage) "%" else showUnit
                    val rangeStart = if (showAsPercentage) "${(valueRange.start * 100).roundToInt()}" else valueRange.start.toString()
                    val rangeEnd = if (showAsPercentage) "${(valueRange.endInclusive * 100).roundToInt()}" else valueRange.endInclusive.toString()
                    Text(
                        text = stringResource(
                            id = R.string.slider_input_dialog_prompt,
                            label,
                            rangeStart,
                            rangeEnd,
                            if (unitStr.isNotEmpty()) " $unitStr" else "",
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { inputStr -> if (currentlyEnabled) textInput = inputStr },
                        enabled = enabled,
                        singleLine = true,
                        label = { Text(text = label) },
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = enabled,
                    onClick = {
                        if (!currentlyEnabled) return@TextButton
                        textInput.toFloatOrNull()?.let { enteredValue ->
                            val normalizedValue = if (showAsPercentage) enteredValue / 100f else enteredValue
                            val clamped = normalizedValue.coerceIn(valueRange.start, valueRange.endInclusive)
                            sliderValue = clamped
                            onValueChangeFinished(clamped)
                        }
                        showDialog = false
                    },
                ) {
                    Text(text = stringResource(id = android.R.string.ok))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(text = stringResource(id = android.R.string.cancel))
                }
            },
        )
    }

    PreferenceTemplate(
        title = {
            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = label,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 8.dp),
                )
                CompositionLocalProvider(
                    LocalContentColor provides MaterialTheme.colorScheme.onSurface,
                    LocalTextStyle provides MaterialTheme.typography.bodyLarge,
                ) {
                    val snapVal = snapSliderValue(valueRange.start, if (enabled) sliderValue else value, step)
                    val displayText = if (showAsPercentage) {
                        stringResource(
                            id = R.string.n_percent,
                            (snapVal * 100).roundToInt(),
                        ) + " $showUnit"
                    } else {
                        snapVal.roundToInt().toString() + " $showUnit"
                    }
                    Text(
                        text = displayText,
                        modifier = Modifier
                            .clickable(enabled = enabled) {
                                if (!currentlyEnabled) return@clickable
                                textInput = if (showAsPercentage) {
                                    (snapVal * 100).roundToInt().toString()
                                } else {
                                    snapVal.toString()
                                }
                                showDialog = true
                            }
                            .padding(4.dp),
                        color = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        },
        description = {
            Column {
                Slider(
                    value = if (enabled) sliderValue else value,
                    onValueChange = { newValue -> if (currentlyEnabled) sliderValue = newValue },
                    onValueChangeFinished = { if (currentlyEnabled) onValueChangeFinished(sliderValue) },
                    enabled = enabled,
                    valueRange = valueRange,
                    steps = getSteps(valueRange, step),
                    modifier = Modifier
                        .padding(top = 2.dp, bottom = 12.dp)
                        .padding(horizontal = 10.dp)
                        .height(24.dp),
                )
                description?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                    )
                }
            }
        },
        modifier = modifier.semantics { if (!enabled) disabled() },
        enabled = enabled,
        applyPaddings = false,
    )
}

fun getSteps(valueRange: ClosedFloatingPointRange<Float>, step: Float): Int {
    if (step == 0f) return 0
    val start = valueRange.start.toBigDecimal()
    val end = valueRange.endInclusive.toBigDecimal()
    val decimalSteps = (end - start) / step.toBigDecimal()
    val steps = decimalSteps.toInt()
    require(decimalSteps.compareTo(steps.toBigDecimal()) == 0) {
        "value range must be a multiple of step"
    }
    return steps - 1
}

fun snapSliderValue(start: Float, value: Float, step: Float): Float {
    if (step == 0f) return value
    val distance = value - start
    val stepsFromStart = (distance / step).roundToInt()
    val snappedDistance = stepsFromStart * step
    return start + snappedDistance
}

@PreviewLawnchair
@Composable
private fun SliderPreferencePreview(
    @PreviewParameter(SliderPreferencePreviewParameterProvider::class) sliderValue: Float,
) {
    LawnchairTheme {
        PreferenceGroupPreviewContainer {
            SliderPreference(
                label = "Label",
                value = sliderValue,
                onValueChangeFinished = {},
                valueRange = 0f..1f,
                step = 0.1f,
                showAsPercentage = true,
            )
        }
    }
}

private class SliderPreferencePreviewParameterProvider : PreviewParameterProvider<Float> {
    override val values = sequenceOf(0f, 0.25f, 0.5f, 0.75f, 1f)
}
