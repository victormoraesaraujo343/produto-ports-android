package app.ports.launcher.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.view.TextureView
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Uma peça no quadro: posição do centro e altura em pixels da tela, giro em graus.
 * `z` é profundidade em pixels (positivo vem pra frente).
 */
class Instancia(val malha: String, val x: Float, val y: Float, val z: Float, val altura: Float, val rx: Float, val ry: Float, val rz: Float, val alfa: Float = 1f)

/**
 * Palco 3D transparente por cima da tela, só enquanto há o que animar. Desenha as malhas do
 * Blender (assets/3d) com a luz do próprio Blender, gravada em esferas (matcap). Sem biblioteca.
 */
class Palco3D(contexto: Context, private val escuro: Boolean, private val etiquetas: Map<String, Bitmap>, private val quadro: () -> List<Instancia>, private val aoPrimeiroQuadro: () -> Unit) : TextureView(contexto), TextureView.SurfaceTextureListener {
    private var fio: HandlerThread? = null
    private var mao: Handler? = null
    private val vivo = AtomicBoolean(false)

    init { isOpaque = false; surfaceTextureListener = this }

    override fun onSurfaceTextureAvailable(s: SurfaceTexture, l: Int, a: Int) {
        vivo.set(true)
        fio = HandlerThread("palco3d").also { it.start(); mao = Handler(it.looper) }
        mao?.post { try { desenhar(s, l, a) } catch (e: RuntimeException) { android.util.Log.w("Palco3D", "sem 3D neste aparelho", e); post(aoPrimeiroQuadro) } }
    }
    override fun onSurfaceTextureSizeChanged(s: SurfaceTexture, l: Int, a: Int) = Unit
    override fun onSurfaceTextureUpdated(s: SurfaceTexture) = Unit
    override fun onSurfaceTextureDestroyed(s: SurfaceTexture): Boolean {
        vivo.set(false)
        // quem solta a superfície é o fio do desenho, depois do último quadro
        mao?.post { s.release() }; fio?.quitSafely()
        return false
    }

