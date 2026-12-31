package com.example.model

enum class HitLevel {
    HIGH,
    MID,
    LOW,
    SPECIAL
}

enum class MoveSlot(val code: String) {
    LP("1"),
    RP("2"),
    LK("3"),
    RK("4"),
    LAUNCHER("df+2"),
    HOP_KICK("uf+4"),
    SWEEP("d+3"),
    HOMING("f,f+4"),
    POWER_CRUSH("ARMOR"),
    THROW("1+3"),
    RAGE_ART("RAGE")
}

enum class LimbType {
    LEFT_ARM,
    RIGHT_ARM,
    LEFT_LEG,
    RIGHT_LEG,
    BODY
}

enum class FightingStyle(val displayName: String, val displayNameAr: String) {
    IRON_KARATE("Iron Karate", "كاراتيه الحديد"),
    TEMPEST_TAEKWONDO("Tempest Taekwondo", "تايكوندو العاصفة"),
    TITAN_BOXER("Titan Boxer", "ملاكمة العمالقة"),
    COLOSSUS_GRAPPLER("Colossus Grappler", "مصارع الجبابرة"),
    SHADOW_NINJA("Shadow Ninja", "نينجا الظل"),
    SOLAR_ACROBAT("Solar Acrobat", "بهلوان الشمس")
}

enum class HairStyle(val label: String) {
    SPIKED("Spiked"),
    PONYTAIL("Ponytail"),
    SWEPT("Swept"),
    MOHAWK("Mohawk"),
    BALD("Shaved"),
    BRAIDS("Braids")
}

enum class VisorStyle(val label: String) {
    NONE("Open Face"),
    HEADBAND("Headband"),
    MASK("Ninja Mask"),
    VISOR("Cyber Visor"),
    CROWN("Forge Crown"),
    SCAR("Battle Scar")
}

enum class WeaponType(val label: String) {
    NONE("Unarmed"),
    GAUNTLETS("Iron Gauntlets"),
    TONFA("Glow Tonfa"),
    ENERGY_BLADE("Energy Blade"),
    CHAINS("Forge Chains")
}

enum class FacialMood {
    NEUTRAL,
    FIERCE,
    WINCING,
    EXHAUSTED,
    VICTORY
}

enum class FighterAction {
    IDLE,
    WALK_FWD,
    WALK_BACK,
    BACKDASH,
    SIDESTEP_IN,
    SIDESTEP_OUT,
    CROUCH,
    JUMP,
    GUARD_HIGH,
    GUARD_LOW,
    LOW_PARRY,
    ATTACK,
    THROW_ATTEMPT,
    THROWN,
    HITSTUN_HIGH,
    HITSTUN_MID,
    HITSTUN_LOW,
    BLOCKSTUN,
    CH_CRUMPLE,
    WALL_SPLAT,
    AIR_HIT,
    KNOCKDOWN,
    WAKEUP_ROLL,
    VICTORY,
    DEFEAT
}

enum class AiDifficulty(val label: String) {
    EASY("Easy"),
    NORMAL("Normal"),
    HARD("Hard"),
    MASTER("Master")
}

enum class DummyMode {
    STAND,
    CROUCH,
    GUARD_ALL,
    ATTACK,
    SIDESTEP
}

enum class GraphicsQuality {
    LOW,
    MEDIUM,
    HIGH
}

enum class GameMode {
    ARCADE,
    VERSUS,
    TRAINING
}

enum class AppScreen {
    MENU,
    CHAR_SELECT,
    FIGHT,
    STUDIO
}

enum class MatchPhase {
    ROUND_INTRO,
    FIGHTING,
    ROUND_OVER,
    MATCH_OVER
}

enum class CalloutKind {
    NONE,
    ROUND_START,
    FIGHT,
    COUNTER,
    CLASH,
    WALL_SPLAT,
    LOW_PARRY,
    POWER_CRUSH,
    HIGH_CRUSH,
    LOW_CRUSH,
    RAGE_ART,
    KO,
    TIME_OVER,
    VICTORY,
    DRAW
}

