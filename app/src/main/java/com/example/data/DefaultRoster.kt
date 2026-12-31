package com.example.data

import com.example.model.FighterDNA
import com.example.model.FightingStyle
import com.example.model.HairStyle
import com.example.model.HitLevel
import com.example.model.LimbType
import com.example.model.MoveData
import com.example.model.MoveSlot
import com.example.model.VisorStyle
import com.example.model.WeaponType

object DefaultRoster {

    /**
     * Generates a complete 11-move kit tailored to any fighting style, supporting Style Mixing.
     */
    fun buildMoveset(
        baseStyle: FightingStyle,
        launcherStyle: FightingStyle = baseStyle,
        sweepStyle: FightingStyle = baseStyle,
        homingStyle: FightingStyle = baseStyle,
        armorStyle: FightingStyle = baseStyle,
        throwStyle: FightingStyle = baseStyle,
        rageStyle: FightingStyle = baseStyle
    ): Map<MoveSlot, MoveData> {
        val base = baseMovesFor(baseStyle).toMutableMap()
        base[MoveSlot.LAUNCHER] = launcherMoveFor(launcherStyle)
        base[MoveSlot.SWEEP] = sweepMoveFor(sweepStyle)
        base[MoveSlot.HOMING] = homingMoveFor(homingStyle)
        base[MoveSlot.POWER_CRUSH] = armorMoveFor(armorStyle)
        base[MoveSlot.THROW] = throwMoveFor(throwStyle)
        base[MoveSlot.RAGE_ART] = rageMoveFor(rageStyle)
        return base
    }

