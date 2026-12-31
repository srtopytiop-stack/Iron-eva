package com.example.engine

import com.example.model.ClothNodeRender
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Fast, allocation-free Verlet integration cloth/hair/scarf chain solver.
 * Couples to bone anchor position, fighter velocity, torso capsule collision,
 * stage wind gusts, and transient radial combat shockwaves.
 */
class VerletChain(val nodeCount: Int, val segmentLength: Float) {
    val x = FloatArray(nodeCount)
    val y = FloatArray(nodeCount)
    val z = FloatArray(nodeCount)
    private val oldX = FloatArray(nodeCount)
    private val oldY = FloatArray(nodeCount)
    private val oldZ = FloatArray(nodeCount)

    fun reset(anchorX: Float, anchorY: Float, anchorZ: Float, facing: Float) {
        for (i in 0 until nodeCount) {
            val px = anchorX - facing * (i * segmentLength * 0.85f)
            val py = anchorY - (i * segmentLength * 0.25f)
            x[i] = px; oldX[i] = px
            y[i] = py; oldY[i] = py
            z[i] = anchorZ; oldZ[i] = anchorZ
        }
    }

    fun applyShockwave(originX: Float, originY: Float, strength: Float) {
        for (i in 1 until nodeCount) {
            val dx = x[i] - originX
            val dy = y[i] - originY
            val dist = sqrt(dx * dx + dy * dy).coerceAtLeast(0.12f)
            val push = (strength / (dist + 0.5f)).coerceAtMost(0.24f)
            oldX[i] -= (dx / dist) * push
            oldY[i] -= (dy / dist) * push
        }
    }

    fun step(
        anchorX: Float,
        anchorY: Float,
        anchorZ: Float,
        bodyCenterX: Float,
        bodyCenterY: Float,
        bodyRadius: Float,
        facing: Float,
        windStrength: Float,
        time: Float,
        iterations: Int,
        gravity: Float = -0.011f,
        damping: Float = 0.88f
    ) {
        if (nodeCount <= 1) return

        // Pin node 0 directly to live parent bone anchor
        x[0] = anchorX; oldX[0] = anchorX
        y[0] = anchorY; oldY[0] = anchorY
        z[0] = anchorZ; oldZ[0] = anchorZ

        // Integrate free nodes
        for (i in 1 until nodeCount) {
            val vx = (x[i] - oldX[i]) * damping
            val vy = (y[i] - oldY[i]) * damping
            val vz = (z[i] - oldZ[i]) * damping

            oldX[i] = x[i]
            oldY[i] = y[i]
            oldZ[i] = z[i]

            val gust = sin(time * 4.2f + i * 0.9f + anchorX * 1.4f) * 0.008f +
                sin(time * 9.1f + i * 1.6f) * 0.004f
            val windX = (-facing * 0.009f + gust) * windStrength
            val windZ = sin(time * 3.1f + i * 1.1f) * 0.005f * windStrength

            x[i] += vx + windX
            y[i] += vy + gravity
            z[i] += vz + windZ
        }

        // Constraint relaxation + simple torso capsule collision
        val minBodyDist = bodyRadius + 0.05f
        for (iter in 0 until iterations) {
            x[0] = anchorX; y[0] = anchorY; z[0] = anchorZ
            for (i in 0 until nodeCount - 1) {
                val dx = x[i + 1] - x[i]
                val dy = y[i + 1] - y[i]
                val dz = z[i + 1] - z[i]
                val dist = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.0001f)
                val diff = (dist - segmentLength) / dist
                if (i == 0) {
                    x[i + 1] -= dx * diff
                    y[i + 1] -= dy * diff
                    z[i + 1] -= dz * diff
                } else {
                    val half = diff * 0.5f
                    x[i] += dx * half
                    y[i] += dy * half
                    z[i] += dz * half
                    x[i + 1] -= dx * half
                    y[i + 1] -= dy * half
                    z[i + 1] -= dz * half
                }
            }

            // Keep nodes from clipping through floor or torso
            for (i in 1 until nodeCount) {
                if (y[i] < 0.06f) y[i] = 0.06f
                val bx = x[i] - bodyCenterX
                val by = y[i] - bodyCenterY
                val bd = sqrt(bx * bx + by * by)
                if (bd < minBodyDist && bd > 0.001f) {
                    val push = (minBodyDist - bd) / bd
                    x[i] += bx * push * 0.65f
                    y[i] += by * push * 0.35f
                }
            }
        }
    }

    fun copyTo(out: Array<ClothNodeRender>): Int {
        val count = nodeCount.coerceAtMost(out.size)
        for (i in 0 until count) {
            out[i].x = x[i]
            out[i].y = y[i]
            out[i].z = z[i]
        }
        return count
    }
}

class FighterVerletRig {
    val scarf = VerletChain(nodeCount = 7, segmentLength = 0.115f)
    val belt = VerletChain(nodeCount = 5, segmentLength = 0.105f)
    val hair = VerletChain(nodeCount = 5, segmentLength = 0.088f)

    fun reset(x: Float, y: Float, z: Float, height: Float, facing: Float) {
        scarf.reset(x - facing * 0.11f, y + 1.56f * height, z + 0.04f, facing)
        belt.reset(x - facing * 0.14f, y + 0.90f * height, z + 0.05f, facing)
        hair.reset(x - facing * 0.10f, y + 1.78f * height, z, facing)
    }

    fun applyShockwave(ox: Float, oy: Float, strength: Float) {
        scarf.applyShockwave(ox, oy, strength)
        belt.applyShockwave(ox, oy, strength * 0.85f)
        hair.applyShockwave(ox, oy, strength * 0.9f)
    }

    fun step(
        x: Float, y: Float, z: Float, height: Float, facing: Float,
        crouchDrop: Float, windStrength: Float, time: Float, iterations: Int
    ) {
        val bodyY = y + (1.18f - crouchDrop * 0.5f) * height
        scarf.step(
            anchorX = x - facing * 0.12f,
            anchorY = y + (1.58f - crouchDrop * 0.85f) * height,
            anchorZ = z + 0.06f,
            bodyCenterX = x, bodyCenterY = bodyY, bodyRadius = 0.24f,
            facing = facing, windStrength = windStrength, time = time, iterations = iterations
        )
        belt.step(
            anchorX = x - facing * 0.15f,
            anchorY = y + (0.90f - crouchDrop * 0.45f) * height,
            anchorZ = z + 0.07f,
            bodyCenterX = x, bodyCenterY = y + 0.72f * height, bodyRadius = 0.22f,
            facing = facing, windStrength = windStrength * 0.9f, time = time + 1.2f, iterations = iterations
        )
        hair.step(
            anchorX = x - facing * 0.10f,
            anchorY = y + (1.76f - crouchDrop * 0.90f) * height,
            anchorZ = z + 0.01f,
            bodyCenterX = x, bodyCenterY = bodyY + 0.2f, bodyRadius = 0.18f,
            facing = facing, windStrength = windStrength * 1.15f, time = time + 0.6f, iterations = iterations
        )
    }
}
