package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.engine.CombatEngine
import com.example.i18n.UiText
import com.example.model.CalloutKind
import com.example.model.DummyMode
import com.example.model.FighterDNA
import com.example.model.GameMode
import com.example.model.GraphicsQuality
import com.example.model.InputBits
import com.example.model.MatchHudSnapshot
import com.example.model.MatchPhase
import com.example.model.RenderDebugFlags
import com.example.ui.theme.ForgeCyan
import com.example.ui.theme.ForgeEmber
import com.example.ui.theme.ForgeEmberBright
import com.example.ui.theme.ForgeGold
import com.example.ui.theme.ForgeObsidian
import com.example.ui.theme.ForgeSteel
import com.example.ui.theme.ForgeSteelBorder
import com.example.ui.theme.ForgeSurface
import com.example.ui.theme.ForgeTextMuted
import com.example.ui.theme.ForgeTextPrimary
import com.example.ui.theme.JetBrainsMonoFont
import kotlin.math.abs

@Composable
fun FightScreen(
    engine: CombatEngine,
    hud: MatchHudSnapshot,
    p1Dna: FighterDNA,
    gameMode: GameMode,
    ladderStage: Int,
    ladderTotal: Int,
    isLadderChampion: Boolean,
    buttonScale: Float,
    quality: GraphicsQuality,
    showHitboxesInitial: Boolean,
    text: UiText,
    onButtonScaleChange: (Float) -> Unit,
    onInputBitChanged: (bit: Int, pressed: Boolean) -> Unit,
    onSetDpadMask: (mask: Int) -> Unit,
    onRematch: () -> Unit,
    onNextOpponent: () -> Unit,
    onEditFighter: () -> Unit,
    onCharSelect: () -> Unit,
    onMainMenu: () -> Unit
) {
    var paused by remember { mutableStateOf(false) }
    var showMoveList by remember { mutableStateOf(false) }
    var showHitboxes by remember { mutableStateOf(showHitboxesInitial) }
    var dummyMode by remember { mutableStateOf(DummyMode.STAND) }

    BackHandler { paused = !paused }

    val debugFlags = remember(showHitboxes, quality) {
        RenderDebugFlags(
            showCapsules = showHitboxes && gameMode == GameMode.TRAINING,
            showRibbons = quality != GraphicsQuality.LOW,
            showVerlet = true,
            quality = quality
        )
    }

    Box(modifier = Modifier.fillMaxSize().background(ForgeObsidian)) {
        ForgeGLSurface(
            engine = engine,
            debugFlags = debugFlags,
            modifier = Modifier.fillMaxSize().testTag("gl_arena_view")
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top HUD
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FightTopHud(
                    hud = hud,
                    gameMode = gameMode,
                    ladderStage = ladderStage,
                    ladderTotal = ladderTotal,
                    text = text,
                    onPause = { paused = true }
                )

                // Training Mode live Frame-Data & Dummy strip
                if (gameMode == GameMode.TRAINING) {
                    TrainingStrip(
                        hud = hud,
                        showHitboxes = showHitboxes,
                        dummyMode = dummyMode,
                        text = text,
                        onToggleHitboxes = { showHitboxes = !showHitboxes },
                        onSelectDummy = {
                            dummyMode = it
                            engine.dummyMode = it
                        }
                    )
                }
            }

            // Center callouts, combos & Match Over modal
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f),
                contentAlignment = Alignment.Center
            ) {
                if (hud.p1Combo >= 2) {
                    ComboBadge(
                        text.comboFmt(hud.p1Combo),
                        Color(hud.p1AccentArgb),
                        Modifier.align(Alignment.CenterStart).padding(start = 10.dp).testTag("p1_combo_badge")
                    )
                }
                if (hud.p2Combo >= 2) {
                    ComboBadge(
                        text.comboFmt(hud.p2Combo),
                        Color(hud.p2AccentArgb),
                        Modifier.align(Alignment.CenterEnd).padding(end = 10.dp).testTag("p2_combo_badge")
                    )
                }

                androidx.compose.animation.AnimatedVisibility(
                    visible = hud.callout != CalloutKind.NONE && hud.phase != MatchPhase.MATCH_OVER,
                    enter = fadeIn() + scaleIn(spring(dampingRatio = 0.62f, stiffness = 430f)),
                    exit = fadeOut()
                ) {
                    val (label, col) = when (hud.callout) {
                        CalloutKind.ROUND_START -> text.roundFmt(hud.roundNumber) to ForgeTextPrimary
                        CalloutKind.FIGHT -> text.fight to ForgeGold
                        CalloutKind.COUNTER -> text.counterHit to ForgeEmberBright
                        CalloutKind.CLASH -> text.clash to ForgeGold
                        CalloutKind.WALL_SPLAT -> text.wallSplat to ForgeEmber
                        CalloutKind.LOW_PARRY -> text.lowParry to ForgeGold
                        CalloutKind.POWER_CRUSH -> text.powerCrush to Color(0xFF22C55E)
                        CalloutKind.HIGH_CRUSH -> text.highCrush to ForgeCyan
                        CalloutKind.LOW_CRUSH -> text.lowCrush to Color(0xFF10B981)
                        CalloutKind.RAGE_ART -> text.rageArt to ForgeGold
                        CalloutKind.KO -> text.ko to Color(0xFFEF4444)
                        CalloutKind.TIME_OVER -> text.timeOver to ForgeTextPrimary
                        CalloutKind.DRAW -> text.draw to ForgeGold
                        else -> "" to ForgeTextPrimary
                    }
                    if (label.isNotEmpty()) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.displayLarge.copy(
                                color = col,
                                fontSize = if (hud.callout == CalloutKind.KO || hud.callout == CalloutKind.FIGHT) 38.sp else 28.sp,
                                letterSpacing = 2.5.sp
                            ),
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, ForgeObsidian.copy(alpha = 0.72f), Color.Transparent)
                                    )
                                )
                                .padding(horizontal = 34.dp, vertical = 6.dp)
                                .testTag("center_callout")
                        )
                    }
                }

                if (hud.phase == MatchPhase.MATCH_OVER) {
                    MatchResultModal(
                        hud = hud,
                        gameMode = gameMode,
                        isLadderChampion = isLadderChampion,
                        text = text,
                        onRematch = onRematch,
                        onNextOpponent = onNextOpponent,
                        onEditFighter = onEditFighter,
                        onCharSelect = onCharSelect,
                        onMainMenu = onMainMenu
                    )
                }
            }

            // Bottom multi-touch arcade deck
            val sc = buttonScale.coerceIn(0.78f, 1.25f)
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                MultiTouchDPad(sizeDp = (138f * sc).dp, onDpadMaskChanged = onSetDpadMask)

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        if (hud.p1RageReady) {
                            HoldActionPad(
                                label = text.rage,
                                icon = Icons.Rounded.Bolt,
                                accent = ForgeGold,
                                size = (50f * sc).dp,
                                testTag = "btn_rage",
                                onPressedChanged = { onInputBitChanged(InputBits.RAGE, it) }
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            HoldActionPad(
                                label = text.sidestep,
                                icon = Icons.Rounded.SwapHoriz,
                                accent = Color(0xFFA855F7),
                                size = (48f * sc).dp,
                                testTag = "btn_sidestep",
                                onPressedChanged = { onInputBitChanged(InputBits.SIDESTEP, it) }
                            )
                            HoldActionPad(
                                label = text.grab,
                                icon = Icons.Rounded.TouchApp,
                                accent = ForgeEmberBright,
                                size = (48f * sc).dp,
                                testTag = "btn_grab",
                                onPressedChanged = { onInputBitChanged(InputBits.GRAB, it) }
                            )
                        }
                        HoldActionPad(
                            label = text.guard,
                            icon = Icons.Rounded.Shield,
                            accent = ForgeCyan,
                            size = (52f * sc).dp,
                            testTag = "btn_guard",
                            onPressedChanged = { onInputBitChanged(InputBits.GUARD, it) }
                        )
                    }

                    FourLimbDiamondPad(scale = sc, onButtonChanged = onInputBitChanged)
                }
            }
        }

        if (paused) {
            PauseModal(
                text = text,
                buttonScale = buttonScale,
                onButtonScaleChange = onButtonScaleChange,
                onResume = { paused = false },
                onOpenMoveList = { paused = false; showMoveList = true },
                onRestart = { paused = false; onRematch() },
                onCharSelect = { paused = false; onCharSelect() },
                onMainMenu = { paused = false; onMainMenu() }
            )
        }

        if (showMoveList) {
            MoveListModal(dna = p1Dna, text = text, onDismiss = { showMoveList = false })
        }
    }
}