    private fun baseMovesFor(style: FightingStyle): Map<MoveSlot, MoveData> = when (style) {
        FightingStyle.IRON_KARATE -> mapOf(
            MoveSlot.LP to MoveData(MoveSlot.LP, "Iron Jab", "1", LimbType.LEFT_ARM, HitLevel.HIGH, 6, 3, 9, 52, 4, 15, 10, 0.45f, reach = 1.40f, hitboxYOffset = 1.48f, hitboxHalfHeight = 0.28f, forwardStep = 0.16f),
            MoveSlot.RP to MoveData(MoveSlot.RP, "Straight Forge", "2", LimbType.RIGHT_ARM, HitLevel.MID, 9, 4, 12, 85, 7, 19, 11, 0.56f, reach = 1.46f, hitboxYOffset = 1.24f, hitboxHalfHeight = 0.34f, forwardStep = 0.22f),
            MoveSlot.LK to MoveData(MoveSlot.LK, "Snap Shin", "3", LimbType.LEFT_LEG, HitLevel.LOW, 10, 4, 14, 70, 5, 17, 10, 0.44f, reach = 1.58f, hitboxYOffset = 0.40f, hitboxHalfHeight = 0.32f, forwardStep = 0.18f, isHighCrush = true),
            MoveSlot.RK to MoveData(MoveSlot.RK, "Anvil Thrust", "4", LimbType.RIGHT_LEG, HitLevel.MID, 12, 4, 16, 108, 10, 22, 12, 0.90f, launchY = 3.0f, reach = 1.72f, hitboxYOffset = 1.14f, hitboxHalfHeight = 0.36f, forwardStep = 0.26f),
            MoveSlot.HOP_KICK to MoveData(MoveSlot.HOP_KICK, "Rising Crane", "uf+4", LimbType.RIGHT_LEG, HitLevel.MID, 11, 5, 17, 98, 8, 25, 11, 0.52f, launchY = 6.2f, reach = 1.56f, hitboxYOffset = 1.25f, hitboxHalfHeight = 0.42f, forwardStep = 0.30f, isLauncher = true, isLowCrush = true)
        )
        FightingStyle.TEMPEST_TAEKWONDO -> mapOf(
            MoveSlot.LP to MoveData(MoveSlot.LP, "Gale Snap", "1", LimbType.LEFT_ARM, HitLevel.HIGH, 5, 3, 8, 46, 3, 14, 9, 0.40f, reach = 1.32f, hitboxYOffset = 1.46f, hitboxHalfHeight = 0.27f, forwardStep = 0.14f),
            MoveSlot.RP to MoveData(MoveSlot.RP, "Pulse Palm", "2", LimbType.RIGHT_ARM, HitLevel.MID, 8, 4, 11, 78, 6, 17, 10, 0.55f, reach = 1.40f, hitboxYOffset = 1.26f, hitboxHalfHeight = 0.34f, forwardStep = 0.22f),
            MoveSlot.LK to MoveData(MoveSlot.LK, "Volt Low Kick", "3", LimbType.LEFT_LEG, HitLevel.LOW, 9, 4, 13, 68, 5, 16, 10, 0.46f, reach = 1.66f, hitboxYOffset = 0.42f, hitboxHalfHeight = 0.32f, forwardStep = 0.20f, isHighCrush = true),
            MoveSlot.RK to MoveData(MoveSlot.RK, "Crescent Whip", "4", LimbType.RIGHT_LEG, HitLevel.HIGH, 10, 4, 14, 102, 9, 22, 12, 0.72f, launchY = 3.8f, reach = 1.82f, hitboxYOffset = 1.44f, hitboxHalfHeight = 0.38f, forwardStep = 0.30f, isLowCrush = true),
            MoveSlot.HOP_KICK to MoveData(MoveSlot.HOP_KICK, "Sky Axe Kick", "uf+4", LimbType.RIGHT_LEG, HitLevel.MID, 12, 5, 17, 105, 9, 26, 12, 0.62f, launchY = 6.4f, reach = 1.72f, hitboxYOffset = 1.28f, hitboxHalfHeight = 0.44f, forwardStep = 0.32f, isLauncher = true, isLowCrush = true, causesWallBounce = true)
        )
        FightingStyle.TITAN_BOXER -> mapOf(
            MoveSlot.LP to MoveData(MoveSlot.LP, "Sonic Jab", "1", LimbType.LEFT_ARM, HitLevel.HIGH, 5, 3, 7, 50, 4, 15, 10, 0.42f, reach = 1.38f, hitboxYOffset = 1.48f, hitboxHalfHeight = 0.28f, forwardStep = 0.18f),
            MoveSlot.RP to MoveData(MoveSlot.RP, "Liver Hook", "2", LimbType.RIGHT_ARM, HitLevel.MID, 8, 4, 11, 95, 8, 22, 11, 0.64f, reach = 1.44f, hitboxYOffset = 1.12f, hitboxHalfHeight = 0.36f, forwardStep = 0.24f),
            MoveSlot.LK to MoveData(MoveSlot.LK, "Weave Body", "3", LimbType.LEFT_ARM, HitLevel.LOW, 9, 4, 13, 72, 5, 18, 10, 0.46f, reach = 1.40f, hitboxYOffset = 0.68f, hitboxHalfHeight = 0.32f, forwardStep = 0.26f, isHighCrush = true),
            MoveSlot.RK to MoveData(MoveSlot.RK, "Cross Cannon", "4", LimbType.RIGHT_ARM, HitLevel.HIGH, 10, 4, 14, 112, 10, 23, 12, 0.96f, launchY = 3.2f, reach = 1.54f, hitboxYOffset = 1.44f, hitboxHalfHeight = 0.34f, forwardStep = 0.34f),
            MoveSlot.HOP_KICK to MoveData(MoveSlot.HOP_KICK, "Gazelle Upper", "uf+4", LimbType.LEFT_ARM, HitLevel.MID, 11, 5, 16, 104, 9, 25, 11, 0.50f, launchY = 6.5f, reach = 1.46f, hitboxYOffset = 1.28f, hitboxHalfHeight = 0.44f, forwardStep = 0.32f, isLauncher = true, isLowCrush = true)
        )
        FightingStyle.COLOSSUS_GRAPPLER -> mapOf(
            MoveSlot.LP to MoveData(MoveSlot.LP, "Club Jab", "1", LimbType.LEFT_ARM, HitLevel.HIGH, 7, 4, 10, 66, 6, 17, 11, 0.58f, reach = 1.52f, hitboxYOffset = 1.52f, hitboxHalfHeight = 0.32f, forwardStep = 0.20f),
            MoveSlot.RP to MoveData(MoveSlot.RP, "Hammer Chop", "2", LimbType.RIGHT_ARM, HitLevel.MID, 11, 5, 14, 114, 10, 22, 13, 0.72f, reach = 1.58f, hitboxYOffset = 1.28f, hitboxHalfHeight = 0.42f, forwardStep = 0.24f),
            MoveSlot.LK to MoveData(MoveSlot.LK, "Quake Stomp", "3", LimbType.LEFT_LEG, HitLevel.LOW, 11, 4, 15, 84, 7, 19, 10, 0.52f, reach = 1.62f, hitboxYOffset = 0.38f, hitboxHalfHeight = 0.34f, forwardStep = 0.20f, isHighCrush = true),
            MoveSlot.RK to MoveData(MoveSlot.RK, "Battering Knee", "4", LimbType.RIGHT_LEG, HitLevel.MID, 12, 5, 16, 124, 12, 24, 12, 1.05f, launchY = 3.8f, reach = 1.64f, hitboxYOffset = 1.18f, hitboxHalfHeight = 0.40f, forwardStep = 0.32f, causesWallBounce = true),
            MoveSlot.HOP_KICK to MoveData(MoveSlot.HOP_KICK, "Titan Dropkick", "uf+4", LimbType.RIGHT_LEG, HitLevel.MID, 14, 6, 19, 122, 12, 27, 12, 1.12f, launchY = 5.4f, reach = 1.88f, hitboxYOffset = 1.20f, hitboxHalfHeight = 0.46f, forwardStep = 0.42f, isLauncher = true, isLowCrush = true, causesWallBounce = true)
        )
        FightingStyle.SHADOW_NINJA -> mapOf(
            MoveSlot.LP to MoveData(MoveSlot.LP, "Needle Strike", "1", LimbType.LEFT_ARM, HitLevel.HIGH, 5, 3, 7, 45, 3, 14, 9, 0.38f, reach = 1.42f, hitboxYOffset = 1.44f, hitboxHalfHeight = 0.26f, forwardStep = 0.20f),
            MoveSlot.RP to MoveData(MoveSlot.RP, "Viper Palm", "2", LimbType.RIGHT_ARM, HitLevel.MID, 8, 4, 11, 78, 6, 18, 10, 0.52f, reach = 1.48f, hitboxYOffset = 1.22f, hitboxHalfHeight = 0.32f, forwardStep = 0.28f),
            MoveSlot.LK to MoveData(MoveSlot.LK, "Shade Trip", "3", LimbType.LEFT_LEG, HitLevel.LOW, 9, 4, 12, 66, 5, 18, 10, 0.45f, reach = 1.68f, hitboxYOffset = 0.36f, hitboxHalfHeight = 0.30f, forwardStep = 0.26f, isHighCrush = true),
            MoveSlot.RK to MoveData(MoveSlot.RK, "Phantom Slash", "4", LimbType.RIGHT_LEG, HitLevel.MID, 10, 4, 14, 98, 9, 22, 11, 0.78f, launchY = 3.8f, reach = 1.80f, hitboxYOffset = 1.28f, hitboxHalfHeight = 0.38f, forwardStep = 0.36f, isLowCrush = true),
            MoveSlot.HOP_KICK to MoveData(MoveSlot.HOP_KICK, "Night Vault", "uf+4", LimbType.RIGHT_LEG, HitLevel.MID, 10, 5, 15, 96, 8, 25, 10, 0.54f, launchY = 6.3f, reach = 1.68f, hitboxYOffset = 1.26f, hitboxHalfHeight = 0.42f, forwardStep = 0.36f, isLauncher = true, isLowCrush = true)
        )
        FightingStyle.SOLAR_ACROBAT -> mapOf(
            MoveSlot.LP to MoveData(MoveSlot.LP, "Flare Tap", "1", LimbType.LEFT_ARM, HitLevel.HIGH, 6, 3, 8, 48, 3, 14, 9, 0.40f, reach = 1.36f, hitboxYOffset = 1.40f, hitboxHalfHeight = 0.28f, forwardStep = 0.16f),
            MoveSlot.RP to MoveData(MoveSlot.RP, "Ginga Elbow", "2", LimbType.RIGHT_ARM, HitLevel.MID, 9, 4, 11, 82, 7, 18, 10, 0.54f, reach = 1.44f, hitboxYOffset = 1.20f, hitboxHalfHeight = 0.34f, forwardStep = 0.26f),
            MoveSlot.LK to MoveData(MoveSlot.LK, "Compass Sweep", "3", LimbType.LEFT_LEG, HitLevel.LOW, 9, 5, 13, 72, 6, 19, 10, 0.50f, reach = 1.72f, hitboxYOffset = 0.38f, hitboxHalfHeight = 0.32f, forwardStep = 0.24f, isHighCrush = true),
            MoveSlot.RK to MoveData(MoveSlot.RK, "Helios Kick", "4", LimbType.RIGHT_LEG, HitLevel.MID, 11, 5, 15, 104, 9, 23, 11, 0.84f, launchY = 4.0f, reach = 1.78f, hitboxYOffset = 1.30f, hitboxHalfHeight = 0.40f, forwardStep = 0.34f, isLowCrush = true),
            MoveSlot.HOP_KICK to MoveData(MoveSlot.HOP_KICK, "Sunburst Flip", "uf+4", LimbType.RIGHT_LEG, HitLevel.MID, 11, 5, 16, 102, 9, 26, 11, 0.56f, launchY = 6.5f, reach = 1.70f, hitboxYOffset = 1.30f, hitboxHalfHeight = 0.42f, forwardStep = 0.34f, isLauncher = true, isLowCrush = true)
        )
    }

