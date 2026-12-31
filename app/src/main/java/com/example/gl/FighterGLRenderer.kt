package com.example.gl

import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.data.StageLibrary
import com.example.engine.CombatEngine
import com.example.model.FacialMood
import com.example.model.FighterAction
import com.example.model.FighterRenderPose
import com.example.model.FightingStyle
import com.example.model.GraphicsQuality
import com.example.model.HairStyle
import com.example.model.LimbType
import com.example.model.MoveSlot
import com.example.model.RenderDebugFlags
import com.example.model.RenderSnapshot
import com.example.model.VisorStyle
import com.example.model.WeaponType
import com.example.model.WeatherParticle
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * AAA OpenGL ES 3.0 Renderer for Iron Fist Forge:
 * - Multi-stage parallax skies, reflective decks, wall-splat flash & weather particles
 * - Analytical 2-Bone IK limbs with anti-foot-sliding & 6 distinct fighting-style silhouettes
 * - Verlet cloth/scarf/belt/hair ribbons, facial expressions, weapons & ghost afterimages
 * - Training / Rig Lab debug overlay (skeleton bones, IK targets, color-coded hit/hurt capsules)
 */
class FighterGLRenderer(
    private val engine: CombatEngine
) : GLSurfaceView.Renderer {

    @Volatile
    var debugFlags: RenderDebugFlags = RenderDebugFlags()

    private val snapshot = RenderSnapshot()
    private val random = Random(77)
    private var lastFrameNanos: Long = 0L

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val viewProjMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)

    // Shader programs
    private var backdropProgram = 0
    private var floorProgram = 0
    private var meshProgram = 0
    private var vfxProgram = 0
    private var debugProgram = 0

    // Geometry buffers
    private var quadVao = 0
    private var floorVao = 0
    private var sphereVao = 0
    private var sphereIndexCount = 0
    private var debugVao = 0
    private var debugVbo = 0
    private val debugLineVerts = FloatArray(24)
    private val debugLineBuf: FloatBuffer = ByteBuffer.allocateDirect(24 * 4)
        .order(ByteOrder.nativeOrder()).asFloatBuffer()

    // Weather particles pool
    private val weatherParticles = Array(48) { WeatherParticle() }

    // Scratch color arrays (zero GC inside hot render loop)
    private val skinBuf = FloatArray(3)
    private val primaryBuf = FloatArray(3)
    private val secondaryBuf = FloatArray(3)
    private val accentBuf = FloatArray(3)
    private val hairBuf = FloatArray(3)
    private val beltBuf = FloatArray(3)
    private val darkEyeBuf = floatArrayOf(0.06f, 0.07f, 0.09f)
    private val whiteEyeBuf = floatArrayOf(0.95f, 0.96f, 0.99f)
    private val goldBuf = floatArrayOf(1.0f, 0.78f, 0.14f)
    private val cyanBuf = floatArrayOf(0.18f, 0.90f, 1.0f)

    // Uniform locations
    private var bdTimeLoc = -1; private var bdCamXLoc = -1
    private var bdZenithLoc = -1; private var bdMidLoc = -1; private var bdHorLoc = -1
    private var bdPriLoc = -1; private var bdSecLoc = -1; private var bdThemeLoc = -1
    private var bdRageDimLoc = -1; private var bdSilLoc = -1

    private var flViewProjLoc = -1; private var flTimeLoc = -1
    private var flP1XZLoc = -1; private var flP2XZLoc = -1
    private var flP1AccLoc = -1; private var flP2AccLoc = -1
    private var flBaseLoc = -1; private var flGridLoc = -1; private var flPriLoc = -1
    private var flHalfWLoc = -1; private var flWallLLoc = -1; private var flWallRLoc = -1
    private var flRageDimLoc = -1; private var flSilLoc = -1

    private var msViewProjLoc = -1; private var msModelLoc = -1; private var msOutlineExpLoc = -1
    private var msColorLoc = -1; private var msAccentLoc = -1; private var msCamPosLoc = -1
    private var msStagePriLoc = -1; private var msStageSecLoc = -1
    private var msHitFlashLoc = -1; private var msBlockFlashLoc = -1; private var msArmorFlashLoc = -1
    private var msRagePulseLoc = -1; private var msWearLoc = -1; private var msDepthTintLoc = -1
    private var msAlphaLoc = -1; private var msIsOutlineLoc = -1; private var msSilLoc = -1

    private var vxViewProjLoc = -1; private var vxCenterLoc = -1; private var vxScaleLoc = -1
    private var vxColorLoc = -1; private var vxModeLoc = -1

    private var dbViewProjLoc = -1; private var dbColorLoc = -1

    private var aspectRatio = 16f / 9f

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.03f, 0.04f, 0.07f, 1.0f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        GLES30.glDepthFunc(GLES30.GL_LEQUAL)
        GLES30.glEnable(GLES30.GL_CULL_FACE)
        GLES30.glCullFace(GLES30.GL_BACK)

        backdropProgram = ForgeShaders.linkProgram(ForgeShaders.BACKDROP_VERTEX, ForgeShaders.BACKDROP_FRAGMENT)
        floorProgram = ForgeShaders.linkProgram(ForgeShaders.FLOOR_VERTEX, ForgeShaders.FLOOR_FRAGMENT)
        meshProgram = ForgeShaders.linkProgram(ForgeShaders.MESH_VERTEX, ForgeShaders.MESH_FRAGMENT)
        vfxProgram = ForgeShaders.linkProgram(ForgeShaders.VFX_VERTEX, ForgeShaders.VFX_FRAGMENT)
        debugProgram = 0

        cacheUniforms()
        createQuadMesh()
        createFloorMesh()
        createUnitSphereMesh(latBands = 9, lonBands = 12)
        initWeather()

        lastFrameNanos = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES30.glViewport(0, 0, width, height)
        aspectRatio = if (height > 0) width.toFloat() / height.toFloat() else 16f / 9f
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = if (lastFrameNanos == 0L) CombatEngine.FIXED_DT else ((now - lastFrameNanos) / 1_000_000_000f)
        lastFrameNanos = now

        engine.advanceFrame(dt)
        engine.copyRenderSnapshot(snapshot)

        val flags = debugFlags
        val stageVis = StageLibrary.byId(snapshot.stageId)
        val silInt = if (flags.silhouetteMode) 1 else 0

        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)

        val camDist = 6.35f / snapshot.camZoom.coerceIn(0.72f, 1.45f)
        val camX = snapshot.camX + snapshot.shakeX
        val camY = snapshot.camY + 0.50f + snapshot.shakeY
        val camZ = camDist
        Matrix.perspectiveM(projMatrix, 0, 38f, aspectRatio, 0.2f, 60f)
        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, snapshot.camX, snapshot.camY, 0f, 0f, 1f, 0f)
        Matrix.multiplyMM(viewProjMatrix, 0, projMatrix, 0, viewMatrix, 0)

        drawBackdrop(stageVis, silInt)
        drawFloor(stageVis, silInt)
        drawFighters(camX, camY, camZ, stageVis, flags, silInt)
        if (!flags.silhouetteMode) {
            drawVfx(stageVis, flags, dt)
        }
        if (flags.showCapsules || flags.showSkeleton || flags.showIkTargets) {
            drawDebugOverlays(flags)
        }
    }

    private fun drawBackdrop(st: com.example.data.StageVisuals, silInt: Int) {
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(backdropProgram)
        GLES30.glUniform1f(bdTimeLoc, snapshot.elapsedTime)
        GLES30.glUniform1f(bdCamXLoc, snapshot.camX)
        GLES30.glUniform3f(bdZenithLoc, st.zenithRgb.first, st.zenithRgb.second, st.zenithRgb.third)
        GLES30.glUniform3f(bdMidLoc, st.midSkyRgb.first, st.midSkyRgb.second, st.midSkyRgb.third)
        GLES30.glUniform3f(bdHorLoc, st.horizonRgb.first, st.horizonRgb.second, st.horizonRgb.third)
        GLES30.glUniform3f(bdPriLoc, st.primaryLightRgb.first, st.primaryLightRgb.second, st.primaryLightRgb.third)
        GLES30.glUniform3f(bdSecLoc, st.secondaryLightRgb.first, st.secondaryLightRgb.second, st.secondaryLightRgb.third)
        GLES30.glUniform1i(bdThemeLoc, st.themeIndex)
        GLES30.glUniform1f(bdRageDimLoc, snapshot.rageDimAmount)
        GLES30.glUniform1i(bdSilLoc, silInt)
        GLES30.glBindVertexArray(quadVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawFloor(st: com.example.data.StageVisuals, silInt: Int) {
        GLES30.glUseProgram(floorProgram)
        GLES30.glUniformMatrix4fv(flViewProjLoc, 1, false, viewProjMatrix, 0)
        GLES30.glUniform1f(flTimeLoc, snapshot.elapsedTime)
        GLES30.glUniform2f(flP1XZLoc, snapshot.p1.x, snapshot.p1.z)
        GLES30.glUniform2f(flP2XZLoc, snapshot.p2.x, snapshot.p2.z)
        unpackColor(snapshot.p1.accentArgb, accentBuf)
        GLES30.glUniform3f(flP1AccLoc, accentBuf[0], accentBuf[1], accentBuf[2])
        unpackColor(snapshot.p2.accentArgb, accentBuf)
        GLES30.glUniform3f(flP2AccLoc, accentBuf[0], accentBuf[1], accentBuf[2])
        GLES30.glUniform3f(flBaseLoc, st.floorBaseRgb.first, st.floorBaseRgb.second, st.floorBaseRgb.third)
        GLES30.glUniform3f(flGridLoc, st.gridRgb.first, st.gridRgb.second, st.gridRgb.third)
        GLES30.glUniform3f(flPriLoc, st.primaryLightRgb.first, st.primaryLightRgb.second, st.primaryLightRgb.third)
        GLES30.glUniform1f(flHalfWLoc, CombatEngine.STAGE_HALF_WIDTH)
        GLES30.glUniform1f(flWallLLoc, snapshot.wallFlashLeft)
        GLES30.glUniform1f(flWallRLoc, snapshot.wallFlashRight)
        GLES30.glUniform1f(flRageDimLoc, snapshot.rageDimAmount)
        GLES30.glUniform1i(flSilLoc, silInt)
        GLES30.glBindVertexArray(floorVao)
        GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        GLES30.glBindVertexArray(0)
    }

    private fun drawFighters(
        camX: Float, camY: Float, camZ: Float,
        st: com.example.data.StageVisuals,
        flags: RenderDebugFlags,
        silInt: Int
    ) {
        GLES30.glUseProgram(meshProgram)
        GLES30.glUniformMatrix4fv(msViewProjLoc, 1, false, viewProjMatrix, 0)
        GLES30.glUniform3f(msCamPosLoc, camX, camY, camZ)
        GLES30.glUniform3f(msStagePriLoc, st.primaryLightRgb.first, st.primaryLightRgb.second, st.primaryLightRgb.third)
        GLES30.glUniform3f(msStageSecLoc, st.secondaryLightRgb.first, st.secondaryLightRgb.second, st.secondaryLightRgb.third)
        GLES30.glUniform1i(msSilLoc, silInt)
        GLES30.glUniform1f(msAlphaLoc, 1.0f)
        GLES30.glBindVertexArray(sphereVao)

        if (snapshot.labSingleFighter) {
            drawSingleFighter(snapshot.p1, flags)
        } else {
            // Dynamic Z-sorting so sidestepping fighters pass naturally in front & behind!
            if (snapshot.p1.z <= snapshot.p2.z) {
                drawSingleFighter(snapshot.p1, flags)
                drawSingleFighter(snapshot.p2, flags)
            } else {
                drawSingleFighter(snapshot.p2, flags)
                drawSingleFighter(snapshot.p1, flags)
            }
        }

        // Translucent Ghost Afterimages (Medium/High quality)
        if (!flags.silhouetteMode && flags.quality != GraphicsQuality.LOW) {
            GLES30.glEnable(GLES30.GL_BLEND)
            GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
            GLES30.glDepthMask(false)
            for (g in snapshot.ghosts) {
                if (!g.active) continue
                val a = (g.life / g.maxLife).coerceIn(0f, 1f) * 0.42f
                accentBuf[0] = g.r; accentBuf[1] = g.g; accentBuf[2] = g.b
                GLES30.glUniform3f(msAccentLoc, g.r, g.g, g.b)
                GLES30.glUniform1f(msAlphaLoc, a)
                GLES30.glUniform1f(msHitFlashLoc, 0f)
                GLES30.glUniform1f(msBlockFlashLoc, 0f)
                GLES30.glUniform1f(msArmorFlashLoc, 0f)
                GLES30.glUniform1f(msRagePulseLoc, 0f)
                drawSphereNoOutline(g.x, g.y + 1.1f * g.height, g.z, 0.28f, 0.62f * g.height, 0.22f, accentBuf, 1.1f)
            }
            GLES30.glUniform1f(msAlphaLoc, 1.0f)
            GLES30.glDepthMask(true)
            GLES30.glDisable(GLES30.GL_BLEND)
        }

        GLES30.glBindVertexArray(0)
    }

    private fun drawSingleFighter(pose: FighterRenderPose, flags: RenderDebugFlags) {
        val f = pose.facing
        val t = snapshot.elapsedTime
        val h = pose.height
        val legLen = pose.legLength
        val bulk = pose.torsoBulk
        val sh = pose.shoulderWidth
        val armT = pose.armThickness

        // Distinct biomechanical idle rhythm per fighting style
        val (bounceFreq, bounceAmp, baseLeanBoost) = when (pose.style) {
            FightingStyle.IRON_KARATE -> Triple(5.2f, 0.042f, 0.02f)
            FightingStyle.TEMPEST_TAEKWONDO -> Triple(6.8f, 0.062f, -0.04f)
            FightingStyle.TITAN_BOXER -> Triple(7.2f, 0.048f, 0.09f)
            FightingStyle.COLOSSUS_GRAPPLER -> Triple(3.6f, 0.026f, 0.05f)
            FightingStyle.SHADOW_NINJA -> Triple(6.0f, 0.036f, 0.14f)
            FightingStyle.SOLAR_ACROBAT -> Triple(6.2f, 0.058f, 0.06f)
        }
        val idleBob = if (pose.action == FighterAction.IDLE) sin(t * bounceFreq + pose.x) * bounceAmp else 0f
        val gingaSway = if (pose.style == FightingStyle.SOLAR_ACROBAT && pose.action == FighterAction.IDLE) sin(t * 3.1f) * 0.12f else 0f

        var pelvisY = (0.94f * legLen * h) + idleBob
        var torsoTilt = pose.stanceLean + baseLeanBoost
        var rootRoll = 0f

        var frontFootX = 0.28f + gingaSway
        var frontFootY = 0.05f
        var backFootX = -0.32f - gingaSway
        var backFootY = 0.05f

        var frontHandX = if (pose.style == FightingStyle.TITAN_BOXER) 0.34f else 0.44f
        var frontHandY = if (pose.style == FightingStyle.TITAN_BOXER) 1.48f else 1.38f + idleBob
        var backHandX = 0.20f
        var backHandY = if (pose.style == FightingStyle.TITAN_BOXER) 1.42f else 1.30f + idleBob
        var activeTipHighlight = false

        when (pose.action) {
            FighterAction.WALK_FWD -> {
                val stride = sin(pose.actionFrame * 0.28f)
                frontFootX = 0.26f + stride * 0.28f
                frontFootY = 0.05f + max0(stride) * 0.12f
                backFootX = -0.24f - stride * 0.28f
                backFootY = 0.05f + max0(-stride) * 0.12f
                pelvisY -= abs(stride) * 0.04f
                torsoTilt = 0.20f
            }
            FighterAction.WALK_BACK, FighterAction.BACKDASH -> {
                val stride = sin(pose.actionFrame * 0.26f)
                frontFootX = 0.22f - stride * 0.24f
                backFootX = -0.28f + stride * 0.24f
                torsoTilt = if (pose.action == FighterAction.BACKDASH) -0.24f else -0.05f
            }
            FighterAction.SIDESTEP_IN, FighterAction.SIDESTEP_OUT -> {
                torsoTilt = 0.18f
                pelvisY -= 0.06f
                frontFootX = 0.34f
                backFootX = -0.34f
            }
            FighterAction.CROUCH -> {
                pelvisY = 0.54f * legLen * h
                torsoTilt = 0.36f
                frontHandX = 0.34f; frontHandY = 0.94f
                backHandX = 0.18f; backHandY = 0.90f
            }
            FighterAction.JUMP -> {
                pelvisY += 0.06f
                frontFootX = 0.22f; frontFootY = 0.34f
                backFootX = -0.26f; backFootY = 0.24f
                frontHandX = 0.38f; frontHandY = 1.56f
            }
            FighterAction.GUARD_HIGH -> {
                pelvisY -= 0.06f; torsoTilt = -0.06f
                frontHandX = 0.26f; frontHandY = 1.58f
                backHandX = 0.36f; backHandY = 1.46f
            }
            FighterAction.GUARD_LOW -> {
                pelvisY = 0.52f * legLen * h; torsoTilt = 0.28f
                frontHandX = 0.34f; frontHandY = 0.88f
                backHandX = 0.24f; backHandY = 1.04f
            }
            FighterAction.LOW_PARRY -> {
                pelvisY = 0.64f * legLen * h; torsoTilt = 0.22f
                frontHandX = 0.66f; frontHandY = 0.56f
                backHandX = 0.14f; backHandY = 1.24f
            }
            FighterAction.THROW_ATTEMPT -> {
                val p = sin((pose.actionFrame / 26f).coerceIn(0f, 1f) * PI.toFloat())
                torsoTilt = 0.26f - p * 0.42f
                frontHandX = 0.62f; frontHandY = 1.38f + p * 0.32f
                backHandX = 0.56f; backHandY = 1.30f + p * 0.32f
            }
            FighterAction.THROWN -> {
                rootRoll = -pose.actionFrame * 0.22f
                torsoTilt = -0.45f
            }
            FighterAction.ATTACK -> {
                val p = computeMovePhase(pose)
                activeTipHighlight = pose.isActiveAttack
                when (pose.activeMoveSlot) {
                    MoveSlot.LP -> {
                        torsoTilt = 0.12f + p * 0.20f
                        frontHandX = 0.26f + p * 0.98f
                        frontHandY = 1.46f + p * 0.06f
                        backHandX = 0.08f - p * 0.10f
                    }
                    MoveSlot.RP -> {
                        torsoTilt = 0.08f + p * 0.28f
                        backHandX = 0.08f + p * 1.02f
                        backHandY = 1.18f + p * 0.26f
                        frontHandX = 0.14f - p * 0.20f
                    }
                    MoveSlot.LAUNCHER -> {
                        pelvisY -= (1f - max0(p)) * 0.18f
                        torsoTilt = 0.04f + p * 0.22f
                        backHandX = 0.10f + p * 0.92f
                        backHandY = 0.88f + p * 0.94f
                        frontFootX = 0.42f + p * 0.14f
                    }
                    MoveSlot.LK, MoveSlot.SWEEP -> {
                        pelvisY = 0.54f * legLen * h
                        torsoTilt = 0.34f - p * 0.28f
                        frontFootX = 0.20f + p * 1.24f
                        frontFootY = 0.08f + p * 0.18f
                        backFootX = -0.34f
                    }
                    MoveSlot.RK, MoveSlot.HOP_KICK -> {
                        pelvisY += max0(p) * (if (pose.activeMoveSlot == MoveSlot.HOP_KICK) 0.26f else 0.14f)
                        torsoTilt = -0.10f - p * 0.38f
                        backFootX = -0.18f + p * 1.38f
                        backFootY = 0.12f + p * 1.14f
                        frontHandX = 0.10f - p * 0.30f
                    }
                    MoveSlot.HOMING -> {
                        torsoTilt = -0.05f - p * 0.25f
                        backFootX = -0.10f + p * 1.44f
                        backFootY = 0.20f + p * 0.96f
                        frontHandX = 0.42f - p * 0.58f
                    }
                    MoveSlot.POWER_CRUSH -> {
                        torsoTilt = 0.38f * max0(p)
                        pelvisY -= 0.08f
                        frontHandX = 0.32f + p * 0.86f
                        frontHandY = 1.22f
                        backHandX = 0.36f + p * 0.72f
                        backHandY = 1.28f
                    }
                    MoveSlot.RAGE_ART -> {
                        val pulse = sin(pose.actionFrame * 1.1f) * 0.25f
                        torsoTilt = 0.28f + pulse * 0.18f
                        frontHandX = 0.32f + max0(p) * 1.18f + pulse * 0.20f
                        frontHandY = 1.36f + pulse * 0.18f
                        backHandX = 0.24f + max0(p) * 0.96f - pulse * 0.20f
                        backHandY = 1.24f - pulse * 0.15f
                        backFootX = -0.22f + max0(p) * 0.38f
                    }
                    MoveSlot.THROW -> {
                        frontHandX = 0.25f + p * 0.92f
                        frontHandY = 1.32f
                        backHandX = 0.22f + p * 0.86f
                        backHandY = 1.26f
                    }
                    null -> Unit
                }
            }
            FighterAction.HITSTUN_HIGH -> {
                torsoTilt = -0.34f; pelvisY -= 0.04f
                frontHandX = -0.08f; frontHandY = 1.48f
            }
            FighterAction.HITSTUN_MID -> {
                torsoTilt = 0.44f; pelvisY -= 0.14f
                frontHandX = 0.22f; frontHandY = 1.02f
            }
            FighterAction.HITSTUN_LOW -> {
                torsoTilt = 0.22f; pelvisY -= 0.24f
            }
            FighterAction.CH_CRUMPLE -> {
                val slump = (pose.actionFrame / 42f).coerceIn(0f, 1f)
                pelvisY = (0.94f - slump * 0.56f) * legLen * h
                torsoTilt = 0.35f + slump * 0.42f
            }
            FighterAction.WALL_SPLAT -> {
                torsoTilt = -0.18f; pelvisY += 0.10f
                frontHandX = 0.18f; frontHandY = 1.66f
                backHandX = -0.18f; backHandY = 1.62f
            }
            FighterAction.BLOCKSTUN -> {
                torsoTilt = -0.20f; pelvisY -= 0.06f
                frontHandX = 0.22f; frontHandY = 1.50f
                backHandX = 0.34f; backHandY = 1.42f
            }
            FighterAction.AIR_HIT, FighterAction.WAKEUP_ROLL -> {
                rootRoll = pose.actionFrame * 0.24f
                torsoTilt = -0.28f
            }
            FighterAction.KNOCKDOWN, FighterAction.DEFEAT -> {
                pelvisY = 0.18f; rootRoll = -1.46f
            }
            FighterAction.VICTORY -> {
                val wave = sin(t * 4.5f) * 0.06f
                frontHandX = 0.22f; frontHandY = 1.98f + wave
                backHandX = -0.22f; backHandY = 1.24f
            }
            else -> Unit
        }

        unpackColor(pose.skinArgb, skinBuf)
        unpackColor(pose.primaryArgb, primaryBuf)
        unpackColor(pose.secondaryArgb, secondaryBuf)
        unpackColor(pose.accentArgb, accentBuf)
        unpackColor(pose.hairArgb, hairBuf)
        unpackColor(pose.beltArgb, beltBuf)

        val ragePulse = if (pose.rageReady && !flags.silhouetteMode) (0.5f + 0.5f * sin(t * 8.0f)) * 0.85f else 0f
        val wear = (1.0f - pose.hpRatio).coerceIn(0f, 1f)

        GLES30.glUniform3f(msAccentLoc, accentBuf[0], accentBuf[1], accentBuf[2])
        GLES30.glUniform1f(msHitFlashLoc, pose.hitFlash)
        GLES30.glUniform1f(msBlockFlashLoc, pose.blockFlash)
        GLES30.glUniform1f(msArmorFlashLoc, pose.armorFlash + if (pose.isArmoredNow) 0.42f else 0f)
        GLES30.glUniform1f(msRagePulseLoc, ragePulse)
        GLES30.glUniform1f(msWearLoc, wear)

        val baseX = pose.x
        val baseY = pose.y
        val baseZ = pose.z

        val hipX = baseX
        val hipY = baseY + pelvisY
        val leanX = sin(torsoTilt) * f
        val leanY = cos(torsoTilt)
        val chestX = hipX + leanX * (0.44f * h)
        val chestY = hipY + leanY * (0.44f * h)
        val headAngle = torsoTilt + pose.headLookAngle
        val headX = chestX + sin(headAngle) * f * (0.36f * h)
        val headY = chestY + cos(headAngle) * (0.36f * h)

        val cosR = cos(rootRoll)
        val sinR = sin(rootRoll)
        fun wx(lx: Float, ly: Float): Float {
            val dx = lx * h; val dy = ly - pelvisY
            return baseX + (dx * cosR - dy * sinR) * f
        }
        fun wy(lx: Float, ly: Float): Float {
            val dx = lx * h; val dy = ly - pelvisY
            return baseY + pelvisY + (dx * sinR + dy * cosR)
        }

        val torsoChestWX = if (rootRoll != 0f) wx(leanX * 0.44f * f, pelvisY + leanY * 0.44f) else chestX
        val torsoChestWY = if (rootRoll != 0f) wy(leanX * 0.44f * f, pelvisY + leanY * 0.44f) else chestY
        val headWX = if (rootRoll != 0f) wx(leanX * 0.80f * f, pelvisY + leanY * 0.80f) else headX
        val headWY = if (rootRoll != 0f) wy(leanX * 0.80f * f, pelvisY + leanY * 0.80f) else headY

        val backZ = baseZ - 0.16f
        val frontZ = baseZ + 0.16f

        // 1. Back leg
        drawLimb2Bone(
            hipX, hipY, backZ, wx(backFootX, backFootY), wy(backFootX, backFootY), backZ,
            0.46f * legLen * h, 0.44f * legLen * h, f,
            0.125f * bulk, 0.098f * bulk, secondaryBuf, primaryBuf, 0.72f,
            activeTipHighlight && pose.activeMoveLimb == LimbType.RIGHT_LEG, accentBuf, WeaponType.NONE
        )

        // 2. Back arm
        drawLimb2Bone(
            torsoChestWX, torsoChestWY + 0.04f * h, backZ - 0.03f,
            wx(backHandX, backHandY), wy(backHandX, backHandY), backZ - 0.02f,
            0.34f * h, 0.32f * h, -f,
            0.088f * armT, 0.074f * armT, skinBuf, accentBuf, 0.72f,
            activeTipHighlight && pose.activeMoveLimb == LimbType.RIGHT_ARM, accentBuf, pose.weaponType
        )

        // 3. Verlet Cape / Scarf / Belt Ribbons
        if (flags.showVerlet) {
            if (pose.hasCape || pose.scarfLength > 0.1f) {
                drawVerletChain(pose.scarfNodes, pose.scarfCount, if (pose.hasCape) 0.11f else 0.038f * (0.4f + pose.scarfLength * 0.9f), if (pose.hasCape) secondaryBuf else accentBuf, 0.90f, baseZ - 0.04f)
            }
            if (pose.beltTailLength > 0.1f) {
                drawVerletChain(pose.beltNodes, pose.beltCount, 0.044f * (0.4f + pose.beltTailLength * 0.8f), beltBuf, 0.95f, baseZ + 0.08f)
            }
        }

        // 4. Sculpted Torso, Belt, Shoulders & Head
        drawCapsuleSegment(hipX, hipY, baseZ, torsoChestWX, torsoChestWY, baseZ, 0.21f * bulk * sh * 0.92f, primaryBuf, 0.98f)
        drawSphere(hipX, hipY - 0.02f * h, baseZ, 0.22f * bulk, 0.085f * h, 0.18f * bulk, beltBuf, 1.0f)
        drawSphere(torsoChestWX + f * 0.02f, torsoChestWY, baseZ + 0.02f, 0.23f * sh, 0.19f * h, 0.17f * bulk, secondaryBuf, 1.0f)
        drawSphere(torsoChestWX + f * 0.14f, torsoChestWY + 0.02f, baseZ + 0.10f, 0.055f, 0.055f, 0.04f, accentBuf, 1.25f)

        drawHeadAndExpressions(headWX, headWY, baseZ, f, h, pose, flags)

        // 5. Front leg
        drawLimb2Bone(
            hipX, hipY, frontZ, wx(frontFootX, frontFootY), wy(frontFootX, frontFootY), frontZ,
            0.46f * legLen * h, 0.44f * legLen * h, f,
            0.128f * bulk, 0.102f * bulk, primaryBuf, secondaryBuf, 1.0f,
            activeTipHighlight && pose.activeMoveLimb == LimbType.LEFT_LEG, accentBuf, WeaponType.NONE
        )

        // 6. Front arm & shoulder pauldron
        drawLimb2Bone(
            torsoChestWX, torsoChestWY + 0.04f * h, frontZ + 0.02f,
            wx(frontHandX, frontHandY), wy(frontHandX, frontHandY), frontZ + 0.02f,
            0.34f * h, 0.32f * h, -f,
            0.090f * armT, 0.076f * armT, skinBuf, accentBuf, 1.0f,
            activeTipHighlight && pose.activeMoveLimb == LimbType.LEFT_ARM, accentBuf, pose.weaponType
        )
        drawSphere(torsoChestWX, torsoChestWY + 0.08f * h, frontZ, 0.108f * sh, 0.088f * h, 0.095f, secondaryBuf, 1.0f)
    }

    private fun drawHeadAndExpressions(
        hx: Float, hy: Float, hz: Float, f: Float, h: Float,
        pose: FighterRenderPose, flags: RenderDebugFlags
    ) {
        // Head base
        drawSphere(hx, hy, hz, 0.145f * h, 0.165f * h, 0.145f * h, skinBuf, 1.0f)

        // Hair style variations
        when (pose.hairStyle) {
            HairStyle.SPIKED -> {
                drawSphere(hx - f * 0.02f, hy + 0.08f * h, hz, 0.155f * h, 0.105f * h, 0.155f * h, hairBuf, 1.0f)
                drawCapsuleSegment(hx - f * 0.04f, hy + 0.12f * h, hz, hx - f * 0.14f, hy + 0.25f * h, hz, 0.055f * h, hairBuf, 1.0f)
                drawCapsuleSegment(hx + f * 0.03f, hy + 0.13f * h, hz, hx + f * 0.08f, hy + 0.24f * h, hz, 0.045f * h, hairBuf, 1.0f)
            }
            HairStyle.PONYTAIL -> {
                drawSphere(hx - f * 0.02f, hy + 0.08f * h, hz, 0.152f * h, 0.10f * h, 0.15f * h, hairBuf, 1.0f)
                if (flags.showVerlet) drawVerletChain(pose.hairNodes, pose.hairCount, 0.044f * h, hairBuf, 1.0f, hz)
            }
            HairStyle.SWEPT -> {
                drawCapsuleSegment(hx + f * 0.05f, hy + 0.11f * h, hz, hx - f * 0.18f, hy + 0.14f * h, hz, 0.088f * h, hairBuf, 1.0f)
            }
            HairStyle.MOHAWK -> {
                drawCapsuleSegment(hx - f * 0.08f, hy + 0.14f * h, hz, hx + f * 0.08f, hy + 0.22f * h, hz, 0.068f * h, hairBuf, 1.0f)
            }
            HairStyle.BRAIDS -> {
                drawSphere(hx - f * 0.02f, hy + 0.08f * h, hz, 0.154f * h, 0.10f * h, 0.15f * h, hairBuf, 1.0f)
                if (flags.showVerlet) drawVerletChain(pose.hairNodes, pose.hairCount, 0.036f * h, hairBuf, 0.96f, hz + 0.04f)
            }
            HairStyle.BALD -> Unit
        }

        // Visor / Mask / Crown / Headband
        when (pose.visorStyle) {
            VisorStyle.HEADBAND -> drawSphere(hx, hy + 0.052f * h, hz + 0.01f, 0.158f * h, 0.030f * h, 0.155f * h, accentBuf, 1.15f)
            VisorStyle.MASK -> drawSphere(hx + f * 0.05f, hy - 0.045f * h, hz + 0.02f, 0.135f * h, 0.082f * h, 0.145f * h, primaryBuf, 1.0f)
            VisorStyle.VISOR -> drawSphere(hx + f * 0.09f, hy + 0.026f * h, hz + 0.02f, 0.088f * h, 0.034f * h, 0.135f * h, accentBuf, 1.45f)
            VisorStyle.CROWN -> {
                drawSphere(hx, hy + 0.095f * h, hz, 0.16f * h, 0.042f * h, 0.155f * h, goldBuf, 1.2f)
                drawCapsuleSegment(hx + f * 0.04f, hy + 0.12f * h, hz, hx + f * 0.06f, hy + 0.25f * h, hz, 0.032f * h, goldBuf, 1.25f)
            }
            VisorStyle.SCAR -> drawCapsuleSegment(hx + f * 0.11f, hy + 0.05f * h, hz + 0.09f, hx + f * 0.10f, hy - 0.04f * h, hz + 0.09f, 0.014f, accentBuf, 1.0f)
            VisorStyle.NONE -> Unit
        }

        // Procedural Facial Expressions (skipped when wearing full visor or silhouette mode)
        if (!flags.silhouetteMode && pose.visorStyle != VisorStyle.VISOR) {
            val eyeColor = if (pose.rageReady) goldBuf else whiteEyeBuf
            val eyeY = hy + 0.02f * h
            val eyeX = hx + f * 0.128f * h
            val eyeH = when (pose.facialMood) {
                FacialMood.FIERCE -> 0.016f * h
                FacialMood.WINCING -> 0.010f * h
                else -> 0.020f * h
            }
            drawSphereNoOutline(eyeX, eyeY, hz + 0.048f, 0.024f * h, eyeH, 0.018f, eyeColor, 1.1f)
            drawSphereNoOutline(eyeX + f * 0.014f, eyeY, hz + 0.054f, 0.010f * h, eyeH * 0.8f, 0.014f, darkEyeBuf, 1.0f)
            // Dynamic brow tilt
            val browAngle = when (pose.facialMood) {
                FacialMood.FIERCE -> -0.02f * h
                FacialMood.WINCING -> 0.025f * h
                else -> -0.008f * h
            }
            drawCapsuleSegment(eyeX - f * 0.03f, eyeY + 0.036f * h, hz + 0.05f, eyeX + f * 0.03f, eyeY + 0.036f * h + browAngle, hz + 0.05f, 0.012f * h, hairBuf, 1.0f)
        }

        if (!flags.silhouetteMode && pose.visorStyle != VisorStyle.MASK) {
            val mouthY = hy - 0.068f * h
            val mouthX = hx + f * 0.122f * h
            val mouthOpen = when (pose.facialMood) {
                FacialMood.FIERCE, FacialMood.WINCING -> 0.028f * h
                FacialMood.EXHAUSTED -> 0.018f * h
                else -> 0.010f * h
            }
            drawSphereNoOutline(mouthX, mouthY, hz + 0.040f, 0.026f * h, mouthOpen, 0.018f, darkEyeBuf, 1.0f)
        }
    }

    private fun drawVerletChain(
        nodes: Array<com.example.model.ClothNodeRender>,
        count: Int,
        radius: Float,
        color: FloatArray,
        depthTint: Float,
        zBias: Float
    ) {
        if (count < 2) return
        for (i in 0 until count - 1) {
            val taper = 1f - (i.toFloat() / count.toFloat()) * 0.55f
            drawCapsuleSegment(
                nodes[i].x, nodes[i].y, zBias + (nodes[i].z * 0.25f),
                nodes[i + 1].x, nodes[i + 1].y, zBias + (nodes[i + 1].z * 0.25f),
                radius * taper, color, depthTint
            )
        }
    }

    private fun drawLimb2Bone(
        rootX: Float, rootY: Float, rootZ: Float,
        targetX: Float, targetY: Float, targetZ: Float,
        len1: Float, len2: Float, bendDir: Float,
        r1: Float, r2: Float,
        limbColor: FloatArray, tipColor: FloatArray,
        depthTint: Float, highlightTip: Boolean, accent: FloatArray,
        weapon: WeaponType
    ) {
        val dx = targetX - rootX
        val dy = targetY - rootY
        val rawDist = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val maxReach = (len1 + len2) * 0.985f
        val minReach = abs(len1 - len2) + 0.02f
        val d = rawDist.coerceIn(minReach, maxReach)

        val dirX = dx / rawDist
        val dirY = dy / rawDist
        val cx = rootX + dirX * d
        val cy = rootY + dirY * d

        val cosA = ((len1 * len1 + d * d - len2 * len2) / (2f * len1 * d)).coerceIn(-1f, 1f)
        val sinA = sqrt((1f - cosA * cosA).coerceAtLeast(0f))
        val midX = rootX + (dirX * cosA - dirY * bendDir * sinA) * len1
        val midY = rootY + (dirY * cosA + dirX * bendDir * sinA) * len1
        val midZ = (rootZ + targetZ) * 0.5f

        drawCapsuleSegment(rootX, rootY, rootZ, midX, midY, midZ, r1, limbColor, depthTint)
        drawCapsuleSegment(midX, midY, midZ, cx, cy, targetZ, r2, limbColor, depthTint)

        val tc = if (highlightTip) accent else tipColor
        val tr = if (highlightTip) r2 * 1.48f else r2 * 1.18f
        drawSphere(cx, cy, targetZ, tr, tr, tr, tc, if (highlightTip) 1.55f else depthTint)

        // Optional weapon props anchored to wrist/hand
        when (weapon) {
            WeaponType.GAUNTLETS -> drawSphere(cx, cy, targetZ, r2 * 1.38f, r2 * 1.24f, r2 * 1.38f, secondaryBuf, depthTint * 1.05f)
            WeaponType.TONFA -> drawCapsuleSegment(midX, midY, targetZ + 0.04f, cx + dirX * 0.24f, cy + dirY * 0.24f, targetZ + 0.04f, 0.028f, cyanBuf, 1.3f)
            WeaponType.ENERGY_BLADE -> drawCapsuleSegment(cx, cy, targetZ + 0.03f, cx + dirX * 0.48f, cy + dirY * 0.48f, targetZ + 0.03f, 0.022f, accent, 1.65f)
            WeaponType.CHAINS -> drawCapsuleSegment(midX, midY, targetZ + 0.04f, cx + dirX * 0.16f, cy - 0.16f, targetZ + 0.04f, 0.026f, goldBuf, 1.15f)
            WeaponType.NONE -> Unit
        }
    }

    private fun computeMovePhase(pose: FighterRenderPose): Float {
        val f = pose.actionFrame.toFloat()
        val s = pose.activeMoveStartup.toFloat().coerceAtLeast(1f)
        val a = pose.activeMoveActive.toFloat().coerceAtLeast(1f)
        val r = pose.activeMoveRecovery.toFloat().coerceAtLeast(1f)
        return when {
            f < s -> -0.28f * sin((f / s) * (PI.toFloat() * 0.5f))
            f < s + a -> 1.14f
            else -> {
                val u = ((f - s - a) / r).coerceIn(0f, 1f)
                1.0f - (u * u * (3f - 2f * u))
            }
        }
    }

    private fun drawCapsuleSegment(
        x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float,
        radius: Float, color: FloatArray, depthTint: Float
    ) {
        val mx = (x1 + x2) * 0.5f
        val my = (y1 + y2) * 0.5f
        val mz = (z1 + z2) * 0.5f
        val dx = x2 - x1; val dy = y2 - y1
        val len = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        val angleDeg = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, mx, my, mz)
        Matrix.rotateM(modelMatrix, 0, angleDeg, 0f, 0f, 1f)
        Matrix.scaleM(modelMatrix, 0, len * 0.55f + radius * 0.5f, radius, radius)
        drawMeshPass(color, depthTint)
    }

    private fun drawSphere(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, color: FloatArray, depthTint: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        drawMeshPass(color, depthTint)
    }

    private fun drawSphereNoOutline(x: Float, y: Float, z: Float, sx: Float, sy: Float, sz: Float, color: FloatArray, depthTint: Float) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.scaleM(modelMatrix, 0, sx, sy, sz)
        GLES30.glUniformMatrix4fv(msModelLoc, 1, false, modelMatrix, 0)
        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glUniform1i(msIsOutlineLoc, 0)
        GLES30.glUniform1f(msOutlineExpLoc, 0.0f)
        GLES30.glUniform3f(msColorLoc, color[0], color[1], color[2])
        GLES30.glUniform1f(msDepthTintLoc, depthTint)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, sphereIndexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    private fun drawMeshPass(color: FloatArray, depthTint: Float) {
        GLES30.glUniformMatrix4fv(msModelLoc, 1, false, modelMatrix, 0)
        GLES30.glCullFace(GLES30.GL_FRONT)
        GLES30.glUniform1i(msIsOutlineLoc, 1)
        GLES30.glUniform1f(msOutlineExpLoc, 0.075f)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, sphereIndexCount, GLES30.GL_UNSIGNED_SHORT, 0)

        GLES30.glCullFace(GLES30.GL_BACK)
        GLES30.glUniform1i(msIsOutlineLoc, 0)
        GLES30.glUniform1f(msOutlineExpLoc, 0.0f)
        GLES30.glUniform3f(msColorLoc, color[0], color[1], color[2])
        GLES30.glUniform1f(msDepthTintLoc, depthTint)
        GLES30.glDrawElements(GLES30.GL_TRIANGLES, sphereIndexCount, GLES30.GL_UNSIGNED_SHORT, 0)
    }

    private fun drawVfx(st: com.example.data.StageVisuals, flags: RenderDebugFlags, dt: Float) {
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE)
        GLES30.glDepthMask(false)
        GLES30.glUseProgram(vfxProgram)
        GLES30.glUniformMatrix4fv(vxViewProjLoc, 1, false, viewProjMatrix, 0)
        GLES30.glBindVertexArray(quadVao)

        // Stage weather particles
        updateAndDrawWeather(st, dt)

        // Motion arc ribbons
        if (flags.showRibbons) {
            GLES30.glUniform1i(vxModeLoc, 0)
            for (rp in snapshot.ribbons) {
                if (!rp.active) continue
                val a = (rp.life / rp.maxLife).coerceIn(0f, 1f)
                GLES30.glUniform3f(vxCenterLoc, rp.x, rp.y, rp.z)
                GLES30.glUniform2f(vxScaleLoc, rp.size * 1.3f, rp.size * 0.9f)
                GLES30.glUniform4f(vxColorLoc, rp.r, rp.g, rp.b, a * 0.78f)
                GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
            }
        }

        // Impact shockwave ring
        if (snapshot.impactRingActive) {
            val p = snapshot.impactRingProgress
            GLES30.glUniform1i(vxModeLoc, 1)
            GLES30.glUniform3f(vxCenterLoc, snapshot.impactRingX, snapshot.impactRingY, 0.35f)
            val s = 0.20f + p * 0.98f
            GLES30.glUniform2f(vxScaleLoc, s, s)
            GLES30.glUniform4f(vxColorLoc, snapshot.impactRingR, snapshot.impactRingG, snapshot.impactRingB, (1f - p) * 0.95f)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        }

        // Hit sparks
        GLES30.glUniform1i(vxModeLoc, 0)
        for (spark in snapshot.sparks) {
            if (!spark.active) continue
            val s = spark.size * (0.6f + spark.alpha * 0.75f)
            GLES30.glUniform3f(vxCenterLoc, spark.x, spark.y, spark.z)
            GLES30.glUniform2f(vxScaleLoc, s * 1.35f, s)
            GLES30.glUniform4f(vxColorLoc, spark.r, spark.g, spark.b, spark.alpha)
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        }

        GLES30.glBindVertexArray(0)
        GLES30.glDepthMask(true)
        GLES30.glDisable(GLES30.GL_BLEND)
    }

    private fun updateAndDrawWeather(st: com.example.data.StageVisuals, dt: Float) {
        val count = when (debugFlags.quality) {
            GraphicsQuality.LOW -> 14
            GraphicsQuality.MEDIUM -> 28
            GraphicsQuality.HIGH -> weatherParticles.size
        }
        GLES30.glUniform1i(vxModeLoc, if (st.weatherMode == 0) 2 else 0)
        for (i in 0 until count) {
            val wp = weatherParticles[i]
            when (st.weatherMode) {
                0 -> { // Rain
                    wp.x -= dt * 1.2f; wp.y -= dt * 6.8f
                    if (wp.y < 0f) { wp.y = 4.5f; wp.x = (random.nextFloat() * 12f - 6f) }
                    GLES30.glUniform3f(vxCenterLoc, wp.x + snapshot.camX * 0.4f, wp.y, wp.z)
                    GLES30.glUniform2f(vxScaleLoc, 0.012f, 0.19f)
                    GLES30.glUniform4f(vxColorLoc, 0.55f, 0.85f, 1.0f, 0.34f)
                }
                1 -> { // Cherry petals
                    wp.x -= dt * (0.9f + sin(snapshot.elapsedTime + wp.phase) * 0.4f)
                    wp.y -= dt * 0.65f
                    if (wp.y < 0f) { wp.y = 4.2f; wp.x = random.nextFloat() * 12f - 4f }
                    GLES30.glUniform3f(vxCenterLoc, wp.x, wp.y, wp.z)
                    GLES30.glUniform2f(vxScaleLoc, 0.06f, 0.04f)
                    GLES30.glUniform4f(vxColorLoc, 1.0f, 0.62f, 0.72f, 0.65f)
                }
                2 -> { // Rising embers
                    wp.x += dt * sin(snapshot.elapsedTime * 2f + wp.phase) * 0.45f
                    wp.y += dt * 1.45f
                    if (wp.y > 4.4f) { wp.y = 0.05f; wp.x = random.nextFloat() * 11f - 5.5f }
                    GLES30.glUniform3f(vxCenterLoc, wp.x, wp.y, wp.z)
                    GLES30.glUniform2f(vxScaleLoc, 0.055f, 0.055f)
                    GLES30.glUniform4f(vxColorLoc, 1.0f, 0.48f, 0.12f, 0.72f)
                }
                else -> { // Desert sand
                    wp.x -= dt * 3.8f
                    wp.y += dt * sin(snapshot.elapsedTime + wp.phase) * 0.3f
                    if (wp.x < -6f) { wp.x = 6f; wp.y = random.nextFloat() * 3.8f }
                    GLES30.glUniform3f(vxCenterLoc, wp.x, wp.y, wp.z)
                    GLES30.glUniform2f(vxScaleLoc, 0.08f, 0.025f)
                    GLES30.glUniform4f(vxColorLoc, 0.94f, 0.76f, 0.44f, 0.40f)
                }
            }
            GLES30.glDrawArrays(GLES30.GL_TRIANGLE_STRIP, 0, 4)
        }
    }

    private fun drawDebugOverlays(flags: RenderDebugFlags) {
        if (debugProgram == 0) {
            debugProgram = ForgeShaders.linkProgram(ForgeShaders.DEBUG_VERTEX, ForgeShaders.DEBUG_FRAGMENT)
            if (debugProgram == 0) return
            dbViewProjLoc = GLES30.glGetUniformLocation(debugProgram, "uViewProj")
            dbColorLoc = GLES30.glGetUniformLocation(debugProgram, "uColor")
            createDebugBuffer()
        }
        GLES30.glDisable(GLES30.GL_DEPTH_TEST)
        GLES30.glUseProgram(debugProgram)
        GLES30.glUniformMatrix4fv(dbViewProjLoc, 1, false, viewProjMatrix, 0)
        GLES30.glBindVertexArray(debugVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, debugVbo)

        drawFighterDebug(snapshot.p1, flags)
        if (!snapshot.labSingleFighter) drawFighterDebug(snapshot.p2, flags)

        GLES30.glBindVertexArray(0)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
    }

    private fun drawFighterDebug(p: FighterRenderPose, flags: RenderDebugFlags) {
        if (flags.showCapsules) {
            val h = p.height
            val halfW = 0.38f * p.torsoBulk
            val top = p.y + (if (p.isHighCrushing) 1.12f else 1.85f) * h
            val bottom = p.y + (if (p.isLowCrushing) 0.52f else 0f)
            // Hurtbox (Cyan), Armor (Green), Parry (Purple)
            when {
                p.isParryingNow -> drawRectBox(p.x - halfW, bottom, p.x + halfW, top, p.z + 0.3f, 0.78f, 0.25f, 1f, 0.95f)
                p.isArmoredNow -> drawRectBox(p.x - halfW, bottom, p.x + halfW, top, p.z + 0.3f, 0.18f, 0.98f, 0.42f, 0.95f)
                else -> drawRectBox(p.x - halfW, bottom, p.x + halfW, top, p.z + 0.3f, 0.18f, 0.90f, 1f, 0.85f)
            }
            // Pushbox (Yellow)
            drawRectBox(p.x - 0.39f, p.y, p.x + 0.39f, p.y + 0.9f, p.z + 0.25f, 1f, 0.85f, 0.16f, 0.65f)
            // Active Hitbox (Red) / Homing (Gold)
            if (p.isActiveAttack) {
                if (p.isHomingNow) {
                    drawRectBox(p.activeHitMinX, p.activeHitMinY, p.activeHitMaxX, p.activeHitMaxY, p.z + 0.36f, 1f, 0.82f, 0.10f, 0.98f)
                } else {
                    drawRectBox(p.activeHitMinX, p.activeHitMinY, p.activeHitMaxX, p.activeHitMaxY, p.z + 0.36f, 1f, 0.20f, 0.20f, 0.98f)
                }
            }
        }
        if (flags.showSkeleton) {
            val h = p.height
            val hipY = p.y + 0.94f * p.legLength * h
            drawLine(p.x, hipY, p.z + 0.35f, p.x, hipY + 0.46f * h, p.z + 0.35f, 1f, 1f, 0.25f)
            drawLine(p.x, hipY + 0.46f * h, p.z + 0.35f, p.x, hipY + 0.80f * h, p.z + 0.35f, 1f, 1f, 0.25f)
            drawLine(p.x, hipY, p.z + 0.35f, p.plantedLeadFootX, 0.05f, p.z + 0.35f, 0.2f, 1f, 0.6f)
            drawLine(p.x, hipY, p.z + 0.35f, p.plantedBackFootX, 0.05f, p.z + 0.35f, 0.2f, 1f, 0.6f)
        }
        if (flags.showIkTargets) {
            drawRectBox(p.plantedLeadFootX - 0.08f, 0f, p.plantedLeadFootX + 0.08f, 0.14f, p.z + 0.35f, 0.2f, 1f, 0.4f, 0.95f)
            drawRectBox(p.plantedBackFootX - 0.08f, 0f, p.plantedBackFootX + 0.08f, 0.14f, p.z + 0.35f, 0.2f, 1f, 0.4f, 0.95f)
            drawRectBox(p.activeTipX - 0.08f, p.activeTipY - 0.08f, p.activeTipX + 0.08f, p.activeTipY + 0.08f, p.z + 0.35f, 1f, 0.4f, 0.15f, 0.95f)
        }
    }

    private fun drawRectBox(x0: Float, y0: Float, x1: Float, y1: Float, z: Float, r: Float, g: Float, b: Float, a: Float) {
        val v = debugLineVerts
        v[0] = x0; v[1] = y0; v[2] = z; v[3] = x1; v[4] = y0; v[5] = z
        v[6] = x1; v[7] = y0; v[8] = z; v[9] = x1; v[10] = y1; v[11] = z
        v[12] = x1; v[13] = y1; v[14] = z; v[15] = x0; v[16] = y1; v[17] = z
        v[18] = x0; v[19] = y1; v[20] = z; v[21] = x0; v[22] = y0; v[23] = z
        debugLineBuf.clear(); debugLineBuf.put(v, 0, 24); debugLineBuf.position(0)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, 24 * 4, debugLineBuf)
        GLES30.glUniform4f(dbColorLoc, r, g, b, a)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, 8)
    }

    private fun drawLine(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, r: Float, g: Float, b: Float) {
        val v = debugLineVerts
        v[0] = x0; v[1] = y0; v[2] = z0; v[3] = x1; v[4] = y1; v[5] = z1
        debugLineBuf.clear(); debugLineBuf.put(v, 0, 6); debugLineBuf.position(0)
        GLES30.glBufferSubData(GLES30.GL_ARRAY_BUFFER, 0, 6 * 4, debugLineBuf)
        GLES30.glUniform4f(dbColorLoc, r, g, b, 0.95f)
        GLES30.glDrawArrays(GLES30.GL_LINES, 0, 2)
    }

    private fun initWeather() {
        for (wp in weatherParticles) {
            wp.x = random.nextFloat() * 12f - 6f
            wp.y = random.nextFloat() * 4.5f
            wp.z = random.nextFloat() * 2.4f - 1.4f
            wp.phase = random.nextFloat() * 6.28f
        }
    }

    private fun unpackColor(argb: Long, out: FloatArray): FloatArray {
        out[0] = ((argb shr 16) and 0xFF) / 255f
        out[1] = ((argb shr 8) and 0xFF) / 255f
        out[2] = (argb and 0xFF) / 255f
        return out
    }

    private fun max0(v: Float): Float = if (v > 0f) v else 0f

    private fun cacheUniforms() {
        bdTimeLoc = GLES30.glGetUniformLocation(backdropProgram, "uTime")
        bdCamXLoc = GLES30.glGetUniformLocation(backdropProgram, "uCamX")
        bdZenithLoc = GLES30.glGetUniformLocation(backdropProgram, "uZenith")
        bdMidLoc = GLES30.glGetUniformLocation(backdropProgram, "uMidSky")
        bdHorLoc = GLES30.glGetUniformLocation(backdropProgram, "uHorizon")
        bdPriLoc = GLES30.glGetUniformLocation(backdropProgram, "uPrimaryLight")
        bdSecLoc = GLES30.glGetUniformLocation(backdropProgram, "uSecondaryLight")
        bdThemeLoc = GLES30.glGetUniformLocation(backdropProgram, "uStageTheme")
        bdRageDimLoc = GLES30.glGetUniformLocation(backdropProgram, "uRageDim")
        bdSilLoc = GLES30.glGetUniformLocation(backdropProgram, "uSilhouetteMode")

        flViewProjLoc = GLES30.glGetUniformLocation(floorProgram, "uViewProj")
        flTimeLoc = GLES30.glGetUniformLocation(floorProgram, "uTime")
        flP1XZLoc = GLES30.glGetUniformLocation(floorProgram, "uP1XZ")
        flP2XZLoc = GLES30.glGetUniformLocation(floorProgram, "uP2XZ")
        flP1AccLoc = GLES30.glGetUniformLocation(floorProgram, "uP1Accent")
        flP2AccLoc = GLES30.glGetUniformLocation(floorProgram, "uP2Accent")
        flBaseLoc = GLES30.glGetUniformLocation(floorProgram, "uFloorBase")
        flGridLoc = GLES30.glGetUniformLocation(floorProgram, "uGridColor")
        flPriLoc = GLES30.glGetUniformLocation(floorProgram, "uPrimaryLight")
        flHalfWLoc = GLES30.glGetUniformLocation(floorProgram, "uStageHalfWidth")
        flWallLLoc = GLES30.glGetUniformLocation(floorProgram, "uWallFlashL")
        flWallRLoc = GLES30.glGetUniformLocation(floorProgram, "uWallFlashR")
        flRageDimLoc = GLES30.glGetUniformLocation(floorProgram, "uRageDim")
        flSilLoc = GLES30.glGetUniformLocation(floorProgram, "uSilhouetteMode")

        msViewProjLoc = GLES30.glGetUniformLocation(meshProgram, "uViewProj")
        msModelLoc = GLES30.glGetUniformLocation(meshProgram, "uModel")
        msOutlineExpLoc = GLES30.glGetUniformLocation(meshProgram, "uOutlineExpand")
        msColorLoc = GLES30.glGetUniformLocation(meshProgram, "uColor")
        msAccentLoc = GLES30.glGetUniformLocation(meshProgram, "uAccent")
        msCamPosLoc = GLES30.glGetUniformLocation(meshProgram, "uCamPos")
        msStagePriLoc = GLES30.glGetUniformLocation(meshProgram, "uStagePrimary")
        msStageSecLoc = GLES30.glGetUniformLocation(meshProgram, "uStageSecondary")
        msHitFlashLoc = GLES30.glGetUniformLocation(meshProgram, "uHitFlash")
        msBlockFlashLoc = GLES30.glGetUniformLocation(meshProgram, "uBlockFlash")
        msArmorFlashLoc = GLES30.glGetUniformLocation(meshProgram, "uArmorFlash")
        msRagePulseLoc = GLES30.glGetUniformLocation(meshProgram, "uRagePulse")
        msWearLoc = GLES30.glGetUniformLocation(meshProgram, "uBattleWear")
        msDepthTintLoc = GLES30.glGetUniformLocation(meshProgram, "uDepthTint")
        msAlphaLoc = GLES30.glGetUniformLocation(meshProgram, "uAlpha")
        msIsOutlineLoc = GLES30.glGetUniformLocation(meshProgram, "uIsOutline")
        msSilLoc = GLES30.glGetUniformLocation(meshProgram, "uSilhouetteMode")

        vxViewProjLoc = GLES30.glGetUniformLocation(vfxProgram, "uViewProj")
        vxCenterLoc = GLES30.glGetUniformLocation(vfxProgram, "uCenter")
        vxScaleLoc = GLES30.glGetUniformLocation(vfxProgram, "uScale")
        vxColorLoc = GLES30.glGetUniformLocation(vfxProgram, "uColor")
        vxModeLoc = GLES30.glGetUniformLocation(vfxProgram, "uMode")
    }

    private fun createQuadMesh() {
        val verts = floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
        val vaoArr = IntArray(1); val vboArr = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoArr, 0); GLES30.glGenBuffers(1, vboArr, 0)
        quadVao = vaoArr[0]
        GLES30.glBindVertexArray(quadVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboArr[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, floatBuffer(verts), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 2, GLES30.GL_FLOAT, false, 8, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun createFloorMesh() {
        val verts = floatArrayOf(-10f, 0f, -4.5f, -10f, 0f, 4.0f, 10f, 0f, -4.5f, 10f, 0f, 4.0f)
        val vaoArr = IntArray(1); val vboArr = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoArr, 0); GLES30.glGenBuffers(1, vboArr, 0)
        floorVao = vaoArr[0]
        GLES30.glBindVertexArray(floorVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboArr[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, verts.size * 4, floatBuffer(verts), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun createDebugBuffer() {
        val vaoArr = IntArray(1); val vboArr = IntArray(1)
        GLES30.glGenVertexArrays(1, vaoArr, 0); GLES30.glGenBuffers(1, vboArr, 0)
        debugVao = vaoArr[0]; debugVbo = vboArr[0]
        GLES30.glBindVertexArray(debugVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, debugVbo)
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, 24 * 4, null, GLES30.GL_DYNAMIC_DRAW)
        GLES30.glEnableVertexAttribArray(0)
        GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 12, 0)
        GLES30.glBindVertexArray(0)
    }

    private fun createUnitSphereMesh(latBands: Int, lonBands: Int) {
        val vd = ArrayList<Float>()
        val idx = ArrayList<Short>()
        for (lat in 0..latBands) {
            val theta = lat * PI / latBands
            val st = sin(theta).toFloat(); val ct = cos(theta).toFloat()
            for (lon in 0..lonBands) {
                val phi = lon * 2.0 * PI / lonBands
                val x = cos(phi).toFloat() * st; val y = ct; val z = sin(phi).toFloat() * st
                vd.add(x); vd.add(y); vd.add(z); vd.add(x); vd.add(y); vd.add(z)
            }
        }
        for (lat in 0 until latBands) {
            for (lon in 0 until lonBands) {
                val f = (lat * (lonBands + 1) + lon).toShort()
                val s = (f + lonBands + 1).toShort()
                idx.add(f); idx.add(s); idx.add((f + 1).toShort())
                idx.add(s); idx.add((s + 1).toShort()); idx.add((f + 1).toShort())
            }
        }
        sphereIndexCount = idx.size
        val va = vd.toFloatArray(); val ia = idx.toShortArray()
        val vaoArr = IntArray(1); val vboArr = IntArray(2)
        GLES30.glGenVertexArrays(1, vaoArr, 0); GLES30.glGenBuffers(2, vboArr, 0)
        sphereVao = vaoArr[0]
        GLES30.glBindVertexArray(sphereVao)
        GLES30.glBindBuffer(GLES30.GL_ARRAY_BUFFER, vboArr[0])
        GLES30.glBufferData(GLES30.GL_ARRAY_BUFFER, va.size * 4, floatBuffer(va), GLES30.GL_STATIC_DRAW)
        GLES30.glEnableVertexAttribArray(0); GLES30.glVertexAttribPointer(0, 3, GLES30.GL_FLOAT, false, 24, 0)
        GLES30.glEnableVertexAttribArray(1); GLES30.glVertexAttribPointer(1, 3, GLES30.GL_FLOAT, false, 24, 12)
        GLES30.glBindBuffer(GLES30.GL_ELEMENT_ARRAY_BUFFER, vboArr[1])
        GLES30.glBufferData(GLES30.GL_ELEMENT_ARRAY_BUFFER, ia.size * 2, shortBuffer(ia), GLES30.GL_STATIC_DRAW)
        GLES30.glBindVertexArray(0)
    }

    private fun floatBuffer(data: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(data.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
            put(data); position(0)
        }

    private fun shortBuffer(data: ShortArray): ShortBuffer =
        ByteBuffer.allocateDirect(data.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply {
            put(data); position(0)
        }
}
