package com.example.ui

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.SportsMma
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.DefaultRoster
import com.example.engine.CombatEngine
import com.example.i18n.AppLanguage
import com.example.i18n.UiText
import com.example.model.FighterDNA
import com.example.model.FightingStyle
import com.example.model.GraphicsQuality
import com.example.model.HairStyle
import com.example.model.MatchHudSnapshot
import com.example.model.MoveSlot
import com.example.model.RenderDebugFlags
import com.example.model.VisorStyle
import com.example.model.WeaponType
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

private val PALETTE_SWATCHES = listOf(
    0xFFD8A07AL, 0xFFE3B598L, 0xFFB87F5CL, 0xFF8C5B3CL, 0xFF5D3A24L,
    0xFF1E222BL, 0xFF172638L, 0xFF2D2246L, 0xFF541F26L, 0xFF193230L,
    0xFFFF5722L, 0xFF22D3EEL, 0xFFF5B700L, 0xFFA855F7L, 0xFFEF4444L, 0xFF10B981L, 0xFFF8FAACL
)

@Composable
fun CharacterCreatorScreen(
    initialFighter: FighterDNA,
    labEngine: CombatEngine,
    labHud: MatchHudSnapshot,
    quality: GraphicsQuality,
    language: AppLanguage,
    text: UiText,
    onSave: (FighterDNA) -> Unit,
    onDelete: (String) -> Unit,
    onTestFight: (FighterDNA) -> Unit,
    onImportPortrait: (Uri, String, Boolean, (String?) -> Unit) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    var dna by remember(initialFighter.id) { mutableStateOf(initialFighter) }
    var activeTab by remember { mutableIntStateOf(0) }
    var removeChroma by remember { mutableStateOf(true) }
    var savedBanner by remember { mutableStateOf(false) }

    // Rig & Animation Lab State
    var labPaused by remember { mutableStateOf(false) }
    var labSpeed by remember { mutableStateOf(1.0f) }
    var labWind by remember { mutableStateOf(1.0f) }
    var labMove by remember { mutableStateOf(MoveSlot.LAUNCHER) }
    var showSkeleton by remember { mutableStateOf(false) }
    var showIk by remember { mutableStateOf(false) }
    var showCapsules by remember { mutableStateOf(true) }
    var showRibbons by remember { mutableStateOf(true) }
    var showVerlet by remember { mutableStateOf(true) }
    var silhouetteMode by remember { mutableStateOf(false) }

    val debugFlags = remember(showSkeleton, showIk, showCapsules, showRibbons, showVerlet, silhouetteMode, quality) {
        RenderDebugFlags(
            showSkeleton = showSkeleton,
            showIkTargets = showIk,
            showCapsules = showCapsules && activeTab == 5,
            showRibbons = showRibbons,
            showVerlet = showVerlet,
            silhouetteMode = silhouetteMode && activeTab == 5,
            quality = quality
        )
    }

    LaunchedEffect(initialFighter.id) {
        labEngine.configureLabPreview(initialFighter, labMove)
    }
    LaunchedEffect(dna) {
        labEngine.updateLabFighterDna(dna)
    }
    LaunchedEffect(labPaused) { labEngine.labPaused = labPaused }
    LaunchedEffect(labSpeed) { labEngine.labSpeed = labSpeed }
    LaunchedEffect(labWind) { labEngine.labWindOverride = labWind }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportPortrait(uri, dna.id, removeChroma) { path ->
                if (path != null) {
                    dna = dna.copy(portraitPath = path)
                }
            }
        }
    }

    fun rebuildMoves(updated: FighterDNA): FighterDNA = updated.copy(
        moves = DefaultRoster.buildMoveset(
            updated.style, updated.launcherStyle, updated.sweepStyle,
            updated.homingStyle, updated.armorStyle, updated.throwStyle, updated.rageStyle
        )
    )

    val tabs = listOf(text.tabIdentity, text.tabBody, text.tabGear, text.tabColors, text.tabMoves, text.tabLab)

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ForgeObsidian)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val isWide = maxWidth >= 660.dp

        val previewBlock: @Composable (Modifier) -> Unit = { mod ->
            Box(modifier = mod.clip(RoundedCornerShape(14.dp)).border(1.5.dp, ForgeSteelBorder, RoundedCornerShape(14.dp))) {
                ForgeGLSurface(engine = labEngine, debugFlags = debugFlags, modifier = Modifier.fillMaxSize())
                // Top corner name + style badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = ForgeObsidian.copy(alpha = 0.72f),
                    modifier = Modifier.align(Alignment.TopStart).padding(8.dp)
                ) {
                    Text(
                        text = "${dna.name} · ${if (language == AppLanguage.AR) dna.style.displayNameAr else dna.style.displayName}",
                        style = MaterialTheme.typography.labelSmall.copy(color = Color(dna.accentArgb)),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                if (savedBanner) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF10B981),
                        modifier = Modifier.align(Alignment.TopEnd).padding(8.dp)
                    ) {
                        Text(text.savedToast, fontSize = 10.sp, color = ForgeObsidian, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                    }
                }
            }
        }

        val controlsBlock: @Composable (Modifier) -> Unit = { mod ->
            Column(
                modifier = mod
                    .background(ForgeSurface, RoundedCornerShape(14.dp))
                    .border(1.dp, ForgeSteelBorder, RoundedCornerShape(14.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header actions
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("studio_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = text.back, tint = ForgeTextPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (dna.isCustom) {
                            IconButton(onClick = { onDelete(dna.id) }, modifier = Modifier.testTag("studio_delete_btn")) {
                                Icon(Icons.Rounded.Delete, contentDescription = text.deleteFighter, tint = Color(0xFFEF4444))
                            }
                        }
                        Button(
                            onClick = {
                                val toSave = dna.copy(isCustom = true)
                                dna = toSave
                                onSave(toSave)
                                savedBanner = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ForgeCyan),
                            modifier = Modifier.height(40.dp).testTag("studio_save_btn")
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, tint = ForgeObsidian, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(text.saveFighter, color = ForgeObsidian, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = { onTestFight(dna) },
                            colors = ButtonDefaults.buttonColors(containerColor = ForgeEmber),
                            modifier = Modifier.height(40.dp).testTag("studio_test_fight_btn")
                        ) {
                            Icon(Icons.Rounded.SportsMma, contentDescription = null, tint = ForgeTextPrimary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(text.testFight, color = ForgeTextPrimary, fontSize = 11.sp)
                        }
                    }
                }

                // Multi-tab strip
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(tabs.indices.toList()) { idx ->
                        val active = idx == activeTab
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (active) ForgeEmber.copy(alpha = 0.25f) else ForgeObsidian)
                                .border(1.dp, if (active) ForgeEmber else ForgeSteelBorder, RoundedCornerShape(8.dp))
                                .clickable { activeTab = idx }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                                .testTag("studio_tab_$idx")
                        ) {
                            Text(tabs[idx], fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = if (active) ForgeTextPrimary else ForgeTextMuted)
                        }
                    }
                }

                // Active Tab Content
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    when (activeTab) {
                        0 -> { // Identity + Portrait Import
                            OutlinedTextField(
                                value = dna.name,
                                onValueChange = { dna = dna.copy(name = it.uppercase().take(16)) },
                                label = { Text(text.fighterName) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = dna.title,
                                onValueChange = { dna = dna.copy(title = it.take(28)) },
                                label = { Text(text.fighterTitle) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(text.baseStyle, style = MaterialTheme.typography.labelSmall.copy(color = ForgeGold))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(FightingStyle.entries) { st ->
                                    StudioChip(
                                        label = if (language == AppLanguage.AR) st.displayNameAr else st.displayName,
                                        selected = dna.style == st,
                                        accent = ForgeEmber
                                    ) { dna = rebuildMoves(dna.copy(style = st)) }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                val bmp = remember(dna.portraitPath) {
                                    dna.portraitPath?.let { p ->
                                        val f = File(p)
                                        if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                                    }
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = dna.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).border(1.dp, ForgeCyan, RoundedCornerShape(10.dp))
                                    )
                                }
                                Button(
                                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ForgeSteel),
                                    modifier = Modifier.testTag("import_portrait_btn")
                                ) { Text(text.importPortrait, color = ForgeCyan, fontSize = 11.sp) }
                                if (dna.portraitPath != null) {
                                    OutlinedButton(onClick = { dna = dna.copy(portraitPath = null) }) {
                                        Text(text.clearPortrait, color = Color(0xFFEF4444), fontSize = 10.sp)
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(text.removeChroma, style = MaterialTheme.typography.bodyMedium.copy(color = ForgeTextPrimary))
                                Switch(checked = removeChroma, onCheckedChange = { removeChroma = it })
                            }
                        }

                        1 -> { // Body DNA
                            DnaSlider(text.height, dna.height, 0.85f..1.20f) { dna = dna.copy(height = it) }
                            DnaSlider(text.shoulders, dna.shoulderWidth, 0.82f..1.35f) { dna = dna.copy(shoulderWidth = it) }
                            DnaSlider(text.torsoBulk, dna.torsoBulk, 0.82f..1.35f) { dna = dna.copy(torsoBulk = it) }
                            DnaSlider(text.armThickness, dna.armThickness, 0.82f..1.35f) { dna = dna.copy(armThickness = it) }
                            DnaSlider(text.legLength, dna.legLength, 0.86f..1.20f) { dna = dna.copy(legLength = it) }
                            DnaSlider(text.stanceLean, dna.stanceLean, -0.05f..0.34f) { dna = dna.copy(stanceLean = it) }
                        }

                        2 -> { // Hair, Visor, Weapon, Verlet Gear
                            Text(text.hairStyle, style = MaterialTheme.typography.labelSmall.copy(color = ForgeGold))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(HairStyle.entries) { h ->
                                    StudioChip(h.label, dna.hairStyle == h, ForgeCyan) { dna = dna.copy(hairStyle = h) }
                                }
                            }
                            Text(text.visorStyle, style = MaterialTheme.typography.labelSmall.copy(color = ForgeGold))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(VisorStyle.entries) { v ->
                                    StudioChip(v.label, dna.visorStyle == v, ForgeCyan) { dna = dna.copy(visorStyle = v) }
                                }
                            }
                            Text(text.weaponType, style = MaterialTheme.typography.labelSmall.copy(color = ForgeGold))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(WeaponType.entries) { w ->
                                    StudioChip(w.label, dna.weaponType == w, ForgeEmber) { dna = dna.copy(weaponType = w) }
                                }
                            }
                            DnaSlider(text.scarfLength, dna.scarfLength, 0f..1f) { dna = dna.copy(scarfLength = it) }
                            DnaSlider(text.beltTail, dna.beltTailLength, 0f..1f) { dna = dna.copy(beltTailLength = it) }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text(text.capeToggle, style = MaterialTheme.typography.bodyMedium.copy(color = ForgeTextPrimary))
                                Switch(checked = dna.hasCape, onCheckedChange = { dna = dna.copy(hasCape = it) })
                            }
                        }

                        3 -> { // Palette Swatches
                            ColorSwatchRow(text.skinColor, dna.skinArgb) { dna = dna.copy(skinArgb = it) }
                            ColorSwatchRow(text.primaryColor, dna.primaryArgb) { dna = dna.copy(primaryArgb = it) }
                            ColorSwatchRow(text.secondaryColor, dna.secondaryArgb) { dna = dna.copy(secondaryArgb = it) }
                            ColorSwatchRow(text.accentColor, dna.accentArgb) { dna = dna.copy(accentArgb = it) }
                            ColorSwatchRow(text.hairColor, dna.hairArgb) { dna = dna.copy(hairArgb = it) }
                            ColorSwatchRow(text.beltColor, dna.beltArgb) { dna = dna.copy(beltArgb = it) }
                        }

                        4 -> { // Style Mixing
                            MixStyleRow(text.moveMixLauncher, dna.launcherStyle) { dna = rebuildMoves(dna.copy(launcherStyle = it)) }
                            MixStyleRow(text.moveMixSweep, dna.sweepStyle) { dna = rebuildMoves(dna.copy(sweepStyle = it)) }
                            MixStyleRow(text.moveMixHoming, dna.homingStyle) { dna = rebuildMoves(dna.copy(homingStyle = it)) }
                            MixStyleRow(text.moveMixArmor, dna.armorStyle) { dna = rebuildMoves(dna.copy(armorStyle = it)) }
                            MixStyleRow(text.moveMixThrow, dna.throwStyle) { dna = rebuildMoves(dna.copy(throwStyle = it)) }
                            MixStyleRow(text.moveMixRage, dna.rageStyle) { dna = rebuildMoves(dna.copy(rageStyle = it)) }
                        }

                        5 -> { // Rig & Animation Lab
                            Text(text.previewMove, style = MaterialTheme.typography.labelSmall.copy(color = ForgeGold))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                items(MoveSlot.entries) { slot ->
                                    StudioChip(slot.code, labMove == slot, ForgeEmber) {
                                        labMove = slot
                                        labEngine.setLabMove(slot)
                                    }
                                }
                            }

                            // Color-coded Startup / Active / Recovery Frame Timeline Scrubber
                            val mv = dna.moves[labMove]
                            val totalF = (mv?.totalFrames ?: labHud.labTotalFrames).coerceAtLeast(1)
                            val sF = (mv?.startupFrames ?: 6).toFloat() / totalF
                            val aF = (mv?.activeFrames ?: 4).toFloat() / totalF
                            val rF = (1f - sF - aF).coerceAtLeast(0.01f)
                            Column {
                                Row(Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(4.dp))) {
                                    Box(Modifier.weight(sF.coerceAtLeast(0.01f)).fillMaxHeight().background(ForgeCyan))
                                    Box(Modifier.weight(aF.coerceAtLeast(0.01f)).fillMaxHeight().background(Color(0xFFEF4444)))
                                    Box(Modifier.weight(rF).fillMaxHeight().background(Color(0xFF22C55E)))
                                }
                                Slider(
                                    value = labHud.labFrame.toFloat().coerceIn(0f, (totalF - 1).toFloat()),
                                    onValueChange = {
                                        labPaused = true
                                        labEngine.setLabScrubFrame(it.toInt())
                                    },
                                    valueRange = 0f..(totalF - 1).coerceAtLeast(1).toFloat(),
                                    colors = SliderDefaults.colors(thumbColor = ForgeGold, activeTrackColor = ForgeGold),
                                    modifier = Modifier.testTag("lab_timeline_scrubber")
                                )
                                Text(
                                    "F ${labHud.labFrame} / $totalF  (S:${mv?.startupFrames ?: 0} A:${mv?.activeFrames ?: 0} R:${mv?.recoveryFrames ?: 0})",
                                    fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = ForgeTextMuted
                                )
                            }

                            // Playback controls
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(
                                    onClick = { labPaused = !labPaused },
                                    colors = ButtonDefaults.buttonColors(containerColor = ForgeSteel),
                                    modifier = Modifier.testTag("lab_play_pause_btn")
                                ) {
                                    Icon(if (labPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, contentDescription = null, tint = ForgeGold)
                                    Text(if (labPaused) text.play else text.pause, fontSize = 10.sp, color = ForgeTextPrimary)
                                }
                                OutlinedButton(onClick = { labPaused = true; labEngine.stepLabFrame(-1) }) { Text(text.prevFrame, fontSize = 10.sp, color = ForgeCyan) }
                                OutlinedButton(onClick = { labPaused = true; labEngine.stepLabFrame(1) }) { Text(text.nextFrame, fontSize = 10.sp, color = ForgeCyan) }
                            }

                            DnaSlider("${text.speed} (${String.format("%.1f", labSpeed)}×)", labSpeed, 0.1f..1.5f) { labSpeed = it }
                            DnaSlider(text.windGust, labWind, 0f..2.5f) { labWind = it }

                            // Debug toggles
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                item { StudioChip(text.showSkeleton, showSkeleton, ForgeGold) { showSkeleton = !showSkeleton } }
                                item { StudioChip(text.showIkTargets, showIk, Color(0xFF22C55E)) { showIk = !showIk } }
                                item { StudioChip(text.showCapsules, showCapsules, Color(0xFFEF4444)) { showCapsules = !showCapsules } }
                                item { StudioChip(text.showRibbons, showRibbons, ForgeCyan) { showRibbons = !showRibbons } }
                                item { StudioChip(text.showVerlet, showVerlet, Color(0xFFA855F7)) { showVerlet = !showVerlet } }
                                item { StudioChip(text.silhouetteCheck, silhouetteMode, ForgeTextPrimary) { silhouetteMode = !silhouetteMode } }
                            }

                            // Reaction Impulse triggers
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Button(onClick = { labEngine.triggerLabReaction("HIT") }, colors = ButtonDefaults.buttonColors(containerColor = ForgeSteel)) { Text(text.testHitRecoil, fontSize = 10.sp, color = ForgeGold) }
                                Button(onClick = { labEngine.triggerLabReaction("CH") }, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF7F1D1D))) { Text(text.testCounterHit, fontSize = 10.sp, color = ForgeTextPrimary) }
                                Button(onClick = { labEngine.triggerLabReaction("LAUNCH") }, colors = ButtonDefaults.buttonColors(containerColor = ForgeSteel)) { Text(text.testLaunch, fontSize = 10.sp, color = ForgeCyan) }
                            }
                        }
                    }
                }
            }
        }

        if (isWide) {
            Row(modifier = Modifier.fillMaxSize().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                previewBlock(Modifier.weight(1.05f).fillMaxHeight())
                controlsBlock(Modifier.weight(1.15f).fillMaxHeight())
            }
        } else {
            Column(modifier = Modifier.fillMaxSize().padding(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                previewBlock(Modifier.fillMaxWidth().height(230.dp))
                controlsBlock(Modifier.fillMaxWidth().weight(1f))
            }
        }
    }
}

