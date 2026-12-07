package com.bohdan.horror

import android.content.Context
import android.opengl.GLES30
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.cos
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt

class GameHolder {
    @Volatile var g: Game = Game()
    @Volatile var hud: HudState? = null
    @Volatile var inMenu = true
    @Volatile var started = false
    @Volatile var menuMsg = ""
    @Volatile var modVersion = 0
    @Volatile var reloadModels = false
}

class GameRenderer(private val ctx: Context, private val holder: GameHolder) : GLSurfaceView.Renderer {
    private lateinit var shader: Shader
    private lateinit var world: GlbModel
    private lateinit var monster: GlbModel
    private lateinit var melon: GlbModel
    private lateinit var gun: GlbModel
    private lateinit var stairs: GlbModel
    private lateinit var taser: GlbModel
    private lateinit var chase: GlbModel
    private lateinit var lab: GlbModel
    private lateinit var syringe: GlbModel
    private lateinit var boltModel: GlbModel
    private lateinit var gibModel: GlbModel
    private lateinit var mutant: GlbModel
    private lateinit var lab2: GlbModel
    private lateinit var bike: GlbModel
    private lateinit var arena: GlbModel
    private lateinit var cube: GlbModel
    private lateinit var remote: GlbModel
    private lateinit var tower: GlbModel
    private lateinit var buttons: GlbModel
    private lateinit var roof: GlbModel
    private lateinit var highrise: GlbModel
    private lateinit var human: GlbModel
    private lateinit var sofa: GlbModel
    private lateinit var campM: GlbModel
    private lateinit var trainM: GlbModel
    private lateinit var miniM: GlbModel
    private lateinit var roadM: GlbModel
    private var uTint = 0
    private var uBoost = 0
    private var w = 1; private var h = 1
    private var last = 0L
    private val proj = FloatArray(16); private val view = FloatArray(16); private val vp = FloatArray(16)
    private val lp = FloatArray(12); private val li = FloatArray(4)
    private var uCam = 0; private var uDir = 0; private var uFlash = 0; private var uAmb = 0; private var uMoon = 0
    private var uLP = 0; private var uLI = 0; private var uFogC = 0; private var uFogD = 0

    private val VS = """#version 300 es
layout(location=0) in vec3 aPos;
layout(location=1) in vec3 aNor;
layout(location=2) in vec2 aUv;
uniform mat4 uMVP;
uniform mat4 uModel;
out vec3 vW;
out vec3 vN;
out vec2 vUv;
void main() {
  vec4 w = uModel * vec4(aPos, 1.0);
  vW = w.xyz;
  vN = mat3(uModel) * aNor;
  vUv = aUv;
  gl_Position = uMVP * vec4(aPos, 1.0);
}
"""
    private val FS = """#version 300 es
precision mediump float;
in vec3 vW;
in vec3 vN;
in vec2 vUv;
uniform sampler2D uTex;
uniform float uUseTex;
uniform vec4 uColor;
uniform vec3 uEmis;
uniform vec3 uCam;
uniform vec3 uDir;
uniform float uFlash;
uniform vec3 uAmb;
uniform float uMoon;
uniform vec3 uLP[4];
uniform float uLI[4];
uniform vec3 uFogC;
uniform float uFogD;
uniform float uBoost;
uniform vec3 uTint;
out vec4 o;
void main() {
  vec3 n = normalize(vN);
  if (!gl_FrontFacing) n = -n;
  vec3 base = uColor.rgb;
  if (uUseTex > 0.5) base = texture(uTex, vUv).rgb;
  base *= uTint;
  vec3 L = uAmb + vec3(0.35, 0.42, 0.65) * uMoon * max(dot(n, normalize(vec3(-0.3, 0.8, -0.4))), 0.0);
  for (int i = 0; i < 4; i++) {
    vec3 d = uLP[i] - vW;
    float dist = length(d);
    float att = uLI[i] / (1.0 + 0.12 * dist * dist);
    L += vec3(1.0, 0.85, 0.6) * att * (0.35 + 0.65 * max(dot(n, d / dist), 0.0));
  }
  vec3 tf = vW - uCam;
  float fd = length(tf);
  vec3 tfn = tf / max(fd, 0.001);
  float cone = smoothstep(0.80, 0.93, dot(tfn, uDir));
  L += vec3(1.0, 0.95, 0.85) * uFlash * cone / (1.0 + 0.06 * fd * fd) * max(dot(n, -tfn), 0.25);
  L += vec3(uBoost);
  vec3 col = base * L + uEmis;
  float f = 1.0 - exp(-uFogD * fd);
  col = mix(col, uFogC, clamp(f, 0.0, 1.0));
  o = vec4(col, 1.0);
}
"""