    fun launcherMoveFor(style: FightingStyle): MoveData = when (style) {
        FightingStyle.IRON_KARATE -> MoveData(MoveSlot.LAUNCHER, "Forge Electric", "df+2", LimbType.RIGHT_ARM, HitLevel.MID, 11, 4, 16, 128, 14, 28, 13, 0.56f, launchY = 6.8f, reach = 1.56f, hitboxYOffset = 1.26f, hitboxHalfHeight = 0.46f, forwardStep = 0.36f, isLauncher = true, isElectric = true)
        FightingStyle.TEMPEST_TAEKWONDO -> MoveData(MoveSlot.LAUNCHER, "Spiral Lift", "df+2", LimbType.RIGHT_LEG, HitLevel.MID, 11, 5, 16, 116, 11, 27, 12, 0.62f, launchY = 6.6f, reach = 1.78f, hitboxYOffset = 1.32f, hitboxHalfHeight = 0.44f, forwardStep = 0.34f, isLauncher = true, isLowCrush = true)
        FightingStyle.TITAN_BOXER -> MoveData(MoveSlot.LAUNCHER, "Meteor Upper", "df+2", LimbType.RIGHT_ARM, HitLevel.MID, 10, 4, 15, 124, 12, 27, 12, 0.50f, launchY = 6.9f, reach = 1.50f, hitboxYOffset = 1.28f, hitboxHalfHeight = 0.46f, forwardStep = 0.32f, isLauncher = true, isElectric = true)
        FightingStyle.COLOSSUS_GRAPPLER -> MoveData(MoveSlot.LAUNCHER, "Titan Scoop", "df+2", LimbType.RIGHT_ARM, HitLevel.MID, 13, 5, 18, 136, 14, 29, 13, 0.66f, launchY = 6.5f, reach = 1.62f, hitboxYOffset = 1.22f, hitboxHalfHeight = 0.48f, forwardStep = 0.32f, isLauncher = true)
        FightingStyle.SHADOW_NINJA -> MoveData(MoveSlot.LAUNCHER, "Eclipse Rise", "df+2", LimbType.RIGHT_ARM, HitLevel.MID, 10, 4, 15, 114, 10, 27, 11, 0.54f, launchY = 6.7f, reach = 1.60f, hitboxYOffset = 1.30f, hitboxHalfHeight = 0.44f, forwardStep = 0.38f, isLauncher = true, isElectric = true)
        FightingStyle.SOLAR_ACROBAT -> MoveData(MoveSlot.LAUNCHER, "Cartwheel Arc", "df+2", LimbType.LEFT_LEG, HitLevel.MID, 12, 5, 16, 118, 11, 27, 11, 0.58f, launchY = 6.8f, reach = 1.72f, hitboxYOffset = 1.26f, hitboxHalfHeight = 0.44f, forwardStep = 0.36f, isLauncher = true, isHighCrush = true)
    }

