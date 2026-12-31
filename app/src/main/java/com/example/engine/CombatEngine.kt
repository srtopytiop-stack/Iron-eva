package com.example.engine

import com.example.data.StageLibrary
import com.example.model.AfterimageGhost
import com.example.model.AiDifficulty
import com.example.model.CalloutKind
import com.example.model.DummyMode
import com.example.model.FacialMood
import com.example.model.FighterAction
import com.example.model.FighterDNA
import com.example.model.FighterRenderPose
import com.example.model.FighterRuntimeState
import com.example.model.FrameTelemetry
import com.example.model.GameMode
import com.example.model.GraphicsQuality
import com.example.model.HitLevel
import com.example.model.HitSpark
import com.example.model.InputBits
import com.example.model.LimbType
import com.example.model.MatchHudSnapshot
import com.example.model.MatchPhase
import com.example.model.MoveData
import com.example.model.MoveSlot
import com.example.model.RenderSnapshot
import com.example.model.RibbonPoint
import com.example.model.StageId
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

interface CombatEventListener {
    fun onHit(isCounter: Boolean, isHeavy: Boolean)
    fun onBlock()
    fun onClash()
    fun onLowParry()
    fun onPowerCrush()
    fun onElectric()
    fun onRageArt()
    fun onRoundStart()
    fun onKo()
    fun onSidestep()
}

/**
 * Decoupled 60Hz fixed-timestep AAA 2.5D fighting-game simulation engine.
 * Features:
 * - Analytical anti-foot-sliding anchors & smooth head look-at
 * - True 2.5D Z-axis Sidestep & Korean Backdash Cancel
 * - High Crush, Low Crush, Low Parry, Power Crush armor, Homing tracking
 * - Trade & Clash resolution, Wall-Splat / Wall-Bounce, IK-locked Throws, Rage Art
 * - Verlet secondary cloth/hair/scarf simulation coupled to wind & shockwaves
 * - 4-tier reactive CPU AI + Training Dummy + Attract Diorama + Rig & Animation Lab mode
 */