    private fun desenhar(s: SurfaceTexture, l: Int, a: Int) {
        val tela = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY); EGL14.eglInitialize(tela, null, 0, null, 0)
        fun escolher(amostras: Int): EGLConfig? {
            val cfg = arrayOfNulls<EGLConfig>(1); val n = IntArray(1)
            EGL14.eglChooseConfig(tela, intArrayOf(EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_DEPTH_SIZE, 16, EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SAMPLE_BUFFERS, if (amostras > 0) 1 else 0, EGL14.EGL_SAMPLES, amostras, EGL14.EGL_NONE), 0, cfg, 0, 1, n, 0)
            return cfg[0].takeIf { n[0] > 0 }
        }
        val cfg = escolher(4) ?: escolher(0) ?: error("sem configuração EGL")
        val ctx = EGL14.eglCreateContext(tela, cfg, EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
        val sup = EGL14.eglCreateWindowSurface(tela, cfg, s, intArrayOf(EGL14.EGL_NONE), 0)
        check(EGL14.eglMakeCurrent(tela, sup, sup, ctx)) { "eglMakeCurrent" }
        try {
            val cena = Cena(l, a)
            var primeiro = true
            while (vivo.get()) {
                cena.quadro(quadro())
                if (!EGL14.eglSwapBuffers(tela, sup)) break // espera o vsync
                if (primeiro) { primeiro = false; post(aoPrimeiroQuadro) }
            }
        } finally {
            EGL14.eglMakeCurrent(tela, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
            EGL14.eglDestroySurface(tela, sup); EGL14.eglDestroyContext(tela, ctx)
        }
    }

    /** Tudo aqui roda no fio do palco, com o contexto GL ativo. */
    private inner class Cena(private val l: Int, private val a: Int) {
        private val programa = montar()
        private val uMvp = u("uMvp"); private val uMv = u("uMv"); private val uModo = u("uModo"); private val uAlfa = u("uAlfa"); private val uMatcap = u("uMatcap"); private val uEtiqueta = u("uEtiqueta")
        private val matcaps = listOf("casca_${if (escuro) "escuro" else "claro"}", "", "metal", "escuro", "disco").map { if (it.isEmpty()) 0 else textura(context.assets.open("3d/matcap_$it.png").use(BitmapFactory::decodeStream)) }
        private val malhas = etiquetas.mapValues { (nome, img) -> Malha(nome, textura(img)) }
        private val proj = FloatArray(16); private val vista = FloatArray(16); private val modelo = FloatArray(16); private val mv = FloatArray(16); private val mvp = FloatArray(16)

        init {
            // câmera em que o plano z=0 bate com os pixels da tela: a peça sai exatamente de onde estava
            val fov = 24f; val dist = a / 2f / kotlin.math.tan(Math.toRadians(fov / 2.0)).toFloat()
            Matrix.perspectiveM(proj, 0, fov, l / a.toFloat(), dist * .2f, dist * 2.2f)
            Matrix.setLookAtM(vista, 0, l / 2f, -a / 2f, dist, l / 2f, -a / 2f, 0f, 0f, 1f, 0f)
            GLES20.glViewport(0, 0, l, a); GLES20.glClearColor(0f, 0f, 0f, 0f)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST); GLES20.glEnable(GLES20.GL_BLEND); GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        }

        fun quadro(pecas: List<Instancia>) {
            GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT); GLES20.glUseProgram(programa)
            for (p in pecas) {
                val m = malhas[p.malha] ?: continue
                Matrix.setIdentityM(modelo, 0); Matrix.translateM(modelo, 0, p.x, -p.y, p.z)
                Matrix.rotateM(modelo, 0, p.rx, 1f, 0f, 0f); Matrix.rotateM(modelo, 0, p.ry, 0f, 1f, 0f); Matrix.rotateM(modelo, 0, p.rz, 0f, 0f, 1f)
                val k = p.altura / 1.5f; Matrix.scaleM(modelo, 0, k, k, k) // a grade tem 150 unidades de 0,01
                Matrix.multiplyMM(mv, 0, vista, 0, modelo, 0); Matrix.multiplyMM(mvp, 0, proj, 0, mv, 0)
                GLES20.glUniformMatrix4fv(uMvp, 1, false, mvp, 0); GLES20.glUniformMatrix4fv(uMv, 1, false, mv, 0); GLES20.glUniform1f(uAlfa, p.alfa)
                m.desenhar()
            }
        }

