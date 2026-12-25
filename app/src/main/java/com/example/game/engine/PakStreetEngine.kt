package com.example.game.engine

import com.example.game.model.CameraMode
import com.example.game.model.CityId
import com.example.game.model.HudSnapshot
import com.example.game.model.MissionCompletionEvent
import com.example.game.model.MissionSpec
import com.example.game.model.RemotePlayerState
import com.example.game.model.VehicleId
import com.example.game.world.AabbCollider
import com.example.game.world.CityBuilder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class ControlsInput {
    @Volatile var throttle: Float = 0f   // -1..1 (gas / reverse-brake)
    @Volatile var steer: Float = 0f      // -1 (left) .. 1 (right)
    @Volatile var boost: Boolean = false
    @Volatile var handbrake: Boolean = false
    @Volatile var lookYawOffset: Float = 0f
}

data class AiVehicle(
    var x: Float,
    var z: Float,
    var headingRad: Float,
    var speed: Float,
    val vehicle: VehicleId,
    var wheelAngle: Float = 0f,
    var axisAlongZ: Boolean = true,
    var laneDir: Float = 1f,
)

data class PedestrianEntity(
    var x: Float,
    var z: Float,
    var headingRad: Float,
    var speed: Float,
    var walkPhase: Float,
)

data class CoinPickup(
    var x: Float,
    var z: Float,
    var collected: Boolean = false,
    var respawnTimer: Float = 0f,
)

data class Particle(
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float,
    var vy: Float,
    var vz: Float,
    var life: Float,
    var maxLife: Float,
    var r: Float,
    var g: Float,
    var b: Float,
    var size: Float,
)

data class ActiveMission(
    val spec: MissionSpec,
    var checkpointIndex: Int = 0,
    var timeLeftSec: Float = spec.timeLimitSec.toFloat(),
    var elapsedSec: Float = 0f,
)

/**
 * Core real-time simulation engine for PakStreet.
 * Thread-safe snapshot exchange between the GL render thread and Compose HUD.
 */