@Composable
private fun FightTopHud(
    hud: MatchHudSnapshot,
    gameMode: GameMode,
    ladderStage: Int,
    ladderTotal: Int,
    text: UiText,
    onPause: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FighterHealthCluster(
            name = hud.p1Name, hp = hud.p1Hp, delayedHp = hud.p1DelayedHp, maxHp = hud.p1MaxHp,
            rage = hud.p1Rage, rageReady = hud.p1RageReady, roundsWon = hud.p1Rounds,
            accent = Color(hud.p1AccentArgb), isLeft = true, modifier = Modifier.weight(1f)
        )

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = ForgeSurface.copy(alpha = 0.88f),
            modifier = Modifier.border(1.5.dp, ForgeSteelBorder, RoundedCornerShape(10.dp)).testTag("match_timer")
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = if (gameMode == GameMode.ARCADE) text.ladderStageFmt(ladderStage, ladderTotal) else text.roundFmt(hud.roundNumber),
                    style = MaterialTheme.typography.labelSmall.copy(color = ForgeGold, fontSize = 8.sp)
                )
                Text(
                    text = if (gameMode == GameMode.TRAINING) "∞" else hud.timerSeconds.toString().padStart(2, '0'),
                    fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold,
                    fontSize = 22.sp, lineHeight = 24.sp,
                    color = if (hud.timerSeconds <= 15 && gameMode != GameMode.TRAINING) Color(0xFFEF4444) else ForgeTextPrimary
                )
            }
        }

        FighterHealthCluster(
            name = hud.p2Name, hp = hud.p2Hp, delayedHp = hud.p2DelayedHp, maxHp = hud.p2MaxHp,
            rage = hud.p2Rage, rageReady = hud.p2RageReady, roundsWon = hud.p2Rounds,
            accent = Color(hud.p2AccentArgb), isLeft = false, modifier = Modifier.weight(1f)
        )

        IconButton(onClick = onPause, modifier = Modifier.testTag("pause_button")) {
            Box(
                modifier = Modifier.size(34.dp).clip(CircleShape)
                    .background(ForgeSurface.copy(alpha = 0.85f))
                    .border(1.dp, ForgeSteelBorder, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Pause, contentDescription = text.paused, tint = ForgeTextPrimary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun TrainingStrip(
    hud: MatchHudSnapshot,
    showHitboxes: Boolean,
    dummyMode: DummyMode,
    text: UiText,
    onToggleHitboxes: () -> Unit,
    onSelectDummy: (DummyMode) -> Unit
) {
    val ft = hud.frameTelemetry
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ForgeObsidian.copy(alpha = 0.72f), RoundedCornerShape(8.dp))
            .border(1.dp, ForgeSteelBorder.copy(alpha = 0.7f), RoundedCornerShape(8.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${ft.notation.ifEmpty { "-" }}  S:${ft.startup} A:${ft.active} R:${ft.recovery}  ${ft.lastOutcome}",
            fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = ForgeCyan
        )

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
            hud.inputHistory.takeLast(5).forEach { token ->
                Text(token, fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = ForgeGold)
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(if (showHitboxes) Color(0xFFEF4444).copy(alpha = 0.3f) else ForgeSurface)
                    .border(1.dp, if (showHitboxes) Color(0xFFEF4444) else ForgeSteelBorder, RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleHitboxes)
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("toggle_hitbox_btn")
            ) {
                Text(text.hitboxes, fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = ForgeTextPrimary)
            }
            val nextDummy = DummyMode.entries[(dummyMode.ordinal + 1) % DummyMode.entries.size]
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(ForgeSteel)
                    .clickable { onSelectDummy(nextDummy) }
                    .padding(horizontal = 6.dp, vertical = 3.dp)
                    .testTag("dummy_mode_btn")
            ) {
                val lbl = when (dummyMode) {
                    DummyMode.STAND -> text.dummyStand
                    DummyMode.CROUCH -> text.dummyCrouch
                    DummyMode.GUARD_ALL -> text.dummyGuardAll
                    DummyMode.ATTACK -> text.dummyAttack
                    DummyMode.SIDESTEP -> text.dummySidestep
                }
                Text("${text.dummyMode}:$lbl", fontFamily = JetBrainsMonoFont, fontSize = 9.sp, color = ForgeGold)
            }
        }
    }
}

