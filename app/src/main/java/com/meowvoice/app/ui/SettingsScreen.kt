package com.meowvoice.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.meowvoice.app.MeowApp
import com.meowvoice.app.R
import com.meowvoice.app.StandbyNotification
import com.meowvoice.app.data.ThemeChoice
import com.meowvoice.app.widget.VoiceWidget

/** アプリ設定。作りは Meow シリーズでそろえる（見本は Meow Note） */
@Composable
fun SettingsScreen(
    onClose: () -> Unit,
    onExport: () -> Unit,
    onLicenses: () -> Unit,
    /** 通知の許可を確かめてから実行する */
    withNotifications: (() -> Unit) -> Unit,
) {
    val c = LocalColors.current
    val app = LocalContext.current.applicationContext as MeowApp
    var theme by remember { mutableStateOf(app.prefs.theme) }
    var standby by remember { mutableStateOf(app.prefs.standby) }
    BackHandler(onBack = onClose)

    Column(Modifier.fillMaxSize().background(c.background).statusBarsPadding().navigationBarsPadding()) {
        ScreenHeader(stringResource(R.string.settings_title), onClose)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
            Section(stringResource(R.string.section_display)) {
                ChoiceRow(
                    title = stringResource(R.string.theme),
                    options = ThemeChoice.entries.map {
                        stringResource(
                            when (it) {
                                ThemeChoice.SYSTEM -> R.string.theme_system
                                ThemeChoice.LIGHT -> R.string.theme_light
                                ThemeChoice.DARK -> R.string.theme_dark
                            },
                        )
                    },
                    selected = theme.ordinal,
                    onSelect = { i ->
                        val choice = ThemeChoice.entries[i]
                        theme = choice
                        app.prefs.theme = choice
                        app.applyTheme(choice)
                        VoiceWidget.updateAll(app)
                    },
                )
            }
            Section(stringResource(R.string.section_notification)) {
                fun setStandby(on: Boolean) {
                    standby = on
                    app.prefs.standby = on
                    StandbyNotification.update(app)
                }
                SwitchRow(
                    title = stringResource(R.string.standby),
                    summary = stringResource(R.string.standby_about),
                    checked = standby,
                    onChange = { on -> if (on) withNotifications { setStandby(true) } else setStandby(false) },
                )
            }
            Section(stringResource(R.string.section_other)) {
                ActionRow(stringResource(R.string.licenses), stringResource(R.string.licenses_about), onLicenses)
            }
            Section(stringResource(R.string.section_data)) {
                ActionRow(stringResource(R.string.export), stringResource(R.string.export_about), onExport)
            }
            Footer()
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    val c = LocalColors.current
    Text(title, color = c.accent, fontSize = 13.sp, modifier = Modifier.padding(start = 8.dp, top = 18.dp, bottom = 8.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(c.card)) {
        content()
    }
}

@Composable
private fun RowBase(modifier: Modifier, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).then(modifier).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
private fun TitleSummary(title: String, summary: String?, modifier: Modifier = Modifier) {
    val c = LocalColors.current
    Column(modifier) {
        Text(title, color = c.text, fontSize = 15.sp)
        if (summary != null) {
            Spacer(Modifier.height(2.dp))
            Text(summary, color = c.textSub, fontSize = 12.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun Chevron() {
    Icon(Icons.chevron, contentDescription = null, tint = LocalColors.current.textSub, modifier = Modifier.size(20.dp))
}

@Composable
private fun SwitchRow(title: String, summary: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = LocalColors.current
    RowBase(Modifier.toggleable(checked, role = Role.Switch, onValueChange = onChange)) {
        TitleSummary(title, summary, Modifier.weight(1f))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onAccent,
                checkedTrackColor = c.accent,
                uncheckedThumbColor = c.textSub,
                uncheckedTrackColor = c.background,
                uncheckedBorderColor = c.textSub,
            ),
        )
    }
}

/** 押すと、選ぶ画面が出る行 */
@Composable
private fun ChoiceRow(title: String, options: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    val c = LocalColors.current
    var open by remember { mutableStateOf(false) }
    RowBase(Modifier.clickable(role = Role.Button) { open = true }) {
        TitleSummary(title, options.getOrNull(selected), Modifier.weight(1f))
        Chevron()
    }
    if (open) {
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column {
                    options.forEachIndexed { i, label ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelect(i); open = false }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = i == selected,
                                onClick = { onSelect(i); open = false },
                                colors = RadioButtonDefaults.colors(selectedColor = c.accent, unselectedColor = c.textSub),
                            )
                            Text(label, color = c.text, fontSize = 15.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun ActionRow(title: String, summary: String, onClick: () -> Unit) {
    RowBase(Modifier.clickable(role = Role.Button, onClick = onClick)) {
        TitleSummary(title, summary, Modifier.weight(1f))
        Chevron()
    }
}

/** いちばん下の猫と版の番号 */
@Composable
private fun Footer() {
    val c = LocalColors.current
    val context = LocalContext.current
    val version = remember {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: ""
    }
    Column(Modifier.fillMaxWidth().padding(top = 28.dp, bottom = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Image(remember(c.accent) { Icons.cat(c.accent) }, contentDescription = null)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(R.string.header_title), color = c.textSub, fontSize = 12.sp, letterSpacing = 3.sp)
        Text("ver $version", color = c.textSub, fontSize = 11.sp)
    }
}