    private fun compile(type: Int, src: String): Int {
        val s = GLES30.glCreateShader(type)
        GLES30.glShaderSource(s, src); GLES30.glCompileShader(s)
        val ok = IntArray(1); GLES30.glGetShaderiv(s, GLES30.GL_COMPILE_STATUS, ok, 0)
        if (ok[0] == 0) throw RuntimeException("Shader error: " + GLES30.glGetShaderInfoLog(s))
        return s
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES30.glClearColor(0.01f, 0.015f, 0.04f, 1f)
        GLES30.glEnable(GLES30.GL_DEPTH_TEST)
        val p = GLES30.glCreateProgram()
        GLES30.glAttachShader(p, compile(GLES30.GL_VERTEX_SHADER, VS))
        GLES30.glAttachShader(p, compile(GLES30.GL_FRAGMENT_SHADER, FS))
        GLES30.glLinkProgram(p)
        shader = Shader(p)
        uCam = GLES30.glGetUniformLocation(p, "uCam"); uDir = GLES30.glGetUniformLocation(p, "uDir")
        uFlash = GLES30.glGetUniformLocation(p, "uFlash"); uAmb = GLES30.glGetUniformLocation(p, "uAmb")
        uMoon = GLES30.glGetUniformLocation(p, "uMoon"); uLP = GLES30.glGetUniformLocation(p, "uLP")
        uLI = GLES30.glGetUniformLocation(p, "uLI"); uFogC = GLES30.glGetUniformLocation(p, "uFogC")
        uFogD = GLES30.glGetUniformLocation(p, "uFogD")
        uBoost = GLES30.glGetUniformLocation(p, "uBoost")
        uTint = GLES30.glGetUniformLocation(p, "uTint")
        loadModels()
        last = System.nanoTime()
    }

    private fun doLoad() {
        world = GlbModel(ctx, "world.glb")
        monster = GlbModel(ctx, "monster.glb")
        melon = GlbModel(ctx, "melon.glb")
        gun = GlbModel(ctx, "gun.glb")
        stairs = GlbModel(ctx, "stairs.glb")
        taser = GlbModel(ctx, "taser.glb")
        chase = GlbModel(ctx, "chase.glb")
        lab = GlbModel(ctx, "lab.glb")
        syringe = GlbModel(ctx, "syringe.glb")
        boltModel = GlbModel(ctx, "bolt.glb")
        gibModel = GlbModel(ctx, "gibs.glb")
        mutant = GlbModel(ctx, "mutant.glb")
        lab2 = GlbModel(ctx, "lab2.glb")
        bike = GlbModel(ctx, "bike.glb")
        arena = GlbModel(ctx, "arena.glb")
        cube = GlbModel(ctx, "cube.glb")
        remote = GlbModel(ctx, "remote.glb")
        tower = GlbModel(ctx, "tower.glb")
        buttons = GlbModel(ctx, "buttons.glb")
        roof = GlbModel(ctx, "roof.glb")
        highrise = GlbModel(ctx, "highrise.glb")
        human = GlbModel(ctx, "human.glb")
        sofa = GlbModel(ctx, "sofa.glb")
        campM = GlbModel(ctx, "camp.glb")
        trainM = GlbModel(ctx, "train.glb")
        miniM = GlbModel(ctx, "minigun.glb")
        roadM = GlbModel(ctx, "road.glb")
    }

    private fun loadModels() {
        try { doLoad() } catch (e: Exception) {
            Mod.clear(ctx); holder.menuMsg = "Мод пошкоджено й вимкнено"; holder.modVersion++
            doLoad()
        }
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        w = width; h = height
        GLES30.glViewport(0, 0, width, height)
    }

    private fun drawTower(g: Game) {
        val kp = (g.py / 3f).toInt()
        for (k in max(0, kp - 2)..kp + 3) {
            if (g.towerFloors <= k) continue
            val appear = min(1f, g.towerFloors - k)
            val m = FloatArray(16); Matrix.setIdentityM(m, 0); Matrix.translateM(m, 0, 0f, 3f * k - (1f - appear) * 3f, 0f)
            for (i in 0..2) tower.node("door$i")?.visible = if (k == 4) !g.dOpen4[i] else if (k == 5) !g.dOpen5[i] else true
            tower.draw(shader, vp, m)
        }
    }

