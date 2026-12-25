package com.example.game.engine

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import com.example.game.model.CameraMode
import com.example.game.model.VehicleId
import com.example.game.world.BuiltCity
import com.example.game.world.CityBuilder
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * High-performance OpenGL ES 2.0 renderer for PakStreet.
 * Supports dynamic 24-hour sky gradients, sun/moon arcs, twinkling night stars,
 * dynamic directional & hemisphere lighting, vehicle headlights, atmospheric fog,
 * articulated Pakistani vehicles, glowing mission beacons, coins, and particle FX.
 */
class PakStreetRenderer(
    private val engine: PakStreetEngine,
) : GLSurfaceView.Renderer {

    private var worldProgram = 0
    private var unlitProgram = 0

    // World shader handles
    private var uMvp = 0
    private var uModel = 0
    private var uNormalMat = 0
    private var uSunDir = 0
    private var uSunColor = 0
    private var uAmbientSky = 0
    private var uAmbientGround = 0
    private var uFogColor = 0
    private var uFogStart = 0
    private var uFogEnd = 0
    private var uCamPos = 0
    private var uNightFactor = 0
    private var uHeadlightPos = 0
    private var uHeadlightDir = 0
    private var uHeadlightOn = 0
    private var aPos = 0
    private var aNorm = 0
    private var aColor = 0

    // Unlit shader handles
    private var uUnlitMvp = 0
    private var aUnlitPos = 0
    private var aUnlitColor = 0

    private lateinit var builtCity: BuiltCity
    private lateinit var vehicleRigs: Map<VehicleId, VehicleModels.Rig>
    private lateinit var characterMesh: GlMesh
    private lateinit var coinMesh: GlMesh
    private lateinit var beaconMesh: GlMesh
    private lateinit var particleMesh: GlMesh
    private lateinit var starMesh: GlMesh
    private lateinit var sunDiscMesh: GlMesh

    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val normalMatrix = FloatArray(9)

    // Smooth camera state
    private var camX = 0f
    private var camY = 7f
    private var camZ = 28f
    private var lookX = 0f
    private var lookY = 1.8f
    private var lookZ = 10f
    private var lastFrameNs = 0L

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)

        worldProgram = createProgram(Shaders.WORLD_VERTEX, Shaders.WORLD_FRAGMENT)
        uMvp = GLES20.glGetUniformLocation(worldProgram, "uMvpMatrix")
        uModel = GLES20.glGetUniformLocation(worldProgram, "uModelMatrix")
        uNormalMat = GLES20.glGetUniformLocation(worldProgram, "uNormalMatrix")
        uSunDir = GLES20.glGetUniformLocation(worldProgram, "uSunDir")
        uSunColor = GLES20.glGetUniformLocation(worldProgram, "uSunColor")
        uAmbientSky = GLES20.glGetUniformLocation(worldProgram, "uAmbientSky")
        uAmbientGround = GLES20.glGetUniformLocation(worldProgram, "uAmbientGround")
        uFogColor = GLES20.glGetUniformLocation(worldProgram, "uFogColor")
        uFogStart = GLES20.glGetUniformLocation(worldProgram, "uFogStart")
        uFogEnd = GLES20.glGetUniformLocation(worldProgram, "uFogEnd")
        uCamPos = GLES20.glGetUniformLocation(worldProgram, "uCamPos")
        uNightFactor = GLES20.glGetUniformLocation(worldProgram, "uNightFactor")
        uHeadlightPos = GLES20.glGetUniformLocation(worldProgram, "uHeadlightPos")
        uHeadlightDir = GLES20.glGetUniformLocation(worldProgram, "uHeadlightDir")
        uHeadlightOn = GLES20.glGetUniformLocation(worldProgram, "uHeadlightOn")
        aPos = GLES20.glGetAttribLocation(worldProgram, "aPosition")
        aNorm = GLES20.glGetAttribLocation(worldProgram, "aNormal")
        aColor = GLES20.glGetAttribLocation(worldProgram, "aColor")

        unlitProgram = createProgram(Shaders.UNLIT_VERTEX, Shaders.UNLIT_FRAGMENT)
        uUnlitMvp = GLES20.glGetUniformLocation(unlitProgram, "uMvpMatrix")
        aUnlitPos = GLES20.glGetAttribLocation(unlitProgram, "aPosition")
        aUnlitColor = GLES20.glGetAttribLocation(unlitProgram, "aColor")

        vehicleRigs = VehicleModels.buildAll()
        characterMesh = VehicleModels.buildCharacterMesh()
        coinMesh = buildCoinMesh()
        beaconMesh = buildBeaconMesh()
        particleMesh = buildUnitCubeMesh()
        starMesh = buildStarfieldMesh()
        sunDiscMesh = buildSunDiscMesh()

        rebuildCity()
        lastFrameNs = System.nanoTime()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        val safeH = if (height <= 0) 1 else height
        GLES20.glViewport(0, 0, width, safeH)
        val aspect = width.toFloat() / safeH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 58f, aspect, 0.5f, 460f)
    }

    private fun rebuildCity() {
        builtCity = CityBuilder.build(engine.currentCity)
        engine.colliders = builtCity.colliders
        engine.pendingCityRebuild = false
    }

    override fun onDrawFrame(gl: GL10?) {
        val now = System.nanoTime()
        val dt = ((now - lastFrameNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
        lastFrameNs = now

        if (engine.pendingCityRebuild) {
            rebuildCity()
        }

        engine.update(dt)

        // Compute dynamic day-night palette
        val hour = engine.hourOfDay
        val sunAngle = ((hour - 6f) / 12f) * PI.toFloat() // 0 dawn, PI/2 noon, PI sunset
        val sunElev = sin(sunAngle)
        val nightFactor = (1f - ((sunElev + 0.12f) / 0.48f).coerceIn(0f, 1f))
        val sunsetFactor = (1f - kotlin.math.abs(sunElev - 0.16f) / 0.36f).coerceIn(0f, 1f)

        val skyR = lerp(lerp(0.24f, 0.96f, sunsetFactor), 0.04f, nightFactor)
        val skyG = lerp(lerp(0.60f, 0.52f, sunsetFactor), 0.07f, nightFactor)
        val skyB = lerp(lerp(0.88f, 0.34f, sunsetFactor), 0.16f, nightFactor)

        val sunR = lerp(lerp(1.0f, 1.0f, sunsetFactor), 0.30f, nightFactor)
        val sunG = lerp(lerp(0.95f, 0.58f, sunsetFactor), 0.38f, nightFactor)
        val sunB = lerp(lerp(0.85f, 0.30f, sunsetFactor), 0.58f, nightFactor)

        val sunDirX = cos(sunAngle) * 0.72f
        val sunDirY = if (sunElev > -0.1f) sunElev.coerceAtLeast(0.18f) else 0.45f
        val sunDirZ = 0.42f

        GLES20.glClearColor(skyR, skyG, skyB, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Smooth spring chase camera
        updateCamera(dt)

        Matrix.setLookAtM(viewMatrix, 0, camX, camY, camZ, lookX, lookY, lookZ, 0f, 1f, 0f)
        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)

        // Draw sky stars & glowing sun/moon
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glUseProgram(unlitProgram)
        if (nightFactor > 0.25f) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, camX, camY, camZ)
            Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
            GLES20.glUniformMatrix4fv(uUnlitMvp, 1, false, mvpMatrix, 0)
            starMesh.draw(aUnlitPos, -1, aUnlitColor)
        }
        // Sun / moon orb in sky
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, camX + sunDirX * 180f, camY + sunDirY * 140f, camZ + sunDirZ * 180f)
        Matrix.scaleM(modelMatrix, 0, 14f, 14f, 14f)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(uUnlitMvp, 1, false, mvpMatrix, 0)
        sunDiscMesh.draw(aUnlitPos, -1, aUnlitColor)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)

        // Activate world lit shader
        GLES20.glUseProgram(worldProgram)
        GLES20.glUniform3f(uSunDir, sunDirX, sunDirY, sunDirZ)
        GLES20.glUniform3f(uSunColor, sunR, sunG, sunB)
        GLES20.glUniform3f(uAmbientSky, lerp(0.54f, 0.14f, nightFactor), lerp(0.60f, 0.18f, nightFactor), lerp(0.72f, 0.30f, nightFactor))
        GLES20.glUniform3f(uAmbientGround, lerp(0.32f, 0.08f, nightFactor), lerp(0.28f, 0.09f, nightFactor), lerp(0.24f, 0.12f, nightFactor))
        GLES20.glUniform3f(uFogColor, skyR, skyG, skyB)
        GLES20.glUniform1f(uFogStart, 85f)
        GLES20.glUniform1f(uFogEnd, 290f)
        GLES20.glUniform3f(uCamPos, camX, camY, camZ)
        GLES20.glUniform1f(uNightFactor, nightFactor)

        val fwdX = sin(engine.headingRad)
        val fwdZ = cos(engine.headingRad)
        val headlightsOn = engine.inVehicle && engine.areHeadlightsOn()
        GLES20.glUniform1f(uHeadlightOn, if (headlightsOn) 1f else 0f)
        GLES20.glUniform3f(
            uHeadlightPos,
            engine.playerX + fwdX * engine.currentVehicle.halfLength,
            1.0f,
            engine.playerZ + fwdZ * engine.currentVehicle.halfLength,
        )
        GLES20.glUniform3f(uHeadlightDir, fwdX, -0.14f, fwdZ)

        // 1. City world mesh
        Matrix.setIdentityM(modelMatrix, 0)
        drawWorldMesh(builtCity.mesh)

        // 2. Player vehicle (either driven or parked)
        val vehX = if (engine.inVehicle) engine.playerX else engine.parkedVehicleX
        val vehZ = if (engine.inVehicle) engine.playerZ else engine.parkedVehicleZ
        val vehHeading = if (engine.inVehicle) engine.headingRad else engine.parkedVehicleHeading
        val vehPitch = if (engine.inVehicle) engine.pitchRad else 0f
        val vehRoll = if (engine.inVehicle) engine.rollRad else 0f
        val vehBounce = if (engine.inVehicle) engine.bounceY else 0f
        drawVehicle(engine.currentVehicle, vehX, vehBounce, vehZ, vehHeading, vehPitch, vehRoll, engine.wheelSpinRad)

        // 3. On-foot character when outside vehicle
        if (!engine.inVehicle) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, engine.playerX, engine.bounceY, engine.playerZ)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(engine.headingRad.toDouble()).toFloat(), 0f, 1f, 0f)
            drawWorldMesh(characterMesh)
        }

        // 4. Autonomous AI traffic
        for (ai in engine.aiTraffic) {
            drawVehicle(ai.vehicle, ai.x, 0f, ai.z, ai.headingRad, 0f, 0f, ai.wheelAngle)
        }

        // 5. Real-time multiplayer remote players!
        for (rp in engine.remotePlayers) {
            val sm = engine.getSmoothedRemoteTransform(rp.userId) ?: continue
            drawVehicle(rp.vehicle, sm[0], 0f, sm[1], sm[2], 0f, 0f, engine.worldTime * 4f)
            // Floating cyan diamond marker above multiplayer racers
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, sm[0], 4.8f + sin(engine.worldTime * 3.5f) * 0.25f, sm[1])
            Matrix.rotateM(modelMatrix, 0, engine.worldTime * 95f, 0f, 1f, 0f)
            Matrix.scaleM(modelMatrix, 0, 0.7f, 0.9f, 0.7f)
            drawWorldMesh(coinMesh)
        }

        // 6. Pedestrians on sidewalks
        for (p in engine.pedestrians) {
            val bob = kotlin.math.abs(sin(p.walkPhase)) * 0.08f
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, p.x, bob, p.z)
            Matrix.rotateM(modelMatrix, 0, Math.toDegrees(p.headingRad.toDouble()).toFloat(), 0f, 1f, 0f)
            drawWorldMesh(characterMesh)
        }

        // 7. Spinning Golden Rupee Coins
        val coinRot = engine.worldTime * 120f
        for (c in engine.coins) {
            if (c.collected) continue
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, c.x, 1.35f + sin(engine.worldTime * 3f + c.x) * 0.22f, c.z)
            Matrix.rotateM(modelMatrix, 0, coinRot, 0f, 1f, 0f)
            drawWorldMesh(coinMesh)
        }

        // 8. Active Mission Glowing Waypoint Beacon!
        val mission = engine.activeMission
        if (mission != null) {
            val cp = mission.spec.checkpoints.getOrNull(mission.checkpointIndex)
            if (cp != null) {
                val pulse = 1.0f + sin(engine.worldTime * 5f) * 0.14f
                Matrix.setIdentityM(modelMatrix, 0)
                Matrix.translateM(modelMatrix, 0, cp.first, 0f, cp.second)
                Matrix.rotateM(modelMatrix, 0, engine.worldTime * 45f, 0f, 1f, 0f)
                Matrix.scaleM(modelMatrix, 0, pulse, 1f, pulse)
                drawWorldMesh(beaconMesh)
            }
        }

        // 9. Particles (exhaust, chai steam, drift dust, sparks)
        for (pt in engine.particles) {
            val alpha = 1f - (pt.life / pt.maxLife)
            val s = pt.size * (0.6f + 0.9f * (1f - alpha))
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, pt.x, pt.y, pt.z)
            Matrix.scaleM(modelMatrix, 0, s, s, s)
            drawWorldMesh(particleMesh)
        }
    }

    private fun updateCamera(dt: Float) {
        val fwdX = sin(engine.headingRad + engine.input.lookYawOffset)
        val fwdZ = cos(engine.headingRad + engine.input.lookYawOffset)
        val speedMs = kotlin.math.hypot(engine.velX, engine.velZ)

        val (backDist, height, lookAhead) = when {
            !engine.inVehicle -> Triple(6.2f, 3.2f, 4.0f)
            engine.cameraMode == CameraMode.CHASE_CLOSE -> {
                val base = if (engine.currentVehicle == VehicleId.BUS || engine.currentVehicle == VehicleId.TRUCK) 13.5f else 8.8f
                Triple(base + speedMs * 0.14f, 4.4f + speedMs * 0.04f, 6.0f)
            }
            engine.cameraMode == CameraMode.CHASE_FAR -> {
                Triple(16.5f + speedMs * 0.18f, 7.6f, 8.0f)
            }
            else -> Triple(26f, 22f, 4.0f)
        }

        val shakeX = if (engine.camShake > 0f) (sin(engine.worldTime * 47f) * engine.camShake * 0.6f) else 0f
        val shakeY = if (engine.camShake > 0f) (cos(engine.worldTime * 53f) * engine.camShake * 0.4f) else 0f

        val targetX = engine.playerX - fwdX * backDist + shakeX
        val targetY = height + shakeY
        val targetZ = engine.playerZ - fwdZ * backDist
        val targetLookX = engine.playerX + fwdX * lookAhead
        val targetLookY = if (engine.inVehicle) 1.55f else 1.35f
        val targetLookZ = engine.playerZ + fwdZ * lookAhead

        val k = (dt * 7.2f).coerceAtMost(1f)
        camX += (targetX - camX) * k
        camY += (targetY - camY) * k
        camZ += (targetZ - camZ) * k
        lookX += (targetLookX - lookX) * (k * 1.3f).coerceAtMost(1f)
        lookY += (targetLookY - lookY) * k
        lookZ += (targetLookZ - lookZ) * (k * 1.3f).coerceAtMost(1f)
    }

    private fun drawVehicle(
        vehicle: VehicleId,
        x: Float, y: Float, z: Float,
        headingRad: Float,
        pitchRad: Float,
        rollRad: Float,
        wheelSpinRad: Float,
    ) {
        val rig = vehicleRigs[vehicle] ?: return
        val degY = Math.toDegrees(headingRad.toDouble()).toFloat()
        val degPitch = Math.toDegrees(pitchRad.toDouble()).toFloat()
        val degRoll = Math.toDegrees(rollRad.toDouble()).toFloat()

        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        Matrix.rotateM(modelMatrix, 0, degY, 0f, 1f, 0f)
        Matrix.rotateM(modelMatrix, 0, degPitch, 1f, 0f, 0f)
        Matrix.rotateM(modelMatrix, 0, degRoll, 0f, 0f, 1f)
        drawWorldMesh(rig.body)

        val wheelDeg = Math.toDegrees(wheelSpinRad.toDouble()).toFloat()
        for (off in rig.wheelOffsets) {
            Matrix.setIdentityM(modelMatrix, 0)
            Matrix.translateM(modelMatrix, 0, x, y, z)
            Matrix.rotateM(modelMatrix, 0, degY, 0f, 1f, 0f)
            Matrix.translateM(modelMatrix, 0, off.first, off.second, off.third)
            Matrix.rotateM(modelMatrix, 0, wheelDeg, 1f, 0f, 0f)
            drawWorldMesh(rig.wheel)
        }
    }

    private fun drawWorldMesh(mesh: GlMesh) {
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        // Extract upper-left 3x3 for normal transform
        normalMatrix[0] = modelMatrix[0]; normalMatrix[1] = modelMatrix[1]; normalMatrix[2] = modelMatrix[2]
        normalMatrix[3] = modelMatrix[4]; normalMatrix[4] = modelMatrix[5]; normalMatrix[5] = modelMatrix[6]
        normalMatrix[6] = modelMatrix[8]; normalMatrix[7] = modelMatrix[9]; normalMatrix[8] = modelMatrix[10]

        GLES20.glUniformMatrix4fv(uMvp, 1, false, mvpMatrix, 0)
        GLES20.glUniformMatrix4fv(uModel, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix3fv(uNormalMat, 1, false, normalMatrix, 0)
        mesh.draw(aPos, aNorm, aColor)
    }

    private fun buildCoinMesh(): GlMesh {
        val mb = MeshBuilder(400)
        mb.box(0f, 0f, 0f, 0.72f, 0.72f, 0.16f, 1.0f, 0.84f, 0.12f, 0.55f)
        mb.box(0f, 0f, 0f, 0.42f, 0.42f, 0.22f, 1.0f, 0.96f, 0.48f, 0.55f)
        return mb.build()
    }

    private fun buildBeaconMesh(): GlMesh {
        val mb = MeshBuilder(800)
        mb.cylinderY(0f, 0.08f, 0f, 4.4f, 4.4f, 0.35f, 14, 1.0f, 0.82f, 0.14f, 0.55f)
        mb.cylinderY(0f, 0.4f, 0f, 0.65f, 0.18f, 24f, 8, 0.20f, 0.96f, 0.64f, 0.55f)
        mb.pyramid(0f, 4.2f, 0f, 2.2f, 2.2f, 2.6f, 1.0f, 0.86f, 0.16f, 0.55f)
        return mb.build()
    }

    private fun buildUnitCubeMesh(): GlMesh {
        val mb = MeshBuilder(240)
        mb.box(0f, 0f, 0f, 1f, 1f, 1f, 0.94f, 0.92f, 0.86f, 0.86f)
        return mb.build()
    }

    private fun buildStarfieldMesh(): GlMesh {
        val mb = MeshBuilder(1600)
        val rng = Random(1947)
        for (i in 0 until 65) {
            val theta = rng.nextFloat() * PI.toFloat() * 2f
            val phi = 0.2f + rng.nextFloat() * 1.15f
            val dist = 210f
            val x = cos(theta) * cos(phi) * dist
            val y = sin(phi) * dist
            val z = sin(theta) * cos(phi) * dist
            val s = 0.8f + rng.nextFloat() * 1.2f
            mb.box(x, y, z, s, s, s, 0.96f, 0.96f, 1.0f, 1f)
        }
        return mb.build()
    }

    private fun buildSunDiscMesh(): GlMesh {
        val mb = MeshBuilder(300)
        mb.box(0f, 0f, 0f, 1f, 1f, 1f, 1.0f, 0.92f, 0.66f, 1f)
        return mb.build()
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t

    private fun createProgram(vertSrc: String, fragSrc: String): Int {
        val v = compileShader(GLES20.GL_VERTEX_SHADER, vertSrc)
        val f = compileShader(GLES20.GL_FRAGMENT_SHADER, fragSrc)
        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, v)
        GLES20.glAttachShader(p, f)
        GLES20.glLinkProgram(p)
        return p
    }

    private fun compileShader(type: Int, src: String): Int {
        val s = GLES20.glCreateShader(type)
        GLES20.glShaderSource(s, src)
        GLES20.glCompileShader(s)
        return s
    }
}