        private inner class Malha(nome: String, private val etiqueta: Int) {
            private val grupos: List<Triple<Int, Int, Int>> // material, vbo, vértices
            init {
                val b = ByteBuffer.wrap(context.assets.open("3d/$nome.bin").use { it.readBytes() }).order(ByteOrder.LITTLE_ENDIAN)
                grupos = List(b.int) {
                    val mat = b.int; val n = b.int; val dados = ByteBuffer.allocateDirect(n * 32).order(ByteOrder.nativeOrder())
                    repeat(n * 8) { dados.putFloat(b.float) }; dados.flip()
                    val id = IntArray(1); GLES20.glGenBuffers(1, id, 0); GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, id[0]); GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, n * 32, dados, GLES20.GL_STATIC_DRAW)
                    Triple(mat, id[0], n)
                }
            }
            fun desenhar() = grupos.forEach { (mat, vbo, n) ->
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
                for ((i, t, o) in listOf(Triple(0, 3, 0), Triple(1, 3, 12), Triple(2, 2, 24))) { GLES20.glEnableVertexAttribArray(i); GLES20.glVertexAttribPointer(i, t, GLES20.GL_FLOAT, false, 32, o) }
                GLES20.glActiveTexture(GLES20.GL_TEXTURE0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, if (mat == 1) matcaps[0] else matcaps[mat]); GLES20.glUniform1i(uMatcap, 0)
                GLES20.glActiveTexture(GLES20.GL_TEXTURE1); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, etiqueta); GLES20.glUniform1i(uEtiqueta, 1)
                GLES20.glUniform1f(uModo, mat.toFloat()); GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, n)
            }
        }

        private fun u(n: String) = GLES20.glGetUniformLocation(programa, n)
        private fun textura(b: Bitmap): Int {
            val id = IntArray(1); GLES20.glGenTextures(1, id, 0); GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id[0])
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE); GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, b, 0); return id[0]
        }
        private fun montar(): Int {
            fun parte(tipo: Int, codigo: String) = GLES20.glCreateShader(tipo).also { s ->
                GLES20.glShaderSource(s, codigo); GLES20.glCompileShader(s); val ok = IntArray(1); GLES20.glGetShaderiv(s, GLES20.GL_COMPILE_STATUS, ok, 0); check(ok[0] != 0) { GLES20.glGetShaderInfoLog(s) }
            }
            val p = GLES20.glCreateProgram(); GLES20.glAttachShader(p, parte(GLES20.GL_VERTEX_SHADER, VERTICE)); GLES20.glAttachShader(p, parte(GLES20.GL_FRAGMENT_SHADER, PIXEL))
            listOf("aPos", "aNor", "aUv").forEachIndexed { i, n -> GLES20.glBindAttribLocation(p, i, n) }
            GLES20.glLinkProgram(p); val ok = IntArray(1); GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, ok, 0); check(ok[0] != 0) { GLES20.glGetProgramInfoLog(p) }
            return p
        }
    }

    private companion object {
        const val VERTICE = """
            uniform mat4 uMvp, uMv; attribute vec3 aPos, aNor; attribute vec2 aUv;
            varying vec3 vNor, vPos, vLoc; varying vec2 vUv;
            void main() { vNor = mat3(uMv[0].xyz, uMv[1].xyz, uMv[2].xyz) * aNor; vPos = (uMv * vec4(aPos, 1.)).xyz; vLoc = aPos; vUv = aUv; gl_Position = uMvp * vec4(aPos, 1.); }"""

        /* modo: 0 casca, 1 etiqueta, 2 metal, 3 escuro, 4 disco */
        const val PIXEL = """
            precision highp float;
            uniform sampler2D uMatcap, uEtiqueta; uniform float uModo, uAlfa; uniform mat4 uMv;
            varying vec3 vNor, vPos, vLoc; varying vec2 vUv;
            vec3 arcoIris(float x) { return clamp(vec3(1.) - abs(vec3(3.2) * (vec3(x) - vec3(.72, .48, .22)) * 1.6), 0., 1.); }
            void main() {
                vec3 n = normalize(vNor), v = normalize(-vPos);
                // a esfera de luz vale pra quem olha de frente: gira junto com a direção do olhar
                vec3 dx = normalize(cross(vec3(0., 1., 0.), v)), dy = cross(v, dx);
                vec3 luz = texture2D(uMatcap, vec2(dot(dx, n), -dot(dy, n)) * .485 + .5).rgb;
                vec3 foco = normalize(vec3(-.45, .62, .64)), h = normalize(foco + v);
                // luz perto: cai de cima à esquerda até embaixo à direita, como no render
                float perto = 1.12 + dot(vLoc.xy, vec2(-.17, .19));
                vec3 cor;
                if (uModo > .5 && uModo < 1.5) {
                    vec3 capa = texture2D(uEtiqueta, vUv).rgb;
                    float brilho = pow(max(dot(n, h), 0.), 46.) * .42 + pow(max(dot(n, h), 0.), 7.) * .05;
                    cor = capa * (.60 + .46 * max(dot(n, foco), 0.)) * perto + vec3(1., .985, .95) * brilho;
                } else if (uModo > 3.5) {
                    vec3 raio = normalize(vec3(vLoc.xy, 0.) + 1e-5), lado = cross(vec3(0., 0., 1.), raio);
                    vec3 trilha = normalize(mat3(uMv[0].xyz, uMv[1].xyz, uMv[2].xyz) * lado);
                    float w = abs(dot(foco, trilha) + dot(v, trilha));
                    vec3 leque = arcoIris(fract(w * 2.3)) * smoothstep(.02, .2, w) * smoothstep(1.1, .35, w);
                    float faixa = pow(1. - min(w, 1.), 14.);
                    cor = luz * .75 + leque * .42 + vec3(.95) * faixa * .7;
                } else cor = luz * (uModo < .5 ? perto : 1.);
                gl_FragColor = vec4(cor * uAlfa, uAlfa);
            }"""
    }
}