@Composable
private fun FighterHealthCluster(
    name: String, hp: Int, delayedHp: Float, maxHp: Int, rage: Float, rageReady: Boolean,
    roundsWon: Int, accent: Color, isLeft: Boolean, modifier: Modifier = Modifier
) {
    val hpFrac = (hp.toFloat() / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val delayedFrac = (delayedHp / maxHp.coerceAtLeast(1)).coerceIn(0f, 1f)
    val rageFrac = (rage / 100f).coerceIn(0f, 1f)

    Column(modifier = modifier, horizontalAlignment = if (isLeft) Alignment.Start else Alignment.End) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isLeft) {
                Text(name, style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary, fontSize = 13.sp))
                RoundPips(roundsWon, accent)
            } else {
                RoundPips(roundsWon, accent)
                Text(name, style = MaterialTheme.typography.titleMedium.copy(color = ForgeTextPrimary, fontSize = 13.sp))
            }
        }

        Box(
            modifier = Modifier.fillMaxWidth().height(15.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(ForgeObsidian.copy(alpha = 0.85f))
                .border(1.dp, if (rageReady) ForgeGold else ForgeSteelBorder, RoundedCornerShape(4.dp))
        ) {
            Box(
                modifier = Modifier.fillMaxHeight().fillMaxWidth(delayedFrac)
                    .align(if (isLeft) Alignment.CenterEnd else Alignment.CenterStart)
                    .background(Color(0xFFFFD54F).copy(alpha = 0.72f))
            )
            Box(
                modifier = Modifier.fillMaxHeight().fillMaxWidth(hpFrac)
                    .align(if (isLeft) Alignment.CenterEnd else Alignment.CenterStart)
                    .background(
                        Brush.horizontalGradient(
                            if (hpFrac < 0.25f) listOf(Color(0xFFDC2626), ForgeEmber)
                            else if (isLeft) listOf(ForgeEmber, ForgeEmberBright)
                            else listOf(accent, Color(0xFF67E8F9))
                        )
                    )
            )
        }
        Spacer(Modifier.height(2.dp))
        Box(
            modifier = Modifier.fillMaxWidth(0.55f).height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(ForgeObsidian.copy(alpha = 0.7f))
        ) {
            Box(
                modifier = Modifier.fillMaxHeight().fillMaxWidth(if (rageReady) 1f else rageFrac)
                    .align(if (isLeft) Alignment.CenterEnd else Alignment.CenterStart)
                    .background(if (rageReady) ForgeGold else accent.copy(alpha = 0.82f))
            )
        }
    }
}