enum class StageId(
    val title: String,
    val titleAr: String,
    val windStrength: Float,
    val weatherKind: WeatherKind
) {
    ROOFTOP_STORM("Rooftop Storm", "سطح العاصفة", 1.15f, WeatherKind.RAIN),
    SUNSET_DOJO("Sunset Dojo", "دوجو الغروب", 0.55f, WeatherKind.PETALS),
    MAGMA_FOUNDRY("Magma Foundry", "مصنع الحمم", 0.85f, WeatherKind.EMBERS),
    DESERT_RUINS("Desert Ruins", "أطلال الصحراء", 1.45f, WeatherKind.SAND)
}

enum class WeatherKind {
    RAIN,
    PETALS,
    EMBERS,
    SAND
}

data class MoveData(
    val slot: MoveSlot,
    val name: String,
    val notation: String,
    val limb: LimbType,
    val hitLevel: HitLevel,
    val startupFrames: Int,
    val activeFrames: Int,
    val recoveryFrames: Int,
    val damage: Int,
    val chipDamage: Int = 4,
    val hitstunFrames: Int,
    val blockstunFrames: Int,
    val knockbackX: Float,
    val launchY: Float = 0f,
    val reach: Float,
    val hitboxYOffset: Float,
    val hitboxHalfHeight: Float,
    val forwardStep: Float = 0.0f,
    val isLauncher: Boolean = false,
    val isHighCrush: Boolean = false,
    val isLowCrush: Boolean = false,
    val isHoming: Boolean = false,
    val isPowerCrush: Boolean = false,
    val isThrow: Boolean = false,
    val isRageArt: Boolean = false,
    val causesWallBounce: Boolean = false,
    val isElectric: Boolean = false,
    val multiHits: Int = 1
) {
    val totalFrames: Int get() = startupFrames + activeFrames + recoveryFrames
    val hitAdvantage: Int get() = hitstunFrames - recoveryFrames
    val blockAdvantage: Int get() = blockstunFrames - recoveryFrames

    fun isActiveFrame(frame: Int): Boolean =
        frame >= startupFrames && frame < (startupFrames + activeFrames)

    fun isStartupFrame(frame: Int): Boolean = frame < startupFrames
}

data class FighterDNA(
    val id: String,
    val name: String,
    val title: String,
    val style: FightingStyle,
    val isCustom: Boolean = false,
    val height: Float = 1.0f,
    val shoulderWidth: Float = 1.0f,
    val torsoBulk: Float = 1.0f,
    val armThickness: Float = 1.0f,
    val legLength: Float = 1.0f,
    val stanceLean: Float = 0.12f,
    val skinArgb: Long,
    val primaryArgb: Long,
    val secondaryArgb: Long,
    val accentArgb: Long,
    val hairArgb: Long,
    val beltArgb: Long,
    val hairStyle: HairStyle = HairStyle.SPIKED,
    val visorStyle: VisorStyle = VisorStyle.HEADBAND,
    val weaponType: WeaponType = WeaponType.NONE,
    val scarfLength: Float = 0.65f,
    val beltTailLength: Float = 0.65f,
    val hasCape: Boolean = false,
    val portraitPath: String? = null,
    // Style mixing overrides for signature slots
    val launcherStyle: FightingStyle = style,
    val sweepStyle: FightingStyle = style,
    val homingStyle: FightingStyle = style,
    val armorStyle: FightingStyle = style,
    val throwStyle: FightingStyle = style,
    val rageStyle: FightingStyle = style,
    val moves: Map<MoveSlot, MoveData>
)

object InputBits {
    const val LEFT = 1 shl 0
    const val RIGHT = 1 shl 1
    const val UP = 1 shl 2
    const val DOWN = 1 shl 3
    const val LP = 1 shl 4
    const val RP = 1 shl 5
    const val LK = 1 shl 6
    const val RK = 1 shl 7
    const val GUARD = 1 shl 8
    const val SIDESTEP = 1 shl 9
    const val GRAB = 1 shl 10
    const val RAGE = 1 shl 11
}

