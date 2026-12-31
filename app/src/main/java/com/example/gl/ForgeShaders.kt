package com.example.gl

import android.opengl.GLES30
import android.util.Log

/**
 * AAA Custom GLSL ES 3.00 Shader Suite for Iron Fist Forge:
 * 1. Multi-stage parallax backdrop with moon/sun, silhouettes, Rage dim, & Silhouette check mode
 * 2. Reflective 3D arena deck with dual shadows, stage palettes, and wall-splat glow walls
 * 3. Sculpted dual-lit Fresnel rim-shaded fighter meshes with Rage glow, ghost alpha, & battle wear
 * 4. Additive VFX shader (hit sparks, electric crackles, shockwave rings, motion arc ribbons)
 * 5. Crisp debug line/capsule overlay shader for Training Mode & Rig Lab
 */
object ForgeShaders {
    private const val TAG = "ForgeShaders"

    const val BACKDROP_VERTEX = """#version 300 es
        layout(location = 0) in vec2 aPos;
        out vec2 vUv;
        void main() {
            vUv = aPos * 0.5 + 0.5;
            gl_Position = vec4(aPos, 0.999, 1.0);
        }
    """

    const val BACKDROP_FRAGMENT = """#version 300 es
        precision mediump float;
        in vec2 vUv;
        uniform float uTime;
        uniform float uCamX;
        uniform vec3 uZenith;
        uniform vec3 uMidSky;
        uniform vec3 uHorizon;
        uniform vec3 uPrimaryLight;
        uniform vec3 uSecondaryLight;
        uniform int uStageTheme;
        uniform float uRageDim;
        uniform int uSilhouetteMode;
        out vec4 fragColor;

        float hash(float n) {
            return fract(sin(n) * 43758.5453123);
        }

        void main() {
            if (uSilhouetteMode == 1) {
                // Classic AAA fighting-game readability check backdrop
                vec3 brightBg = mix(vec3(0.86, 0.89, 0.92), vec3(0.96, 0.97, 0.99), vUv.y);
                fragColor = vec4(brightBg, 1.0);
                return;
            }

            float y = vUv.y;
            float x = vUv.x;

            vec3 col = mix(uHorizon, uMidSky, smoothstep(0.24, 0.58, y));
            col = mix(col, uZenith, smoothstep(0.58, 1.0, y));

            // Celestial body (moon / sunset / forge core)
            vec2 orbPos = vec2(uStageTheme == 1 ? 0.52 : 0.74 - uCamX * 0.015, uStageTheme == 1 ? 0.46 : 0.78);
            float orbDist = length((vUv - orbPos) * vec2(1.6, 1.0));
            col += uPrimaryLight * exp(-orbDist * (uStageTheme == 1 ? 5.5 : 9.0)) * 0.48;
            float orbRadius = uStageTheme == 1 ? 0.14 : 0.065;
            col += mix(uPrimaryLight, vec3(1.0, 0.96, 0.88), 0.7) * smoothstep(orbRadius, orbRadius - 0.016, orbDist) * 0.72;

            // Parallax skyline / temple roofs / foundry stacks / desert ruins
            float sx = x * (uStageTheme == 3 ? 10.0 : 14.0) + uCamX * 0.30;
            float id = floor(sx);
            float h = 0.25 + hash(id * 13.7 + float(uStageTheme) * 5.0) * (uStageTheme == 1 ? 0.20 : 0.28);
            if (y < h && y > 0.18) {
                col = mix(col, uZenith * 0.65, 0.92);
                if (uStageTheme == 0 || uStageTheme == 2) {
                    float wx = fract(sx);
                    float wy = fract(y * 34.0);
                    float ws = hash(id * 41.0 + floor(y * 34.0) * 7.3);
                    if (wx > 0.22 && wx < 0.78 && wy > 0.30 && wy < 0.72 && ws > 0.80) {
                        vec3 winCol = ws > 0.91 ? uSecondaryLight : uPrimaryLight;
                        col += winCol * 0.42;
                    }
                }
            }

            // Midground architectural pillars
            float gx = x * 6.0 + uCamX * 0.72;
            float gid = floor(gx);
            float gf = fract(gx);
            if (gf > 0.43 && gf < 0.53 && y < 0.56 + hash(gid * 7.1) * 0.16) {
                col = mix(col, uZenith * 0.45, 0.88);
            }

            // Atmospheric horizon glow band
            float band = exp(-abs(y - 0.30) * 7.2);
            float pulse = 0.86 + 0.14 * sin(uTime * 1.9 + x * 4.5);
            col += mix(uHorizon, uSecondaryLight, 0.35) * band * 0.26 * pulse;

            // Cinematic Rage Art dim + vignette
            float vig = smoothstep(1.18, 0.30, length((vUv - 0.5) * vec2(1.25, 1.1)));
            col *= (0.70 + 0.30 * vig);
            col = mix(col, vec3(0.02, 0.02, 0.03), uRageDim);

            fragColor = vec4(col, 1.0);
        }
    """