class PakStreetEngine(
    initialCity: CityId = CityId.KARACHI,
    initialVehicle: VehicleId = VehicleId.RICKSHAW,
) {
    val input = ControlsInput()

    @Volatile var currentCity: CityId = initialCity
        private set
    @Volatile var pendingCityRebuild: Boolean = false

    // Player / active vehicle physics state
    var playerX = 0f
    var playerZ = 18f
    var velX = 0f
    var velZ = 0f
    var headingRad = PI.toFloat() // Face north down main boulevard
    var currentVehicle: VehicleId = initialVehicle
    var inVehicle = true
    var parkedVehicleX = 0f
    var parkedVehicleZ = 18f
    var parkedVehicleHeading = PI.toFloat()

    // Dynamic physics tilt / suspension / wheel spin
    var wheelSpinRad = 0f
    var pitchRad = 0f
    var rollRad = 0f
    var bounceY = 0f
    var walkPhase = 0f
    var prevSpeedMs = 0f

    // Day-night cycle (0..24h)
    var hourOfDay = 17.6f // Golden-hour sunset on first launch!
    var autoCycleEnabled = true
    var headlightsManualOverride: Boolean? = null
    var nitroFuel = 1f
    var cameraMode = CameraMode.CHASE_CLOSE
    var camShake = 0f

    // World entities
    var colliders: List<AabbCollider> = emptyList()
    val aiTraffic = mutableListOf<AiVehicle>()
    val pedestrians = mutableListOf<PedestrianEntity>()
    val coins = mutableListOf<CoinPickup>()
    val particles = mutableListOf<Particle>()
    var worldTime = 0f

    // Missions & rewards
    var activeMission: ActiveMission? = null
    @Volatile var onMissionComplete: ((MissionCompletionEvent) -> Unit)? = null
    @Volatile var onMissionFailed: ((String) -> Unit)? = null
    @Volatile var onCoinCollected: (() -> Unit)? = null
    var coinsSession = 0
    var bonusCashSession = 0
    var bonusXpSession = 0

    // Remote multiplayer players keyed by userId
    @Volatile var remotePlayers: List<RemotePlayerState> = emptyList()
    private val smoothedRemote = mutableMapOf<String, FloatArray>() // [x, z, headingRad]

    private val rng = Random(2026)
    private var hudAccumulator = 0f
    private var particleAccum = 0f

    @Volatile var latestHud: HudSnapshot = HudSnapshot(city = initialCity, vehicle = initialVehicle)
        private set

    init {
        populateWorldEntities()
    }

    fun switchCity(city: CityId) {
        if (city == currentCity) return
        currentCity = city
        playerX = 0f
        playerZ = 18f
        velX = 0f
        velZ = 0f
        headingRad = PI.toFloat()
        parkedVehicleX = 0f
        parkedVehicleZ = 18f
        parkedVehicleHeading = headingRad
        inVehicle = true
        activeMission = null
        populateWorldEntities()
        pendingCityRebuild = true
    }

    fun switchVehicle(vehicle: VehicleId) {
        currentVehicle = vehicle
        inVehicle = true
        parkedVehicleX = playerX
        parkedVehicleZ = playerZ
        parkedVehicleHeading = headingRad
        rollRad = 0f
        pitchRad = 0f
        bounceY = 0.25f
    }

    fun toggleEnterExitVehicle() {
        if (inVehicle) {
            // Hop out to the left side of the vehicle
            parkedVehicleX = playerX
            parkedVehicleZ = playerZ
            parkedVehicleHeading = headingRad
            val leftX = cos(headingRad + PI.toFloat() * 0.5f) * (currentVehicle.halfWidth + 1.25f)
            val leftZ = -sin(headingRad + PI.toFloat() * 0.5f) * (currentVehicle.halfWidth + 1.25f)
            playerX += leftX
            playerZ += leftZ
            velX = 0f
            velZ = 0f
            inVehicle = false
        } else {
            val dist = hypot(playerX - parkedVehicleX, playerZ - parkedVehicleZ)
            if (dist < 6.5f) {
                playerX = parkedVehicleX
                playerZ = parkedVehicleZ
                headingRad = parkedVehicleHeading
                inVehicle = true
                return
            }
            // Or hop into any nearby AI Pakistani vehicle!
            val nearby = aiTraffic.minByOrNull { hypot(it.x - playerX, it.z - playerZ) }
            if (nearby != null && hypot(nearby.x - playerX, nearby.z - playerZ) < 6.5f) {
                currentVehicle = nearby.vehicle
                playerX = nearby.x
                playerZ = nearby.z
                headingRad = nearby.headingRad
                parkedVehicleX = nearby.x
                parkedVehicleZ = nearby.z
                parkedVehicleHeading = nearby.headingRad
                inVehicle = true
                aiTraffic.remove(nearby)
            }
        }
    }

    fun cycleCameraMode() {
        cameraMode = when (cameraMode) {
            CameraMode.CHASE_CLOSE -> CameraMode.CHASE_FAR
            CameraMode.CHASE_FAR -> CameraMode.HIGH_OVERVIEW
            CameraMode.HIGH_OVERVIEW -> CameraMode.CHASE_CLOSE
        }
    }

    fun toggleHeadlights() {
        val currentlyOn = areHeadlightsOn()
        headlightsManualOverride = !currentlyOn
    }

    fun areHeadlightsOn(): Boolean {
        return headlightsManualOverride ?: (hourOfDay < 6.8f || hourOfDay >= 17.2f)
    }

    fun setTimeHour(hour: Float) {
        hourOfDay = ((hour % 24f) + 24f) % 24f
    }

    fun startMission(spec: MissionSpec) {
        if (spec.city != currentCity) {
            switchCity(spec.city)
        }
        switchVehicle(spec.vehicle)
        playerX = 0f
        playerZ = 18f
        velX = 0f
        velZ = 0f
        val first = spec.checkpoints.firstOrNull()
        headingRad = if (first != null) {
            atan2(first.first - playerX, first.second - playerZ)
        } else {
            PI.toFloat()
        }
        activeMission = ActiveMission(spec = spec)
        bounceY = 0.2f
    }

    fun abortMission() {
        activeMission = null
    }

    private fun populateWorldEntities() {
        aiTraffic.clear()
        pedestrians.clear()
        coins.clear()
        particles.clear()

        val coords = CityBuilder.ROAD_COORDS
        val types = VehicleId.entries

        // Spawn 18 autonomous Pakistani traffic vehicles
        for (i in 0 until 18) {
            val axisZ = i % 2 == 0
            val laneCoord = coords[(i + 1) % coords.size]
            val dir = if (i % 4 < 2) 1f else -1f
            val laneOffset = if (dir > 0f) 3.4f else -3.4f
            val pos = -160f + (i * 19f) % 320f
            val x = if (axisZ) laneCoord + laneOffset else pos
            val z = if (axisZ) pos else laneCoord - laneOffset
            val heading = if (axisZ) {
                if (dir > 0f) 0f else PI.toFloat()
            } else {
                if (dir > 0f) (PI * 0.5).toFloat() else (-PI * 0.5).toFloat()
            }
            val vehicle = types[i % types.size]
            aiTraffic.add(
                AiVehicle(
                    x = x,
                    z = z,
                    headingRad = heading,
                    speed = 6.5f + rng.nextFloat() * 6.5f,
                    vehicle = vehicle,
                    axisAlongZ = axisZ,
                    laneDir = dir,
                )
            )
        }

        // Spawn 16 pedestrians along bazaar sidewalks
        for (i in 0 until 16) {
            val rx = coords[rng.nextInt(coords.size)]
            val rz = -150f + rng.nextFloat() * 300f
            val side = if (rng.nextBoolean()) 9.2f else -9.2f
            pedestrians.add(
                PedestrianEntity(
                    x = rx + side,
                    z = rz,
                    headingRad = if (rng.nextBoolean()) 0f else PI.toFloat(),
                    speed = 1.4f + rng.nextFloat() * 0.8f,
                    walkPhase = rng.nextFloat() * 6.28f,
                )
            )
        }

        // Spawn golden Rupee coin pickups along boulevards
        for (c in listOf(-120f, -60f, 0f, 60f, 120f)) {
            for (p in listOf(-150f, -90f, -30f, 30f, 90f, 150f)) {
                if (abs(c) < 1f && abs(p - 18f) < 10f) continue
                if ((c.toInt() + p.toInt()) % 60 == 0) {
                    coins.add(CoinPickup(x = c, z = p))
                }
            }
        }
    }

    fun update(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        worldTime += dt

        // Dynamic day-night progression (~4 min per full 24h cycle)
        if (autoCycleEnabled) {
            hourOfDay = (hourOfDay + dt * 0.09f) % 24f
        }

        if (inVehicle) {
            updateVehiclePhysics(dt)
        } else {
            updateOnFoot(dt)
        }

        // Keep inside city perimeter
        val lim = CityBuilder.WORLD_HALF - 4f
        if (playerX < -lim) { playerX = -lim; velX *= -0.35f }
        if (playerX > lim) { playerX = lim; velX *= -0.35f }
        if (playerZ < -lim) { playerZ = -lim; velZ *= -0.35f }
        if (playerZ > lim) { playerZ = lim; velZ *= -0.35f }

        resolveWorldCollisions()
        updateAiTraffic(dt)
        updatePedestrians(dt)
        updateCoins(dt)
        updateParticles(dt)
        updateMission(dt)
        smoothRemotePlayers(dt)

        if (camShake > 0f) camShake = (camShake - dt * 2.8f).coerceAtLeast(0f)

        hudAccumulator += dt
        if (hudAccumulator >= 0.06f) {
            hudAccumulator = 0f
            publishHudSnapshot()
        }
    }

    private fun updateVehiclePhysics(dt: Float) {
        val spec = currentVehicle
        val fwdX = sin(headingRad)
        val fwdZ = cos(headingRad)
        val rightX = cos(headingRad)
        val rightZ = -sin(headingRad)

        var forwardVel = velX * fwdX + velZ * fwdZ
        var lateralVel = velX * rightX + velZ * rightZ

        val maxSpeedMs = spec.maxSpeedKmh / 3.6f
        val boostActive = input.boost && nitroFuel > 0.05f && input.throttle > 0.1f
        val effectiveMaxMs = if (boostActive) maxSpeedMs * 1.38f else maxSpeedMs

        if (boostActive) {
            nitroFuel = (nitroFuel - dt * 0.34f).coerceAtLeast(0f)
        } else {
            nitroFuel = (nitroFuel + dt * 0.08f).coerceAtMost(1f)
        }

        val throttle = input.throttle
        val accelMult = if (boostActive) 1.85f else 1f
        if (throttle > 0.02f) {
            forwardVel += throttle * spec.accelForce * accelMult * dt
        } else if (throttle < -0.02f) {
            if (forwardVel > 1.0f) {
                forwardVel += throttle * spec.brakeForce * dt
            } else {
                forwardVel += throttle * (spec.accelForce * 0.62f) * dt
            }
        } else {
            // Natural rolling drag
            forwardVel *= (1f - 1.15f * dt).coerceAtLeast(0f)
        }

        if (input.handbrake) {
            forwardVel *= (1f - 2.6f * dt).coerceAtLeast(0f)
        }

        forwardVel = forwardVel.coerceIn(-maxSpeedMs * 0.38f, effectiveMaxMs)

        // Realistic speed-dependent steering
        val speedFactor = (abs(forwardVel) / 7f).coerceIn(0f, 1f)
        val reverseSign = if (forwardVel >= -0.2f) 1f else -1f
        val steerInput = input.steer // -1 left, +1 right
        headingRad -= steerInput * spec.turnRate * speedFactor * reverseSign * dt

        // Lateral tire grip (drifting lowers grip for juicy arcade-realistic slides!)
        val grip = if (input.handbrake) spec.driftGrip * 0.32f else spec.driftGrip
        lateralVel *= (1f - grip * dt).coerceAtLeast(0f)

        // Reconstruct world velocity from new heading basis
        val nFwdX = sin(headingRad)
        val nFwdZ = cos(headingRad)
        val nRightX = cos(headingRad)
        val nRightZ = -sin(headingRad)

        velX = nFwdX * forwardVel + nRightX * lateralVel
        velZ = nFwdZ * forwardVel + nRightZ * lateralVel

        playerX += velX * dt
        playerZ += velZ * dt

        // Suspension pitch/roll/motorcycle lean!
        val accelActual = (forwardVel - prevSpeedMs) / dt
        prevSpeedMs = forwardVel
        val targetPitch = (-accelActual * 0.0045f).coerceIn(-spec.bodyPitchFactor, spec.bodyPitchFactor)
        val targetRoll = (-steerInput * speedFactor * spec.bodyRollFactor).coerceIn(-0.48f, 0.48f)
        pitchRad += (targetPitch - pitchRad) * (dt * 7f).coerceAtMost(1f)
        rollRad += (targetRoll - rollRad) * (dt * 8f).coerceAtMost(1f)
        bounceY += (0f - bounceY) * (dt * 9f).coerceAtMost(1f)

        // Wheel spin
        wheelSpinRad += (forwardVel / 0.35f) * dt

        // Keep parkedVehicle synced to current vehicle
        parkedVehicleX = playerX
        parkedVehicleZ = playerZ
        parkedVehicleHeading = headingRad

        // Spawn exhaust smoke, chai steam (thela!), boost flame, or drift dust!
        particleAccum += dt
        if (particleAccum >= 0.06f) {
            particleAccum = 0f
            val rearX = playerX - nFwdX * (spec.halfLength + 0.2f)
            val rearZ = playerZ - nFwdZ * (spec.halfLength + 0.2f)
            if (boostActive) {
                spawnParticle(rearX, 0.45f, rearZ, -nFwdX * 3f, 0.6f, -nFwdZ * 3f, 0.32f, 1.0f, 0.62f, 0.14f, 0.42f)
            } else if (spec == VehicleId.THELA) {
                // Iconic steaming chai pot cloud!
                spawnParticle(playerX - 0.3f, 1.55f, playerZ + 0.2f, (rng.nextFloat() - 0.5f) * 0.6f, 1.8f, (rng.nextFloat() - 0.5f) * 0.6f, 0.85f, 0.94f, 0.96f, 0.98f, 0.28f)
            } else if (abs(lateralVel) > 2.8f) {
                // Drift dust cloud
                spawnParticle(rearX, 0.18f, rearZ, (rng.nextFloat() - 0.5f) * 1.5f, 0.8f, (rng.nextFloat() - 0.5f) * 1.5f, 0.55f, 0.82f, 0.76f, 0.66f, 0.46f)
            } else if (abs(forwardVel) > 3f) {
                spawnParticle(rearX, 0.26f, rearZ, (rng.nextFloat() - 0.5f) * 0.4f, 0.55f, (rng.nextFloat() - 0.5f) * 0.4f, 0.45f, 0.72f, 0.72f, 0.74f, 0.20f)
            }
        }
    }

    private fun updateOnFoot(dt: Float) {
        val walkSpeed = if (input.boost) 10.5f else 6.2f
        val fwdX = sin(headingRad)
        val fwdZ = cos(headingRad)
        headingRad -= input.steer * 2.8f * dt
        val move = input.throttle.coerceIn(-0.6f, 1f) * walkSpeed
        velX = fwdX * move
        velZ = fwdZ * move
        playerX += velX * dt
        playerZ += velZ * dt
        if (abs(move) > 0.3f) {
            walkPhase += dt * (if (input.boost) 14f else 9f)
            bounceY = abs(sin(walkPhase)) * 0.10f
        } else {
            bounceY *= 0.8f
        }
        rollRad *= 0.85f
        pitchRad *= 0.85f
    }

    private fun resolveWorldCollisions() {
        val radius = if (inVehicle) currentVehicle.halfWidth + 0.35f else 0.5f
        for (c in colliders) {
            val closestX = playerX.coerceIn(c.minX, c.maxX)
            val closestZ = playerZ.coerceIn(c.minZ, c.maxZ)
            val dx = playerX - closestX
            val dz = playerZ - closestZ
            val distSq = dx * dx + dz * dz
            if (distSq < radius * radius) {
                val dist = kotlin.math.sqrt(distSq).coerceAtLeast(0.001f)
                val nx = if (distSq > 0.0001f) dx / dist else 0f
                val nz = if (distSq > 0.0001f) dz / dist else 1f
                val pen = radius - dist
                playerX += nx * pen
                playerZ += nz * pen
                val vn = velX * nx + velZ * nz
                if (vn < 0f) {
                    velX -= 1.38f * vn * nx
                    velZ -= 1.38f * vn * nz
                    if (abs(vn) > 5f) camShake = (abs(vn) / 28f).coerceAtMost(0.65f)
                }
            }
        }

        // Collisions against AI traffic vehicles
        if (inVehicle) {
            for (ai in aiTraffic) {
                val dx = playerX - ai.x
                val dz = playerZ - ai.z
                val minDist = currentVehicle.halfWidth + ai.vehicle.halfWidth + 0.5f
                val distSq = dx * dx + dz * dz
                if (distSq < minDist * minDist && distSq > 0.001f) {
                    val dist = kotlin.math.sqrt(distSq)
                    val nx = dx / dist
                    val nz = dz / dist
                    val pen = (minDist - dist) * 0.6f
                    playerX += nx * pen
                    playerZ += nz * pen
                    ai.x -= nx * pen * 0.8f
                    ai.z -= nz * pen * 0.8f
                    velX += nx * 3.5f
                    velZ += nz * 3.5f
                    camShake = 0.35f
                    bounceY = 0.14f
                }
            }
        }
    }

    private fun updateAiTraffic(dt: Float) {
        val lim = CityBuilder.WORLD_HALF
        for (ai in aiTraffic) {
            val dx = sin(ai.headingRad)
            val dz = cos(ai.headingRad)
            // Slow gently if player is directly in front
            val pDist = hypot(playerX - ai.x, playerZ - ai.z)
            val factor = if (pDist < 9f) 0.25f else 1f
            ai.x += dx * ai.speed * factor * dt
            ai.z += dz * ai.speed * factor * dt
            ai.wheelAngle += (ai.speed * factor / 0.38f) * dt
            if (ai.x > lim) ai.x = -lim
            if (ai.x < -lim) ai.x = lim
            if (ai.z > lim) ai.z = -lim
            if (ai.z < -lim) ai.z = lim
        }
    }

    private fun updatePedestrians(dt: Float) {
        val lim = CityBuilder.WORLD_HALF - 15f
        for (p in pedestrians) {
            p.z += cos(p.headingRad) * p.speed * dt
            p.walkPhase += dt * 6.5f
            if (p.z > lim) p.headingRad = PI.toFloat()
            if (p.z < -lim) p.headingRad = 0f
        }
    }

    private fun updateCoins(dt: Float) {
        for (c in coins) {
            if (c.collected) {
                c.respawnTimer -= dt
                if (c.respawnTimer <= 0f) c.collected = false
            } else {
                val dist = hypot(playerX - c.x, playerZ - c.z)
                if (dist < 3.0f) {
                    c.collected = true
                    c.respawnTimer = 28f
                    coinsSession += 1
                    bonusCashSession += 150
                    bonusXpSession += 20
                    nitroFuel = (nitroFuel + 0.25f).coerceAtMost(1f)
                    repeat(6) {
                        spawnParticle(
                            c.x, 1.3f, c.z,
                            (rng.nextFloat() - 0.5f) * 4f,
                            2.5f + rng.nextFloat() * 2f,
                            (rng.nextFloat() - 0.5f) * 4f,
                            0.55f, 1.0f, 0.85f, 0.18f, 0.28f,
                        )
                    }
                    onCoinCollected?.invoke()
                }
            }
        }
    }

    private fun updateParticles(dt: Float) {
        val it = particles.iterator()
        while (it.hasNext()) {
            val p = it.next()
            p.life += dt
            if (p.life >= p.maxLife) {
                it.remove()
            } else {
                p.x += p.vx * dt
                p.y += p.vy * dt
                p.z += p.vz * dt
                p.vy *= 0.96f
            }
        }
    }

    private fun spawnParticle(
        x: Float, y: Float, z: Float,
        vx: Float, vy: Float, vz: Float,
        maxLife: Float, r: Float, g: Float, b: Float, size: Float,
    ) {
        if (particles.size > 110) particles.removeAt(0)
        particles.add(Particle(x, y, z, vx, vy, vz, 0f, maxLife, r, g, b, size))
    }

    private fun updateMission(dt: Float) {
        val m = activeMission ?: return
        m.elapsedSec += dt
        m.timeLeftSec -= dt
        if (m.timeLeftSec <= 0f) {
            val titleKey = m.spec.titleKey
            activeMission = null
            onMissionFailed?.invoke(titleKey)
            return
        }
        val cp = m.spec.checkpoints.getOrNull(m.checkpointIndex) ?: return
        val dist = hypot(playerX - cp.first, playerZ - cp.second)
        if (dist < 8.5f) {
            m.checkpointIndex += 1
            bounceY = 0.18f
            repeat(10) {
                spawnParticle(
                    cp.first, 1.5f, cp.second,
                    (rng.nextFloat() - 0.5f) * 8f,
                    4.0f + rng.nextFloat() * 3f,
                    (rng.nextFloat() - 0.5f) * 8f,
                    0.75f, 0.20f, 0.98f, 0.62f, 0.36f,
                )
            }
            if (m.checkpointIndex >= m.spec.checkpoints.size) {
                val event = MissionCompletionEvent(
                    missionId = m.spec.id,
                    titleKey = m.spec.titleKey,
                    city = m.spec.city,
                    timeSec = maxOf(1, m.elapsedSec.toInt()),
                    rewardCash = m.spec.rewardCash,
                    rewardXp = m.spec.rewardXp,
                )
                bonusCashSession += m.spec.rewardCash
                bonusXpSession += m.spec.rewardXp
                activeMission = null
                onMissionComplete?.invoke(event)
            }
        }
    }

    private fun smoothRemotePlayers(dt: Float) {
        val activeIds = remotePlayers.map { it.userId }.toSet()
        smoothedRemote.keys.retainAll(activeIds)
        for (rp in remotePlayers) {
            val targetHeading = (rp.headingDeg * PI / 180.0).toFloat()
            val cur = smoothedRemote[rp.userId]
            if (cur == null) {
                smoothedRemote[rp.userId] = floatArrayOf(rp.x, rp.z, targetHeading)
            } else {
                val k = (dt * 7.5f).coerceAtMost(1f)
                cur[0] += (rp.x - cur[0]) * k
                cur[1] += (rp.z - cur[1]) * k
                cur[2] += angleDiff(targetHeading, cur[2]) * k
            }
        }
    }

    fun getSmoothedRemoteTransform(userId: String): FloatArray? = smoothedRemote[userId]

    private fun angleDiff(target: Float, current: Float): Float {
        var d = target - current
        while (d > PI) d -= (2f * PI.toFloat())
        while (d < -PI) d += (2f * PI.toFloat())
        return d
    }

    private fun publishHudSnapshot() {
        val speedKmh = (hypot(velX, velZ) * 3.6f).toInt()
        val m = activeMission
        val cp = m?.spec?.checkpoints?.getOrNull(m.checkpointIndex)
        val wpDist = if (cp != null) hypot(playerX - cp.first, playerZ - cp.second).toInt() else 0

        val nearVeh: VehicleId? = if (!inVehicle) {
            if (hypot(playerX - parkedVehicleX, playerZ - parkedVehicleZ) < 6.5f) {
                currentVehicle
            } else {
                aiTraffic.minByOrNull { hypot(it.x - playerX, it.z - playerZ) }
                    ?.takeIf { hypot(it.x - playerX, it.z - playerZ) < 6.5f }
                    ?.vehicle
            }
        } else null

        latestHud = HudSnapshot(
            city = currentCity,
            vehicle = currentVehicle,
            inVehicle = inVehicle,
            nearVehicle = nearVeh,
            speedKmh = speedKmh,
            playerX = playerX,
            playerZ = playerZ,
            playerHeadingDeg = Math.toDegrees(headingRad.toDouble()).toFloat(),
            hourOfDay = hourOfDay,
            headlightsOn = areHeadlightsOn(),
            nitroFuel = nitroFuel,
            cameraMode = cameraMode,
            activeMissionId = m?.spec?.id,
            activeMissionTitleKey = m?.spec?.titleKey,
            checkpointIndex = m?.checkpointIndex ?: 0,
            totalCheckpoints = m?.spec?.checkpoints?.size ?: 0,
            missionTimeLeftSec = maxOf(0, (m?.timeLeftSec ?: 0f).toInt()),
            waypointX = cp?.first,
            waypointZ = cp?.second,
            waypointDistanceM = wpDist,
            coinsCollectedSession = coinsSession,
            missionBonusCash = bonusCashSession,
            missionBonusXp = bonusXpSession,
            minimapTraffic = aiTraffic.map { Triple(it.x, it.z, it.vehicle.accentColor.value.toLong()) },
            minimapRemote = remotePlayers.map { Triple(it.x, it.z, it.callsign) },
            minimapCoins = coins.filter { !it.collected }.map { it.x to it.z },
            remoteCount = remotePlayers.size,
        )
    }
}
