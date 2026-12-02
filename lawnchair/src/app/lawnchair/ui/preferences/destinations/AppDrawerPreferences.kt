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

package app.lawnchair.ui.preferences.destinations

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.lawnchair.allapps.DrawerBlurSupport
import app.lawnchair.preferences.PreferenceAdapter
import app.lawnchair.preferences.customPreferenceAdapter
import app.lawnchair.preferences.getAdapter
import app.lawnchair.preferences.preferenceManager
import app.lawnchair.preferences2.preferenceManager2
import app.lawnchair.ui.preferences.LocalIsExpandedScreen
import app.lawnchair.ui.preferences.components.NavigationActionPreference
import app.lawnchair.ui.preferences.components.SuggestionsPreference
import app.lawnchair.ui.preferences.components.colorpreference.ColorPreference
import app.lawnchair.ui.preferences.components.controls.SliderPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreference
import app.lawnchair.ui.preferences.components.controls.SwitchPreferenceWithPreview
import app.lawnchair.ui.preferences.components.layout.DividerColumn
import app.lawnchair.ui.preferences.components.layout.ExpandAndShrink
import app.lawnchair.ui.preferences.components.layout.PreferenceGroup
import app.lawnchair.ui.preferences.components.layout.PreferenceLayout
import app.lawnchair.ui.preferences.navigation.AppDrawerHiddenApps
import com.android.launcher3.R

object AppDrawerRoutes {
    const val HIDDEN_APPS = "hiddenApps"
}

@Composable
fun AppDrawerPreferences(
    modifier: Modifier = Modifier,
) {
    val prefs = preferenceManager()
    val prefs2 = preferenceManager2()
    val context = LocalContext.current
    val resources = context.resources

    PreferenceLayout(
        label = stringResource(id = R.string.app_drawer_label),
        backArrowVisible = !LocalIsExpandedScreen.current,
        modifier = modifier,
    ) {
        val drawerLayoutAdapter = prefs2.drawerLayoutMode.getAdapter()
        DrawerLayoutPreference(drawerLayoutAdapter)
        ExpandAndShrink(visible = drawerLayoutAdapter.state.value == 2) {
            AppDrawerFolderPreferenceItem()
        }
        PreferenceGroup(heading = stringResource(id = R.string.general_label)) {
            val hiddenApps = prefs2.hiddenApps.getAdapter().state.value
            NavigationActionPreference(
                label = stringResource(id = R.string.hidden_apps_label),
                subtitle = resources.getQuantityString(R.plurals.apps_count, hiddenApps.size, hiddenApps.size),
                destination = AppDrawerHiddenApps,
            )
            SearchBarPreference(SearchRoute.DRAWER_SEARCH, showLabel = false)
            SuggestionsPreference()
        }
        PreferenceGroup(heading = stringResource(R.string.style)) {
            ColorPreference(preference = prefs2.appDrawerBackgroundColor)
            SliderPreference(
                label = stringResource(id = R.string.background_opacity),
                adapter = prefs.drawerOpacity.getAdapter(),
                step = 0.1f,
                valueRange = 0F..1F,
                showAsPercentage = true,
            )
            val drawerBlurSupported = DrawerBlurSupport.isSupported()
            SliderPreference(
                label = stringResource(id = R.string.drawer_blur_radius),
                adapter = if (drawerBlurSupported) {
                    prefs2.drawerBlurRadius.getAdapter()
                } else {
                    // Display zero without changing the saved radius or recreating the launcher.
                    customPreferenceAdapter(value = 0, onValueChange = {})
                },
                step = 1,
                valueRange = 0..100,
                showUnit = "px",
                enabled = drawerBlurSupported,
                description = if (drawerBlurSupported) null else stringResource(R.string.drawer_blur_unsupported),
            )
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_search_bar_background),
                adapter = prefs2.appDrawerSearchBarBackground.getAdapter(),
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.grid)) {
            val drawerLayoutModeVal = drawerLayoutAdapter.state.value
            ExpandAndShrink(visible = drawerLayoutModeVal == 0) {
                SliderPreference(
                    label = stringResource(id = R.string.app_drawer_columns),
                    adapter = prefs2.drawerColumns.getAdapter(),
                    step = 1,
                    valueRange = 3..10,
                )
            }
            SliderPreference(
                adapter = if (drawerLayoutModeVal == 1) prefs2.listDrawerCellHeightFactor.getAdapter()
                    else prefs2.drawerCellHeightFactor.getAdapter(),
                label = stringResource(id = R.string.row_height_label),
                valueRange = 0.2F..2F,
                step = 0.05F,
                showAsPercentage = true,
            )
            SliderPreference(
                adapter = prefs2.drawerLeftRightMarginFactor.getAdapter(),
                label = stringResource(id = R.string.app_drawer_indent_label),
                valueRange = 0.0F..1.5F,
                step = 0.05F,
                showAsPercentage = true,
            )
        }
        PreferenceGroup(heading = stringResource(id = R.string.icons)) {
            val drawerLayoutModeVal = drawerLayoutAdapter.state.value
            SliderPreference(
                label = stringResource(id = R.string.icon_sizes),
                adapter = if (drawerLayoutModeVal == 1) prefs2.listDrawerIconSizeFactor.getAdapter()
                    else prefs2.drawerIconSizeFactor.getAdapter(),
                step = 0.05f,
                valueRange = 0.3F..2F,
                showAsPercentage = true,
            )
            val showDrawerLabels = prefs2.showIconLabelsInDrawer.getAdapter()
            SwitchPreference(
                adapter = showDrawerLabels,
                label = stringResource(id = R.string.show_labels),
            )
            ExpandAndShrink(visible = showDrawerLabels.state.value) {
                DividerColumn {
                    SliderPreference(
                        label = stringResource(id = R.string.label_size),
                        adapter = if (drawerLayoutAdapter.state.value == 1)
                            prefs2.listDrawerIconLabelSizeFactor.getAdapter()
                        else prefs2.drawerIconLabelSizeFactor.getAdapter(),
                        step = 0.05F,
                        valueRange = 0.3F..2F,
                        showAsPercentage = true,
                    )
                    SwitchPreference(
                        adapter = prefs2.twoLineAllApps.getAdapter(),
                        label = stringResource(R.string.twoline_label),
                    )
                }
            }
        }
        PreferenceGroup(heading = stringResource(id = R.string.advanced)) {
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_bulk_icon_loading_title),
                description = stringResource(id = R.string.pref_all_apps_bulk_icon_loading_description),
                adapter = prefs.allAppBulkIconLoading.getAdapter(),
            )
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_remember_position_title),
                description = stringResource(id = R.string.pref_all_apps_remember_position_description),
                adapter = prefs2.rememberPosition.getAdapter(),
            )
            val showScrollbarAdapter = prefs2.showScrollbar.getAdapter()
            SwitchPreference(
                label = stringResource(id = R.string.pref_all_apps_show_scrollbar_title),
                adapter = showScrollbarAdapter,
            )
            ExpandAndShrink(visible = showScrollbarAdapter.state.value) {
                DividerColumn {
                    val alphabetIndexAdapter = prefs2.showAlphabetIndexBar.getAdapter()
                    SwitchPreference(
                        label = stringResource(id = R.string.pref_all_apps_alphabet_index_bar),
                        adapter = alphabetIndexAdapter,
                    )
                    ExpandAndShrink(visible = alphabetIndexAdapter.state.value) {
                        DividerColumn {
                            SliderPreference(
                                label = stringResource(id = R.string.pref_all_apps_alphabet_index_bar_height),
                                adapter = prefs2.alphabetIndexBarHeight.getAdapter(),
                                valueRange = 0.3f..1f,
                                step = 0.05f,
                                showAsPercentage = true,
                            )
                            SliderPreference(
                                label = stringResource(id = R.string.pref_all_apps_alphabet_index_bar_vertical_offset),
                                adapter = prefs2.alphabetIndexBarVerticalOffset.getAdapter(),
                                valueRange = -0.5f..0.5f,
                                step = 0.01f,
                                showAsPercentage = true,
                            )
                        }
                    }
                    SwitchPreference(
                        label = stringResource(id = R.string.pref_all_apps_opposite_side_trigger),
                        adapter = prefs2.oppositeSideTrigger.getAdapter(),
                    )
                }
            }
        }
    }
}