    const val FLOOR_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        uniform mat4 uViewProj;
        out vec3 vWorldPos;
        void main() {
            vWorldPos = aPos;
            gl_Position = uViewProj * vec4(aPos, 1.0);
        }
    """

    const val FLOOR_FRAGMENT = """#version 300 es
        precision mediump float;
        in vec3 vWorldPos;
        uniform float uTime;
        uniform vec2 uP1XZ;
        uniform vec2 uP2XZ;
        uniform vec3 uP1Accent;
        uniform vec3 uP2Accent;
        uniform vec3 uFloorBase;
        uniform vec3 uGridColor;
        uniform vec3 uPrimaryLight;
        uniform float uStageHalfWidth;
        uniform float uWallFlashL;
        uniform float uWallFlashR;
        uniform float uRageDim;
        uniform int uSilhouetteMode;
        out vec4 fragColor;

        void main() {
            if (uSilhouetteMode == 1) {
                fragColor = vec4(0.80, 0.83, 0.87, 1.0);
                return;
            }
            vec2 p = vWorldPos.xz;

            float grain = 0.96 + 0.04 * sin(p.x * 36.0 + sin(p.y * 16.0));
            vec3 col = uFloorBase * grain;

            vec2 gridWidth = max(vec2(0.024 + length(p) * 0.004), vec2(0.001));
            vec2 grid = abs(fract(p - 0.5) - 0.5) / gridWidth;
            float line = 1.0 - min(min(grid.x, grid.y), 1.0);
            col = mix(col, uGridColor, line * 0.45);

            // Center fight line
            float centerLine = exp(-abs(p.x) * 28.0);
            col += uPrimaryLight * centerLine * 0.34;

            // Horizontal fighting lane track
            float lane = exp(-abs(p.y) * 2.1);
            col += uGridColor * lane * 0.32;

            // Left & right arena wall boundary glow + Wall-Splat flash!
            float edgeL = exp(-abs(p.x + uStageHalfWidth) * 4.5);
            float edgeR = exp(-abs(p.x - uStageHalfWidth) * 4.5);
            col += vec3(1.0, 0.34, 0.12) * (edgeL * (0.50 + uWallFlashL * 2.2) + edgeR * (0.50 + uWallFlashR * 2.2));

            // Back neon strip
            float backStrip = exp(-abs(p.y + 3.2) * 5.2);
            col += uPrimaryLight * backStrip * 0.40;

            // Fighter floor spotlight reflections
            float d1 = length((p - uP1XZ) * vec2(1.0, 1.5));
            float d2 = length((p - uP2XZ) * vec2(1.0, 1.5));
            col += uP1Accent * exp(-d1 * 1.75) * 0.22;
            col += uP2Accent * exp(-d2 * 1.75) * 0.22;

            // Crisp grounded shadows respecting Z depth sidestepping
            float sh1 = smoothstep(0.68, 0.14, length((p - uP1XZ) * vec2(0.95, 1.9)));
            float sh2 = smoothstep(0.68, 0.14, length((p - uP2XZ) * vec2(0.95, 1.9)));
            col *= (1.0 - max(sh1, sh2) * 0.68);

            // Distance fog
            float fog = smoothstep(2.4, 8.2, length(p * vec2(0.45, 0.95)));
            col = mix(col, uFloorBase * 0.55, fog * 0.85);
            col = mix(col, vec3(0.02, 0.02, 0.03), uRageDim * 0.72);

            fragColor = vec4(col, 1.0);
        }
    """

    const val MESH_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        layout(location = 1) in vec3 aNormal;
        uniform mat4 uViewProj;
        uniform mat4 uModel;
        uniform float uOutlineExpand;
        out vec3 vNormal;
        out vec3 vWorldPos;
        void main() {
            vec3 expandedPos = aPos + aNormal * uOutlineExpand;
            vec4 world = uModel * vec4(expandedPos, 1.0);
            vWorldPos = world.xyz;
            vNormal = normalize(mat3(uModel) * aNormal);
            gl_Position = uViewProj * world;
        }
    """