    fun sweepMoveFor(style: FightingStyle): MoveData = when (style) {
        FightingStyle.IRON_KARATE -> MoveData(MoveSlot.SWEEP, "Hell Sweep", "d+3", LimbType.LEFT_LEG, HitLevel.LOW, 12, 4, 17, 94, 7, 24, 9, 0.62f, launchY = 3.2f, reach = 1.72f, hitboxYOffset = 0.36f, hitboxHalfHeight = 0.34f, forwardStep = 0.28f, isHighCrush = true)
        FightingStyle.TEMPEST_TAEKWONDO -> MoveData(MoveSlot.SWEEP, "Gale Reap", "d+3", LimbType.LEFT_LEG, HitLevel.LOW, 11, 4, 15, 86, 6, 22, 9, 0.56f, reach = 1.80f, hitboxYOffset = 0.38f, hitboxHalfHeight = 0.32f, forwardStep = 0.26f, isHighCrush = true)
        FightingStyle.TITAN_BOXER -> MoveData(MoveSlot.SWEEP, "Iron Shovel", "d+3", LimbType.LEFT_ARM, HitLevel.LOW, 11, 4, 14, 88, 6, 21, 10, 0.54f, reach = 1.50f, hitboxYOffset = 0.56f, hitboxHalfHeight = 0.34f, forwardStep = 0.28f, isHighCrush = true)
        FightingStyle.COLOSSUS_GRAPPLER -> MoveData(MoveSlot.SWEEP, "Anchor Sweep", "d+3", LimbType.RIGHT_LEG, HitLevel.LOW, 14, 5, 18, 106, 8, 25, 10, 0.72f, launchY = 3.5f, reach = 1.84f, hitboxYOffset = 0.34f, hitboxHalfHeight = 0.36f, forwardStep = 0.24f, isHighCrush = true)
        FightingStyle.SHADOW_NINJA -> MoveData(MoveSlot.SWEEP, "Mist Trip", "d+3", LimbType.LEFT_LEG, HitLevel.LOW, 10, 4, 15, 82, 6, 23, 9, 0.58f, launchY = 2.8f, reach = 1.78f, hitboxYOffset = 0.34f, hitboxHalfHeight = 0.30f, forwardStep = 0.32f, isHighCrush = true)
        FightingStyle.SOLAR_ACROBAT -> MoveData(MoveSlot.SWEEP, "Handplant Sweep", "d+3", LimbType.RIGHT_LEG, HitLevel.LOW, 11, 5, 16, 90, 7, 24, 9, 0.60f, launchY = 3.4f, reach = 1.82f, hitboxYOffset = 0.36f, hitboxHalfHeight = 0.32f, forwardStep = 0.30f, isHighCrush = true)
    }