@Composable
private fun DnaSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.bodyMedium.copy(color = ForgeTextPrimary, fontSize = 12.sp))
            Text(String.format("%.2f", value), fontFamily = JetBrainsMonoFont, fontSize = 11.sp, color = ForgeCyan)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = ForgeEmber, activeTrackColor = ForgeEmber)
        )
    }
}

@Composable
private fun StudioChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.25f) else ForgeObsidian)
            .border(1.dp, if (selected) accent else ForgeSteelBorder, RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(label, fontFamily = JetBrainsMonoFont, fontSize = 10.sp, color = if (selected) ForgeTextPrimary else ForgeTextMuted)
    }
}

@Composable
private fun ColorSwatchRow(label: String, current: Long, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = ForgeTextMuted))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(PALETTE_SWATCHES) { hex ->
                val active = current == hex
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color(hex))
                        .border(if (active) 2.5.dp else 1.dp, if (active) ForgeGold else ForgeSteelBorder, CircleShape)
                        .clickable { onSelect(hex) }
                )
            }
        }
    }
}

@Composable
private fun MixStyleRow(label: String, current: FightingStyle, onSelect: (FightingStyle) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall.copy(color = ForgeCyan))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            items(FightingStyle.entries) { st ->
                StudioChip(st.name.substringBefore('_'), current == st, ForgeGold) { onSelect(st) }
            }
        }
    }
}