class InputHistoryEntry(
    var mask: Int = 0,
    var label: String = "",
    var framesHeld: Int = 0
)

class FighterRuntimeState(
    val slotIndex: Int,
    var dna: FighterDNA
) {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f // 2.5D depth lane for sidestepping (-0.9 .. +0.9)
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var facing: Float = 1f

    var hp: Int = MAX_HP
    var maxHp: Int = MAX_HP
    var delayedHp: Float = MAX_HP.toFloat()
    var rage: Float = 0f
    var roundsWon: Int = 0

    var action: FighterAction = FighterAction.IDLE
    var actionFrame: Int = 0
    var activeMove: MoveData? = null
    var moveHasConnected: Boolean = false
    var hitsDeliveredInMove: Int = 0
    var stunDuration: Int = 0

    var comboCount: Int = 0
    var comboDisplayTimer: Int = 0
    var maxComboInMatch: Int = 0
    var counterHitsInMatch: Int = 0
    var totalDamageDealt: Int = 0
    var wallSplatUsed: Boolean = false
    var lowParryWindow: Int = 0
    var lastBackTapFrame: Int = -99
    var sidestepCooldown: Int = 0

    var hitFlash: Float = 0f
    var blockFlash: Float = 0f
    var armorFlash: Float = 0f
    var isCounterHitState: Boolean = false
    var facialMood: FacialMood = FacialMood.NEUTRAL
    var headLookAngle: Float = 0f
    var lastStruckZone: HitLevel = HitLevel.MID

    // Ground-locked foot anchors (world X) for anti-foot-sliding IK
    var plantedLeadFootX: Float = 0f
    var plantedBackFootX: Float = 0f

    // Attack kinematics world tip for ribbon & pose-derived hitbox
    var activeTipX: Float = 0f
    var activeTipY: Float = 0f
    var activeTipZ: Float = 0f

    // Live hit/hurt capsule data for Training / Rig Lab debug visualization
    var isHighCrushing: Boolean = false
    var isLowCrushing: Boolean = false
    var isArmoredNow: Boolean = false
    var isHomingNow: Boolean = false

    val isGrounded: Boolean get() = y <= 0.001f
    val isRageReady: Boolean get() = (hp.toFloat() / maxHp) <= 0.30f || rage >= 99.5f

    fun resetForRound(startX: Float, startFacing: Float) {
        x = startX
        y = 0f
        z = 0f
        vx = 0f
        vy = 0f
        vz = 0f
        facing = startFacing
        hp = maxHp
        delayedHp = maxHp.toFloat()
        rage = 0f
        action = FighterAction.IDLE
        actionFrame = 0
        activeMove = null
        moveHasConnected = false
        hitsDeliveredInMove = 0
        stunDuration = 0
        comboCount = 0
        comboDisplayTimer = 0
        wallSplatUsed = false
        lowParryWindow = 0
        sidestepCooldown = 0
        hitFlash = 0f
        blockFlash = 0f
        armorFlash = 0f
        isCounterHitState = false
        facialMood = FacialMood.NEUTRAL
        plantedLeadFootX = startX + startFacing * 0.28f
        plantedBackFootX = startX - startFacing * 0.32f
        isHighCrushing = false
        isLowCrushing = false
        isArmoredNow = false
        isHomingNow = false
    }

    companion object {
        const val MAX_HP = 1000
    }
}

class HitSpark {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0.25f
    var vx: Float = 0f
    var vy: Float = 0f
    var vz: Float = 0f
    var life: Float = 0f
    var maxLife: Float = 0.25f
    var size: Float = 0.2f
    var r: Float = 1f
    var g: Float = 0.7f
    var b: Float = 0.2f
}

class AfterimageGhost {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var facing: Float = 1f
    var life: Float = 0f
    var maxLife: Float = 0.24f
    var r: Float = 0.2f
    var g: Float = 0.85f
    var b: Float = 1f
    var action: FighterAction = FighterAction.IDLE
    var actionFrame: Int = 0
    var activeMoveSlot: MoveSlot? = null
    var height: Float = 1f
}