    fun homingMoveFor(style: FightingStyle): MoveData = MoveData(
        slot = MoveSlot.HOMING,
        name = when (style) {
            FightingStyle.IRON_KARATE -> "Spinning Wheel"
            FightingStyle.TEMPEST_TAEKWONDO -> "Storm Crescent"
            FightingStyle.TITAN_BOXER -> "Wide Cyclone Hook"
            FightingStyle.COLOSSUS_GRAPPLER -> "Giant Lariat"
            FightingStyle.SHADOW_NINJA -> "Crescent Slash"
            FightingStyle.SOLAR_ACROBAT -> "Solar Tornado"
        },
        notation = "f,f+4",
        limb = if (style == FightingStyle.TITAN_BOXER || style == FightingStyle.COLOSSUS_GRAPPLER) LimbType.RIGHT_ARM else LimbType.RIGHT_LEG,
        hitLevel = HitLevel.MID,
        startupFrames = 13,
        activeFrames = 5,
        recoveryFrames = 15,
        damage = 104,
        chipDamage = 10,
        hitstunFrames = 24,
        blockstunFrames = 12,
        knockbackX = 0.94f,
        launchY = 3.6f,
        reach = 1.84f,
        hitboxYOffset = 1.24f,
        hitboxHalfHeight = 0.44f,
        forwardStep = 0.36f,
        isHoming = true,
        causesWallBounce = true
    )

    fun armorMoveFor(style: FightingStyle): MoveData = MoveData(
        slot = MoveSlot.POWER_CRUSH,
        name = when (style) {
            FightingStyle.COLOSSUS_GRAPPLER -> "Iron Shoulder"
            FightingStyle.TITAN_BOXER -> "Bull Guard Hook"
            else -> "Forge Guard Strike"
        },
        notation = "ARMOR",
        limb = LimbType.BODY,
        hitLevel = HitLevel.MID,
        startupFrames = 14,
        activeFrames = 6,
        recoveryFrames = 16,
        damage = 118,
        chipDamage = 12,
        hitstunFrames = 26,
        blockstunFrames = 12,
        knockbackX = 1.15f,
        launchY = 4.2f,
        reach = 1.66f,
        hitboxYOffset = 1.18f,
        hitboxHalfHeight = 0.46f,
        forwardStep = 0.42f,
        isPowerCrush = true,
        causesWallBounce = true
    )