class CombatEngine(
    p1Dna: FighterDNA,
    p2Dna: FighterDNA
) {
    private val stateLock = Any()
    private val random = Random(1337)

    val p1 = FighterRuntimeState(0, p1Dna)
    val p2 = FighterRuntimeState(1, p2Dna)
    private val p1Verlet = FighterVerletRig()
    private val p2Verlet = FighterVerletRig()

    private val sparkPool = Array(RenderSnapshot.MAX_SPARKS) { HitSpark() }
    private val ghostPool = Array(RenderSnapshot.MAX_GHOSTS) { AfterimageGhost() }
    private val ribbonPool = Array(RenderSnapshot.MAX_RIBBONS) { RibbonPoint() }
    private val inputHistoryRing = ArrayDeque<String>(12)

    @Volatile private var p1InputMask: Int = 0
    @Volatile private var p1AiActive: Boolean = false
    @Volatile private var p2AiActive: Boolean = true
    @Volatile var stageId: StageId = StageId.ROOFTOP_STORM
    @Volatile var gameMode: GameMode = GameMode.VERSUS
    @Volatile var aiDifficulty: AiDifficulty = AiDifficulty.NORMAL
    @Volatile var dummyMode: DummyMode = DummyMode.STAND
    @Volatile var quality: GraphicsQuality = GraphicsQuality.HIGH

    // Animation & Rig Lab controls
    @Volatile var labMode: Boolean = false
    @Volatile var labPaused: Boolean = false
    @Volatile var labSpeed: Float = 1.0f
    @Volatile var labWindOverride: Float = 1.0f
    @Volatile private var labSelectedMove: MoveSlot = MoveSlot.LAUNCHER

    private var prevP1Mask: Int = 0
    private var prevP2Mask: Int = 0
    private var aiDecisionTimer: Int = 0
    private var aiHeldMask: Int = 0
    private var p1AiTimer: Int = 0
    private var p1AiMask: Int = 0

    private var globalFrame: Int = 0
    private var phase: MatchPhase = MatchPhase.ROUND_INTRO
    private var phaseTimerFrames: Int = INTRO_FRAMES
    private var roundNumber: Int = 1
    private var roundTimerFrames: Int = ROUND_DURATION_SECONDS * TICK_RATE
    private var matchElapsedFrames: Int = 0
    private var hitstopFrames: Int = 0
    private var slowMoFrames: Int = 0
    private var rageFreezeFrames: Int = 0

    private var callout: CalloutKind = CalloutKind.ROUND_START
    private var calloutTimerFrames: Int = INTRO_FRAMES
    private var winnerName: String = ""
    private var lastFrameTelemetry: FrameTelemetry = FrameTelemetry()

    private var accumulator: Float = 0f
    private var elapsedTime: Float = 0f
    private var hudTickCounter: Int = 0
    private var wallFlashLeft: Float = 0f
    private var wallFlashRight: Float = 0f

    private var camX: Float = 0f
    private var camY: Float = 1.05f
    private var camZoom: Float = 1.0f
    private var shakeIntensity: Float = 0f
    private var shakeX: Float = 0f
    private var shakeY: Float = 0f

    private var impactRingActive: Boolean = false
    private var impactRingX: Float = 0f
    private var impactRingY: Float = 0f
    private var impactRingLife: Float = 0f
    private var impactRingMaxLife: Float = 0.28f
    private var impactRingR: Float = 1f
    private var impactRingG: Float = 0.5f
    private var impactRingB: Float = 0.15f

    var eventListener: CombatEventListener? = null
    var onHudUpdate: ((MatchHudSnapshot) -> Unit)? = null
    var onMatchComplete: ((winnerP1: Boolean, maxCombo: Int, counters: Int, damage: Int, durationSec: Int) -> Unit)? = null

    init {
        resetMatch()
    }

    fun configureMatch(
        newP1: FighterDNA,
        newP2: FighterDNA,
        newStage: StageId,
        newMode: GameMode,
        newDifficulty: AiDifficulty,
        attractDemo: Boolean = false
    ) {
        synchronized(stateLock) {
            p1.dna = newP1
            p2.dna = newP2
            stageId = newStage
            gameMode = newMode
            aiDifficulty = newDifficulty
            labMode = false
            p1AiActive = attractDemo
            p2AiActive = attractDemo || newMode != GameMode.TRAINING
            resetMatch()
        }
    }

    fun configureLabPreview(dna: FighterDNA, moveSlot: MoveSlot = MoveSlot.LAUNCHER) {
        synchronized(stateLock) {
            labMode = true
            labPaused = false
            labSelectedMove = moveSlot
            p1.dna = dna
            p2.dna = dna
            p1.resetForRound(0f, 1f)
            p2.resetForRound(6.5f, -1f)
            p1Verlet.reset(0f, 0f, 0f, dna.height, 1f)
            val move = dna.moves[moveSlot] ?: dna.moves[MoveSlot.LP]!!
            p1.action = FighterAction.ATTACK
            p1.activeMove = move
            p1.actionFrame = 0
            camX = 0f
            camY = 1.08f
            camZoom = 1.32f
            emitHudSnapshot()
        }
    }

    fun updateLabFighterDna(dna: FighterDNA) {
        synchronized(stateLock) {
            p1.dna = dna
            if (labMode) {
                val curSlot = p1.activeMove?.slot ?: labSelectedMove
                p1.activeMove = dna.moves[curSlot] ?: dna.moves[MoveSlot.LP]
            }
        }
    }

    fun setLabMove(slot: MoveSlot) {
        synchronized(stateLock) {
            labSelectedMove = slot
            val move = p1.dna.moves[slot] ?: return
            p1.action = FighterAction.ATTACK
            p1.activeMove = move
            p1.actionFrame = 0
            p1.x = 0f
            p1.y = 0f
            emitHudSnapshot()
        }
    }

    fun stepLabFrame(delta: Int) {
        synchronized(stateLock) {
            if (!labMode) return
            labPaused = true
            val move = p1.dna.moves[labSelectedMove] ?: return
            p1.action = FighterAction.ATTACK
            p1.activeMove = move
            val maxF = max(1, move.totalFrames)
            p1.actionFrame = (p1.actionFrame + delta).let {
                when {
                    it < 0 -> maxF - 1
                    it >= maxF -> 0
                    else -> it
                }
            }
            updateFighterTipAndFlags(p1)
            val wind = labWindOverride.coerceIn(0f, 2.5f)
            val crouchDrop = if (move.isHighCrush) 0.45f else 0f
            p1Verlet.step(p1.x, p1.y, p1.z, p1.dna.height, p1.facing, crouchDrop, wind, elapsedTime, verletIterations())
            elapsedTime += FIXED_DT
            emitHudSnapshot()
        }
    }

    fun setLabScrubFrame(frame: Int) {
        synchronized(stateLock) {
            if (!labMode) return
            val move = p1.dna.moves[labSelectedMove] ?: return
            p1.action = FighterAction.ATTACK
            p1.activeMove = move
            p1.actionFrame = frame.coerceIn(0, max(0, move.totalFrames - 1))
            updateFighterTipAndFlags(p1)
            emitHudSnapshot()
        }
    }

    fun triggerLabReaction(kind: String) {
        synchronized(stateLock) {
            if (!labMode) return
            p1.activeMove = null
            p1.actionFrame = 0
            when (kind) {
                "HIT" -> {
                    p1.action = FighterAction.HITSTUN_HIGH
                    p1.stunDuration = 28
                    p1.hitFlash = 1f
                    p1.facialMood = FacialMood.WINCING
                    p1Verlet.applyShockwave(p1.x + 0.3f, p1.y + 1.4f, 0.25f)
                    spawnBurst(p1.x + 0.15f, p1.y + 1.45f, 1f, 0.78f, 0.25f, 14)
                }
                "CH" -> {
                    p1.action = FighterAction.CH_CRUMPLE
                    p1.stunDuration = 44
                    p1.hitFlash = 1f
                    p1.facialMood = FacialMood.WINCING
                    p1Verlet.applyShockwave(p1.x + 0.2f, p1.y + 1.2f, 0.45f)
                    spawnBurst(p1.x + 0.12f, p1.y + 1.25f, 1f, 0.28f, 0.15f, 22)
                    triggerImpactRing(p1.x, p1.y + 1.25f, 1f, 0.35f, 0.12f, 0.38f)
                }
                "LAUNCH" -> {
                    p1.action = FighterAction.AIR_HIT
                    p1.vy = 6.2f
                    p1.y = 0.15f
                    p1.hitFlash = 0.9f
                    p1.facialMood = FacialMood.WINCING
                    p1Verlet.applyShockwave(p1.x, p1.y + 0.8f, 0.35f)
                }
            }
            labPaused = false
        }
    }

    fun setP1InputMask(mask: Int) {
        p1InputMask = mask
    }

    fun resetMatch() {
        synchronized(stateLock) {
            p1.roundsWon = 0
            p2.roundsWon = 0
            p1.maxComboInMatch = 0
            p1.counterHitsInMatch = 0
            p1.totalDamageDealt = 0
            matchElapsedFrames = 0
            roundNumber = 1
            winnerName = ""
            inputHistoryRing.clear()
            startRound()
        }
    }

    private fun startRound() {
        p1.resetForRound(startX = -1.72f, startFacing = 1f)
        p2.resetForRound(startX = 1.72f, startFacing = -1f)
        p1Verlet.reset(p1.x, 0f, 0f, p1.dna.height, 1f)
        p2Verlet.reset(p2.x, 0f, 0f, p2.dna.height, -1f)
        roundTimerFrames = ROUND_DURATION_SECONDS * TICK_RATE
        phase = if (gameMode == GameMode.TRAINING) MatchPhase.FIGHTING else MatchPhase.ROUND_INTRO
        phaseTimerFrames = if (gameMode == GameMode.TRAINING) 0 else INTRO_FRAMES
        callout = if (gameMode == GameMode.TRAINING) CalloutKind.NONE else CalloutKind.ROUND_START
        calloutTimerFrames = if (gameMode == GameMode.TRAINING) 0 else INTRO_FRAMES
        hitstopFrames = 0
        slowMoFrames = 0
        rageFreezeFrames = 0
        shakeIntensity = 0f
        wallFlashLeft = 0f
        wallFlashRight = 0f
        impactRingActive = false
        for (spark in sparkPool) spark.active = false
        for (g in ghostPool) g.active = false
        for (r in ribbonPool) r.active = false
        camX = 0f
        camY = 1.08f
        camZoom = 1.0f
        if (!p1AiActive && gameMode != GameMode.TRAINING) {
            eventListener?.onRoundStart()
        }
        emitHudSnapshot()
    }

    fun advanceFrame(deltaSeconds: Float) {
        val clampedDelta = deltaSeconds.coerceIn(0f, 0.05f)
        synchronized(stateLock) {
            val scale = when {
                labMode && labPaused -> 0f
                labMode -> labSpeed.coerceIn(0.1f, 1.5f)
                slowMoFrames > 0 -> 0.42f
                else -> 1.0f
            }
            accumulator += clampedDelta * scale
            var steps = 0
            while (accumulator >= FIXED_DT && steps < 4) {
                if (labMode) {
                    stepLabTick()
                } else {
                    stepFixedTick()
                }
                accumulator -= FIXED_DT
                steps++
            }
        }
    }

    private fun stepLabTick() {
        elapsedTime += FIXED_DT
        updateVfx(FIXED_DT)
        p1.hitFlash = max(0f, p1.hitFlash - FIXED_DT * 4.5f)
        p1.actionFrame++
        when (p1.action) {
            FighterAction.ATTACK -> {
                val move = p1.activeMove ?: p1.dna.moves[labSelectedMove]
                if (move != null && p1.actionFrame >= move.totalFrames) {
                    p1.actionFrame = 0
                }
                p1.facialMood = if (move != null && move.isActiveFrame(p1.actionFrame)) FacialMood.FIERCE else FacialMood.NEUTRAL
            }
            FighterAction.HITSTUN_HIGH, FighterAction.CH_CRUMPLE -> {
                p1.stunDuration--
                if (p1.stunDuration <= 0) setLabMove(labSelectedMove)
            }
            FighterAction.AIR_HIT -> {
                applyGravityAndGround(p1)
                if (p1.y <= 0.001f && p1.vy <= 0f) {
                    setLabMove(labSelectedMove)
                }
            }
            else -> Unit
        }
        updateFighterTipAndFlags(p1)
        val wind = labWindOverride.coerceIn(0f, 2.5f)
        val crouchDrop = if (p1.isHighCrushing) 0.45f else 0f
        p1Verlet.step(p1.x, p1.y, p1.z, p1.dna.height, p1.facing, crouchDrop, wind, elapsedTime, verletIterations())
        camX = 0f
        camY = 1.08f
        camZoom = 1.32f
        hudTickCounter++
        if (hudTickCounter >= 3) {
            hudTickCounter = 0
            emitHudSnapshot()
        }
    }

    private fun stepFixedTick() {
        globalFrame++
        elapsedTime += FIXED_DT
        updateVfx(FIXED_DT)

        wallFlashLeft = max(0f, wallFlashLeft - FIXED_DT * 3.2f)
        wallFlashRight = max(0f, wallFlashRight - FIXED_DT * 3.2f)

        if (slowMoFrames > 0) slowMoFrames--
        if (rageFreezeFrames > 0) {
            rageFreezeFrames--
            updateCamera()
            return
        }

        if (shakeIntensity > 0.001f) {
            shakeX = (random.nextFloat() * 2f - 1f) * shakeIntensity
            shakeY = (random.nextFloat() * 2f - 1f) * shakeIntensity
            shakeIntensity *= 0.85f
        } else {
            shakeX = 0f
            shakeY = 0f
            shakeIntensity = 0f
        }

        p1.delayedHp = approachDelayedHp(p1.delayedHp, p1.hp.toFloat())
        p2.delayedHp = approachDelayedHp(p2.delayedHp, p2.hp.toFloat())

        if (calloutTimerFrames > 0) {
            calloutTimerFrames--
            if (calloutTimerFrames == 0 && phase == MatchPhase.FIGHTING) {
                callout = CalloutKind.NONE
            }
        }

        if (hitstopFrames > 0) {
            hitstopFrames--
            updateCamera()
            return
        }

        when (phase) {
            MatchPhase.ROUND_INTRO -> {
                phaseTimerFrames--
                updateNeutralAnim(p1, p2)
                updateNeutralAnim(p2, p1)
                if (phaseTimerFrames <= 0) {
                    phase = MatchPhase.FIGHTING
                    callout = CalloutKind.FIGHT
                    calloutTimerFrames = 44
                    emitHudSnapshot()
                }
            }

            MatchPhase.FIGHTING -> {
                matchElapsedFrames++
                val p1Mask = if (p1AiActive) computeAiInput(p1, p2, true) else p1InputMask
                val p2Mask = when {
                    gameMode == GameMode.TRAINING -> computeDummyInput()
                    p2AiActive -> computeAiInput(p2, p1, false)
                    else -> 0
                }

                val p1Pressed = p1Mask and prevP1Mask.inv()
                val p2Pressed = p2Mask and prevP2Mask.inv()

                if (!p1AiActive && (p1Pressed != 0)) recordInputHistory(p1Mask, p1Pressed)

                prevP1Mask = p1Mask
                prevP2Mask = p2Mask

                updateFighter(p1, p2, p1Mask, p1Pressed)
                updateFighter(p2, p1, p2Mask, p2Pressed)

                resolvePushboxSeparation()
                resolveCombatHits()

                // Auto HP refill in Training Mode when dummy isn't being comboed
                if (gameMode == GameMode.TRAINING) {
                    if (p2.action == FighterAction.IDLE || p2.action == FighterAction.CROUCH || p2.action == FighterAction.GUARD_HIGH) {
                        if (p2.hp < p2.maxHp) p2.hp = min(p2.maxHp, p2.hp + 18)
                    }
                    if (p1.hp < p1.maxHp) p1.hp = min(p1.maxHp, p1.hp + 10)
                    p1.rage = 100f
                } else {
                    if (roundTimerFrames > 0) {
                        roundTimerFrames--
                        if (roundTimerFrames == 0) resolveRoundEnd(isTimeOver = true)
                    }
                    if (p1.hp <= 0 || p2.hp <= 0) {
                        resolveRoundEnd(isTimeOver = false)
                    }
                }
            }

            MatchPhase.ROUND_OVER -> {
                phaseTimerFrames--
                applyGravityAndGround(p1)
                applyGravityAndGround(p2)
                p1.actionFrame++
                p2.actionFrame++
                p1.vx *= 0.85f
                p2.vx *= 0.85f
                p1.x = (p1.x + p1.vx * FIXED_DT).coerceIn(-STAGE_HALF_WIDTH, STAGE_HALF_WIDTH)
                p2.x = (p2.x + p2.vx * FIXED_DT).coerceIn(-STAGE_HALF_WIDTH, STAGE_HALF_WIDTH)

                if (phaseTimerFrames <= 0) {
                    if (p1AiActive && p2AiActive) {
                        // Endless menu diorama battle
                        resetMatch()
                    } else if (p1.roundsWon >= ROUNDS_TO_WIN || p2.roundsWon >= ROUNDS_TO_WIN) {
                        phase = MatchPhase.MATCH_OVER
                        val p1Won = p1.roundsWon > p2.roundsWon
                        callout = when {
                            p1.roundsWon == p2.roundsWon -> CalloutKind.DRAW
                            p1Won -> {
                                winnerName = p1.dna.name
                                CalloutKind.VICTORY
                            }
                            else -> {
                                winnerName = p2.dna.name
                                CalloutKind.VICTORY
                            }
                        }
                        onMatchComplete?.invoke(
                            p1Won,
                            p1.maxComboInMatch,
                            p1.counterHitsInMatch,
                            p1.totalDamageDealt,
                            matchElapsedFrames / TICK_RATE
                        )
                        emitHudSnapshot()
                    } else {
                        roundNumber++
                        startRound()
                    }
                }
            }

            MatchPhase.MATCH_OVER -> {
                p1.actionFrame++
                p2.actionFrame++
                applyGravityAndGround(p1)
                applyGravityAndGround(p2)
            }
        }

        // Update Verlet secondary motion for both fighters
        val stageWind = StageLibrary.byId(stageId).id.windStrength
        val iters = verletIterations()
        p1Verlet.step(
            p1.x, p1.y, p1.z, p1.dna.height, p1.facing,
            if (p1.isHighCrushing || p1.action == FighterAction.CROUCH) 0.44f else 0f,
            stageWind, elapsedTime, iters
        )
        p2Verlet.step(
            p2.x, p2.y, p2.z, p2.dna.height, p2.facing,
            if (p2.isHighCrushing || p2.action == FighterAction.CROUCH) 0.44f else 0f,
            stageWind, elapsedTime, iters
        )

        updateCamera()
        hudTickCounter++
        if (hudTickCounter >= HUD_SYNC_INTERVAL_TICKS) {
            hudTickCounter = 0
            emitHudSnapshot()
        }
    }

    private fun verletIterations(): Int = when (quality) {
        GraphicsQuality.LOW -> 2
        GraphicsQuality.MEDIUM -> 3
        GraphicsQuality.HIGH -> 5
    }

    private fun approachDelayedHp(current: Float, target: Float): Float =
        if (current > target) max(target, current - 9.2f) else target

    private fun updateNeutralAnim(f: FighterRuntimeState, opp: FighterRuntimeState) {
        f.actionFrame++
        f.facing = if (opp.x >= f.x) 1f else -1f
        f.headLookAngle = computeHeadLookAngle(f, opp)
        f.plantedLeadFootX = f.x + f.facing * 0.28f
        f.plantedBackFootX = f.x - f.facing * 0.32f
    }

    private fun computeHeadLookAngle(f: FighterRuntimeState, opp: FighterRuntimeState): Float {
        val dx = abs(opp.x - f.x).coerceAtLeast(0.4f)
        val dy = (opp.y + 1.4f) - (f.y + 1.55f)
        val target = atan2(dy, dx).coerceIn(-0.42f, 0.42f)
        return f.headLookAngle + (target - f.headLookAngle) * 0.16f
    }

    private fun updateFighter(
        fighter: FighterRuntimeState,
        opponent: FighterRuntimeState,
        mask: Int,
        pressed: Int
    ) {
        fighter.hitFlash = max(0f, fighter.hitFlash - FIXED_DT * 5.0f)
        fighter.blockFlash = max(0f, fighter.blockFlash - FIXED_DT * 5.0f)
        fighter.armorFlash = max(0f, fighter.armorFlash - FIXED_DT * 4.5f)
        if (fighter.lowParryWindow > 0) fighter.lowParryWindow--
        if (fighter.sidestepCooldown > 0) fighter.sidestepCooldown--

        if (fighter.comboDisplayTimer > 0) {
            fighter.comboDisplayTimer--
            if (fighter.comboDisplayTimer == 0) fighter.comboCount = 0
        }

        val moveLeft = (mask and InputBits.LEFT) != 0
        val moveRight = (mask and InputBits.RIGHT) != 0
        val holdUp = (mask and InputBits.UP) != 0
        val holdDown = (mask and InputBits.DOWN) != 0
        val holdGuard = (mask and InputBits.GUARD) != 0

        val holdingBack = if (fighter.facing > 0f) moveLeft else moveRight
        val holdingForward = if (fighter.facing > 0f) moveRight else moveLeft
        val backPressed = if (fighter.facing > 0f) (pressed and InputBits.LEFT) != 0 else (pressed and InputBits.RIGHT) != 0

        // Activate generous Low Parry window when tapping DOWN+FORWARD or DOWN+GUARD
        if (fighter.isGrounded && ((pressed and InputBits.DOWN) != 0 && (holdingForward || holdGuard))) {
            fighter.lowParryWindow = 14
        }

        fighter.actionFrame++
        fighter.headLookAngle = computeHeadLookAngle(fighter, opponent)

        // Smoothly pull Z depth lane back toward 0 when not actively sidestepping
        if (fighter.action != FighterAction.SIDESTEP_IN && fighter.action != FighterAction.SIDESTEP_OUT) {
            fighter.z *= 0.88f
        }

        when (fighter.action) {
            FighterAction.HITSTUN_HIGH,
            FighterAction.HITSTUN_MID,
            FighterAction.HITSTUN_LOW,
            FighterAction.BLOCKSTUN,
            FighterAction.LOW_PARRY -> {
                fighter.vx *= 0.84f
                fighter.facialMood = if (fighter.action == FighterAction.BLOCKSTUN) FacialMood.NEUTRAL else FacialMood.WINCING
                fighter.stunDuration--
                if (fighter.stunDuration <= 0) {
                    fighter.action = if (holdDown && fighter.isGrounded) FighterAction.CROUCH else FighterAction.IDLE
                    fighter.actionFrame = 0
                    fighter.isCounterHitState = false
                }
            }

            FighterAction.CH_CRUMPLE -> {
                fighter.vx *= 0.88f
                fighter.facialMood = FacialMood.WINCING
                fighter.stunDuration--
                if (fighter.stunDuration <= 0) {
                    fighter.action = FighterAction.KNOCKDOWN
                    fighter.actionFrame = 0
                    fighter.stunDuration = 22
                }
            }

            FighterAction.WALL_SPLAT -> {
                fighter.vx = 0f
                fighter.vy = max(fighter.vy - 2.5f * FIXED_DT, -1.0f)
                fighter.y = max(0.0f, fighter.y + fighter.vy * FIXED_DT)
                fighter.facialMood = FacialMood.WINCING
                fighter.stunDuration--
                if (fighter.stunDuration <= 0) {
                    fighter.action = FighterAction.AIR_HIT
                    fighter.actionFrame = 0
                    fighter.vy = 1.6f
                }
            }

            FighterAction.THROW_ATTEMPT -> {
                // Keep opponent locked smoothly in front during throw animation
                if (fighter.actionFrame == 14 && opponent.action == FighterAction.THROWN) {
                    val mv = fighter.activeMove
                    val dmg = mv?.damage ?: 140
                    opponent.hp = max(0, opponent.hp - dmg)
                    fighter.totalDamageDealt += dmg
                    opponent.action = FighterAction.AIR_HIT
                    opponent.actionFrame = 0
                    opponent.vx = fighter.facing * 4.4f
                    opponent.vy = 4.6f
                    opponent.hitFlash = 1f
                    opponent.facialMood = FacialMood.WINCING
                    shakeIntensity = max(shakeIntensity, 0.22f)
                    hitstopFrames = 8
                    spawnBurst(opponent.x, opponent.y + 0.9f, 1f, 0.65f, 0.15f, 18)
                    triggerImpactRing(opponent.x, opponent.y + 0.9f, 1f, 0.55f, 0.12f, 0.34f)
                    p1Verlet.applyShockwave(opponent.x, opponent.y + 1.0f, 0.35f)
                    p2Verlet.applyShockwave(opponent.x, opponent.y + 1.0f, 0.35f)
                    eventListener?.onHit(isCounter = false, isHeavy = true)
                    emitHudSnapshot()
                }
                if (fighter.actionFrame >= 26) {
                    fighter.activeMove = null
                    fighter.action = FighterAction.IDLE
                    fighter.actionFrame = 0
                }
            }

            FighterAction.THROWN -> {
                // Held tightly to attacker's IK hand coordinate
                fighter.x = opponent.x + opponent.facing * 0.72f
                fighter.y = (0.35f + sin(fighter.actionFrame * 0.22f) * 0.42f).coerceAtLeast(0.15f)
                fighter.facialMood = FacialMood.WINCING
                if (fighter.actionFrame > 32) {
                    fighter.action = FighterAction.IDLE
                    fighter.actionFrame = 0
                }
            }

            FighterAction.BACKDASH -> {
                // Korean Backdash Cancel — fast backward burst cancelable into block or attack!
                fighter.vx = -fighter.facing * 5.8f * (1f - (fighter.actionFrame / 16f).coerceIn(0f, 0.7f))
                if (fighter.actionFrame % 3 == 0) spawnGhost(fighter, 0.20f, 0.85f, 1.0f)
                if (holdGuard || pressed != 0) {
                    fighter.action = if (holdGuard) FighterAction.GUARD_HIGH else FighterAction.IDLE
                    fighter.actionFrame = 0
                } else if (fighter.actionFrame >= 12) {
                    fighter.action = FighterAction.IDLE
                    fighter.actionFrame = 0
                }
            }

            FighterAction.SIDESTEP_IN, FighterAction.SIDESTEP_OUT -> {
                val dir = if (fighter.action == FighterAction.SIDESTEP_IN) -1f else 1f
                val phase = fighter.actionFrame / 16f
                fighter.z = dir * sin(phase * Math.PI.toFloat()) * 0.88f
                fighter.vx *= 0.82f
                if (fighter.actionFrame % 3 == 0) spawnGhost(fighter, 0.65f, 0.45f, 1.0f)
                if (fighter.actionFrame >= 16) {
                    fighter.z = 0f
                    fighter.action = FighterAction.IDLE
                    fighter.actionFrame = 0
                    fighter.sidestepCooldown = 10
                }
            }

            FighterAction.AIR_HIT -> {
                fighter.vx *= 0.99f
                fighter.facialMood = FacialMood.WINCING
                // Detect Wall-Splat / Wall-Bounce on stage boundary impact!
                val atWall = abs(fighter.x) >= STAGE_HALF_WIDTH - 0.14f
                if (atWall && !fighter.wallSplatUsed && abs(fighter.vx) > 1.6f && fighter.y > 0.25f) {
                    fighter.wallSplatUsed = true
                    fighter.action = FighterAction.WALL_SPLAT
                    fighter.actionFrame = 0
                    fighter.stunDuration = 28
                    fighter.vy = 0f
                    fighter.vx = 0f
                    if (fighter.x < 0) wallFlashLeft = 1f else wallFlashRight = 1f
                    callout = CalloutKind.WALL_SPLAT
                    calloutTimerFrames = 42
                    shakeIntensity = max(shakeIntensity, 0.22f)
                    spawnBurst(fighter.x, fighter.y + 0.9f, 1f, 0.48f, 0.12f, 18)
                    triggerImpactRing(fighter.x, fighter.y + 0.9f, 1f, 0.48f, 0.12f, 0.34f)
                    eventListener?.onHit(isCounter = false, isHeavy = true)
                } else if (fighter.y <= 0.001f && fighter.vy <= 0f) {
                    fighter.y = 0f
                    fighter.vy = 0f
                    fighter.action = FighterAction.KNOCKDOWN
                    fighter.actionFrame = 0
                    fighter.stunDuration = 26
                    fighter.wallSplatUsed = false
                    spawnBurst(fighter.x, 0.1f, 0.92f, 0.78f, 0.58f, 8)
                    shakeIntensity = max(shakeIntensity, 0.10f)
                }
            }

            FighterAction.KNOCKDOWN -> {
                fighter.vx *= 0.78f
                fighter.facialMood = FacialMood.EXHAUSTED
                fighter.stunDuration--
                if (fighter.stunDuration <= 0) {
                    if (holdingBack) {
                        fighter.action = FighterAction.WAKEUP_ROLL
                        fighter.actionFrame = 0
                        fighter.vx = -fighter.facing * 4.2f
                    } else {
                        fighter.action = FighterAction.IDLE
                        fighter.actionFrame = 0
                        fighter.comboCount = 0
                    }
                }
            }

            FighterAction.WAKEUP_ROLL -> {
                fighter.vx *= 0.90f
                if (fighter.actionFrame >= 16) {
                    fighter.action = FighterAction.IDLE
                    fighter.actionFrame = 0
                    fighter.comboCount = 0
                }
            }

            FighterAction.ATTACK -> {
                val move = fighter.activeMove
                if (move == null) {
                    fighter.action = FighterAction.IDLE
                    fighter.actionFrame = 0
                } else {
                    fighter.facialMood = if (move.isRageArt || move.isLauncher || move.isPowerCrush) FacialMood.FIERCE else FacialMood.NEUTRAL
                    if (fighter.actionFrame in 2..(move.startupFrames + 1)) {
                        fighter.vx = fighter.facing * (move.forwardStep / max(1, move.startupFrames)) * 13.5f
                    } else {
                        fighter.vx *= 0.76f
                    }

                    // Spawn afterimages on launchers, homing, armor & rage moves
                    if ((move.isElectric || move.isRageArt || move.isHoming) && fighter.actionFrame % 2 == 0) {
                        val rgb = unpackRgb(fighter.dna.accentArgb)
                        spawnGhost(fighter, rgb[0], rgb[1], rgb[2])
                    }

                    // Emit motion ribbon along active limb tip
                    updateFighterTipAndFlags(fighter)
                    if (move.isActiveFrame(fighter.actionFrame)) {
                        val r = if (move.isHoming) 1.0f else if (move.isElectric) 0.28f else unpackRgb(fighter.dna.accentArgb)[0]
                        val g = if (move.isHoming) 0.80f else if (move.isElectric) 0.90f else unpackRgb(fighter.dna.accentArgb)[1]
                        val b = if (move.isHoming) 0.15f else if (move.isElectric) 1.0f else unpackRgb(fighter.dna.accentArgb)[2]
                        spawnRibbon(fighter.activeTipX, fighter.activeTipY, fighter.z + 0.18f, r, g, b, if (move.isRageArt) 0.24f else 0.15f)
                    }

                    if (fighter.actionFrame >= move.totalFrames) {
                        fighter.activeMove = null
                        fighter.moveHasConnected = false
                        fighter.hitsDeliveredInMove = 0
                        fighter.action = if (holdDown && fighter.isGrounded) FighterAction.CROUCH else FighterAction.IDLE
                        fighter.actionFrame = 0
                    }
                }
            }

            FighterAction.VICTORY -> {
                fighter.vx *= 0.82f
                fighter.facialMood = FacialMood.VICTORY
            }

            FighterAction.DEFEAT -> {
                fighter.vx *= 0.82f
                fighter.facialMood = FacialMood.EXHAUSTED
            }

            else -> {
                fighter.facing = if (opponent.x >= fighter.x) 1f else -1f
                fighter.facialMood = if (fighter.hp < fighter.maxHp * 0.25f) FacialMood.EXHAUSTED else FacialMood.NEUTRAL

                // Detect double-tap back for Korean Backdash!
                if (backPressed && fighter.isGrounded) {
                    if (globalFrame - fighter.lastBackTapFrame <= 15) {
                        fighter.action = FighterAction.BACKDASH
                        fighter.actionFrame = 0
                        fighter.lastBackTapFrame = -99
                        eventListener?.onSidestep()
                        updateFighterTipAndFlags(fighter)
                        return
                    }
                    fighter.lastBackTapFrame = globalFrame
                }

                // Resolve attack input with directional command overrides (df+2, uf+4, d+3, f,f+4, 1+3, RAGE)
                val requestedMove = when {
                    (pressed and InputBits.RAGE) != 0 && fighter.isRageReady -> MoveSlot.RAGE_ART
                    (pressed and InputBits.GRAB) != 0 -> MoveSlot.THROW
                    (pressed and InputBits.SIDESTEP) != 0 && fighter.sidestepCooldown == 0 && fighter.isGrounded -> {
                        fighter.action = if (holdDown) FighterAction.SIDESTEP_OUT else FighterAction.SIDESTEP_IN
                        fighter.actionFrame = 0
                        eventListener?.onSidestep()
                        null
                    }
                    (pressed and InputBits.RP) != 0 && holdDown && holdingForward -> MoveSlot.LAUNCHER
                    (pressed and InputBits.RK) != 0 && holdUp -> MoveSlot.HOP_KICK
                    (pressed and InputBits.LK) != 0 && holdDown -> MoveSlot.SWEEP
                    (pressed and InputBits.RK) != 0 && holdingForward -> MoveSlot.HOMING
                    (pressed and InputBits.RP) != 0 && holdGuard -> MoveSlot.POWER_CRUSH
                    (pressed and InputBits.LP) != 0 -> MoveSlot.LP
                    (pressed and InputBits.RP) != 0 -> MoveSlot.RP
                    (pressed and InputBits.LK) != 0 -> MoveSlot.LK
                    (pressed and InputBits.RK) != 0 -> MoveSlot.RK
                    else -> null
                }

                if (fighter.action == FighterAction.SIDESTEP_IN || fighter.action == FighterAction.SIDESTEP_OUT) {
                    updateFighterTipAndFlags(fighter)
                    return
                }

                if (requestedMove != null && fighter.isGrounded) {
                    val move = fighter.dna.moves[requestedMove]
                    if (move != null) {
                        fighter.action = FighterAction.ATTACK
                        fighter.actionFrame = 0
                        fighter.activeMove = move
                        fighter.moveHasConnected = false
                        fighter.hitsDeliveredInMove = 0
                        fighter.vx = 0f

                        if (move.isRageArt) {
                            fighter.rage = 0f
                            rageFreezeFrames = 26
                            callout = CalloutKind.RAGE_ART
                            calloutTimerFrames = 56
                            triggerImpactRing(fighter.x, fighter.y + 1.2f, 1f, 0.72f, 0.12f, 0.45f)
                            val verlet = if (fighter.slotIndex == 0) p1Verlet else p2Verlet
                            verlet.applyShockwave(fighter.x, fighter.y + 1.1f, 0.55f)
                            eventListener?.onRageArt()
                        } else if (move.isElectric) {
                            eventListener?.onElectric()
                        }
                        if (move.isLowCrush) {
                            fighter.vy = 4.6f
                            fighter.y = 0.08f
                        }
                    }
                } else if (!fighter.isGrounded) {
                    fighter.action = FighterAction.JUMP
                } else if (holdGuard && holdDown) {
                    fighter.action = FighterAction.GUARD_LOW
                    fighter.vx = 0f
                } else if (holdGuard || (holdingBack && !holdDown && isThreatActive(opponent))) {
                    fighter.action = FighterAction.GUARD_HIGH
                    fighter.vx = 0f
                } else if (holdingBack && holdDown && isThreatActive(opponent)) {
                    fighter.action = FighterAction.GUARD_LOW
                    fighter.vx = 0f
                } else if (holdUp) {
                    fighter.vy = JUMP_VELOCITY
                    fighter.y = 0.02f
                    fighter.vx = when {
                        moveRight -> WALK_FWD_SPEED * 0.96f
                        moveLeft -> -WALK_FWD_SPEED * 0.96f
                        else -> 0f
                    }
                    fighter.action = FighterAction.JUMP
                    fighter.actionFrame = 0
                } else if (holdDown) {
                    fighter.action = FighterAction.CROUCH
                    fighter.vx = 0f
                } else if (holdingForward) {
                    fighter.action = FighterAction.WALK_FWD
                    fighter.vx = fighter.facing * WALK_FWD_SPEED
                    updatePlantedFeet(fighter)
                } else if (holdingBack) {
                    fighter.action = FighterAction.WALK_BACK
                    fighter.vx = -fighter.facing * WALK_BACK_SPEED
                    updatePlantedFeet(fighter)
                } else {
                    fighter.action = FighterAction.IDLE
                    fighter.vx *= 0.72f
                    // Anti-foot-sliding: keep feet anchored to ground world X!
                    if (abs(fighter.plantedLeadFootX - (fighter.x + fighter.facing * 0.28f)) > 0.35f) {
                        fighter.plantedLeadFootX = fighter.x + fighter.facing * 0.28f
                    }
                    if (abs(fighter.plantedBackFootX - (fighter.x - fighter.facing * 0.32f)) > 0.35f) {
                        fighter.plantedBackFootX = fighter.x - fighter.facing * 0.32f
                    }
                }
            }
        }

        fighter.x = (fighter.x + fighter.vx * FIXED_DT).coerceIn(-STAGE_HALF_WIDTH, STAGE_HALF_WIDTH)
        applyGravityAndGround(fighter)
        updateFighterTipAndFlags(fighter)
    }

    private fun updatePlantedFeet(fighter: FighterRuntimeState) {
        val phase = sin(fighter.actionFrame * 0.28f)
        if (phase > 0f) {
            fighter.plantedLeadFootX = fighter.x + fighter.facing * (0.26f + phase * 0.24f)
            fighter.plantedBackFootX = fighter.x - fighter.facing * 0.24f
        } else {
            fighter.plantedBackFootX = fighter.x - fighter.facing * (0.26f - phase * 0.24f)
            fighter.plantedLeadFootX = fighter.x + fighter.facing * 0.24f
        }
    }

    private fun updateFighterTipAndFlags(f: FighterRuntimeState) {
        val mv = f.activeMove
        f.isHighCrushing = f.action == FighterAction.CROUCH ||
            f.action == FighterAction.GUARD_LOW ||
            (f.action == FighterAction.ATTACK && mv?.isHighCrush == true)
        f.isLowCrushing = !f.isGrounded ||
            (f.action == FighterAction.ATTACK && mv?.isLowCrush == true)
        f.isArmoredNow = f.action == FighterAction.ATTACK &&
            mv?.isPowerCrush == true &&
            f.actionFrame in 4..(mv.startupFrames + mv.activeFrames)
        f.isHomingNow = f.action == FighterAction.ATTACK &&
            mv?.isHoming == true &&
            f.actionFrame < (mv.startupFrames + mv.activeFrames)

        if (f.action == FighterAction.ATTACK && mv != null) {
            f.activeTipX = f.x + f.facing * (mv.reach * f.dna.height * 0.88f)
            f.activeTipY = f.y + mv.hitboxYOffset * f.dna.height
            f.activeTipZ = f.z + 0.16f
        } else {
            f.activeTipX = f.x + f.facing * 0.4f
            f.activeTipY = f.y + 1.3f
            f.activeTipZ = f.z
        }
    }

    private fun applyGravityAndGround(fighter: FighterRuntimeState) {
        if (fighter.y > 0f || fighter.vy > 0f) {
            val gravMult = if (fighter.action == FighterAction.AIR_HIT && fighter.comboCount > 3) 1.18f else 1.0f
            fighter.vy -= GRAVITY * gravMult * FIXED_DT
            fighter.y += fighter.vy * FIXED_DT
            if (fighter.y <= 0f) {
                fighter.y = 0f
                fighter.vy = 0f
                if (fighter.action == FighterAction.JUMP) {
                    fighter.action = FighterAction.IDLE
                    fighter.actionFrame = 0
                }
            }
        }
    }

    private fun isThreatActive(opponent: FighterRuntimeState): Boolean {
        val move = opponent.activeMove ?: return false
        return opponent.action == FighterAction.ATTACK && opponent.actionFrame < move.startupFrames + move.activeFrames
    }

    private fun resolvePushboxSeparation() {
        // Sidestepping fighters pass cleanly past each other on depth Z!
        if (abs(p1.z - p2.z) > 0.45f) return
        val minDist = 0.78f
        val dx = p2.x - p1.x
        val absDx = abs(dx)
        val dy = abs(p2.y - p1.y)
        if (absDx < minDist && dy < 1.35f) {
            val push = (minDist - absDx) * 0.5f
            val dir = if (dx >= 0f) 1f else -1f
            p1.x = (p1.x - dir * push).coerceIn(-STAGE_HALF_WIDTH, STAGE_HALF_WIDTH)
            p2.x = (p2.x + dir * push).coerceIn(-STAGE_HALF_WIDTH, STAGE_HALF_WIDTH)
        }
    }

    private fun resolveCombatHits() {
        val p1Hit = checkAttackHit(p1, p2)
        val p2Hit = checkAttackHit(p2, p1)

        if (p1Hit != null && p2Hit != null) {
            // Dramatic Clash on simultaneous heavy/special attacks!
            if (p1Hit.damage >= 90 && p2Hit.damage >= 90) {
                p1.moveHasConnected = true
                p2.moveHasConnected = true
                p1.vx = -p1.facing * 4.2f
                p2.vx = -p2.facing * 4.2f
                val cx = (p1.x + p2.x) * 0.5f
                val cy = (p1.y + p2.y) * 0.5f + 1.25f
                hitstopFrames = 14
                shakeIntensity = 0.24f
                callout = CalloutKind.CLASH
                calloutTimerFrames = 48
                spawnBurst(cx, cy, 1f, 0.92f, 0.45f, 24)
                triggerImpactRing(cx, cy, 1f, 0.92f, 0.45f, 0.40f)
                p1Verlet.applyShockwave(cx, cy, 0.50f)
                p2Verlet.applyShockwave(cx, cy, 0.50f)
                eventListener?.onClash()
                emitHudSnapshot()
            } else {
                applyHit(p1, p2, p1Hit, isTrade = true)
                applyHit(p2, p1, p2Hit, isTrade = true)
            }
        } else if (p1Hit != null) {
            applyHit(p1, p2, p1Hit, isTrade = false)
        } else if (p2Hit != null) {
            applyHit(p2, p1, p2Hit, isTrade = false)
        }
    }

    private fun checkAttackHit(attacker: FighterRuntimeState, defender: FighterRuntimeState): MoveData? {
        if (attacker.action != FighterAction.ATTACK) return null
        val move = attacker.activeMove ?: return null
        if (attacker.moveHasConnected) return null
        if (!move.isActiveFrame(attacker.actionFrame)) return null
        if (defender.action == FighterAction.KNOCKDOWN || defender.action == FighterAction.THROWN || defender.action == FighterAction.WAKEUP_ROLL) return null

        // True 2.5D Sidestep evasion — non-homing moves whiff cleanly in Z!
        val zDelta = abs(attacker.z - defender.z)
        if (zDelta > 0.36f && !move.isHoming) return null

        // Genuine High Crush: ducks cleanly under HIGH attacks!
        if (move.hitLevel == HitLevel.HIGH && defender.isHighCrushing) {
            if (attacker.actionFrame == move.startupFrames) {
                callout = CalloutKind.HIGH_CRUSH
                calloutTimerFrames = 26
            }
            return null
        }

        // Genuine Low Crush: hops cleanly over LOW sweeps!
        if (move.hitLevel == HitLevel.LOW && defender.isLowCrushing) {
            if (attacker.actionFrame == move.startupFrames) {
                callout = CalloutKind.LOW_CRUSH
                calloutTimerFrames = 26
            }
            return null
        }

        val hitFront = attacker.x + attacker.facing * (move.reach * attacker.dna.height)
        val hitBack = attacker.x + attacker.facing * 0.14f
        val hitMinX = min(hitFront, hitBack)
        val hitMaxX = max(hitFront, hitBack)

        val defHalfW = 0.38f * defender.dna.torsoBulk
        if (hitMaxX < defender.x - defHalfW || hitMinX > defender.x + defHalfW) return null

        val hitY = attacker.y + move.hitboxYOffset * attacker.dna.height
        val hitMinY = hitY - move.hitboxHalfHeight
        val hitMaxY = hitY + move.hitboxHalfHeight

        val defTop = defender.y + (if (defender.isHighCrushing) 1.12f else 1.85f) * defender.dna.height
        val defBottom = defender.y + (if (defender.isLowCrushing) 0.52f else 0f)
        if (hitMaxY < defBottom || hitMinY > defTop) return null

        return move
    }

    private fun applyHit(
        attacker: FighterRuntimeState,
        defender: FighterRuntimeState,
        move: MoveData,
        isTrade: Boolean
    ) {
        attacker.moveHasConnected = true

        val contactX = (attacker.x + defender.x) * 0.5f + attacker.facing * 0.12f
        val contactY = defender.y + (move.hitboxYOffset * 0.85f).coerceIn(0.35f, 1.55f)
        defender.lastStruckZone = move.hitLevel

        // IK-locked Throw handling!
        if (move.isThrow) {
            attacker.action = FighterAction.THROW_ATTEMPT
            attacker.actionFrame = 0
            defender.action = FighterAction.THROWN
            defender.actionFrame = 0
            defender.activeMove = null
            attacker.comboCount++
            attacker.comboDisplayTimer = 100
            if (attacker.slotIndex == 0) recordTelemetry(move, "THROW")
            eventListener?.onHit(isCounter = false, isHeavy = true)
            return
        }

        // Low Parry check!
        if (move.hitLevel == HitLevel.LOW && defender.lowParryWindow > 0 && defender.isGrounded) {
            defender.action = FighterAction.LOW_PARRY
            defender.actionFrame = 0
            defender.stunDuration = 8
            defender.lowParryWindow = 0
            attacker.action = FighterAction.AIR_HIT
            attacker.actionFrame = 0
            attacker.vy = 4.2f
            attacker.vx = -attacker.facing * 2.2f
            callout = CalloutKind.LOW_PARRY
            calloutTimerFrames = 44
            hitstopFrames = 10
            shakeIntensity = 0.14f
            spawnBurst(contactX, contactY, 1f, 0.85f, 0.18f, 18)
            triggerImpactRing(contactX, contactY, 1f, 0.85f, 0.18f, 0.34f)
            eventListener?.onLowParry()
            if (attacker.slotIndex == 0) recordTelemetry(move, "PARRIED")
            emitHudSnapshot()
            return
        }

        // Power Crush armor absorption (blocks High/Mid while continuing attack!)
        if (defender.isArmoredNow && move.hitLevel != HitLevel.LOW && !move.isThrow) {
            val grayDmg = (move.damage * 0.45f).toInt()
            defender.hp = max(1, defender.hp - grayDmg)
            defender.armorFlash = 1f
            callout = CalloutKind.POWER_CRUSH
            calloutTimerFrames = 30
            spawnBurst(contactX, contactY, 0.22f, 0.96f, 0.45f, 10)
            eventListener?.onPowerCrush()
            if (attacker.slotIndex == 0) recordTelemetry(move, "ARMORED")
            return
        }

        val isBlocked = defender.isGrounded && when (move.hitLevel) {
            HitLevel.HIGH -> defender.action == FighterAction.GUARD_HIGH || defender.action == FighterAction.GUARD_LOW
            HitLevel.MID -> defender.action == FighterAction.GUARD_HIGH
            HitLevel.LOW -> defender.action == FighterAction.GUARD_LOW
            HitLevel.SPECIAL -> false
        }

        if (isBlocked) {
            defender.hp = max(1, defender.hp - move.chipDamage)
            defender.rage = min(100f, defender.rage + 3.5f)
            defender.action = FighterAction.BLOCKSTUN
            defender.actionFrame = 0
            defender.stunDuration = move.blockstunFrames
            defender.vx = attacker.facing * move.knockbackX * 2.1f
            defender.blockFlash = 1.0f
            hitstopFrames = max(hitstopFrames, 4)
            shakeIntensity = max(shakeIntensity, 0.05f)
            spawnBurst(contactX, contactY, 0.25f, 0.85f, 1.0f, 8)
            triggerImpactRing(contactX, contactY, 0.25f, 0.85f, 1.0f, 0.18f)
            if (attacker.slotIndex == 0) recordTelemetry(move, "BLOCK ${signed(move.blockAdvantage)}")
            eventListener?.onBlock()
            return
        }

        val isCounter = !isTrade &&
            defender.action == FighterAction.ATTACK &&
            (defender.activeMove?.isStartupFrame(defender.actionFrame) == true)

        // Authentic Fighting-Game Juggle Scaling Curve (100% -> 30%)
        val comboScale = (1.0f - (attacker.comboCount * 0.10f)).coerceAtLeast(0.30f)
        val counterMult = if (isCounter) 1.20f else 1.0f
        val totalDamage = (move.damage * comboScale * counterMult).toInt().coerceAtLeast(10)

        defender.hp = max(0, defender.hp - totalDamage)
        defender.rage = min(100f, defender.rage + totalDamage * 0.14f)
        attacker.rage = min(100f, attacker.rage + totalDamage * 0.07f)

        attacker.comboCount++
        attacker.comboDisplayTimer = 100
        attacker.totalDamageDealt += totalDamage
        if (attacker.comboCount > attacker.maxComboInMatch) {
            attacker.maxComboInMatch = attacker.comboCount
        }
        if (isCounter) attacker.counterHitsInMatch++

        defender.hitFlash = 1.0f
        defender.isCounterHitState = isCounter
        defender.activeMove = null
        defender.moveHasConnected = false

        val shouldLaunch = (move.isLauncher && (isCounter || !defender.isGrounded || move.launchY >= 5.0f)) ||
            (!defender.isGrounded && move.launchY > 0.5f) ||
            move.causesWallBounce

        if (isCounter && move.damage >= 90 && defender.isGrounded && !move.isLauncher) {
            defender.action = FighterAction.CH_CRUMPLE
            defender.actionFrame = 0
            defender.stunDuration = 42
            defender.vx = attacker.facing * 1.1f
            slowMoFrames = 26
        } else if (shouldLaunch || !defender.isGrounded) {
            defender.action = FighterAction.AIR_HIT
            defender.actionFrame = 0
            defender.vy = max(move.launchY, 4.6f)
            defender.y = max(defender.y, 0.10f)
            defender.vx = attacker.facing * move.knockbackX * (if (move.causesWallBounce) 4.4f else 2.8f)
        } else {
            defender.action = when (move.hitLevel) {
                HitLevel.HIGH -> FighterAction.HITSTUN_HIGH
                HitLevel.MID -> FighterAction.HITSTUN_MID
                else -> FighterAction.HITSTUN_LOW
            }
            defender.actionFrame = 0
            defender.stunDuration = move.hitstunFrames + (if (isCounter) 8 else 0)
            defender.vx = attacker.facing * move.knockbackX * 3.1f
        }

        val isHeavy = move.damage >= 95 || isCounter || shouldLaunch || move.isRageArt
        hitstopFrames = max(hitstopFrames, if (move.isRageArt) 12 else if (isCounter) 10 else if (isHeavy) 6 else 4)
        shakeIntensity = max(shakeIntensity, if (move.isRageArt) 0.28f else if (isCounter) 0.20f else if (isHeavy) 0.12f else 0.06f)

        // Shockwave pushes both fighters' Verlet cloth & hair!
        val shockStrength = if (isHeavy) 0.42f else 0.18f
        p1Verlet.applyShockwave(contactX, contactY, shockStrength)
        p2Verlet.applyShockwave(contactX, contactY, shockStrength)

        if (isCounter) {
            callout = CalloutKind.COUNTER
            calloutTimerFrames = 44
            slowMoFrames = max(slowMoFrames, 18)
            spawnBurst(contactX, contactY, 1.0f, 0.26f, 0.15f, 18)
            triggerImpactRing(contactX, contactY, 1.0f, 0.35f, 0.15f, 0.34f)
        } else if (move.isElectric) {
            spawnBurst(contactX, contactY, 0.28f, 0.90f, 1.0f, 16)
            triggerImpactRing(contactX, contactY, 0.25f, 0.88f, 1.0f, 0.30f)
        } else if (isHeavy) {
            spawnBurst(contactX, contactY, 1.0f, 0.62f, 0.18f, 14)
            triggerImpactRing(contactX, contactY, 1.0f, 0.68f, 0.20f, 0.25f)
        } else {
            spawnBurst(contactX, contactY, 1.0f, 0.88f, 0.45f, 8)
            triggerImpactRing(contactX, contactY, 1.0f, 0.85f, 0.45f, 0.18f)
        }

        if (attacker.slotIndex == 0) {
            recordTelemetry(move, if (isCounter) "CH ${signed(move.hitAdvantage + 8)}" else "HIT ${signed(move.hitAdvantage)}")
        }

        eventListener?.onHit(isCounter = isCounter, isHeavy = isHeavy)
        emitHudSnapshot()
    }

    private fun recordTelemetry(move: MoveData, outcome: String) {
        lastFrameTelemetry = FrameTelemetry(
            moveName = move.name,
            notation = move.notation,
            hitLevel = move.hitLevel,
            startup = move.startupFrames,
            active = move.activeFrames,
            recovery = move.recoveryFrames,
            currentFrame = p1.actionFrame,
            advantageOnHit = move.hitAdvantage,
            advantageOnBlock = move.blockAdvantage,
            damage = move.damage,
            lastOutcome = outcome,
            isHighCrush = move.isHighCrush,
            isLowCrush = move.isLowCrush,
            isHoming = move.isHoming,
            isArmor = move.isPowerCrush
        )
    }

    private fun recordInputHistory(mask: Int, pressed: Int) {
        val dir = when {
            (mask and InputBits.DOWN) != 0 && (mask and InputBits.RIGHT) != 0 -> "↘"
            (mask and InputBits.DOWN) != 0 && (mask and InputBits.LEFT) != 0 -> "↙"
            (mask and InputBits.UP) != 0 && (mask and InputBits.RIGHT) != 0 -> "↗"
            (mask and InputBits.UP) != 0 && (mask and InputBits.LEFT) != 0 -> "↖"
            (mask and InputBits.LEFT) != 0 -> "←"
            (mask and InputBits.RIGHT) != 0 -> "→"
            (mask and InputBits.UP) != 0 -> "↑"
            (mask and InputBits.DOWN) != 0 -> "↓"
            else -> ""
        }
        val btn = buildString {
            if ((pressed and InputBits.LP) != 0) append("1")
            if ((pressed and InputBits.RP) != 0) append("2")
            if ((pressed and InputBits.LK) != 0) append("3")
            if ((pressed and InputBits.RK) != 0) append("4")
            if ((pressed and InputBits.GRAB) != 0) append("G")
            if ((pressed and InputBits.RAGE) != 0) append("R!")
            if ((pressed and InputBits.SIDESTEP) != 0) append("SS")
            if ((pressed and InputBits.GUARD) != 0) append("B")
        }
        val token = "$dir$btn"
        if (token.isNotEmpty()) {
            if (inputHistoryRing.size >= 10) inputHistoryRing.removeFirst()
            inputHistoryRing.addLast(token)
        }
    }

    private fun resolveRoundEnd(isTimeOver: Boolean) {
        phase = MatchPhase.ROUND_OVER
        phaseTimerFrames = ROUND_OVER_FRAMES
        when {
            p1.hp > p2.hp -> {
                p1.roundsWon++
                p1.action = FighterAction.VICTORY
                p2.action = FighterAction.DEFEAT
                p1.actionFrame = 0
                p2.actionFrame = 0
                callout = if (isTimeOver) CalloutKind.TIME_OVER else CalloutKind.KO
            }
            p2.hp > p1.hp -> {
                p2.roundsWon++
                p2.action = FighterAction.VICTORY
                p1.action = FighterAction.DEFEAT
                p1.actionFrame = 0
                p2.actionFrame = 0
                callout = if (isTimeOver) CalloutKind.TIME_OVER else CalloutKind.KO
            }
            else -> {
                p1.roundsWon++
                p2.roundsWon++
                callout = CalloutKind.DRAW
            }
        }
        calloutTimerFrames = ROUND_OVER_FRAMES
        hitstopFrames = if (isTimeOver) 0 else 16
        slowMoFrames = if (isTimeOver) 0 else 36
        shakeIntensity = if (isTimeOver) 0f else 0.24f
        if (!p1AiActive) eventListener?.onKo()
        emitHudSnapshot()
    }

    private fun computeDummyInput(): Int = when (dummyMode) {
        DummyMode.STAND -> 0
        DummyMode.CROUCH -> InputBits.DOWN
        DummyMode.GUARD_ALL -> InputBits.GUARD
        DummyMode.ATTACK -> if (globalFrame % 65 < 2) InputBits.LP else 0
        DummyMode.SIDESTEP -> if (globalFrame % 95 < 2) InputBits.SIDESTEP else 0
    }

    private fun computeAiInput(self: FighterRuntimeState, opp: FighterRuntimeState, isP1Side: Boolean): Int {
        val timer = if (isP1Side) p1AiTimer else aiDecisionTimer
        if (timer > 0) {
            if (isP1Side) p1AiTimer-- else aiDecisionTimer--
            return if (isP1Side) p1AiMask else aiHeldMask
        }

        val aggression = when (aiDifficulty) {
            AiDifficulty.EASY -> 0.28f
            AiDifficulty.NORMAL -> 0.50f
            AiDifficulty.HARD -> 0.72f
            AiDifficulty.MASTER -> 0.90f
        }
        val dist = abs(self.x - opp.x)
        val oppAttacking = opp.action == FighterAction.ATTACK
        val roll = random.nextFloat()
        val fwd = if (self.facing > 0f) InputBits.RIGHT else InputBits.LEFT
        val back = if (self.facing > 0f) InputBits.LEFT else InputBits.RIGHT

        val mask = when {
            oppAttacking && dist < 2.2f && roll < (0.35f + aggression * 0.35f) -> {
                if (roll < 0.14f) InputBits.SIDESTEP
                else InputBits.GUARD or (if (opp.activeMove?.hitLevel == HitLevel.LOW) InputBits.DOWN else 0)
            }
            self.isRageReady && dist < 2.3f && roll < aggression * 0.22f -> InputBits.RAGE
            dist > 2.25f -> if (roll < 0.85f) fwd else InputBits.SIDESTEP
            dist in 1.48f..2.25f -> when {
                roll < 0.30f -> fwd
                roll < 0.48f -> InputBits.LK
                roll < 0.65f -> fwd or InputBits.RK // Homing!
                roll < 0.78f -> InputBits.DOWN or InputBits.LK // Sweep!
                roll < 0.88f -> InputBits.GUARD or InputBits.RP // Power crush!
                else -> back
            }
            else -> when {
                roll < 0.22f -> InputBits.LP
                roll < 0.40f -> InputBits.RP
                roll < 0.54f -> InputBits.DOWN or fwd or InputBits.RP // Launcher!
                roll < 0.66f -> InputBits.GRAB
                roll < 0.80f -> InputBits.LK
                roll < 0.90f -> InputBits.UP or InputBits.RK // Hop-kick!
                else -> InputBits.GUARD
            }
        }

        val react = when (aiDifficulty) {
            AiDifficulty.EASY -> random.nextInt(18, 28)
            AiDifficulty.NORMAL -> random.nextInt(12, 22)
            AiDifficulty.HARD -> random.nextInt(8, 15)
            AiDifficulty.MASTER -> random.nextInt(5, 11)
        }
        if (isP1Side) {
            p1AiMask = mask; p1AiTimer = react
        } else {
            aiHeldMask = mask; aiDecisionTimer = react
        }
        return mask
    }

    private fun spawnBurst(x: Float, y: Float, r: Float, g: Float, b: Float, count: Int) {
        val cap = when (quality) {
            GraphicsQuality.LOW -> max(3, count / 2)
            GraphicsQuality.MEDIUM -> count
            GraphicsQuality.HIGH -> count
        }
        var spawned = 0
        for (spark in sparkPool) {
            if (!spark.active) {
                val angle = random.nextFloat() * Math.PI.toFloat() * 2f
                val speed = 1.6f + random.nextFloat() * 4.6f
                spark.active = true
                spark.x = x; spark.y = y; spark.z = 0.28f
                spark.vx = cos(angle) * speed
                spark.vy = sin(angle) * speed + 0.65f
                spark.maxLife = 0.16f + random.nextFloat() * 0.20f
                spark.life = spark.maxLife
                spark.size = 0.08f + random.nextFloat() * 0.13f
                spark.r = r; spark.g = g; spark.b = b
                spawned++
                if (spawned >= cap) break
            }
        }
    }

    private fun spawnGhost(f: FighterRuntimeState, r: Float, g: Float, b: Float) {
        if (quality == GraphicsQuality.LOW) return
        for (ghost in ghostPool) {
            if (!ghost.active) {
                ghost.active = true
                ghost.x = f.x; ghost.y = f.y; ghost.z = f.z - 0.06f
                ghost.facing = f.facing
                ghost.maxLife = 0.22f
                ghost.life = ghost.maxLife
                ghost.r = r; ghost.g = g; ghost.b = b
                ghost.action = f.action
                ghost.actionFrame = f.actionFrame
                ghost.activeMoveSlot = f.activeMove?.slot
                ghost.height = f.dna.height
                break
            }
        }
    }

    private fun spawnRibbon(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, size: Float) {
        if (quality == GraphicsQuality.LOW) return
        for (rp in ribbonPool) {
            if (!rp.active) {
                rp.active = true
                rp.x = x; rp.y = y; rp.z = z
                rp.maxLife = 0.16f
                rp.life = rp.maxLife
                rp.r = r; rp.g = g; rp.b = b
                rp.size = size
                break
            }
        }
    }

    private fun triggerImpactRing(x: Float, y: Float, r: Float, g: Float, b: Float, duration: Float) {
        impactRingActive = true
        impactRingX = x; impactRingY = y
        impactRingMaxLife = duration; impactRingLife = duration
        impactRingR = r; impactRingG = g; impactRingB = b
    }

    private fun updateVfx(dt: Float) {
        for (spark in sparkPool) {
            if (!spark.active) continue
            spark.life -= dt
            if (spark.life <= 0f) spark.active = false
            else {
                spark.x += spark.vx * dt
                spark.y += spark.vy * dt
                spark.vy -= 5.8f * dt
            }
        }
        for (g in ghostPool) {
            if (!g.active) continue
            g.life -= dt
            if (g.life <= 0f) g.active = false
        }
        for (rp in ribbonPool) {
            if (!rp.active) continue
            rp.life -= dt
            if (rp.life <= 0f) rp.active = false
        }
        if (impactRingActive) {
            impactRingLife -= dt
            if (impactRingLife <= 0f) impactRingActive = false
        }
    }

    private fun updateCamera() {
        val midX = (p1.x + p2.x) * 0.5f
        val maxY = max(p1.y, p2.y)
        val dist = abs(p1.x - p2.x)
        val targetCamX = if (rageFreezeFrames > 0) p1.x * 0.5f + p2.x * 0.5f else midX.coerceIn(-2.3f, 2.3f)
        val targetCamY = (1.08f + maxY * 0.35f).coerceIn(1.05f, 1.98f)
        val targetZoom = when {
            rageFreezeFrames > 0 -> 1.38f
            slowMoFrames > 0 -> 1.28f
            dist < 1.9f -> 1.16f
            dist < 3.4f -> 1.0f
            else -> (1.0f - (dist - 3.4f) * 0.085f).coerceAtLeast(0.76f)
        }
        camX += (targetCamX - camX) * 0.14f
        camY += (targetCamY - camY) * 0.12f
        camZoom += (targetZoom - camZoom) * 0.10f
    }

    fun copyRenderSnapshot(out: RenderSnapshot) {
        synchronized(stateLock) {
            copyPose(p1, p1Verlet, out.p1)
            copyPose(p2, p2Verlet, out.p2)
            out.camX = camX
            out.camY = camY
            out.camZoom = camZoom
            out.shakeX = shakeX
            out.shakeY = shakeY
            out.elapsedTime = elapsedTime
            out.stageId = stageId
            out.rageDimAmount = if (rageFreezeFrames > 0) 0.72f else 0f
            out.wallFlashLeft = wallFlashLeft
            out.wallFlashRight = wallFlashRight
            out.labSingleFighter = labMode

            for (i in sparkPool.indices) {
                val src = sparkPool[i]
                val dst = out.sparks[i]
                dst.active = src.active
                if (src.active) {
                    dst.x = src.x; dst.y = src.y; dst.z = src.z
                    dst.size = src.size
                    dst.alpha = (src.life / src.maxLife).coerceIn(0f, 1f)
                    dst.r = src.r; dst.g = src.g; dst.b = src.b
                }
            }
            for (i in ghostPool.indices) {
                val src = ghostPool[i]
                val dst = out.ghosts[i]
                dst.active = src.active
                if (src.active) {
                    dst.x = src.x; dst.y = src.y; dst.z = src.z
                    dst.facing = src.facing
                    dst.life = src.life; dst.maxLife = src.maxLife
                    dst.r = src.r; dst.g = src.g; dst.b = src.b
                    dst.action = src.action; dst.actionFrame = src.actionFrame
                    dst.activeMoveSlot = src.activeMoveSlot; dst.height = src.height
                }
            }
            for (i in ribbonPool.indices) {
                val src = ribbonPool[i]
                val dst = out.ribbons[i]
                dst.active = src.active
                if (src.active) {
                    dst.x = src.x; dst.y = src.y; dst.z = src.z
                    dst.life = src.life; dst.maxLife = src.maxLife
                    dst.r = src.r; dst.g = src.g; dst.b = src.b
                    dst.size = src.size
                }
            }
            out.impactRingActive = impactRingActive
            if (impactRingActive) {
                out.impactRingX = impactRingX; out.impactRingY = impactRingY
                out.impactRingProgress = 1f - (impactRingLife / impactRingMaxLife).coerceIn(0f, 1f)
                out.impactRingR = impactRingR; out.impactRingG = impactRingG; out.impactRingB = impactRingB
            }
        }
    }

    private fun copyPose(src: FighterRuntimeState, verlet: FighterVerletRig, dst: FighterRenderPose) {
        val mv = src.activeMove
        dst.x = src.x; dst.y = src.y; dst.z = src.z
        dst.facing = src.facing
        dst.action = src.action; dst.actionFrame = src.actionFrame
        dst.activeMoveSlot = mv?.slot
        dst.activeMoveStartup = mv?.startupFrames ?: 6
        dst.activeMoveActive = mv?.activeFrames ?: 4
        dst.activeMoveRecovery = mv?.recoveryFrames ?: 10
        dst.activeMoveHitLevel = mv?.hitLevel ?: HitLevel.MID
        dst.activeMoveLimb = mv?.limb ?: LimbType.LEFT_ARM
        dst.activeMoveHoming = mv?.isHoming == true
        dst.activeMovePowerCrush = mv?.isPowerCrush == true
        dst.activeMoveElectric = mv?.isElectric == true
        dst.activeMoveRage = mv?.isRageArt == true
        dst.hitFlash = src.hitFlash; dst.blockFlash = src.blockFlash; dst.armorFlash = src.armorFlash
        dst.hpRatio = src.hp.toFloat() / src.maxHp.toFloat()
        dst.rageRatio = src.rage / 100f
        dst.rageReady = src.isRageReady
        dst.facialMood = src.facialMood
        dst.headLookAngle = src.headLookAngle
        dst.height = src.dna.height; dst.shoulderWidth = src.dna.shoulderWidth
        dst.torsoBulk = src.dna.torsoBulk; dst.armThickness = src.dna.armThickness
        dst.legLength = src.dna.legLength; dst.stanceLean = src.dna.stanceLean
        dst.style = src.dna.style
        dst.hairStyle = src.dna.hairStyle; dst.visorStyle = src.dna.visorStyle
        dst.weaponType = src.dna.weaponType
        dst.scarfLength = src.dna.scarfLength; dst.beltTailLength = src.dna.beltTailLength
        dst.hasCape = src.dna.hasCape
        dst.skinArgb = src.dna.skinArgb; dst.primaryArgb = src.dna.primaryArgb
        dst.secondaryArgb = src.dna.secondaryArgb; dst.accentArgb = src.dna.accentArgb
        dst.hairArgb = src.dna.hairArgb; dst.beltArgb = src.dna.beltArgb
        dst.plantedLeadFootX = src.plantedLeadFootX
        dst.plantedBackFootX = src.plantedBackFootX
        dst.isActiveAttack = src.action == FighterAction.ATTACK && mv != null && mv.isActiveFrame(src.actionFrame)
        dst.isHighCrushing = src.isHighCrushing
        dst.isLowCrushing = src.isLowCrushing
        dst.isArmoredNow = src.isArmoredNow
        dst.isHomingNow = src.isHomingNow
        dst.isParryingNow = src.lowParryWindow > 0 || src.action == FighterAction.LOW_PARRY
        dst.activeTipX = src.activeTipX; dst.activeTipY = src.activeTipY
        if (mv != null) {
            val f = src.facing
            val reach = mv.reach * src.dna.height
            dst.activeHitMinX = min(src.x + f * 0.14f, src.x + f * reach)
            dst.activeHitMaxX = max(src.x + f * 0.14f, src.x + f * reach)
            val hy = src.y + mv.hitboxYOffset * src.dna.height
            dst.activeHitMinY = hy - mv.hitboxHalfHeight
            dst.activeHitMaxY = hy + mv.hitboxHalfHeight
        }
        dst.scarfCount = verlet.scarf.copyTo(dst.scarfNodes)
        dst.beltCount = verlet.belt.copyTo(dst.beltNodes)
        dst.hairCount = verlet.hair.copyTo(dst.hairNodes)
    }

    private fun emitHudSnapshot() {
        val listener = onHudUpdate ?: return
        val labMv = p1.dna.moves[labSelectedMove]
        val liveTelemetry = if (p1.action == FighterAction.ATTACK && p1.activeMove != null) {
            val m = p1.activeMove!!
            lastFrameTelemetry.copy(
                moveName = m.name, notation = m.notation, hitLevel = m.hitLevel,
                startup = m.startupFrames, active = m.activeFrames, recovery = m.recoveryFrames,
                currentFrame = p1.actionFrame, advantageOnHit = m.hitAdvantage, advantageOnBlock = m.blockAdvantage,
                damage = m.damage, isHighCrush = m.isHighCrush, isLowCrush = m.isLowCrush,
                isHoming = m.isHoming, isArmor = m.isPowerCrush
            )
        } else {
            lastFrameTelemetry
        }

        listener(
            MatchHudSnapshot(
                p1Name = p1.dna.name, p2Name = p2.dna.name,
                p1Hp = p1.hp, p1DelayedHp = p1.delayedHp, p1MaxHp = p1.maxHp,
                p2Hp = p2.hp, p2DelayedHp = p2.delayedHp, p2MaxHp = p2.maxHp,
                p1Rage = p1.rage, p2Rage = p2.rage,
                p1RageReady = p1.isRageReady, p2RageReady = p2.isRageReady,
                p1Rounds = p1.roundsWon, p2Rounds = p2.roundsWon,
                p1Combo = p1.comboCount, p2Combo = p2.comboCount,
                p1AccentArgb = p1.dna.accentArgb, p2AccentArgb = p2.dna.accentArgb,
                p1MaxCombo = p1.maxComboInMatch,
                p1Counters = p1.counterHitsInMatch,
                p1DamageDealt = p1.totalDamageDealt,
                matchDurationSeconds = matchElapsedFrames / TICK_RATE,
                roundNumber = roundNumber,
                timerSeconds = (roundTimerFrames / TICK_RATE).coerceIn(0, ROUND_DURATION_SECONDS),
                phase = phase,
                callout = callout,
                winnerName = winnerName,
                p1WonMatch = p1.roundsWon > p2.roundsWon,
                rageFreezeActive = rageFreezeFrames > 0,
                stageId = stageId,
                frameTelemetry = liveTelemetry,
                inputHistory = inputHistoryRing.toList(),
                labFrame = p1.actionFrame,
                labTotalFrames = labMv?.totalFrames ?: 24
            )
        )
    }

    private fun unpackRgb(argb: Long): FloatArray = floatArrayOf(
        ((argb shr 16) and 0xFF) / 255f,
        ((argb shr 8) and 0xFF) / 255f,
        (argb and 0xFF) / 255f
    )

    private fun signed(v: Int): String = if (v >= 0) "+$v" else "$v"

    companion object {
        const val TICK_RATE = 60
        const val FIXED_DT = 1f / TICK_RATE
        const val STAGE_HALF_WIDTH = 4.4f
        const val GRAVITY = 19.5f
        const val JUMP_VELOCITY = 8.5f
        const val WALK_FWD_SPEED = 3.35f
        const val WALK_BACK_SPEED = 2.55f
        const val ROUND_DURATION_SECONDS = 99
        const val ROUNDS_TO_WIN = 2
        const val INTRO_FRAMES = 74
        const val ROUND_OVER_FRAMES = 100
        const val HUD_SYNC_INTERVAL_TICKS = 2
    }
}
