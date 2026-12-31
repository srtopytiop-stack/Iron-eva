package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.local.AppSettingsEntity
import com.example.data.local.MatchRecordEntity
import com.example.i18n.AppLanguage
import com.example.i18n.UiText
import com.example.model.GraphicsQuality
import com.example.ui.theme.ForgeCyan
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgeGold
import com.example.ui.theme.ForgeObsidian
import com.example.ui.theme.ForgeSteel
import com.example.ui.theme.ForgeSteelBorder
import com.example.ui.theme.ForgeSurface
import com.example.ui.theme.ForgeTextMuted
import com.example.ui.theme.ForgeTextPrimary
import com.example.ui.theme.JetBrainsMonoFont

@Composable
fun SettingsModal(
    settings: AppSettingsEntity,
    recentMatches: List<MatchRecordEntity>,
    text: UiText,
    onUpdateSettings: (AppSettingsEntity) -> Unit,
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onResetData: () -> Unit,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = ForgeSurface,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .border(1.5.dp, ForgeSteelBorder, RoundedCornerShape(18.dp))
                .testTag("settings_modal")
        ) {
            Column(
                modifier = Modifier
                    .padding(18.dp)
                    .heightIn(max = 540.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text.settingsTitle, style = MaterialTheme.typography.titleLarge.copy(color = ForgeGold))
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.testTag("settings_close_btn")) {
                        Text(text.close, color = ForgeTextPrimary)
                    }
                }

                // Language selector
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text.language, style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SettingPill("EN", settings.languageCode == "en", ForgeCyan) {
                            onUpdateSettings(settings.copy(languageCode = AppLanguage.EN.code))
                        }
                        SettingPill("العربية", settings.languageCode == "ar", ForgeCyan) {
                            onUpdateSettings(settings.copy(languageCode = AppLanguage.AR.code))
                        }
                    }
                }

                // Graphics Quality
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text.graphicsQuality, style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        SettingPill(text.low, settings.graphicsQuality == GraphicsQuality.LOW.name, ForgeEmber) {
                            onUpdateSettings(settings.copy(graphicsQuality = GraphicsQuality.LOW.name))
                        }
                        SettingPill(text.medium, settings.graphicsQuality == GraphicsQuality.MEDIUM.name, ForgeEmber) {
                            onUpdateSettings(settings.copy(graphicsQuality = GraphicsQuality.MEDIUM.name))
                        }
                        SettingPill(text.high, settings.graphicsQuality == GraphicsQuality.HIGH.name, ForgeEmber) {
                            onUpdateSettings(settings.copy(graphicsQuality = GraphicsQuality.HIGH.name))
                        }
                    }
                }

                // Volume Sliders
                Column {
                    Text("${text.sfxVolume}: ${(settings.sfxVolume * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium.copy(color = ForgeTextPrimary))
                    Slider(
                        value = settings.sfxVolume,
                        onValueChange = { onUpdateSettings(settings.copy(sfxVolume = it)) },
                        colors = SliderDefaults.colors(thumbColor = ForgeEmber, activeTrackColor = ForgeEmber)
                    )
                }
                Column {
                    Text("${text.bgmVolume}: ${(settings.bgmVolume * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium.copy(color = ForgeTextPrimary))
                    Slider(
                        value = settings.bgmVolume,
                        onValueChange = { onUpdateSettings(settings.copy(bgmVolume = it)) },
                        colors = SliderDefaults.colors(thumbColor = ForgeCyan, activeTrackColor = ForgeCyan)
                    )
                }

                // Haptics toggle
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(text.haptics, style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary))
                    Switch(
                        checked = settings.hapticsEnabled,
                        onCheckedChange = { onUpdateSettings(settings.copy(hapticsEnabled = it)) }
                    )
                }

                HorizontalDivider(color = ForgeSteelBorder)

                // JSON Export / Import / Reset Data
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onExportJson,
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeSteel),
                        modifier = Modifier.weight(1f).testTag("export_json_btn")
                    ) { Text(text.exportJson, fontSize = 11.sp, color = ForgeCyan) }
                    Button(
                        onClick = onImportJson,
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeSteel),
                        modifier = Modifier.weight(1f).testTag("import_json_btn")
                    ) { Text(text.importJson, fontSize = 11.sp, color = ForgeGold) }
                    OutlinedButton(
                        onClick = onResetData,
                        modifier = Modifier.testTag("reset_data_btn")
                    ) { Text(text.resetData, fontSize = 11.sp, color = Color(0xFFEF4444)) }
                }

                HorizontalDivider(color = ForgeSteelBorder)

                Text(text.matchHistory, style = MaterialTheme.typography.titleMedium.copy(color = ForgeCyan))
                if (recentMatches.isEmpty()) {
                    Text(text.noHistory, style = MaterialTheme.typography.bodyMedium.copy(color = ForgeTextMuted))
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        recentMatches.take(8).forEach { rec ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ForgeObsidian.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    "${rec.p1Name} vs ${rec.p2Name}",
                                    style = MaterialTheme.typography.bodyMedium.copy(color = ForgeTextPrimary)
                                )
                                Text(
                                    "${if (rec.p1Won) "WIN" else "LOSS"} · ${rec.maxCombo}H · ${rec.damageDealt}",
                                    fontFamily = JetBrainsMonoFont,
                                    fontSize = 11.sp,
                                    color = if (rec.p1Won) ForgeGold else Color(0xFFEF4444)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingPill(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .background(if (selected) accent.copy(alpha = 0.25f) else ForgeObsidian, RoundedCornerShape(10.dp))
            .border(1.dp, if (selected) accent else ForgeSteelBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFont,
            fontSize = 11.sp,
            color = if (selected) ForgeTextPrimary else ForgeTextMuted
        )
    }
}
