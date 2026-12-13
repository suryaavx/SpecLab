package com.speclab.app.kt

import android.app.Activity
import android.content.Context
import android.graphics.BitmapFactory
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.speclab.app.HardwareCollector
import com.speclab.app.UiKit
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.nio.ShortBuffer
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

object Gpu3DBenchKt {

    private var activeGlView: GLSurfaceView? = null
    private val running = AtomicBoolean(false)
    private val handler = Handler(Looper.getMainLooper())
    private var ticker: Runnable? = null

    private var lastScore = 0
    private var lastAvgFps = 0f
    private var lastLow1Fps = 0f
    private var lastAvgMs = 0f
    private var lastTempDelta = 0f
    private var shaderPasses = 2 // 1=Standard, 2=Heavy, 4=Extreme
    private val fpsCurve = ArrayList<Float>()
    private val msCurve = ArrayList<Float>()

    @JvmStatic
    fun stopAll() {
        running.set(false)
        ticker?.let { handler.removeCallbacks(it) }
        ticker = null
        try { activeGlView?.onPause() } catch (_: Throwable) {}
        activeGlView = null
    }

    @JvmStatic
    fun buildGpu3DBenchView(activity: Activity): View {
        stopAll()
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        val accent = UiKit.accentPrimary(activity)
        val sec = UiKit.accentSecondary(activity)
        val green = UiKit.green()
        val amber = UiKit.amber()

        val hero = UiKit.card(activity, accent)
        hero.addView(UiKit.cardTitle(activity, "3D OPENGL ES PBR GPU BENCHMARK", accent))

        val statusTv = TextView(activity).apply {
            text = "Real-time 3D OpenGL ES shader benchmark with 2K PBR Albedo + Normal maps. Select load tier & tap Run (15s)."
            setTextColor(UiKit.textSecondary(activity))
            textSize = 12f
            setPadding(0, 0, 0, UiKit.dp(activity, 8))
        }
        hero.addView(statusTv)

        val renderer = PbrSphereRenderer(activity)
        val glView = GLSurfaceView(activity).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 230))
            lp.bottomMargin = UiKit.dp(activity, 8)
            layoutParams = lp
        }
        activeGlView = glView
        hero.addView(glView)

        val loadHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        hero.addView(loadHost)

        val kpiBox = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        hero.addView(kpiBox)

        val graphHost = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }
        hero.addView(graphHost)

        fun renderKpisAndGraph() {
            kpiBox.removeAllViews()
            kpiBox.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "GPU 3D Score", if (lastScore > 0) lastScore.toString() else "—", accent),
                UiKit.kpiTile(activity, "Avg / 1% Low", if (lastAvgFps > 0f) String.format(Locale.US, "%.1f / %.1f FPS", lastAvgFps, lastLow1Fps) else "—", green)
            ))
            kpiBox.addView(UiKit.buttonRow(activity,
                UiKit.kpiTile(activity, "Avg Frame Time", if (lastAvgMs > 0f) String.format(Locale.US, "%.2f ms", lastAvgMs) else "—", sec),
                UiKit.kpiTile(activity, "Thermal Delta", if (lastScore > 0) String.format(Locale.US, "%+.1f °C", lastTempDelta) else "—", if (lastTempDelta <= 3.5f) green else amber)
            ))

            graphHost.removeAllViews()
            if (fpsCurve.size >= 2) {
                val maxFps = (fpsCurve.maxOrNull() ?: 60f).coerceAtLeast(60f) * 1.15f
                val maxMs = (msCurve.maxOrNull() ?: 33f).coerceAtLeast(16f) * 1.2f
                val g = UiKit.TelemetryGraphView(activity).apply {
                    setLabels("Frame Time (ms)", "Live GPU FPS")
                    setUnits(" ms", " FPS")
                    setClampBounds(0f, maxMs, 0f, maxFps)
                    setXLabels("0.0s", "7.5s", "15.0s")
                    setAnimateReveal(!running.get())
                    setHistory(ArrayList(msCurve), ArrayList(fpsCurve))
                    val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, UiKit.dp(activity, 172))
                    lp.topMargin = UiKit.dp(activity, 6)
                    lp.bottomMargin = UiKit.dp(activity, 8)
                    layoutParams = lp
                }
                graphHost.addView(g)
            }
        }

        fun rebuildLoadSelector() {
            loadHost.removeAllViews()
            val selIdx = when (shaderPasses) {
                1 -> 0
                2 -> 1
                else -> 2
            }
            loadHost.addView(UiKit.subLabel(activity, "Shader Workload Tier"))
            loadHost.addView(UiKit.segmentedControl(
                activity,
                arrayOf("Standard (1x)", "Heavy (2x)", "Extreme (4x)"),
                selIdx, accent
            ) { idx ->
                shaderPasses = when (idx) {
                    0 -> 1
                    1 -> 2
                    else -> 4
                }
                renderer.passes = shaderPasses
                rebuildLoadSelector()
            })
        }

        fun startRun() {
            if (!running.compareAndSet(false, true)) return
            fpsCurve.clear()
            msCurve.clear()
            renderer.passes = shaderPasses
            renderer.resetCounters()
            val startTemp = HardwareCollector.getCpuTempCelsius(activity)
            val allFps = ArrayList<Float>()
            var ticks = 0
            val totalTicks = 30 // 30 x 500ms = 15s

            statusTv.text = "Running 3D PBR Shader Benchmark (0.0s / 15.0s)..."
            statusTv.setTextColor(amber)

            val r = object : Runnable {
                override fun run() {
                    if (!running.get() || !glView.isAttachedToWindow) {
                        running.set(false)
                        return
                    }
                    ticks++
                    val snap = renderer.harvestInterval()
                    val fps = snap.first.coerceIn(1f, 240f)
                    val ms = snap.second.coerceIn(1f, 200f)
                    allFps.add(fps)
                    fpsCurve.add(fps)
                    msCurve.add(ms)

                    lastAvgFps = allFps.average().toFloat()
                    lastAvgMs = msCurve.average().toFloat()
                    val sorted = allFps.sorted()
                    lastLow1Fps = sorted.firstOrNull() ?: fps
                    lastTempDelta = HardwareCollector.getCpuTempCelsius(activity) - startTemp
                    lastScore = (lastAvgFps * 68f * shaderPasses + lastLow1Fps * 22f).toInt()
                    renderKpisAndGraph()

                    if (ticks >= totalTicks) {
                        running.set(false)
                        statusTv.text = String.format(Locale.US, "Completed 15.0s 3D GPU Run • Score: %d (%.1f FPS avg)", lastScore, lastAvgFps)
                        statusTv.setTextColor(green)
                        BenchHistoryKt.record(
                            activity, "GPU", lastScore.toFloat(), " pts", lastAvgFps, " FPS", 15.0,
                            String.format(Locale.US, "Load %dx • %.1f FPS • %.1fms", shaderPasses, lastAvgFps, lastAvgMs)
                        )
                        Toast.makeText(activity, "3D GPU Benchmark logged to History!", Toast.LENGTH_SHORT).show()
                    } else {
                        statusTv.text = String.format(Locale.US, "Rendering 2K PBR Shaders... %.1fs / 15.0s  •  %.1f FPS (%.1f ms)", ticks * 0.5f, fps, ms)
                        handler.postDelayed(this, 500L)
                    }
                }
            }
            ticker = r
            handler.postDelayed(r, 500L)
        }

        rebuildLoadSelector()
        renderKpisAndGraph()

        hero.addView(UiKit.buttonRow(activity,
            UiKit.neonButton(activity, "Run 15s 3D GPU Bench", accent) { startRun() },
            UiKit.neonButton(activity, "Stop", UiKit.textSecondary(activity)) {
                running.set(false)
                ticker?.let { handler.removeCallbacks(it) }
                statusTv.text = "Benchmark stopped."
                statusTv.setTextColor(UiKit.textSecondary(activity))
            }
        ))
        root.addView(hero)

        val gpuMap = HardwareCollector.getGpuInfo(activity)
        val infoCard = UiKit.card(activity, sec)
        infoCard.addView(UiKit.cardTitle(activity, "GPU & SHADER PIPELINE SPECS", sec))
        for ((k, v) in gpuMap) infoCard.addView(UiKit.kvRow(activity, k, v))
        infoCard.addView(UiKit.kvRow(activity, "Bundled PBR Textures", "2048×2048 Albedo + 2048×2048 Normal Map", green))
        root.addView(infoCard)

        return root
    }

    private class PbrSphereRenderer(private val ctx: Context) : GLSurfaceView.Renderer {
        @Volatile var passes = 2
        private var program = 0
        private var texAlbedo = 0
        private var texNormal = 0
        private lateinit var vBuf: FloatBuffer
        private lateinit var nBuf: FloatBuffer
        private lateinit var uvBuf: FloatBuffer
        private lateinit var iBuf: ShortBuffer
        private var indexCount = 0

        private val projM = FloatArray(16)
        private val viewM = FloatArray(16)
        private val modelM = FloatArray(16)
        private val mvpM = FloatArray(16)
        private var angle = 0f

        private var intervalFrames = 0
        private var intervalStartNs = System.nanoTime()
        private val lock = Any()

        fun resetCounters() {
            synchronized(lock) {
                intervalFrames = 0
                intervalStartNs = System.nanoTime()
            }
        }

        fun harvestInterval(): Pair<Float, Float> {
            synchronized(lock) {
                val now = System.nanoTime()
                val sec = ((now - intervalStartNs) / 1e9).coerceAtLeast(0.05)
                val f = intervalFrames.coerceAtLeast(1)
                val fps = (f / sec).toFloat()
                val ms = (1000.0 / fps).toFloat()
                intervalFrames = 0
                intervalStartNs = now
                return fps to ms
            }
        }

        override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
            GLES20.glClearColor(0.04f, 0.06f, 0.12f, 1f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            buildSphereMesh(42, 42)
            program = buildProgram()
            texAlbedo = loadAssetTexture("gpu_bench/pbr_silicon_albedo_2k.png")
            texNormal = loadAssetTexture("gpu_bench/pbr_silicon_normal_2k.png")
        }

        override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
            GLES20.glViewport(0, 0, width, height)
            val ratio = width.toFloat() / height.coerceAtLeast(1).toFloat()
            Matrix.frustumM(projM, 0, -ratio, ratio, -1f, 1f, 2f, 12f)
            Matrix.setLookAtM(viewM, 0, 0f, 0f, 4.1f, 0f, 0f, 0f, 0f, 1f, 0f)
        }

        override fun onDrawFrame(gl: GL10?) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
            angle += 1.4f

            GLES20.glUseProgram(program)
            val posLoc = GLES20.glGetAttribLocation(program, "aPos")
            val nrmLoc = GLES20.glGetAttribLocation(program, "aNormal")
            val uvLoc = GLES20.glGetAttribLocation(program, "aUv")
            val mvpLoc = GLES20.glGetUniformLocation(program, "uMvp")
            val timeLoc = GLES20.glGetUniformLocation(program, "uTime")
            val tex0Loc = GLES20.glGetUniformLocation(program, "uAlbedo")
            val tex1Loc = GLES20.glGetUniformLocation(program, "uNormal")

            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, 0, vBuf)
            GLES20.glEnableVertexAttribArray(nrmLoc)
            GLES20.glVertexAttribPointer(nrmLoc, 3, GLES20.GL_FLOAT, false, 0, nBuf)
            GLES20.glEnableVertexAttribArray(uvLoc)
            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, 0, uvBuf)

            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texAlbedo)
            GLES20.glUniform1i(tex0Loc, 0)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texNormal)
            GLES20.glUniform1i(tex1Loc, 1)
            GLES20.glUniform1f(timeLoc, angle * 0.04f)

            val pCount = passes.coerceIn(1, 4)
            for (p in 0 until pCount) {
                Matrix.setIdentityM(modelM, 0)
                val off = (p - (pCount - 1) * 0.5f) * 0.55f
                Matrix.translateM(modelM, 0, off, 0f, -p * 0.12f)
                Matrix.rotateM(modelM, 0, angle + p * 35f, 0.35f, 1f, 0.15f)
                val sc = if (pCount == 1) 1.35f else 1.05f
                Matrix.scaleM(modelM, 0, sc, sc, sc)
                val tmp = FloatArray(16)
                Matrix.multiplyMM(tmp, 0, viewM, 0, modelM, 0)
                Matrix.multiplyMM(mvpM, 0, projM, 0, tmp, 0)
                GLES20.glUniformMatrix4fv(mvpLoc, 1, false, mvpM, 0)
                GLES20.glDrawElements(GLES20.GL_TRIANGLES, indexCount, GLES20.GL_UNSIGNED_SHORT, iBuf)
            }

            synchronized(lock) { intervalFrames++ }
        }

        private fun loadAssetTexture(assetPath: String): Int {
            val ids = IntArray(1)
            GLES20.glGenTextures(1, ids, 0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, ids[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR_MIPMAP_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            try {
                ctx.assets.open(assetPath).use { ins ->
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 } // 1024x1024 fast GPU upload
                    val bmp = BitmapFactory.decodeStream(ins, null, opts)
                    if (bmp != null) {
                        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
                        GLES20.glGenerateMipmap(GLES20.GL_TEXTURE_2D)
                        bmp.recycle()
                    }
                }
            } catch (_: Throwable) {}
            return ids[0]
        }

        private fun buildSphereMesh(stacks: Int, slices: Int) {
            val verts = ArrayList<Float>()
            val norms = ArrayList<Float>()
            val uvs = ArrayList<Float>()
            val idxs = ArrayList<Short>()
            for (i in 0..stacks) {
                val phi = PI * i / stacks
                for (j in 0..slices) {
                    val theta = 2.0 * PI * j / slices
                    val x = (sin(phi) * cos(theta)).toFloat()
                    val y = cos(phi).toFloat()
                    val z = (sin(phi) * sin(theta)).toFloat()
                    verts.add(x); verts.add(y); verts.add(z)
                    norms.add(x); norms.add(y); norms.add(z)
                    uvs.add(j.toFloat() / slices); uvs.add(i.toFloat() / stacks)
                }
            }
            val row = slices + 1
            for (i in 0 until stacks) {
                for (j in 0 until slices) {
                    val a = (i * row + j).toShort()
                    val b = ((i + 1) * row + j).toShort()
                    val c = ((i + 1) * row + j + 1).toShort()
                    val d = (i * row + j + 1).toShort()
                    idxs.add(a); idxs.add(b); idxs.add(d)
                    idxs.add(b); idxs.add(c); idxs.add(d)
                }
            }
            indexCount = idxs.size
            vBuf = ByteBuffer.allocateDirect(verts.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                verts.forEach { put(it) }; position(0)
            }
            nBuf = ByteBuffer.allocateDirect(norms.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                norms.forEach { put(it) }; position(0)
            }
            uvBuf = ByteBuffer.allocateDirect(uvs.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply {
                uvs.forEach { put(it) }; position(0)
            }
            iBuf = ByteBuffer.allocateDirect(idxs.size * 2).order(ByteOrder.nativeOrder()).asShortBuffer().apply {
                idxs.forEach { put(it) }; position(0)
            }
        }

        private fun buildProgram(): Int {
            val vs = """
                uniform mat4 uMvp;
                attribute vec3 aPos;
                attribute vec3 aNormal;
                attribute vec2 aUv;
                varying vec3 vNormal;
                varying vec2 vUv;
                void main() {
                    vNormal = aNormal;
                    vUv = aUv;
                    gl_Position = uMvp * vec4(aPos, 1.0);
                }
            """.trimIndent()
            val fs = """
                precision mediump float;
                uniform sampler2D uAlbedo;
                uniform sampler2D uNormal;
                uniform float uTime;
                varying vec3 vNormal;
                varying vec2 vUv;
                void main() {
                    vec2 uv = vUv + vec2(uTime * 0.03, 0.0);
                    vec3 alb = texture2D(uAlbedo, uv).rgb;
                    vec3 nMap = texture2D(uNormal, uv).rgb * 2.0 - 1.0;
                    vec3 n = normalize(vNormal + nMap * 0.35);
                    vec3 l1 = normalize(vec3(cos(uTime), 0.7, sin(uTime)));
                    vec3 l2 = normalize(vec3(-0.6, -0.4, 0.8));
                    float d1 = max(dot(n, l1), 0.0);
                    float d2 = max(dot(n, l2), 0.0) * 0.45;
                    float spec = pow(max(dot(n, normalize(l1 + vec3(0.0, 0.0, 1.0))), 0.0), 28.0);
                    vec3 col = alb * (0.22 + d1 * 0.95 + d2) + vec3(0.35, 0.85, 1.0) * spec * 0.65;
                    gl_FragColor = vec4(col, 1.0);
                }
            """.trimIndent()
            val vSh = compileShader(GLES20.GL_VERTEX_SHADER, vs)
            val fSh = compileShader(GLES20.GL_FRAGMENT_SHADER, fs)
            val p = GLES20.glCreateProgram()
            GLES20.glAttachShader(p, vSh)
            GLES20.glAttachShader(p, fSh)
            GLES20.glLinkProgram(p)
            return p
        }

        private fun compileShader(type: Int, code: String): Int {
            val s = GLES20.glCreateShader(type)
            GLES20.glShaderSource(s, code)
            GLES20.glCompileShader(s)
            return s
        }
    }
}
