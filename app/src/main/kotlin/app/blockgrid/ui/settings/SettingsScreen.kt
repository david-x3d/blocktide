package app.blockgrid.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.blockgrid.R
import app.blockgrid.data.Settings
import app.blockgrid.data.ThemeMode
import app.blockgrid.ui.theme.LocalReducedMotion

private class Entry(
    val icon: Int,
    val title: Int,
    val text: Int?,
    val checked: Boolean,
    val change: (Settings, Boolean) -> Settings,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(settings: Settings, onChange: ((Settings) -> Settings) -> Unit, onBack: () -> Unit) {
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    Scaffold(
        modifier = Modifier.nestedScroll(scroll.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(stringResource(R.string.settings)) },
                navigationIcon = {
                    IconButton(onBack, shapes = IconButtonDefaults.shapes()) {
                        Icon(painterResource(R.drawable.ic_arrow_back), stringResource(R.string.back))
                    }
                },
                scrollBehavior = scroll,
            )
        },
    ) { padding ->
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(padding)
                .fillMaxWidth()
                .wrapContentWidth(Alignment.CenterHorizontally)
                .widthIn(max = 640.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Section(R.string.section_game)
            Entries(
                onChange,
                Entry(R.drawable.ic_casino, R.string.fair_pieces, R.string.fair_pieces_text, settings.fairPieces) { s, on -> s.copy(fairPieces = on) },
            )
            Section(R.string.section_feedback)
            Entries(
                onChange,
                Entry(R.drawable.ic_volume_up, R.string.sound, null, settings.sound) { s, on -> s.copy(sound = on) },
                Entry(R.drawable.ic_vibration, R.string.haptics, null, settings.haptics) { s, on -> s.copy(haptics = on) },
            )
            Section(R.string.section_look)
            Entries(
                onChange,
                Entry(R.drawable.ic_auto_awesome, R.string.particles, R.string.particles_text, settings.particles) { s, on -> s.copy(particles = on) },
                Entry(R.drawable.ic_palette, R.string.amoled, R.string.amoled_text, settings.amoled) { s, on -> s.copy(amoled = on) },
            )
            Text(
                stringResource(R.string.theme),
                Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            ThemePicker(settings.theme) { theme -> onChange { it.copy(theme = theme) } }
            Text(
                stringResource(R.string.block_style),
                Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
                style = MaterialTheme.typography.titleMedium,
            )
            BlockStylePicker(settings.blockStyle) { style -> onChange { it.copy(blockStyle = style) } }
            if (LocalReducedMotion.current) {
                Text(
                    stringResource(R.string.reduced_motion),
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun Section(title: Int) {
    Text(
        stringResource(title),
        Modifier.padding(start = 16.dp, top = 20.dp, bottom = 8.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun Entries(onChange: ((Settings) -> Settings) -> Unit, vararg entries: Entry) {
    Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
        entries.forEachIndexed { i, entry ->
            SegmentedListItem(
                checked = entry.checked,
                onCheckedChange = { on -> onChange { entry.change(it, on) } },
                shapes = ListItemDefaults.segmentedShapes(i, entries.size),
                modifier = Modifier.semantics { role = Role.Switch }.testTag("setting_${stringResource(entry.title)}"),
                leadingContent = { Icon(painterResource(entry.icon), null) },
                supportingContent = entry.text?.let { { Text(stringResource(it)) } },
                trailingContent = { Switch(checked = entry.checked, onCheckedChange = null) },
                colors = ListItemDefaults.segmentedColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    selectedContentColor = MaterialTheme.colorScheme.onSurface,
                    selectedLeadingContentColor = MaterialTheme.colorScheme.primary,
                    selectedSupportingContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ),
            ) {
                Text(stringResource(entry.title))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ThemePicker(selected: ThemeMode, onSelect: (ThemeMode) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        ThemeMode.entries.forEachIndexed { i, mode ->
            ToggleButton(
                checked = mode == selected,
                onCheckedChange = { onSelect(mode) },
                modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                shapes = when (i) {
                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                    ThemeMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                },
            ) {
                Text(
                    stringResource(
                        when (mode) {
                            ThemeMode.SYSTEM -> R.string.theme_system
                            ThemeMode.LIGHT -> R.string.theme_light
                            ThemeMode.DARK -> R.string.theme_dark
                        },
                    ),
                    maxLines = 1,
                )
            }
        }
    }
}