    const val MESH_FRAGMENT = """#version 300 es
        precision mediump float;
        in vec3 vNormal;
        in vec3 vWorldPos;
        uniform vec3 uColor;
        uniform vec3 uAccent;
        uniform vec3 uCamPos;
        uniform vec3 uStagePrimary;
        uniform vec3 uStageSecondary;
        uniform float uHitFlash;
        uniform float uBlockFlash;
        uniform float uArmorFlash;
        uniform float uRagePulse;
        uniform float uBattleWear;
        uniform float uDepthTint;
        uniform float uAlpha;
        uniform int uIsOutline;
        uniform int uSilhouetteMode;
        out vec4 fragColor;

        void main() {
            if (uSilhouetteMode == 1) {
                fragColor = vec4(0.04, 0.05, 0.07, uAlpha);
                return;
            }
            if (uIsOutline == 1) {
                vec3 outCol = mix(vec3(0.03, 0.035, 0.055), uAccent, 0.14);
                fragColor = vec4(outCol, uAlpha);
                return;
            }

            vec3 n = normalize(vNormal);
            vec3 viewDir = normalize(uCamPos - vWorldPos);

            vec3 keyDir = normalize(vec3(-0.52, 0.78, 0.45));
            vec3 fillDir = normalize(vec3(0.75, 0.34, 0.42));

            float ndlKey = max(dot(n, keyDir), 0.0);
            float ndlFill = max(dot(n, fillDir), 0.0);

            // Stylized AAA arcade cel-smooth shading
            float keyBand = mix(ndlKey, smoothstep(0.14, 0.66, ndlKey), 0.54);
            vec3 baseColor = uColor * (1.0 - uBattleWear * 0.20);
            vec3 ambient = baseColor * 0.36;
            vec3 keyLight = baseColor * mix(vec3(1.06, 0.96, 0.88), uStageSecondary, 0.18) * keyBand * 0.88;
            vec3 fillLight = baseColor * mix(vec3(0.6, 0.86, 1.0), uStagePrimary, 0.38) * ndlFill * 0.36;

            vec3 halfVec = normalize(keyDir + viewDir);
            float spec = pow(max(dot(n, halfVec), 0.0), 22.0) * 0.30;

            float fresnel = pow(1.0 - max(dot(n, viewDir), 0.0), 2.7);
            vec3 rimColor = mix(uStagePrimary, uAccent, 0.62);
            vec3 rim = rimColor * fresnel * (0.64 + uRagePulse * 0.85);

            vec3 finalCol = (ambient + keyLight + fillLight + rim + vec3(spec)) * uDepthTint;

            // Rage ember aura pulse when HP <= 30%
            if (uRagePulse > 0.05) {
                finalCol += vec3(1.0, 0.28, 0.08) * fresnel * uRagePulse * 0.55;
            }

            // Emissive combat state flashes
            finalCol = mix(finalCol, vec3(1.0, 0.95, 0.86), clamp(uHitFlash * 0.82, 0.0, 0.82));
            finalCol = mix(finalCol, vec3(0.18, 0.88, 1.0), clamp(uBlockFlash * 0.72, 0.0, 0.72));
            finalCol = mix(finalCol, vec3(0.20, 0.98, 0.45), clamp(uArmorFlash * 0.76, 0.0, 0.76));

            fragColor = vec4(finalCol, uAlpha);
        }
    """