    private fun drawCamp(g: Game) {
        val cp = g.camp
        val id = FloatArray(16); Matrix.setIdentityM(id, 0)
        for (i in 0 until 36) {
            val a = cp.alive[i]
            val n = campM.node("tree$i")
            n?.visible = a
            n?.az = sin(g.time * 55f) * cp.shake[i] * 5f
            n?.ax = cos(g.time * 47f) * cp.shake[i] * 3f
            campM.node("stump$i")?.visible = !a
        }
        for (i in 0 until 24) {
            val n = campM.node("iron$i")
            n?.visible = cp.alive[36 + i]
            n?.py = sin(g.time * 60f) * cp.shake[36 + i] * 0.06f
        }
        for (i in 0 until 16) {
            val n = campM.node("stone$i")
            n?.visible = cp.alive[60 + i]
            n?.py = sin(g.time * 60f) * cp.shake[60 + i] * 0.06f
        }
        campM.draw(shader, vp, id)
        for (i in 0..2) {
            trainM.node("tr${i + 1}")?.visible = cp.built[i]
            trainM.node("sc${i + 1}")?.visible = !cp.built[i]
        }
        val m = FloatArray(16); Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, Camp.TX, 0f, Camp.TZ)
        trainM.draw(shader, vp, m)
    }

    private fun drawRoad(g: Game) {
        val id = FloatArray(16); Matrix.setIdentityM(id, 0)
        roadM.draw(shader, vp, id)
        val cp = g.camp
        for (i in Camp.PEOPLE.indices) {
            val pr = Camp.PEOPLE[i]
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, pr[0], 0f, pr[1] + pr[3] * cp.rt)
            Matrix.rotateM(m, 0, pr[2], 0f, 1f, 0f)
            GLES30.glUniform3f(uTint, 0.6f + 0.15f * (i % 4), 0.7f + 0.1f * (i % 3), 1.2f - 0.12f * (i % 5))
            human.node("shovel")?.visible = false
            human.draw(shader, vp, m)
        }
        GLES30.glUniform3f(uTint, 1f, 1f, 1f)
    }

    private fun drawCampExtras(g: Game, ex: Float, ey: Float, ez: Float, fx: Float, fy: Float, fz: Float, ux: Float, uy: Float, uz: Float) {
        val cp = g.camp
        if (cp.ymOn) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, cp.ymX, cp.ymY, cp.ymZ)
            Matrix.rotateM(m, 0, cp.ymYaw, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, 30f, 1f, 0f, 0f)
            Matrix.scaleM(m, 0, cp.ymScale, cp.ymScale, cp.ymScale)
            GLES30.glUniform3f(uTint, 1.7f, 1.35f, 0.05f); GLES30.glUniform1f(uBoost, 0.3f)
            monster.draw(shader, vp, m)
            GLES30.glUniform3f(uTint, 1f, 1f, 1f); GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.phase == Phase.BATTLE && !g.dead) {
            for (i in 0 until 6) {
                val o = i * 7
                if (cp.trc[o + 6] < 0.07f) {
                    GLES30.glUniform3f(uTint, 1f, 0.85f, 0.4f); GLES30.glUniform1f(uBoost, 1.6f)
                    drawBolt(cp.trc[o], cp.trc[o + 1], cp.trc[o + 2], cp.trc[o + 3], cp.trc[o + 4], cp.trc[o + 5])
                    GLES30.glUniform3f(uTint, 1f, 1f, 1f); GLES30.glUniform1f(uBoost, 0f)
                }
            }
            val jit = if (cp.firing) 0.012f else 0f
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0,
                ex + fx * 0.72f - ux * 0.30f + (Math.random().toFloat() - 0.5f) * jit,
                ey + fy * 0.72f - uy * 0.30f + (Math.random().toFloat() - 0.5f) * jit,
                ez + fz * 0.72f - uz * 0.30f + (Math.random().toFloat() - 0.5f) * jit)
            Matrix.rotateM(m, 0, g.yaw, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, -g.pitch, 1f, 0f, 0f)
            miniM.node("barrels")?.az = cp.barrelAng
            miniM.node("flash")?.visible = cp.firing && ((g.time * 70f).toInt() % 2 == 0)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glUniform1f(uBoost, 0.35f)
            miniM.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
    }

    private fun drawBolt(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float) {
        val dx = x1 - x0; val dy = y1 - y0; val dz = z1 - z0
        val hd = sqrt(dx * dx + dz * dz)
        val len = sqrt(hd * hd + dy * dy)
        val m = FloatArray(16); Matrix.setIdentityM(m, 0)
        Matrix.translateM(m, 0, x0, y0, z0)
        Matrix.rotateM(m, 0, atan2(dx, dz) * Game.DEG, 0f, 1f, 0f)
        Matrix.rotateM(m, 0, -atan2(dy, hd) * Game.DEG, 1f, 0f, 0f)
        Matrix.scaleM(m, 0, 1f, 1f, len)
        boltModel.draw(shader, vp, m)
    }

    override fun onDrawFrame(gl: GL10?) {
        if (holder.reloadModels) { holder.reloadModels = false; loadModels() }
        var g = holder.g
        if (g.wantRestart) { Audio.stopAll(); val ng = Game(); Save.load(ng); holder.g = ng; g = ng; ng.resumeAudio() }
        val now = System.nanoTime()
        val dt = ((now - last) / 1e9f).coerceIn(0.001f, 0.1f)
        last = now
        if (holder.inMenu) { GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT); return }
        g.update(dt)
        holder.hud = g.hudSnapshot()

        val dn = g.dawn
        GLES30.glClearColor(0.01f + 0.55f * dn, 0.015f + 0.6f * dn, 0.04f + 0.7f * dn, 1f)
        GLES30.glClear(GLES30.GL_COLOR_BUFFER_BIT or GLES30.GL_DEPTH_BUFFER_BIT)
        val yawR = g.yaw / Game.DEG; val pitR = g.pitch / Game.DEG; val rollR = g.camRoll / Game.DEG
        val ex = g.px; val ey = 1.6f + g.py + g.camYOff + g.camLift; val ez = g.pz
        val fx = cos(pitR) * sin(yawR); val fy = sin(pitR); val fz = cos(pitR) * cos(yawR)
        val rx = -cos(yawR); val rz = sin(yawR)
        val ux = sin(rollR) * rx; val uy = cos(rollR); val uz = sin(rollR) * rz
        Matrix.setLookAtM(view, 0, ex, ey, ez, ex + fx, ey + fy, ez + fz, ux, uy, uz)
        Matrix.perspectiveM(proj, 0, 58f, w.toFloat() / h.toFloat(), 0.05f, 300f)
        Matrix.multiplyMM(vp, 0, proj, 0, view, 0)

        GLES30.glUseProgram(shader.prog)
        val inside = (g.pz > 0.1f && g.scene != 6 && g.scene != 7 && g.scene != 8) || g.scene == 1 || g.scene == 2 || g.scene == 3 || g.scene == 5
        GLES30.glUniform3f(uCam, ex, ey, ez)
        GLES30.glUniform3f(uDir, fx, fy, fz)
        GLES30.glUniform1f(uFlash, 0.9f)
        if (inside) { GLES30.glUniform3f(uAmb, 0.10f, 0.09f, 0.08f); GLES30.glUniform1f(uMoon, 0f) }
        else { GLES30.glUniform3f(uAmb, 0.07f + 0.45f * dn, 0.08f + 0.42f * dn, 0.13f + 0.32f * dn); GLES30.glUniform1f(uMoon, 0.6f + 0.6f * dn) }
        GLES30.glUniform3f(uFogC, 0.01f + 0.55f * dn, 0.015f + 0.6f * dn, 0.04f + 0.7f * dn)
        GLES30.glUniform1f(uFogD, if (g.boomOn) 0.004f else if (g.py > 20f) 0.006f else if (g.scene == 7) 0.012f + 0.012f * (1f - dn) else if (g.scene == 8) 0.006f else 0.03f)
        val flick = if (((g.time * 9f).toInt() * 7) % 11 == 0) 0.3f else 1f
        lp[0] = 0f; lp[1] = 2.1f; lp[2] = 3f; li[0] = 1.5f * flick
        lp[3] = -7f; lp[4] = 3.4f; lp[5] = -1.9f; li[1] = 2.5f
        lp[6] = 7f; lp[7] = 3.4f; lp[8] = -1.9f; li[2] = 2.5f
        lp[9] = 0f; lp[10] = 0f; lp[11] = 0f; li[3] = 0f
        if (g.phase == Phase.STREET2 && !g.hasTaser) { lp[9] = -13f; lp[10] = 2.2f; lp[11] = -2.8f; li[3] = 2.2f }
        if (g.scene == 1) {
            val fb = Math.floor((g.py / 3f).toDouble()).toFloat() * 3f
            lp[0] = 0f; lp[1] = fb + 2.5f; lp[2] = 0.8f; li[0] = 1.8f * flick
            lp[3] = 0f; lp[4] = fb + 4.0f; lp[5] = 5.0f; li[1] = 1.4f
            lp[6] = 0f; lp[7] = fb + 5.5f; lp[8] = 0.8f; li[2] = 1.1f
            lp[9] = 0f; lp[10] = fb - 0.5f; lp[11] = 0.8f; li[3] = 1.0f
        }
        if (g.scene == 2 || g.scene == 3 || g.scene == 4 || g.scene == 5 || g.scene == 6 || g.scene == 7) {
            val idx = IntArray(4) { -1 }; val dd = FloatArray(4) { 1e9f }
            for (k in g.labLamps.indices) {
                val l = g.labLamps[k]; val dx = l[0] - g.px; val dz = l[1] - g.pz; val d = dx * dx + dz * dz
                var slot = -1
                for (s in 0 until 4) if (d < dd[s]) { slot = s; break }
                if (slot >= 0) {
                    for (s in 3 downTo slot + 1) { dd[s] = dd[s - 1]; idx[s] = idx[s - 1] }
                    dd[slot] = d; idx[slot] = k
                }
            }
            for (s in 0 until 4) {
                if (idx[s] >= 0) {
                    val l = g.labLamps[idx[s]]
                    lp[s * 3] = l[0]; lp[s * 3 + 1] = 2.7f; lp[s * 3 + 2] = l[1]; li[s] = 1.6f * (if (s == 0) flick else 1f)
                } else li[s] = 0f
            }
        } else if (g.chaseVisible && g.px > 40f) {
            val lxc = Math.round(g.px / 14f) * 14f
            lp[0] = lxc - 14f; lp[1] = 3.4f; lp[2] = -2f; li[0] = 2.2f
            lp[3] = lxc; lp[4] = 3.4f; lp[5] = -2f; li[1] = 2.2f
            lp[6] = lxc + 14f; lp[7] = 3.4f; lp[8] = -2f; li[2] = 2.2f
        }
        GLES30.glUniform3fv(uLP, 4, lp, 0)
        GLES30.glUniform1fv(uLI, 4, li, 0)
        GLES30.glUniform1f(uBoost, 0f)
        GLES30.glUniform3f(uTint, 1f, 1f, 1f)

        val id = FloatArray(16); Matrix.setIdentityM(id, 0)
        world.node("door")?.ay = g.doorAng
        world.node("fridgedoor")?.ay = -g.fridgeAng
        for (i in 0 until 4) world.node("cab${i + 1}")?.ay = g.cabAng[i]
        world.node("keyobj")?.visible = g.keyVisible
        if (g.scene == 1) {
            for (i in 1..4) stairs.node("blood$i")?.visible = g.bloodLevel >= i
            stairs.node("ndoorC")?.visible = !g.nDoorOpen
            stairs.node("ndoorO")?.visible = g.nDoorOpen
            if (g.towerMode) drawTower(g) else stairs.draw(shader, vp, id)
        } else if (g.scene == 5) {
            buttons.node("wallL")?.px = g.wallShrink / 2f
            buttons.node("wallR")?.px = -g.wallShrink / 2f
            for (i in 0..9) buttons.node("b$i")?.visible = !g.btnDown[i]
            buttons.draw(shader, vp, id)
        } else if (g.scene == 6) {
            roof.draw(shader, vp, id)
        } else if (g.scene == 4) {
            for (i in 0..3) arena.node("on$i")?.visible = g.stPressed[i]
            arena.draw(shader, vp, id)
        } else if (g.scene == 3) {
            lab2.node("pdoor")?.visible = g.pdoorClosed
            lab2.node("cdoor")?.visible = g.cdoorClosed
            lab2.draw(shader, vp, id)
        } else if (g.scene == 2) {
            lab.node("cave")?.visible = g.caveOn
            lab.draw(shader, vp, id)
        } else if (g.scene == 7) {
            drawCamp(g)
        } else if (g.scene == 8) {
            drawRoad(g)
        } else {
            world.draw(shader, vp, id)
            if (g.chaseVisible) chase.draw(shader, vp, id)
            if (g.highriseOn) highrise.draw(shader, vp, id)
        }

        if (g.monsterVisible) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.mx, g.mBaseY + g.mYOff, g.mz)
            Matrix.rotateM(m, 0, g.mYaw, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, g.mPitch, 1f, 0f, 0f)
            Matrix.rotateM(m, 0, g.mRoll, 0f, 0f, 1f)
            Matrix.scaleM(m, 0, 1f, g.mSY, 1f)
            if (g.frozen) { GLES30.glUniform3f(uTint, 0.45f, 0.8f, 1.7f); GLES30.glUniform1f(uBoost, 0.25f) }
            if (g.phase == Phase.BATTLE) GLES30.glUniform1f(uBoost, 0.2f)
            monster.draw(shader, vp, m)
            if (g.phase == Phase.BATTLE) GLES30.glUniform1f(uBoost, 0f)
            if (g.frozen) { GLES30.glUniform3f(uTint, 1f, 1f, 1f); GLES30.glUniform1f(uBoost, 0f) }
        }

        if (g.mutantOn) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.mx, 0f, g.mz)
            Matrix.rotateM(m, 0, atan2(g.px - g.mx, g.pz - g.mz) * Game.DEG + g.mutantYawOff, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, sin(g.time * 30f) * 2f + g.mutantTilt, 0f, 0f, 1f)
            Matrix.scaleM(m, 0, g.mutantScale, g.mutantScale, g.mutantScale)
            mutant.node("spk1")?.visible = g.mutantSpikes >= 1
            mutant.node("spk2")?.visible = g.mutantSpikes >= 2
            mutant.node("spk3")?.visible = g.mutantSpikes >= 3
            GLES30.glUniform1f(uBoost, 0.3f)
            mutant.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.bVisible) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.bx, g.bBaseY, g.bz)
            Matrix.rotateM(m, 0, g.bYaw, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, g.bPitch, 1f, 0f, 0f)
            GLES30.glUniform3f(uTint, 0.35f, 0.6f, 1.7f)
            monster.draw(shader, vp, m)
            GLES30.glUniform3f(uTint, 1f, 1f, 1f)
        }

        if (g.holding && !g.projActive && !g.dead) {
            val fill = g.charge
            val shake = if (g.charging) fill * 0.02f else 0f
            val bx = ex + fx * 0.55f + rx * (0.24f + shake * sin(g.time * 60f)) + ux * 0f
            val by = ey + fy * 0.55f - 0.22f + shake * cos(g.time * 55f)
            val bz = ez + fz * 0.55f + rz * (0.24f + shake * sin(g.time * 60f))
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, bx, by, bz)
            Matrix.rotateM(m, 0, g.yaw, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, -g.pitch, 1f, 0f, 0f)
            Matrix.rotateM(m, 0, 20f, 0f, 0f, 1f)
            Matrix.scaleM(m, 0, 1.3f + fill * 0.3f, 1.3f + fill * 0.3f, 1.3f + fill * 0.3f)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glUniform1f(uBoost, 0.5f)
            melon.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.gunLevel > 0.01f && !g.dead) {
            val gux = -sin(pitR) * sin(yawR); val guy = cos(pitR); val guz = -sin(pitR) * cos(yawR)
            val lv = g.gunLevel
            val off = -0.55f + 0.34f * lv
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, ex + fx * 0.62f + rx * 0.22f + gux * off, ey + fy * 0.62f + guy * off, ez + fz * 0.62f + rz * 0.22f + guz * off)
            Matrix.rotateM(m, 0, g.yaw + 5f, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, -g.pitch - (if (g.flash > 0.4f) 12f else 0f), 1f, 0f, 0f)
            Matrix.scaleM(m, 0, 1.7f, 1.7f, 1.7f)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glUniform1f(uBoost, 0.55f)
            gun.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.phase == Phase.STREET2 && !g.hasTaser) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, -13f, 0.25f + 0.04f * sin(g.time * 2f), -2.8f)
            Matrix.rotateM(m, 0, g.time * 50f, 0f, 1f, 0f)
            Matrix.scaleM(m, 0, 2.6f, 2.6f, 2.6f)
            GLES30.glUniform1f(uBoost, 0.8f)
            taser.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.hasTaser && (g.phase == Phase.STREET2 || g.phase == Phase.CHASE2 || (g.phase == Phase.LAB && g.labState == 4)) && !g.dead) {
            val tux = -sin(pitR) * sin(yawR); val tuy = cos(pitR); val tuz = -sin(pitR) * cos(yawR)
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, ex + fx * 0.5f + rx * 0.2f + tux * -0.22f, ey + fy * 0.5f + tuy * -0.22f, ez + fz * 0.5f + rz * 0.2f + tuz * -0.22f)
            Matrix.rotateM(m, 0, g.yaw + 6f, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, -g.pitch, 1f, 0f, 0f)
            Matrix.scaleM(m, 0, 3.2f, 3.2f, 3.2f)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glUniform1f(uBoost, if (g.flash > 0.3f) 1.1f else 0.5f)
            taser.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.scene == 2 && g.phase == Phase.LAB && !g.hasSyringe) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, LabData.SYR_X, 0.95f + 0.03f * sin(g.time * 2f), LabData.SYR_Z)
            Matrix.rotateM(m, 0, g.time * 40f, 0f, 1f, 0f)
            Matrix.scaleM(m, 0, 2.2f, 2.2f, 2.2f)
            GLES30.glUniform1f(uBoost, 0.9f)
            syringe.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.zapping) {
            val rnd = kotlin.random.Random((g.time * 30f).toInt())
            GLES30.glUniform1f(uBoost, 1.5f)
            for (coil in 0..1) {
                val cx0 = if (coil == 0) LabData.COIL_AX else LabData.COIL_BX
                val cz0 = if (coil == 0) LabData.COIL_AZ else LabData.COIL_BZ
                var qx = cx0; var qy = 2.8f; var qz = cz0
                for (seg in 1..3) {
                    val t = seg / 3f
                    val jx = if (seg < 3) (rnd.nextFloat() - 0.5f) * 0.8f else 0f
                    val jy = if (seg < 3) (rnd.nextFloat() - 0.5f) * 0.6f else 0f
                    val jz = if (seg < 3) (rnd.nextFloat() - 0.5f) * 0.8f else 0f
                    val tx = cx0 + (g.mx - cx0) * t + jx
                    val ty = 2.8f + (1.3f - 2.8f) * t + jy
                    val tz = cz0 + (g.mz - cz0) * t + jz
                    drawBolt(qx, qy, qz, tx, ty, tz)
                    qx = tx; qy = ty; qz = tz
                }
            }
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.gibOn) {
            GLES30.glUniform3f(uTint, 0.85f, 0.5f, 0.45f)
            for (i in 0 until Game.GIBN) {
                val o = i * 6
                val m = FloatArray(16); Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, g.gib[o], g.gib[o + 1], g.gib[o + 2])
                Matrix.rotateM(m, 0, g.time * 120f + i * 37f, 1f, 0.4f, 0.2f)
                val sc = 0.6f + (i % 5) * 0.25f
                Matrix.scaleM(m, 0, sc, sc, sc)
                gibModel.draw(shader, vp, m)
            }
            GLES30.glUniform3f(uTint, 1f, 1f, 1f)
        }
        if (g.dropOn && g.scene == 2) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.dropX, 0.06f, g.dropZ)
            Matrix.rotateM(m, 0, 90f, 0f, 0f, 1f)
            Matrix.rotateM(m, 0, 30f, 0f, 1f, 0f)
            Matrix.scaleM(m, 0, 2.6f, 2.6f, 2.6f)
            GLES30.glUniform1f(uBoost, 0.6f)
            taser.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.sparkOn && g.scene == 3) {
            GLES30.glUniform3f(uTint, 1f, 0.7f, 0.2f); GLES30.glUniform1f(uBoost, 2f)
            val u = min(1f, g.sparkT / 10f)
            for (d in Lab2Data.dyna) {
                val m = FloatArray(16); Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, Lab2Data.COMP_X - 0.2f + (d[0] - Lab2Data.COMP_X + 0.2f) * u, 0.7f, Lab2Data.COMP_Z + (d[1] - Lab2Data.COMP_Z) * u)
                Matrix.scaleM(m, 0, 0.35f, 0.35f, 0.35f)
                gibModel.draw(shader, vp, m)
            }
            GLES30.glUniform3f(uTint, 1f, 1f, 1f); GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.boomOn) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.px + (247f - g.px) * 0.4f, 4f, -9f)
            Matrix.rotateM(m, 0, g.time * 30f, 0f, 1f, 0f)
            Matrix.scaleM(m, 0, g.boomScale * 3f, g.boomScale * 2f, g.boomScale * 3f)
            GLES30.glUniform3f(uTint, 1f, 0.55f, 0.15f); GLES30.glUniform1f(uBoost, 1.8f)
            gibModel.draw(shader, vp, m)
            GLES30.glUniform3f(uTint, 1f, 1f, 1f); GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.eggOn) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.eggX, g.eggY, g.eggZ)
            Matrix.rotateM(m, 0, g.time * 200f, 1f, 0.3f, 0.5f)
            Matrix.scaleM(m, 0, 4f, 4f, 4f)
            GLES30.glUniform3f(uTint, 0.12f, 0.12f, 0.15f)
            gibModel.draw(shader, vp, m)
            GLES30.glUniform3f(uTint, 1f, 1f, 1f)
        }
        if (g.phase == Phase.BIKE && !g.onBike) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, 226f, 0f, -8f)
            Matrix.rotateM(m, 0, 90f, 0f, 1f, 0f)
            Matrix.scaleM(m, 0, 1.2f, 1.2f, 1.2f)
            GLES30.glUniform1f(uBoost, 0.5f)
            bike.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.onBike) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, ex + fx * 0.25f, g.py, ez + fz * 0.25f)
            Matrix.rotateM(m, 0, g.yaw, 0f, 1f, 0f)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glUniform1f(uBoost, 0.5f)
            bike.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.scene == 4) {
            GLES30.glUniform3f(uTint, 0.55f, 0.55f, 0.62f)
            for (i in 0..3) {
                val m = FloatArray(16); Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, g.stX[i], 0f, g.stPos[i])
                monster.draw(shader, vp, m)
            }
            GLES30.glUniform3f(uTint, 1f, 1f, 1f)
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.cubeX, if (g.cubeHeld) 0.5f else 0f, g.cubeZ)
            cube.draw(shader, vp, m)
        }
        if (g.remoteOn) {
            val rux = -sin(pitR) * sin(yawR); val ruy = cos(pitR); val ruz = -sin(pitR) * cos(yawR)
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            val dn = -0.2f + 0.015f * g.remoteBtn
            Matrix.translateM(m, 0, ex + fx * 0.45f + rx * 0.12f + rux * dn, ey + fy * 0.45f + ruy * dn, ez + fz * 0.45f + rz * 0.12f + ruz * dn)
            Matrix.rotateM(m, 0, g.yaw, 0f, 1f, 0f)
            Matrix.rotateM(m, 0, -g.pitch + 20f, 1f, 0f, 0f)
            Matrix.scaleM(m, 0, 3.2f, 3.2f, 3.2f)
            GLES30.glClear(GLES30.GL_DEPTH_BUFFER_BIT)
            GLES30.glUniform1f(uBoost, 0.6f)
            remote.draw(shader, vp, m)
            GLES30.glUniform1f(uBoost, 0f)
        }
        if (g.scene == 1 && g.towerMode) {
            if (g.portalDoor >= 0) {
                val m = FloatArray(16); Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, -1.2f + 1.2f * g.portalDoor, 13.05f, -0.2f)
                val pul = 1f + 0.08f * sin(g.time * 6f)
                Matrix.scaleM(m, 0, 2.6f * pul, 10f * pul, 0.3f)
                GLES30.glUniform3f(uTint, 0.6f, 0.2f, 1.0f); GLES30.glUniform1f(uBoost, 2.2f)
                gibModel.draw(shader, vp, m)
                GLES30.glUniform3f(uTint, 1f, 1f, 1f); GLES30.glUniform1f(uBoost, 0f)
            }
            for (i in 0..2) if (g.dOpen4[i] && i != g.portalDoor) {
                val m = FloatArray(16); Matrix.setIdentityM(m, 0)
                Matrix.translateM(m, 0, -1.2f + 1.2f * i, 12.2f, -1.2f)
                Matrix.rotateM(m, 0, -90f, 1f, 0f, 0f)
                GLES30.glUniform3f(uTint, 0.7f, 0.7f, 0.75f)
                human.node("shovel")?.visible = false
                human.draw(shader, vp, m)
                GLES30.glUniform3f(uTint, 1f, 1f, 1f)
            }
        }
        drawCampExtras(g, ex, ey, ez, fx, fy, fz, ux, uy, uz)
        if (g.humanOn) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.hx, g.hy, g.hz)
            Matrix.rotateM(m, 0, g.hyaw, 0f, 1f, 0f)
            human.node("shovel")?.visible = g.shovelOn
            human.node("shovel")?.ax = g.shovelAng
            human.draw(shader, vp, m)
        }
        if (g.sofaOn) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.sofaX, 0f, g.sofaZ)
            sofa.draw(shader, vp, m)
        }
        if (g.projActive) {
            val m = FloatArray(16); Matrix.setIdentityM(m, 0)
            Matrix.translateM(m, 0, g.projPos[0], g.projPos[1], g.projPos[2])
            Matrix.rotateM(m, 0, g.time * 500f, 1f, 0.3f, 0f)
            Matrix.scaleM(m, 0, 1.4f, 1.4f, 1.4f)
            melon.draw(shader, vp, m)
        }
    }
}