    fun throwMoveFor(style: FightingStyle): MoveData = MoveData(
        slot = MoveSlot.THROW,
        name = when (style) {
            FightingStyle.COLOSSUS_GRAPPLER -> "Titanic Suplex"
            FightingStyle.SHADOW_NINJA -> "Shadow Neckbreaker"
            else -> "Forge Throw"
        },
        notation = "1+3",
        limb = LimbType.LEFT_ARM,
        hitLevel = HitLevel.SPECIAL,
        startupFrames = 8,
        activeFrames = 4,
        recoveryFrames = 18,
        damage = if (style == FightingStyle.COLOSSUS_GRAPPLER) 175 else 142,
        chipDamage = 0,
        hitstunFrames = 32,
        blockstunFrames = 0,
        knockbackX = 1.22f,
        launchY = 4.6f,
        reach = 1.48f,
        hitboxYOffset = 1.26f,
        hitboxHalfHeight = 0.42f,
        forwardStep = 0.24f,
        isThrow = true
    )

    fun rageMoveFor(style: FightingStyle): MoveData = MoveData(
        slot = MoveSlot.RAGE_ART,
        name = when (style) {
            FightingStyle.IRON_KARATE -> "Molten Fist Cataclysm"
            FightingStyle.TEMPEST_TAEKWONDO -> "Triple Sky Tempest"
            FightingStyle.TITAN_BOXER -> "Overdrive Barrage"
            FightingStyle.COLOSSUS_GRAPPLER -> "Worldbreaker Slam"
            FightingStyle.SHADOW_NINJA -> "Void Flash Zero"
            FightingStyle.SOLAR_ACROBAT -> "Supernova Spiral"
        },
        notation = "RAGE",
        limb = LimbType.RIGHT_ARM,
        hitLevel = HitLevel.MID,
        startupFrames = 15,
        activeFrames = 8,
        recoveryFrames = 18,
        damage = 285,
        chipDamage = 26,
        hitstunFrames = 36,
        blockstunFrames = 14,
        knockbackX = 1.38f,
        launchY = 6.2f,
        reach = 2.08f,
        hitboxYOffset = 1.22f,
        hitboxHalfHeight = 0.56f,
        forwardStep = 0.52f,
        isPowerCrush = true,
        isHoming = true,
        isRageArt = true,
        isElectric = true,
        causesWallBounce = true,
        multiHits = 3
    )

    val kairo = FighterDNA(
        id = "kairo",
        name = "KAIRO",
        title = "Iron Forge Striker",
        style = FightingStyle.IRON_KARATE,
        height = 1.02f, shoulderWidth = 1.08f, torsoBulk = 1.08f, armThickness = 1.06f, legLength = 1.00f, stanceLean = 0.14f,
        skinArgb = 0xFFD8A07A, primaryArgb = 0xFF1E222B, secondaryArgb = 0xFF3A2422,
        accentArgb = 0xFFFF5722, hairArgb = 0xFF15171F, beltArgb = 0xFFEF4444,
        hairStyle = HairStyle.SPIKED, visorStyle = VisorStyle.HEADBAND, weaponType = WeaponType.GAUNTLETS,
        scarfLength = 0.72f, beltTailLength = 0.78f,
        moves = buildMoveset(FightingStyle.IRON_KARATE)
    )

    val sora = FighterDNA(
        id = "sora",
        name = "SORA",
        title = "Tempest Kicker",
        style = FightingStyle.TEMPEST_TAEKWONDO,
        height = 0.98f, shoulderWidth = 0.94f, torsoBulk = 0.92f, armThickness = 0.90f, legLength = 1.10f, stanceLean = 0.08f,
        skinArgb = 0xFFE3B598, primaryArgb = 0xFF172638, secondaryArgb = 0xFF233B57,
        accentArgb = 0xFF22D3EE, hairArgb = 0xFF203554, beltArgb = 0xFFF5B700,
        hairStyle = HairStyle.PONYTAIL, visorStyle = VisorStyle.HEADBAND, weaponType = WeaponType.NONE,
        scarfLength = 0.85f, beltTailLength = 0.72f,
        moves = buildMoveset(FightingStyle.TEMPEST_TAEKWONDO)
    )

