package com.example.ui

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.os.Process
import android.util.Log
import android.view.TextureView
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.engine.CombatEngine
import com.example.gl.FighterGLRenderer
import com.example.model.RenderDebugFlags

/**
 * Dedicated OpenGL ES 3.0 render-thread TextureView.
 * Eliminates Android 14+ SurfaceView/SurfaceSyncGroup 1000ms transaction timeouts,
 * prevents black punch-through artifacts under Compose modals, and respects
 * Compose rounded-corner clipping cleanly while keeping locked 60 FPS GPU rendering.
 */
private class ForgeGLESTextureView(
    context: Context,
    private val renderer: FighterGLRenderer
) : TextureView(context), TextureView.SurfaceTextureListener {

    private var renderThread: GLRenderThread? = null
    private var paused: Boolean = false
    private var pendingStartRunnable: Runnable? = null
    private var pendingSurface: SurfaceTexture? = null
    private var pendingWidth: Int = 1
    private var pendingHeight: Int = 1

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    fun pauseRendering() {
        paused = true
        cancelPendingStart()
        renderThread?.setPaused(true)
    }

    fun resumeRendering() {
        paused = false
        val rt = renderThread
        if (rt != null) {
            rt.setPaused(false)
        } else if (pendingStartRunnable == null) {
            val st = pendingSurface
            if (st != null) {
                val delay = if (hasCompletedFirstWarmup) 80L else 350L
                scheduleStart(st, pendingWidth, pendingHeight, delayMs = delay)
            }
        }
    }

    fun releaseRenderer() {
        cancelPendingStart()
        pendingSurface = null
        renderThread?.requestExit()
        renderThread = null
    }

    private fun cancelPendingStart() {
        pendingStartRunnable?.let { removeCallbacks(it) }
        pendingStartRunnable = null
    }

    private fun scheduleStart(surface: SurfaceTexture, width: Int, height: Int, delayMs: Long) {
        cancelPendingStart()
        pendingSurface = surface
        pendingWidth = width.coerceAtLeast(1)
        pendingHeight = height.coerceAtLeast(1)
        val runnable = Runnable {
            pendingStartRunnable = null
            if (!paused && isAvailable && pendingSurface === surface) {
                renderThread?.requestExit()
                renderThread = GLRenderThread(surface, pendingWidth, pendingHeight, renderer, paused).also {
                    it.start()
                }
            }
        }
        pendingStartRunnable = runnable
        postDelayed(runnable, delayMs)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        val delay = if (hasCompletedFirstWarmup) 120L else 350L
        scheduleStart(surface, width, height, delayMs = delay)
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        pendingWidth = width.coerceAtLeast(1)
        pendingHeight = height.coerceAtLeast(1)
        renderThread?.updateSize(pendingWidth, pendingHeight)
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        releaseRenderer()
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    private class GLRenderThread(
        private val surfaceTexture: SurfaceTexture,
        initialWidth: Int,
        initialHeight: Int,
        private val renderer: FighterGLRenderer,
        initialPaused: Boolean
    ) : Thread("ForgeGLES3Thread") {

        private val lock = Object()

        @Volatile private var running = true
        @Volatile private var paused = initialPaused
        @Volatile private var sizeChanged = true
        private var width = initialWidth.coerceAtLeast(1)
        private var height = initialHeight.coerceAtLeast(1)

        private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
        private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
        private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE

        fun setPaused(value: Boolean) {
            synchronized(lock) {
                paused = value
                lock.notifyAll()
            }
        }

        fun updateSize(w: Int, h: Int) {
            synchronized(lock) {
                width = w.coerceAtLeast(1)
                height = h.coerceAtLeast(1)
                sizeChanged = true
                lock.notifyAll()
            }
        }

        fun requestExit() {
            synchronized(lock) {
                running = false
                lock.notifyAll()
            }
            try {
                join(450L)
            } catch (_: InterruptedException) {
            }
        }

        override fun run() {
            // Compile shaders at background priority so UI/HWUI RenderThread wins frame 0
            try {
                Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            } catch (_: Throwable) {
            }
            if (!initEgl()) {
                cleanupEgl()
                return
            }

            try {
                renderer.onSurfaceCreated(null, null)
                hasCompletedFirstWarmup = true
                var w = width
                var h = height
                synchronized(lock) {
                    w = width
                    h = height
                    sizeChanged = false
                }
                renderer.onSurfaceChanged(null, w, h)
                try {
                    Process.setThreadPriority(Process.THREAD_PRIORITY_DEFAULT)
                } catch (_: Throwable) {
                }

                while (running) {
                    var pendingResize = false
                    synchronized(lock) {
                        while (running && paused) {
                            try {
                                lock.wait(100L)
                            } catch (_: InterruptedException) {
                            }
                        }
                        if (!running) break
                        if (sizeChanged) {
                            w = width
                            h = height
                            sizeChanged = false
                            pendingResize = true
                        }
                    }

                    if (pendingResize) {
                        renderer.onSurfaceChanged(null, w, h)
                    }

                    val frameStart = System.nanoTime()
                    renderer.onDrawFrame(null)
                    if (!EGL14.eglSwapBuffers(eglDisplay, eglSurface)) {
                        val err = EGL14.eglGetError()
                        if (err == EGL14.EGL_CONTEXT_LOST) {
                            break
                        }
                    }

                    // Gentle 60fps pacing so software emulators never peg CPU 100%
                    val elapsedMs = (System.nanoTime() - frameStart) / 1_000_000L
                    val sleepMs = 15L - elapsedMs
                    if (sleepMs > 0L && running) {
                        try {
                            sleep(sleepMs)
                        } catch (_: InterruptedException) {
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "GLES3 render loop error", t)
            } finally {
                cleanupEgl()
            }
        }

        private fun initEgl(): Boolean {
            eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
            if (eglDisplay == EGL14.EGL_NO_DISPLAY) return false

            val version = IntArray(2)
            if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) return false

            val configAttribs = intArrayOf(
                EGL14.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
                EGL14.EGL_SURFACE_TYPE, EGL14.EGL_WINDOW_BIT,
                EGL14.EGL_RED_SIZE, 8,
                EGL14.EGL_GREEN_SIZE, 8,
                EGL14.EGL_BLUE_SIZE, 8,
                EGL14.EGL_ALPHA_SIZE, 8,
                EGL14.EGL_DEPTH_SIZE, 16,
                EGL14.EGL_NONE
            )

            val configs = arrayOfNulls<EGLConfig>(1)
            val numConfigs = IntArray(1)
            val chosen = EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0)
            if (!chosen || numConfigs[0] <= 0 || configs[0] == null) {
                // Fallback to standard ES2-compatible config flag (still requests ES 3.0 context)
                configAttribs[1] = EGL14.EGL_OPENGL_ES2_BIT
                if (!EGL14.eglChooseConfig(eglDisplay, configAttribs, 0, configs, 0, 1, numConfigs, 0) || numConfigs[0] <= 0) {
                    Log.e(TAG, "No suitable EGLConfig found")
                    return false
                }
            }
            val config = configs[0]!!

            val contextAttribs = intArrayOf(
                EGL14.EGL_CONTEXT_CLIENT_VERSION, 3,
                EGL14.EGL_NONE
            )
            eglContext = EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
            if (eglContext == EGL14.EGL_NO_CONTEXT) {
                Log.e(TAG, "Failed to create EGL ES 3.0 context: ${EGL14.eglGetError()}")
                return false
            }

            val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
            eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surfaceTexture, surfaceAttribs, 0)
            if (eglSurface == EGL14.EGL_NO_SURFACE) {
                Log.e(TAG, "Failed to create EGL window surface: ${EGL14.eglGetError()}")
                return false
            }

            return EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)
        }

        private fun cleanupEgl() {
            if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
                if (eglSurface != EGL14.EGL_NO_SURFACE) {
                    EGL14.eglDestroySurface(eglDisplay, eglSurface)
                    eglSurface = EGL14.EGL_NO_SURFACE
                }
                if (eglContext != EGL14.EGL_NO_CONTEXT) {
                    EGL14.eglDestroyContext(eglDisplay, eglContext)
                    eglContext = EGL14.EGL_NO_CONTEXT
                }
                EGL14.eglTerminate(eglDisplay)
                eglDisplay = EGL14.EGL_NO_DISPLAY
            }
        }
    }

    companion object {
        private const val TAG = "ForgeGLESTextureView"
        private const val EGL_OPENGL_ES3_BIT = 0x00000040
        @Volatile
        private var hasCompletedFirstWarmup = false
    }
}

@Composable
fun ForgeGLSurface(
    engine: CombatEngine,
    debugFlags: RenderDebugFlags = RenderDebugFlags(),
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val renderer = remember(engine) { FighterGLRenderer(engine) }
    val textureView = remember(engine) {
        ForgeGLESTextureView(context, renderer)
    }

    LaunchedEffect(debugFlags, renderer) {
        renderer.debugFlags = debugFlags
    }

    DisposableEffect(lifecycleOwner, textureView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> textureView.resumeRendering()
                Lifecycle.Event.ON_PAUSE -> textureView.pauseRendering()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            textureView.releaseRenderer()
        }
    }

    AndroidView(
        factory = { textureView },
        modifier = modifier
    )
}