    const val VFX_VERTEX = """#version 300 es
        layout(location = 0) in vec2 aPos;
        uniform mat4 uViewProj;
        uniform vec3 uCenter;
        uniform vec2 uScale;
        out vec2 vLocal;
        void main() {
            vLocal = aPos;
            vec3 world = uCenter + vec3(aPos.x * uScale.x, aPos.y * uScale.y, 0.0);
            gl_Position = uViewProj * vec4(world, 1.0);
        }
    """

    const val VFX_FRAGMENT = """#version 300 es
        precision mediump float;
        in vec2 vLocal;
        uniform vec4 uColor;
        uniform int uMode; // 0 = glow spark/ribbon, 1 = expanding shockwave ring, 2 = streak/rain
        out vec4 fragColor;

        void main() {
            float d = length(vLocal);
            float alpha = 0.0;
            if (uMode == 0) {
                alpha = exp(-d * d * 5.0) * smoothstep(1.0, 0.55, d);
            } else if (uMode == 1) {
                float ring = exp(-pow((d - 0.72) * 8.5, 2.0));
                alpha = ring * smoothstep(1.0, 0.88, d);
            } else {
                alpha = smoothstep(1.0, 0.1, abs(vLocal.x)) * smoothstep(1.0, 0.0, abs(vLocal.y));
            }
            if (alpha < 0.01) discard;
            fragColor = vec4(uColor.rgb * (1.15 + alpha * 0.45), uColor.a * alpha);
        }
    """

    const val DEBUG_VERTEX = """#version 300 es
        layout(location = 0) in vec3 aPos;
        uniform mat4 uViewProj;
        void main() {
            gl_Position = uViewProj * vec4(aPos, 1.0);
            gl_PointSize = 9.0;
        }
    """

    const val DEBUG_FRAGMENT = """#version 300 es
        precision mediump float;
        uniform vec4 uColor;
        out vec4 fragColor;
        void main() {
            fragColor = uColor;
        }
    """

    fun linkProgram(vertexSource: String, fragmentSource: String): Int {
        val vs = compileShader(GLES30.GL_VERTEX_SHADER, vertexSource)
        val fs = compileShader(GLES30.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES30.glCreateProgram()
        GLES30.glAttachShader(program, vs)
        GLES30.glAttachShader(program, fs)
        GLES30.glLinkProgram(program)
        val status = IntArray(1)
        GLES30.glGetProgramiv(program, GLES30.GL_LINK_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Program link error: ${GLES30.glGetProgramInfoLog(program)}")
            GLES30.glDeleteProgram(program)
            return 0
        }
        GLES30.glDeleteShader(vs)
        GLES30.glDeleteShader(fs)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES30.glCreateShader(type)
        GLES30.glShaderSource(shader, source)
        GLES30.glCompileShader(shader)
        val status = IntArray(1)
        GLES30.glGetShaderiv(shader, GLES30.GL_COMPILE_STATUS, status, 0)
        if (status[0] == 0) {
            Log.e(TAG, "Shader compile error: ${GLES30.glGetShaderInfoLog(shader)}")
        }
        return shader
    }
}