class RibbonPoint {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var life: Float = 0f
    var maxLife: Float = 0.18f
    var r: Float = 1f
    var g: Float = 0.6f
    var b: Float = 0.2f
    var size: Float = 0.14f
}

data class FrameTelemetry(
    val moveName: String = "",
    val notation: String = "",
    val hitLevel: HitLevel = HitLevel.MID,
    val startup: Int = 0,
    val active: Int = 0,
    val recovery: Int = 0,
    val currentFrame: Int = 0,
    val advantageOnHit: Int = 0,
    val advantageOnBlock: Int = 0,
    val damage: Int = 0,
    val lastOutcome: String = "",
    val isHighCrush: Boolean = false,
    val isLowCrush: Boolean = false,
    val isHoming: Boolean = false,
    val isArmor: Boolean = false
)

data class MatchHudSnapshot(
    val p1Name: String = "KAIRO",
    val p2Name: String = "SORA",
    val p1Hp: Int = FighterRuntimeState.MAX_HP,
    val p1DelayedHp: Float = FighterRuntimeState.MAX_HP.toFloat(),
    val p1MaxHp: Int = FighterRuntimeState.MAX_HP,
    val p2Hp: Int = FighterRuntimeState.MAX_HP,
    val p2DelayedHp: Float = FighterRuntimeState.MAX_HP.toFloat(),
    val p2MaxHp: Int = FighterRuntimeState.MAX_HP,
    val p1Rage: Float = 0f,
    val p2Rage: Float = 0f,
    val p1RageReady: Boolean = false,
    val p2RageReady: Boolean = false,
    val p1Rounds: Int = 0,
    val p2Rounds: Int = 0,
    val p1Combo: Int = 0,
    val p2Combo: Int = 0,
    val p1AccentArgb: Long = 0xFFFF5722,
    val p2AccentArgb: Long = 0xFF22D3EE,
    val p1MaxCombo: Int = 0,
    val p1Counters: Int = 0,
    val p1DamageDealt: Int = 0,
    val matchDurationSeconds: Int = 0,
    val roundNumber: Int = 1,
    val timerSeconds: Int = 99,
    val phase: MatchPhase = MatchPhase.ROUND_INTRO,
    val callout: CalloutKind = CalloutKind.ROUND_START,
    val winnerName: String = "",
    val p1WonMatch: Boolean = false,
    val rageFreezeActive: Boolean = false,
    val stageId: StageId = StageId.ROOFTOP_STORM,
    val frameTelemetry: FrameTelemetry = FrameTelemetry(),
    val inputHistory: List<String> = emptyList(),
    val labFrame: Int = 0,
    val labTotalFrames: Int = 24
)

/**
 * Debug overlay configuration shared with the GL render thread.
 */
data class RenderDebugFlags(
    val showSkeleton: Boolean = false,
    val showIkTargets: Boolean = false,
    val showCapsules: Boolean = false,
    val showRibbons: Boolean = true,
    val showVerlet: Boolean = true,
    val silhouetteMode: Boolean = false,
    val quality: GraphicsQuality = GraphicsQuality.HIGH
)

class ClothNodeRender {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
}

