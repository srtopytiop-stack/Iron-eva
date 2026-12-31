package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.i18n.UiText
import com.example.model.FighterDNA
import com.example.model.GameMode
import com.example.model.HitLevel
import com.example.model.MatchHudSnapshot
import com.example.model.MoveSlot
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
fun PauseModal(
    text: UiText,
    buttonScale: Float,
    onButtonScaleChange: (Float) -> Unit,
    onResume: () -> Unit,
    onOpenMoveList: () -> Unit,
    onRestart: () -> Unit,
    onCharSelect: () -> Unit,
    onMainMenu: () -> Unit
) {
    Dialog(onDismissRequest = onResume) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ForgeSurface,
            modifier = Modifier
                .widthIn(max = 380.dp)
                .fillMaxWidth()
                .border(1.5.dp, ForgeSteelBorder, RoundedCornerShape(16.dp))
                .testTag("pause_modal")
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(text.paused, style = MaterialTheme.typography.titleLarge.copy(color = ForgeGold))

                Button(onClick = onResume, colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber), modifier = Modifier.fillMaxWidth().testTag("pause_resume_btn")) {
                    Text(text.resume, color = ForgeTextPrimary)
                }
                Button(onClick = onOpenMoveList, colors = ButtonDefaults.buttonColors(containerColor = ForgeSteel), modifier = Modifier.fillMaxWidth().testTag("pause_movelist_btn")) {
                    Text(text.moveList, color = ForgeCyan)
                }
                Button(onClick = onRestart, colors = ButtonDefaults.buttonColors(containerColor = ForgeSteel), modifier = Modifier.fillMaxWidth()) {
                    Text(text.restart, color = ForgeTextPrimary)
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Text("${text.buttonScale}: ${(buttonScale * 100).toInt()}%", style = MaterialTheme.typography.labelSmall.copy(color = ForgeTextMuted))
                    Slider(
                        value = buttonScale,
                        onValueChange = onButtonScaleChange,
                        valueRange = 0.78f..1.25f,
                        colors = SliderDefaults.colors(thumbColor = ForgeCyan, activeTrackColor = ForgeCyan)
                    )
                }

                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onCharSelect, modifier = Modifier.weight(1f)) {
                        Text(text.charSelect, color = ForgeTextPrimary, fontSize = 11.sp)
                    }
                    OutlinedButton(onClick = onMainMenu, modifier = Modifier.weight(1f)) {
                        Text(text.mainMenu, color = ForgeTextMuted, fontSize = 11.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun MoveListModal(
    dna: FighterDNA,
    text: UiText,
    onDismiss: () -> Unit
) {
    val orderedMoves = MoveSlot.entries.mapNotNull { dna.moves[it] }
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ForgeSurface,
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .border(1.5.dp, Color(dna.accentArgb), RoundedCornerShape(16.dp))
                .testTag("movelist_modal")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                        Text("${dna.name} · ${text.moveList}", style = MaterialTheme.typography.titleLarge.copy(color = ForgeTextPrimary))
                        Text(dna.style.displayName, style = MaterialTheme.typography.labelSmall.copy(color = Color(dna.accentArgb)))
                    }
                    OutlinedButton(onClick = onDismiss) { Text(text.close, color = ForgeTextPrimary) }
                }
                HorizontalDivider(color = ForgeSteelBorder, modifier = Modifier.padding(vertical = 8.dp))
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(orderedMoves, key = { it.slot.name }) { mv ->
                        val levelColor = when (mv.hitLevel) {
                            HitLevel.HIGH -> ForgeCyan
                            HitLevel.MID -> ForgeGold
                            HitLevel.LOW -> Color(0xFFEF4444)
                            HitLevel.SPECIAL -> Color(0xFFA855F7)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ForgeObsidian.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1.3f)) {
                                Text(mv.name, style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary, fontSize = 13.sp))
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(mv.notation, fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = ForgeGold)
                                    if (mv.isHighCrush) Text("HC", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = ForgeCyan)
                                    if (mv.isLowCrush) Text("LC", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = Color(0xFF10B981))
                                    if (mv.isHoming) Text("HOM", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = ForgeGold)
                                    if (mv.isPowerCrush) Text("ARM", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = Color(0xFF22C55E))
                                }
                            }
                            Box(
                                modifier = Modifier
                                    .background(levelColor.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                                    .border(1.dp, levelColor, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(mv.hitLevel.name.take(1), fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = levelColor)
                            }
                            Text(
                                " ${mv.damage}dmg · ${mv.startupFrames}f · ${if (mv.blockAdvantage >= 0) "+" else ""}${mv.blockAdvantage}",
                                fontFamily = JetBrainsMonoFont,
                                fontSize = 10.sp,
                                color = ForgeTextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MatchResultModal(
    hud: MatchHudSnapshot,
    gameMode: GameMode,
    isLadderChampion: Boolean,
    text: UiText,
    onRematch: () -> Unit,
    onNextOpponent: () -> Unit,
    onEditFighter: () -> Unit,
    onCharSelect: () -> Unit,
    onMainMenu: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ForgeSurface.copy(alpha = 0.96f),
        modifier = Modifier
            .widthIn(max = 460.dp)
            .border(2.dp, if (isLadderChampion) ForgeGold else ForgeEmber, RoundedCornerShape(18.dp))
            .testTag("match_over_banner")
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = when {
                    isLadderChampion -> text.championTitle
                    hud.winnerName.isEmpty() -> text.draw
                    else -> text.victoryFmt(hud.winnerName)
                },
                style = MaterialTheme.typography.headlineMedium.copy(color = ForgeGold)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ForgeObsidian.copy(alpha = 0.75f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatChip(text.statsMaxCombo, "${hud.p1MaxCombo}", ForgeCyan)
                StatChip(text.statsCounters, "${hud.p1Counters}", ForgeEmber)
                StatChip(text.statsDamage, "${hud.p1DamageDealt}", ForgeGold)
                StatChip(text.statsDuration, "${hud.matchDurationSeconds}s", ForgeTextPrimary)
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (gameMode == GameMode.ARCADE && hud.p1WonMatch && !isLadderChampion) {
                    Button(
                        onClick = onNextOpponent,
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeGold),
                        modifier = Modifier.weight(1f).testTag("next_challenger_btn")
                    ) { Text(text.nextOpponent, color = ForgeObsidian, fontWeight = FontWeight.Bold) }
                } else {
                    Button(
                        onClick = onRematch,
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber),
                        modifier = Modifier.weight(1f).testTag("rematch_button")
                    ) { Text(text.rematch, color = ForgeTextPrimary) }
                }
                OutlinedButton(onClick = onEditFighter, modifier = Modifier.weight(1f)) {
                    Text(text.editFighter, color = ForgeCyan, fontSize = 11.sp)
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onCharSelect, modifier = Modifier.weight(1f)) {
                    Text(text.charSelect, color = ForgeTextPrimary, fontSize = 11.sp)
                }
                OutlinedButton(onClick = onMainMenu, modifier = Modifier.weight(1f)) {
                    Text(text.mainMenu, color = ForgeTextMuted, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = color)
        Text(label, fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = ForgeTextMuted)
    }
}