@Composable
private fun RoundPips(wins: Int, accent: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(CombatEngine.ROUNDS_TO_WIN) { idx ->
            val filled = idx < wins
            Box(
                modifier = Modifier.size(9.dp).clip(CircleShape)
                    .background(if (filled) accent else ForgeObsidian.copy(alpha = 0.75f))
                    .border(1.dp, if (filled) ForgeGold else ForgeSteelBorder, CircleShape)
            )
        }
    }
}

@Composable
private fun ComboBadge(label: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = ForgeObsidian.copy(alpha = 0.78f),
        modifier = modifier.border(1.5.dp, accent, RoundedCornerShape(10.dp))
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge.copy(color = ForgeGold, fontSize = 18.sp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun MultiTouchDPad(sizeDp: Dp, onDpadMaskChanged: (Int) -> Unit) {
    var activeMask by remember { mutableIntStateOf(0) }
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(ForgeSurface.copy(alpha = 0.36f))
            .border(1.5.dp, ForgeSteelBorder.copy(alpha = 0.65f), CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        var nextMask = 0
                        val cx = size.width / 2f; val cy = size.height / 2f
                        val deadzone = size.width * 0.14f
                        for (c in event.changes) {
                            if (c.pressed) {
                                val dx = c.position.x - cx; val dy = c.position.y - cy
                                if (abs(dx) > deadzone) nextMask = nextMask or (if (dx < 0f) InputBits.LEFT else InputBits.RIGHT)
                                if (abs(dy) > deadzone) nextMask = nextMask or (if (dy < 0f) InputBits.UP else InputBits.DOWN)
                            }
                        }
                        if (nextMask != activeMask) {
                            activeMask = nextMask
                            onDpadMaskChanged(nextMask)
                        }
                    }
                }
            }
            .testTag("virtual_dpad"),
        contentAlignment = Alignment.Center
    ) {
        DpadCap(Icons.Rounded.KeyboardArrowUp, "Up", (activeMask and InputBits.UP) != 0, Modifier.align(Alignment.TopCenter).padding(top = 5.dp))
        DpadCap(Icons.Rounded.KeyboardArrowDown, "Down", (activeMask and InputBits.DOWN) != 0, Modifier.align(Alignment.BottomCenter).padding(bottom = 5.dp))
        DpadCap(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, "Left", (activeMask and InputBits.LEFT) != 0, Modifier.align(Alignment.CenterStart).padding(start = 5.dp))
        DpadCap(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Right", (activeMask and InputBits.RIGHT) != 0, Modifier.align(Alignment.CenterEnd).padding(end = 5.dp))
        Box(Modifier.size(20.dp).clip(CircleShape).background(ForgeObsidian.copy(alpha = 0.6f)).border(1.dp, ForgeSteelBorder, CircleShape))
    }
}