class FighterRenderPose {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var facing: Float = 1f
    var action: FighterAction = FighterAction.IDLE
    var actionFrame: Int = 0
    var activeMoveSlot: MoveSlot? = null
    var activeMoveStartup: Int = 6
    var activeMoveActive: Int = 4
    var activeMoveRecovery: Int = 10
    var activeMoveHitLevel: HitLevel = HitLevel.MID
    var activeMoveLimb: LimbType = LimbType.LEFT_ARM
    var activeMoveHoming: Boolean = false
    var activeMovePowerCrush: Boolean = false
    var activeMoveElectric: Boolean = false
    var activeMoveRage: Boolean = false
    var hitFlash: Float = 0f
    var blockFlash: Float = 0f
    var armorFlash: Float = 0f
    var hpRatio: Float = 1f
    var rageRatio: Float = 0f
    var rageReady: Boolean = false
    var facialMood: FacialMood = FacialMood.NEUTRAL
    var headLookAngle: Float = 0f
    var height: Float = 1f
    var shoulderWidth: Float = 1f
    var torsoBulk: Float = 1f
    var armThickness: Float = 1f
    var legLength: Float = 1f
    var stanceLean: Float = 0.12f
    var style: FightingStyle = FightingStyle.IRON_KARATE
    var hairStyle: HairStyle = HairStyle.SPIKED
    var visorStyle: VisorStyle = VisorStyle.HEADBAND
    var weaponType: WeaponType = WeaponType.NONE
    var scarfLength: Float = 0.65f
    var beltTailLength: Float = 0.65f
    var hasCape: Boolean = false
    var skinArgb: Long = 0xFFD9A682
    var primaryArgb: Long = 0xFF1F2430
    var secondaryArgb: Long = 0xFF32394A
    var accentArgb: Long = 0xFFFF5722
    var hairArgb: Long = 0xFF151821
    var beltArgb: Long = 0xFFD83B1A
    var plantedLeadFootX: Float = 0f
    var plantedBackFootX: Float = 0f
    var isActiveAttack: Boolean = false
    var isHighCrushing: Boolean = false
    var isLowCrushing: Boolean = false
    var isArmoredNow: Boolean = false
    var isHomingNow: Boolean = false
    var isParryingNow: Boolean = false
    var activeTipX: Float = 0f
    var activeTipY: Float = 0f
    var activeHitMinX: Float = 0f
    var activeHitMaxX: Float = 0f
    var activeHitMinY: Float = 0f
    var activeHitMaxY: Float = 0f

    // Pre-allocated Verlet cloth chains for zero-GC rendering
    val scarfNodes = Array(MAX_CLOTH_NODES) { ClothNodeRender() }
    val beltNodes = Array(MAX_CLOTH_NODES) { ClothNodeRender() }
    val hairNodes = Array(MAX_CLOTH_NODES) { ClothNodeRender() }
    var scarfCount: Int = 0
    var beltCount: Int = 0
    var hairCount: Int = 0

    companion object {
        const val MAX_CLOTH_NODES = 7
    }
}

class SparkRenderData {
    var active: Boolean = false
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0.35f
    var size: Float = 0.15f
    var alpha: Float = 1f
    var r: Float = 1f
    var g: Float = 0.8f
    var b: Float = 0.2f
}

class WeatherParticle {
    var x: Float = 0f
    var y: Float = 0f
    var z: Float = 0f
    var vx: Float = 0f
    var vy: Float = 0f
    var size: Float = 0.05f
    var phase: Float = 0f
}

class RenderSnapshot {
    val p1 = FighterRenderPose()
    val p2 = FighterRenderPose()
    val sparks = Array(MAX_SPARKS) { SparkRenderData() }
    val ghosts = Array(MAX_GHOSTS) { AfterimageGhost() }
    val ribbons = Array(MAX_RIBBONS) { RibbonPoint() }
    var camX: Float = 0f
    var camY: Float = 1.05f
    var camZoom: Float = 1.0f
    var shakeX: Float = 0f
    var shakeY: Float = 0f
    var elapsedTime: Float = 0f
    var stageId: StageId = StageId.ROOFTOP_STORM
    var rageDimAmount: Float = 0f
    var wallFlashLeft: Float = 0f
    var wallFlashRight: Float = 0f
    var labSingleFighter: Boolean = false
    var impactRingActive: Boolean = false
    var impactRingX: Float = 0f
    var impactRingY: Float = 0f
    var impactRingProgress: Float = 0f
    var impactRingR: Float = 1f
    var impactRingG: Float = 0.5f
    var impactRingB: Float = 0.15f

    companion object {
        const val MAX_SPARKS = 54
        const val MAX_GHOSTS = 12
        const val MAX_RIBBONS = 32
    }
}
