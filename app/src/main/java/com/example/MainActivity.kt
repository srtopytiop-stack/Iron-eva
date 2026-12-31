package com.example

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.audio.ForgeAudioSynth
import com.example.data.DefaultRoster
import com.example.data.local.AppDatabase
import com.example.data.local.AppSettingsEntity
import com.example.data.local.ForgeRepository
import com.example.data.local.MatchRecordEntity
import com.example.engine.CombatEngine
import com.example.engine.HapticFeedbackHelper
import com.example.i18n.AppLanguage
import com.example.i18n.Strings
import com.example.model.AiDifficulty
import com.example.model.AppScreen
import com.example.model.FighterDNA
import com.example.model.GameMode
import com.example.model.GraphicsQuality
import com.example.model.InputBits
import com.example.model.MatchHudSnapshot
import com.example.model.RenderDebugFlags
import com.example.model.StageId
import com.example.ui.CharacterCreatorScreen
import com.example.ui.CharacterSelectScreen
import com.example.ui.FightScreen
import com.example.ui.MainMenuScreen
import com.example.ui.SettingsModal
import com.example.ui.theme.IronFistForgeTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class MainActivity : ComponentActivity() {

    private lateinit var repository: ForgeRepository
    private lateinit var audioSynth: ForgeAudioSynth
    private lateinit var hapticHelper: HapticFeedbackHelper

    private lateinit var dioramaEngine: CombatEngine
    private val previewEngine: CombatEngine by lazy {
        CombatEngine(DefaultRoster.kairo, DefaultRoster.sora).apply {
            configureLabPreview(DefaultRoster.kairo)
            onHudUpdate = { labHudState.value = it }
        }
    }
    private val fightEngine: CombatEngine by lazy {
        CombatEngine(DefaultRoster.kairo, DefaultRoster.sora).apply {
            eventListener = hapticHelper
            onHudUpdate = { fightHudState.value = it }
        }
    }

    private val fightHudState = MutableStateFlow(MatchHudSnapshot())
    private val labHudState = MutableStateFlow(MatchHudSnapshot())

    private var dpadMask: Int = 0
    private var buttonMask: Int = 0
    private var currentScreen: AppScreen = AppScreen.MENU
    private var previewEngineCreated = false
    private var fightEngineCreated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureImmersiveBars()

        val db = AppDatabase.getInstance(this)
        repository = ForgeRepository(this, db.forgeDao())
        audioSynth = ForgeAudioSynth()
        hapticHelper = HapticFeedbackHelper(this, audioSynth)

        // Only initialize the menu diorama engine synchronously on cold start
        dioramaEngine = CombatEngine(DefaultRoster.kairo, DefaultRoster.sora).apply {
            configureMatch(
                DefaultRoster.kairo, DefaultRoster.sora,
                StageId.ROOFTOP_STORM, GameMode.VERSUS, AiDifficulty.HARD, attractDemo = true
            )
        }

        setContent {
            val settings by repository.settings.collectAsStateWithLifecycle(initialValue = AppSettingsEntity())
            val customFighters by repository.customFighters.collectAsStateWithLifecycle(initialValue = emptyList())
            val recentMatches by repository.recentMatches.collectAsStateWithLifecycle(initialValue = emptyList())
            val scope = rememberCoroutineScope()

            val fullRoster = remember(customFighters) { DefaultRoster.all + customFighters }
            val language = if (settings.languageCode == AppLanguage.AR.code) AppLanguage.AR else AppLanguage.EN
            val text = remember(language) { Strings.get(language) }
            val quality = remember(settings.graphicsQuality) {
                runCatching { GraphicsQuality.valueOf(settings.graphicsQuality) }.getOrDefault(GraphicsQuality.HIGH)
            }

            var screen by remember { mutableStateOf(AppScreen.MENU) }
            var showSettings by remember { mutableStateOf(false) }
            var gameMode by remember { mutableStateOf(GameMode.VERSUS) }
            var selectedStage by remember { mutableStateOf(StageId.ROOFTOP_STORM) }
            var difficulty by remember {
                mutableStateOf(runCatching { AiDifficulty.valueOf(settings.aiDifficulty) }.getOrDefault(AiDifficulty.NORMAL))
            }
            var selectedP1 by remember { mutableStateOf(DefaultRoster.kairo) }
            var selectedP2 by remember { mutableStateOf(DefaultRoster.sora) }
            var editingFighter by remember { mutableStateOf(DefaultRoster.createBlankCustom("custom_${UUID.randomUUID().toString().take(8)}")) }
            var ladderIndex by remember { mutableIntStateOf(0) }
            var ladderOpponents by remember { mutableStateOf(DefaultRoster.all.drop(1)) }
            var isLadderChampion by remember { mutableStateOf(false) }

            val fightHud by fightHudState.collectAsStateWithLifecycle()
            val labHud by labHudState.collectAsStateWithLifecycle()

            // Sync runtime settings to audio, haptics, and engines
            LaunchedEffect(settings) {
                audioSynth.sfxVolume = settings.sfxVolume
                audioSynth.bgmVolume = settings.bgmVolume
                hapticHelper.hapticsEnabled = settings.hapticsEnabled
                dioramaEngine.quality = quality
                if (previewEngineCreated) previewEngine.quality = quality
                if (fightEngineCreated) fightEngine.quality = quality
            }

            // Adaptive orientation: landscape lock during active fights, adaptive elsewhere
            LaunchedEffect(screen) {
                currentScreen = screen
                if (screen == AppScreen.CHAR_SELECT || screen == AppScreen.STUDIO) {
                    previewEngineCreated = true
                }
                if (screen == AppScreen.FIGHT) {
                    fightEngineCreated = true
                }
                audioSynth.bgmActive = (screen == AppScreen.FIGHT)
                val targetOrientation = if (screen == AppScreen.FIGHT) {
                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                } else {
                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }
                if (requestedOrientation != targetOrientation) {
                    requestedOrientation = targetOrientation
                }
            }

            // SAF JSON Export / Import launchers (zero storage permissions!)
            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json")
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val json = repository.exportCustomFightersJson()
                        withContext(Dispatchers.IO) {
                            contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) }
                        }
                        Toast.makeText(this@MainActivity, "Exported JSON", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            val importLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri != null) {
                    scope.launch {
                        val raw = withContext(Dispatchers.IO) {
                            contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        }
                        if (!raw.isNullOrBlank()) {
                            val count = repository.importCustomFightersJson(raw)
                            Toast.makeText(this@MainActivity, "Imported $count fighter(s)", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }

            fun launchFight(p1: FighterDNA, p2: FighterDNA, stage: StageId, mode: GameMode, diff: AiDifficulty) {
                isLadderChampion = false
                fightEngineCreated = true
                fightEngine.quality = quality
                fightEngine.onMatchComplete = { p1Won, maxCombo, counters, damage, duration ->
                    if (mode != GameMode.TRAINING) {
                        lifecycleScope.launch {
                            repository.saveMatchRecord(
                                MatchRecordEntity(
                                    mode = mode.name,
                                    p1Name = p1.name,
                                    p2Name = p2.name,
                                    stageId = stage.name,
                                    p1Won = p1Won,
                                    maxCombo = maxCombo,
                                    counterHits = counters,
                                    damageDealt = damage,
                                    durationSeconds = duration
                                )
                            )
                        }
                        if (mode == GameMode.ARCADE && p1Won && ladderIndex >= ladderOpponents.lastIndex) {
                            isLadderChampion = true
                        }
                    }
                }
                fightEngine.configureMatch(p1, p2, stage, mode, diff, attractDemo = false)
                screen = AppScreen.FIGHT
            }

            IronFistForgeTheme(isArabic = language == AppLanguage.AR) {
                when (screen) {
                    AppScreen.MENU -> MainMenuScreen(
                        dioramaEngine = dioramaEngine,
                        debugFlags = RenderDebugFlags(quality = quality),
                        text = text,
                        language = language,
                        onToggleLanguage = {
                            audioSynth.playUiTap()
                            val next = if (language == AppLanguage.EN) AppLanguage.AR else AppLanguage.EN
                            scope.launch { repository.saveSettings(settings.copy(languageCode = next.code)) }
                        },
                        onStartMode = { mode ->
                            audioSynth.playUiTap()
                            gameMode = mode
                            screen = AppScreen.CHAR_SELECT
                        },
                        onOpenStudio = {
                            audioSynth.playUiTap()
                            editingFighter = DefaultRoster.createBlankCustom("custom_${UUID.randomUUID().toString().take(8)}")
                            screen = AppScreen.STUDIO
                        },
                        onOpenSettings = {
                            audioSynth.playUiTap()
                            showSettings = true
                        }
                    )

                    AppScreen.CHAR_SELECT -> CharacterSelectScreen(
                        roster = fullRoster,
                        previewEngine = previewEngine,
                        selectedP1 = selectedP1,
                        selectedP2 = selectedP2,
                        selectedStage = selectedStage,
                        difficulty = difficulty,
                        gameMode = gameMode,
                        language = language,
                        text = text,
                        debugFlags = RenderDebugFlags(quality = quality),
                        onSelectP1 = { audioSynth.playUiTap(); selectedP1 = it },
                        onSelectP2 = { audioSynth.playUiTap(); selectedP2 = it },
                        onSelectStage = { audioSynth.playUiTap(); selectedStage = it },
                        onSelectDifficulty = {
                            audioSynth.playUiTap()
                            difficulty = it
                            scope.launch { repository.saveSettings(settings.copy(aiDifficulty = it.name)) }
                        },
                        onEditFighter = {
                            editingFighter = it
                            screen = AppScreen.STUDIO
                        },
                        onStartFight = {
                            audioSynth.playUiTap()
                            if (gameMode == GameMode.ARCADE) {
                                ladderOpponents = DefaultRoster.all.filter { it.id != selectedP1.id }.ifEmpty { DefaultRoster.all }
                                ladderIndex = 0
                                val firstOpp = ladderOpponents.first()
                                selectedP2 = firstOpp
                                launchFight(selectedP1, firstOpp, selectedStage, GameMode.ARCADE, difficulty)
                            } else {
                                launchFight(selectedP1, selectedP2, selectedStage, gameMode, difficulty)
                            }
                        },
                        onBack = { screen = AppScreen.MENU }
                    )

                    AppScreen.STUDIO -> CharacterCreatorScreen(
                        initialFighter = editingFighter,
                        labEngine = previewEngine,
                        labHud = labHud,
                        quality = quality,
                        language = language,
                        text = text,
                        onSave = { saved ->
                            audioSynth.playUiTap()
                            scope.launch { repository.saveFighter(saved) }
                            selectedP1 = saved
                        },
                        onDelete = { id ->
                            scope.launch { repository.deleteFighter(id) }
                            screen = AppScreen.CHAR_SELECT
                        },
                        onTestFight = { fighter ->
                            selectedP1 = fighter
                            gameMode = GameMode.TRAINING
                            launchFight(fighter, DefaultRoster.sora, selectedStage, GameMode.TRAINING, difficulty)
                        },
                        onImportPortrait = { uri, fighterId, removeChroma, onDone ->
                            scope.launch {
                                val path = repository.savePortraitFromUri(uri, fighterId, removeChroma)
                                onDone(path)
                            }
                        },
                        onBack = { screen = AppScreen.MENU }
                    )

                    AppScreen.FIGHT -> FightScreen(
                        engine = fightEngine,
                        hud = fightHud,
                        p1Dna = selectedP1,
                        gameMode = gameMode,
                        ladderStage = ladderIndex + 1,
                        ladderTotal = ladderOpponents.size,
                        isLadderChampion = isLadderChampion,
                        buttonScale = settings.buttonScale,
                        quality = quality,
                        showHitboxesInitial = settings.showHitboxesDefault,
                        text = text,
                        onButtonScaleChange = { sc ->
                            scope.launch { repository.saveSettings(settings.copy(buttonScale = sc)) }
                        },
                        onInputBitChanged = { bit, pressed -> updateButtonBit(bit, pressed) },
                        onSetDpadMask = { mask -> dpadMask = mask; pushInputMask() },
                        onRematch = { fightEngine.resetMatch() },
                        onNextOpponent = {
                            if (ladderIndex < ladderOpponents.lastIndex) {
                                ladderIndex++
                                val opp = ladderOpponents[ladderIndex]
                                val nextStage = StageId.entries[ladderIndex % StageId.entries.size]
                                selectedP2 = opp
                                selectedStage = nextStage
                                launchFight(selectedP1, opp, nextStage, GameMode.ARCADE, difficulty)
                            }
                        },
                        onEditFighter = {
                            editingFighter = selectedP1
                            screen = AppScreen.STUDIO
                        },
                        onCharSelect = { screen = AppScreen.CHAR_SELECT },
                        onMainMenu = { screen = AppScreen.MENU }
                    )
                }

                if (showSettings) {
                    SettingsModal(
                        settings = settings,
                        recentMatches = recentMatches,
                        text = text,
                        onUpdateSettings = { updated ->
                            scope.launch { repository.saveSettings(updated) }
                        },
                        onExportJson = { exportLauncher.launch("iron_fist_forge_fighters.json") },
                        onImportJson = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                        onResetData = {
                            scope.launch { repository.resetAllData() }
                            showSettings = false
                        },
                        onDismiss = { showSettings = false }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        window.decorView.postDelayed({
            if (lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                audioSynth.start()
            }
        }, 550L)
    }

    override fun onPause() {
        audioSynth.stop()
        super.onPause()
    }

    override fun onDestroy() {
        audioSynth.stop()
        super.onDestroy()
    }

    private fun configureImmersiveBars() {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        window.decorView.postDelayed({
            if (!isFinishing && !isDestroyed && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }, 450L)
    }

    private fun updateButtonBit(bit: Int, pressed: Boolean) {
        buttonMask = if (pressed) buttonMask or bit else buttonMask and bit.inv()
        pushInputMask()
    }

    private fun pushInputMask() {
        fightEngine.setP1InputMask(dpadMask or buttonMask)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (currentScreen != AppScreen.FIGHT) return super.onKeyDown(keyCode, event)
        val bit = keyCodeToInputBit(keyCode)
        if (bit != 0) {
            if (bit in DPAD_BITS) dpadMask = dpadMask or bit else buttonMask = buttonMask or bit
            pushInputMask()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (currentScreen != AppScreen.FIGHT) return super.onKeyUp(keyCode, event)
        val bit = keyCodeToInputBit(keyCode)
        if (bit != 0) {
            if (bit in DPAD_BITS) dpadMask = dpadMask and bit.inv() else buttonMask = buttonMask and bit.inv()
            pushInputMask()
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun keyCodeToInputBit(keyCode: Int): Int = when (keyCode) {
        KeyEvent.KEYCODE_A, KeyEvent.KEYCODE_DPAD_LEFT -> InputBits.LEFT
        KeyEvent.KEYCODE_D, KeyEvent.KEYCODE_DPAD_RIGHT -> InputBits.RIGHT
        KeyEvent.KEYCODE_W, KeyEvent.KEYCODE_DPAD_UP -> InputBits.UP
        KeyEvent.KEYCODE_S, KeyEvent.KEYCODE_DPAD_DOWN -> InputBits.DOWN
        KeyEvent.KEYCODE_J, KeyEvent.KEYCODE_U -> InputBits.LP
        KeyEvent.KEYCODE_K, KeyEvent.KEYCODE_I -> InputBits.RP
        KeyEvent.KEYCODE_N, KeyEvent.KEYCODE_Z -> InputBits.LK
        KeyEvent.KEYCODE_M, KeyEvent.KEYCODE_X -> InputBits.RK
        KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_SHIFT_LEFT -> InputBits.GUARD
        KeyEvent.KEYCODE_E -> InputBits.SIDESTEP
        KeyEvent.KEYCODE_G -> InputBits.GRAB
        KeyEvent.KEYCODE_R -> InputBits.RAGE
        else -> 0
    }

    companion object {
        private val DPAD_BITS = setOf(InputBits.LEFT, InputBits.RIGHT, InputBits.UP, InputBits.DOWN)
    }
}