@Composable
private fun DrawerLayoutPreference(drawerLayoutAdapter: PreferenceAdapter<Int>) {
    val selectedMode by drawerLayoutAdapter.state
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
        Text(
            text = stringResource(id = R.string.layout),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(bottom = 8.dp),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 0: Default Grid
            DrawerLayoutCard(
                title = stringResource(id = R.string.feed_default),
                selected = selectedMode == 0,
                onClick = { drawerLayoutAdapter.onChange(0) },
                modifier = Modifier.weight(1f),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        repeat(3) {
                            Box(modifier = Modifier.size(12.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape))
                        }
                    }
                }
            }
            // 1: List (Middle)
            DrawerLayoutCard(
                title = stringResource(id = R.string.app_drawer_list_mode),
                selected = selectedMode == 1,
                onClick = { drawerLayoutAdapter.onChange(1) },
                modifier = Modifier.weight(1f),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(2) {
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.surfaceVariant, CircleShape))
                            Box(modifier = Modifier.height(4.dp).fillMaxWidth(0.7f).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(2.dp)))
                        }
                    }
                }
            }
            // 2: Caddy
            DrawerLayoutCard(
                title = stringResource(id = R.string.caddy_beta),
                selected = selectedMode == 2,
                onClick = { drawerLayoutAdapter.onChange(2) },
                modifier = Modifier.weight(1f),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(2) {
                        Box(modifier = Modifier.size(16.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp)))
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerLayoutCard(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
    val backgroundColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)

    androidx.compose.material3.Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = backgroundColor,
        border = androidx.compose.foundation.BorderStroke(2.dp, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .height(32.dp)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
