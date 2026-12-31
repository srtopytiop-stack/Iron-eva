package com.example.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.StageLibrary
import com.example.engine.CombatEngine
import com.example.i18n.AppLanguage
import com.example.i18n.UiText
import com.example.model.AiDifficulty
import com.example.model.FighterDNA
import com.example.model.GameMode
import com.example.model.MoveSlot
import com.example.model.RenderDebugFlags
import com.example.model.StageId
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
import java.io.File

@Composable
fun CharacterSelectScreen(
    roster: List<FighterDNA>,
    previewEngine: CombatEngine,
    selectedP1: FighterDNA,
    selectedP2: FighterDNA,
    selectedStage: StageId,
    difficulty: AiDifficulty,
    gameMode: GameMode,
    language: AppLanguage,
    text: UiText,
    debugFlags: RenderDebugFlags,
    onSelectP1: (FighterDNA) -> Unit,
    onSelectP2: (FighterDNA) -> Unit,
    onSelectStage: (StageId) -> Unit,
    onSelectDifficulty: (AiDifficulty) -> Unit,
    onEditFighter: (FighterDNA) -> Unit,
    onStartFight: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    LaunchedEffect(selectedP1, selectedStage) {
        previewEngine.stageId = selectedStage
        previewEngine.configureLabPreview(selectedP1, MoveSlot.RP)
    }

    Box(modifier = Modifier.fillMaxSize().background(ForgeObsidian)) {
        // Live GLES 3.0 fighter preview backdrop
        ForgeGLSurface(
            engine = previewEngine,
            debugFlags = debugFlags,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            ForgeObsidian.copy(alpha = 0.72f),
                            ForgeObsidian.copy(alpha = 0.18f),
                            ForgeObsidian.copy(alpha = 0.88f)
                        )
                    )
                )
        )

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            val isWide = maxWidth >= 680.dp

            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("select_back_btn")) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = text.back, tint = ForgeTextPrimary)
                        }
                        Column {
                            Text(text.selectFighter, style = MaterialTheme.typography.titleLarge.copy(color = ForgeTextPrimary))
                            Text(
                                text = when (gameMode) {
                                    GameMode.ARCADE -> text.arcadeMode
                                    GameMode.TRAINING -> text.trainingMode
                                    GameMode.VERSUS -> text.versusMode
                                },
                                style = MaterialTheme.typography.labelSmall.copy(color = ForgeGold)
                            )
                        }
                    }

                    // Active P1 info chip + quick Edit
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ForgeSurface.copy(alpha = 0.86f),
                        modifier = Modifier.border(1.5.dp, Color(selectedP1.accentArgb), RoundedCornerShape(12.dp))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Column {
                                Text(selectedP1.name, style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary))
                                Text(
                                    if (language == AppLanguage.AR) selectedP1.style.displayNameAr else selectedP1.style.displayName,
                                    style = MaterialTheme.typography.labelSmall.copy(color = Color(selectedP1.accentArgb))
                                )
                            }
                            if (selectedP1.isCustom) {
                                IconButton(onClick = { onEditFighter(selectedP1) }) {
                                    Icon(Icons.Rounded.Edit, contentDescription = text.editFighter, tint = ForgeCyan, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                // Bottom Selection Dock
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isWide) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            // Roster strip
                            LazyRow(
                                modifier = Modifier.weight(1.35f),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(roster, key = { it.id }) { fighter ->
                                    FighterCard(
                                        dna = fighter,
                                        isP1 = fighter.id == selectedP1.id,
                                        isP2 = gameMode != GameMode.ARCADE && fighter.id == selectedP2.id,
                                        onClick = { onSelectP1(fighter) },
                                        onPickOpponent = { onSelectP2(fighter) }
                                    )
                                }
                            }

                            // Stage + Difficulty + Fight Button
                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.End
                            ) {
                                StagePickerRow(selectedStage, language, onSelectStage)
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (gameMode != GameMode.TRAINING) {
                                        DifficultyRow(difficulty, text, onSelectDifficulty)
                                    }
                                    Button(
                                        onClick = onStartFight,
                                        colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber),
                                        modifier = Modifier.height(48.dp).testTag("start_fight_button")
                                    ) {
                                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ForgeTextPrimary)
                                        Spacer(Modifier.width(4.dp))
                                        Text(text.startFight, style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary))
                                    }
                                }
                            }
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Adaptive(minSize = 98.dp),
                            modifier = Modifier.fillMaxWidth().height(168.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(roster, key = { it.id }) { fighter ->
                                FighterCard(
                                    dna = fighter,
                                    isP1 = fighter.id == selectedP1.id,
                                    isP2 = gameMode != GameMode.ARCADE && fighter.id == selectedP2.id,
                                    onClick = { onSelectP1(fighter) },
                                    onPickOpponent = { onSelectP2(fighter) }
                                )
                            }
                        }
                        StagePickerRow(selectedStage, language, onSelectStage)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (gameMode != GameMode.TRAINING) {
                                DifficultyRow(difficulty, text, onSelectDifficulty)
                            } else Spacer(Modifier.width(1.dp))

                            Button(
                                onClick = onStartFight,
                                colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber),
                                modifier = Modifier.height(48.dp).testTag("start_fight_button")
                            ) {
                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = ForgeTextPrimary)
                                Text(text.startFight, style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FighterCard(
    dna: FighterDNA,
    isP1: Boolean,
    isP2: Boolean,
    onClick: () -> Unit,
    onPickOpponent: () -> Unit
) {
    val accent = Color(dna.accentArgb)
    val portraitBitmap = remember(dna.portraitPath) {
        dna.portraitPath?.let { path ->
            val f = File(path)
            if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
        }
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = ForgeSurface.copy(alpha = 0.88f),
        modifier = Modifier
            .width(96.dp)
            .height(92.dp)
            .border(
                width = if (isP1 || isP2) 2.5.dp else 1.dp,
                color = when {
                    isP1 -> ForgeEmber
                    isP2 -> ForgeCyan
                    else -> ForgeSteelBorder
                },
                shape = RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .testTag("roster_${dna.id}")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (portraitBitmap != null) {
                Image(
                    bitmap = portraitBitmap.asImageBitmap(),
                    contentDescription = dna.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(accent.copy(alpha = 0.35f), ForgeObsidian)))
                )
            }

            // Bottom label strip
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .background(ForgeObsidian.copy(alpha = 0.78f))
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                Text(
                    text = dna.name,
                    style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary, fontSize = 12.sp),
                    maxLines = 1
                )
                Text(
                    text = if (dna.isCustom) "CUSTOM" else dna.style.name.substringBefore('_'),
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 8.sp,
                    color = accent
                )
            }

            // Top P1/CPU badges + tap-as-opponent circle
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (isP1) BadgeDot("P1", ForgeEmber)
                if (isP2) BadgeDot("AI", ForgeCyan)
                if (!isP2) {
                    Box(
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                            .background(ForgeObsidian.copy(alpha = 0.72f))
                            .border(1.dp, ForgeCyan.copy(alpha = 0.6f), CircleShape)
                            .clickable(onClick = onPickOpponent),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("VS", fontSize = 6.sp, fontFamily = JetBrainsMonoFont, color = ForgeCyan)
                    }
                }
            }
        }
    }
}