    val vex = FighterDNA(
        id = "vex",
        name = "VEX",
        title = "Phantom Blade",
        style = FightingStyle.SHADOW_NINJA,
        height = 0.97f, shoulderWidth = 0.96f, torsoBulk = 0.88f, armThickness = 0.88f, legLength = 1.04f, stanceLean = 0.24f,
        skinArgb = 0xFFCFA58A, primaryArgb = 0xFF141320, secondaryArgb = 0xFF2D2246,
        accentArgb = 0xFFA855F7, hairArgb = 0xFF0E0D16, beltArgb = 0xFFE879F9,
        hairStyle = HairStyle.SWEPT, visorStyle = VisorStyle.MASK, weaponType = WeaponType.ENERGY_BLADE,
        scarfLength = 1.0f, beltTailLength = 0.62f, hasCape = true,
        moves = buildMoveset(FightingStyle.SHADOW_NINJA)
    )

    val brutus = FighterDNA(
        id = "brutus",
        name = "BRUTUS",
        title = "Forge Juggernaut",
        style = FightingStyle.COLOSSUS_GRAPPLER,
        height = 1.14f, shoulderWidth = 1.28f, torsoBulk = 1.28f, armThickness = 1.28f, legLength = 0.96f, stanceLean = 0.16f,
        skinArgb = 0xFFB87F5C, primaryArgb = 0xFF262322, secondaryArgb = 0xFF4A3628,
        accentArgb = 0xFFF5B700, hairArgb = 0xFF2B1F18, beltArgb = 0xFFD97706,
        hairStyle = HairStyle.MOHAWK, visorStyle = VisorStyle.SCAR, weaponType = WeaponType.CHAINS,
        scarfLength = 0.25f, beltTailLength = 0.55f,
        moves = buildMoveset(FightingStyle.COLOSSUS_GRAPPLER)
    )

    val rex = FighterDNA(
        id = "rex",
        name = "REX",
        title = "Titan Knuckle",
        style = FightingStyle.TITAN_BOXER,
        height = 1.00f, shoulderWidth = 1.14f, torsoBulk = 1.12f, armThickness = 1.18f, legLength = 0.97f, stanceLean = 0.20f,
        skinArgb = 0xFF8C5B3C, primaryArgb = 0xFF1F242D, secondaryArgb = 0xFF541F26,
        accentArgb = 0xFFEF4444, hairArgb = 0xFF181414, beltArgb = 0xFFF8FAFC,
        hairStyle = HairStyle.BALD, visorStyle = VisorStyle.VISOR, weaponType = WeaponType.GAUNTLETS,
        scarfLength = 0.15f, beltTailLength = 0.40f,
        moves = buildMoveset(FightingStyle.TITAN_BOXER)
    )

    val solis = FighterDNA(
        id = "solis",
        name = "SOLIS",
        title = "Solar Tempest",
        style = FightingStyle.SOLAR_ACROBAT,
        height = 0.99f, shoulderWidth = 0.98f, torsoBulk = 0.95f, armThickness = 0.94f, legLength = 1.07f, stanceLean = 0.15f,
        skinArgb = 0xFFC4865C, primaryArgb = 0xFF193230, secondaryArgb = 0xFF1E564C,
        accentArgb = 0xFF10B981, hairArgb = 0xFF3E2614, beltArgb = 0xFFFBBF24,
        hairStyle = HairStyle.BRAIDS, visorStyle = VisorStyle.CROWN, weaponType = WeaponType.TONFA,
        scarfLength = 0.90f, beltTailLength = 0.85f,
        moves = buildMoveset(FightingStyle.SOLAR_ACROBAT)
    )

    val all: List<FighterDNA> = listOf(kairo, sora, vex, brutus, rex, solis)

    fun createBlankCustom(id: String): FighterDNA = FighterDNA(
        id = id,
        name = "NOVA",
        title = "Custom Forged",
        style = FightingStyle.IRON_KARATE,
        isCustom = true,
        skinArgb = 0xFFD9A682, primaryArgb = 0xFF1A2232, secondaryArgb = 0xFF334155,
        accentArgb = 0xFF38BDF8, hairArgb = 0xFF1E293B, beltArgb = 0xFFFF5722,
        hairStyle = HairStyle.SPIKED, visorStyle = VisorStyle.VISOR, weaponType = WeaponType.GAUNTLETS,
        scarfLength = 0.75f, beltTailLength = 0.70f,
        moves = buildMoveset(FightingStyle.IRON_KARATE)
    )
}