@Composable
private fun DpadCap(icon: ImageVector, contentDescription: String, active: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier.size(40.dp).clip(CircleShape)
            .background(if (active) ForgeEmber.copy(alpha = 0.85f) else ForgeSteel.copy(alpha = 0.60f))
            .border(1.dp, if (active) ForgeGold else ForgeSteelBorder.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = contentDescription, tint = ForgeTextPrimary, modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun FourLimbDiamondPad(scale: Float, onButtonChanged: (bit: Int, pressed: Boolean) -> Unit) {
    val btn = (52f * scale).dp
    Box(modifier = Modifier.size((146f * scale).dp)) {
        LimbButton("1", "LP", ForgeCyan, btn, "btn_lp", Modifier.align(Alignment.CenterStart).padding(bottom = 22.dp)) { onButtonChanged(InputBits.LP, it) }
        LimbButton("2", "RP", ForgeEmber, btn, "btn_rp", Modifier.align(Alignment.TopCenter).padding(start = 22.dp)) { onButtonChanged(InputBits.RP, it) }
        LimbButton("3", "LK", ForgeGold, btn, "btn_lk", Modifier.align(Alignment.BottomCenter).padding(end = 22.dp)) { onButtonChanged(InputBits.LK, it) }
        LimbButton("4", "RK", Color(0xFFEF4444), btn, "btn_rk", Modifier.align(Alignment.CenterEnd).padding(top = 22.dp)) { onButtonChanged(InputBits.RK, it) }
    }
}

@Composable
private fun LimbButton(
    label: String, subLabel: String, accent: Color, size: Dp, testTag: String,
    modifier: Modifier = Modifier, onPressedChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableIntStateOf(0) }
    Box(
        modifier = modifier.size(size).clip(CircleShape)
            .background(if (pressed == 1) accent.copy(alpha = 0.88f) else ForgeSurface.copy(alpha = 0.62f))
            .border(if (pressed == 1) 2.5.dp else 1.5.dp, if (pressed == 1) ForgeTextPrimary else accent.copy(alpha = 0.88f), CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val anyDown = awaitPointerEvent().changes.any { it.pressed }
                        val next = if (anyDown) 1 else 0
                        if (next != pressed) { pressed = next; onPressedChanged(anyDown) }
                    }
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.titleLarge.copy(color = ForgeTextPrimary, fontSize = 17.sp, lineHeight = 17.sp))
            Text(subLabel, fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 8.sp, color = if (pressed == 1) ForgeTextPrimary else accent)
        }
    }
}

@Composable
private fun HoldActionPad(
    label: String, icon: ImageVector, accent: Color, size: Dp, testTag: String, onPressedChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableIntStateOf(0) }
    Box(
        modifier = Modifier.size(size).clip(CircleShape)
            .background(if (pressed == 1) accent.copy(alpha = 0.80f) else ForgeSurface.copy(alpha = 0.56f))
            .border(1.5.dp, if (pressed == 1) ForgeTextPrimary else accent.copy(alpha = 0.8f), CircleShape)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val anyDown = awaitPointerEvent().changes.any { it.pressed }
                        val next = if (anyDown) 1 else 0
                        if (next != pressed) { pressed = next; onPressedChanged(anyDown) }
                    }
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, tint = ForgeTextPrimary, modifier = Modifier.size(18.dp))
            Text(label, fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 7.sp, color = if (pressed == 1) ForgeObsidian else accent)
        }
    }
}