@Composable
private fun BadgeDot(label: String, color: Color) {
    Box(
        modifier = Modifier
            .background(color, RoundedCornerShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp)
    ) {
        Text(label, fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 8.sp, color = ForgeObsidian)
    }
}

@Composable
private fun StagePickerRow(
    selected: StageId,
    language: AppLanguage,
    onSelect: (StageId) -> Unit
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        items(StageLibrary.all, key = { it.id.name }) { st ->
            val active = st.id == selected
            val accent = Color(st.accentHex)
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) accent.copy(alpha = 0.25f) else ForgeSurface.copy(alpha = 0.80f))
                    .border(1.dp, if (active) accent else ForgeSteelBorder, RoundedCornerShape(8.dp))
                    .clickable { onSelect(st.id) }
                    .padding(horizontal = 10.dp, vertical = 7.dp)
                    .testTag("stage_${st.id.name}")
            ) {
                Text(
                    text = if (language == AppLanguage.AR) st.id.titleAr else st.id.title,
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 10.sp,
                    color = if (active) ForgeTextPrimary else ForgeTextMuted
                )
            }
        }
    }
}

@Composable
private fun DifficultyRow(
    difficulty: AiDifficulty,
    text: UiText,
    onSelect: (AiDifficulty) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        AiDifficulty.entries.forEach { d ->
            val active = d == difficulty
            val label = when (d) {
                AiDifficulty.EASY -> text.easy
                AiDifficulty.NORMAL -> text.normal
                AiDifficulty.HARD -> text.hard
                AiDifficulty.MASTER -> text.master
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (active) ForgeGold.copy(alpha = 0.25f) else ForgeSurface.copy(alpha = 0.82f))
                    .border(1.dp, if (active) ForgeGold else ForgeSteelBorder, RoundedCornerShape(8.dp))
                    .clickable { onSelect(d) }
                    .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                Text(label, fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = if (active) ForgeGold else ForgeTextMuted)
            }
        }
    }
}
