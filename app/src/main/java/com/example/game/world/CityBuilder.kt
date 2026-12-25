package com.example.game.world

import com.example.game.engine.GlMesh
import com.example.game.engine.MeshBuilder
import com.example.game.model.CityId
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

data class AabbCollider(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
)

class BuiltCity(
    val city: CityId,
    val mesh: GlMesh,
    val colliders: List<AabbCollider>,
    val roadCoords: List<Float>,
    val worldHalfSize: Float,
)

/**
 * Generates an open-world Pakistani city block grid with wide roads, lane markings,
 * sidewalks, iconic monuments (Mazar-e-Quaid, Minar-e-Pakistan, Faisal Mosque, Bab-e-Khyber,
 * Multan Shrine, Pacco Qillo), bazaar awnings, palm/banyan trees, glowing streetlamps,
 * coastal waves (Karachi), and mountain ridges (Islamabad/Peshawar).
 */
object CityBuilder {
    val ROAD_COORDS = listOf(-180f, -120f, -60f, 0f, 60f, 120f, 180f)
    const val ROAD_WIDTH = 14f
    const val WORLD_HALF = 210f

    fun build(city: CityId): BuiltCity {
        val mb = MeshBuilder(90000)
        val colliders = mutableListOf<AabbCollider>()
        val rng = Random(city.ordinal * 997 + 42)

        val gr = city.groundRgb[0]; val gg = city.groundRgb[1]; val gb = city.groundRgb[2]
        val rr = city.roadTint[0]; val rg = city.roadTint[1]; val rb = city.roadTint[2]

        // Large ground plane extending past horizon
        mb.flatPlane(0f, 0f, 0f, 920f, 920f, gr, gg, gb, 1f)

        // Arabian Sea coast on the south/west horizon for Karachi
        if (city.hasCoast) {
            mb.flatPlane(0f, -0.05f, 340f, 920f, 260f, 0.08f, 0.42f, 0.62f, 1f)
            mb.flatPlane(0f, 0.02f, 212f, 920f, 14f, 0.90f, 0.84f, 0.66f, 1f)
        }

        // Margalla / Khyber hills rim for Islamabad & Peshawar
        if (city.hasHills) {
            for (i in 0 until 14) {
                val angle = (i / 14f) * (Math.PI.toFloat() * 2f)
                val dist = 290f + rng.nextFloat() * 60f
                val hx = cos(angle) * dist
                val hz = sin(angle) * dist
                val hSize = 95f + rng.nextFloat() * 65f
                val hHeight = 36f + rng.nextFloat() * 44f
                if (city == CityId.ISLAMABAD) {
                    mb.pyramid(hx, 0f, hz, hSize, hSize * 0.9f, hHeight, 0.16f, 0.36f, 0.22f)
                } else {
                    mb.pyramid(hx, 0f, hz, hSize, hSize * 0.9f, hHeight, 0.56f, 0.42f, 0.30f)
                }
            }
        }

        // Roads grid (N-S and E-W)
        val roadLen = WORLD_HALF * 2f + 20f
        for (coord in ROAD_COORDS) {
            // Vertical road (along Z)
            mb.flatPlane(coord, 0.04f, 0f, ROAD_WIDTH, roadLen, rr, rg, rb, 1f)
            // Horizontal road (along X)
            mb.flatPlane(0f, 0.045f, coord, roadLen, ROAD_WIDTH, rr, rg, rb, 1f)

            // Center dashed yellow/white lane markings
            var p = -WORLD_HALF
            while (p <= WORLD_HALF) {
                val isIntersection = ROAD_COORDS.any { kotlin.math.abs(it - p) < ROAD_WIDTH * 0.65f }
                if (!isIntersection) {
                    mb.flatPlane(coord, 0.06f, p, 0.38f, 4.2f, 0.96f, 0.80f, 0.22f, 1f)
                    mb.flatPlane(p, 0.06f, coord, 4.2f, 0.38f, 0.96f, 0.80f, 0.22f, 1f)
                }
                p += 11f
            }
        }

        // Iconic central monument plaza inside block around (30, -30) so roads at 0 stay crystal clear!
        buildLandmarkPlaza(mb, colliders, city, 30f, -30f)

        // Populate city blocks between roads
        for (xi in 0 until ROAD_COORDS.size - 1) {
            for (zi in 0 until ROAD_COORDS.size - 1) {
                val bx0 = ROAD_COORDS[xi] + ROAD_WIDTH * 0.5f + 3f
                val bx1 = ROAD_COORDS[xi + 1] - ROAD_WIDTH * 0.5f - 3f
                val bz0 = ROAD_COORDS[zi] + ROAD_WIDTH * 0.5f + 3f
                val bz1 = ROAD_COORDS[zi + 1] - ROAD_WIDTH * 0.5f - 3f
                val cx = (bx0 + bx1) * 0.5f
                val cz = (bz0 + bz1) * 0.5f
                val bw = bx1 - bx0
                val bd = bz1 - bz0

                // Raised concrete sidewalk pad
                mb.box(cx, 0.14f, cz, bw + 3.2f, 0.28f, bd + 3.2f, 0.66f, 0.64f, 0.58f)

                // Streetlamps on block corners
                addStreetLamp(mb, bx0 - 0.8f, bz0 - 0.8f)
                addStreetLamp(mb, bx1 + 0.8f, bz1 + 0.8f)

                // Skip building over the landmark plaza block
                if (kotlin.math.abs(cx - 30f) < 5f && kotlin.math.abs(cz - (-30f)) < 5f) continue

                // Open bazaar park in center-opposite block for easy donuts & drifting
                if (kotlin.math.abs(cx - (-30f)) < 5f && kotlin.math.abs(cz - 30f) < 5f) {
                    mb.flatPlane(cx, 0.30f, cz, bw - 2f, bd - 2f, 0.22f, 0.54f, 0.30f, 1f)
                    addPalmOrTree(mb, cx - 10f, cz - 10f, city.hasCoast)
                    addPalmOrTree(mb, cx + 10f, cz - 10f, city.hasCoast)
                    addPalmOrTree(mb, cx - 10f, cz + 10f, city.hasCoast)
                    addPalmOrTree(mb, cx + 10f, cz + 10f, city.hasCoast)
                    mb.cylinderY(cx, 0.30f, cz, 4.2f, 4.0f, 0.8f, 12, 0.88f, 0.86f, 0.80f)
                    mb.cylinderY(cx, 0.35f, cz, 3.4f, 3.4f, 0.65f, 12, 0.16f, 0.68f, 0.84f)
                    continue
                }

                // 2 buildings per block + colorful bazaar awnings + trees
                val palette = city.buildingPalette
                val colA = palette[rng.nextInt(palette.size)]
                val colB = palette[rng.nextInt(palette.size)]

                val splitVertical = rng.nextBoolean()
                if (splitVertical) {
                    val w1 = bw * 0.44f
                    val h1 = 9f + rng.nextFloat() * 19f
                    val b1x = cx - bw * 0.24f
                    addBuilding(mb, colliders, b1x, cz, w1, h1, bd * 0.72f, colA, rng)
                    val w2 = bw * 0.38f
                    val h2 = 7f + rng.nextFloat() * 14f
                    val b2x = cx + bw * 0.25f
                    addBuilding(mb, colliders, b2x, cz, w2, h2, bd * 0.62f, colB, rng)
                } else {
                    val d1 = bd * 0.42f
                    val h1 = 8f + rng.nextFloat() * 20f
                    val b1z = cz - bd * 0.24f
                    addBuilding(mb, colliders, cx, b1z, bw * 0.76f, h1, d1, colA, rng)
                    val d2 = bd * 0.36f
                    val h2 = 6f + rng.nextFloat() * 13f
                    val b2z = cz + bd * 0.25f
                    addBuilding(mb, colliders, cx, b2z, bw * 0.64f, h2, d2, colB, rng)
                }

                // Roadside tree
                addPalmOrTree(mb, bx0 + 1.8f, bz1 - 1.8f, city.hasCoast)
            }
        }

        return BuiltCity(
            city = city,
            mesh = mb.build(),
            colliders = colliders,
            roadCoords = ROAD_COORDS,
            worldHalfSize = WORLD_HALF,
        )
    }

    private fun addBuilding(
        mb: MeshBuilder,
        colliders: MutableList<AabbCollider>,
        cx: Float, cz: Float,
        w: Float, h: Float, d: Float,
        col: FloatArray,
        rng: Random,
    ) {
        mb.box(cx, h * 0.5f + 0.28f, cz, w, h, d, col[0], col[1], col[2])
        // Roof parapet trim
        mb.box(cx, h + 0.58f, cz, w + 0.5f, 0.65f, d + 0.5f, col[0] * 0.82f, col[1] * 0.82f, col[2] * 0.82f)
        // Festive bazaar awning along street edge
        val awningCols = arrayOf(
            floatArrayOf(0.96f, 0.28f, 0.34f),
            floatArrayOf(0.98f, 0.74f, 0.14f),
            floatArrayOf(0.08f, 0.68f, 0.48f),
            floatArrayOf(0.14f, 0.68f, 0.88f),
        )
        val aw = awningCols[rng.nextInt(awningCols.size)]
        mb.box(cx, 3.2f, cz + d * 0.5f + 0.9f, w * 0.86f, 0.24f, 1.9f, aw[0], aw[1], aw[2])

        // Night-lit glowing windows strip on front & back faces
        var wy = 5.5f
        while (wy < h - 2.0f) {
            val cols = maxOf(2, (w / 4.2f).toInt())
            val spacing = w / (cols + 1)
            for (c in 1..cols) {
                val wx = cx - w * 0.5f + spacing * c
                val lit = rng.nextFloat() < 0.72f
                val alpha = if (lit) 0.86f else 1.0f
                val wr = if (lit) 0.98f else 0.18f
                val wg = if (lit) 0.84f else 0.24f
                val wb = if (lit) 0.48f else 0.30f
                mb.box(wx, wy, cz + d * 0.5f + 0.08f, 1.55f, 1.65f, 0.14f, wr, wg, wb, alpha)
                mb.box(wx, wy, cz - d * 0.5f - 0.08f, 1.55f, 1.65f, 0.14f, wr, wg, wb, alpha)
            }
            wy += 4.2f
        }

        colliders.add(
            AabbCollider(
                minX = cx - w * 0.5f,
                maxX = cx + w * 0.5f,
                minZ = cz - d * 0.5f,
                maxZ = cz + d * 0.5f,
            )
        )
    }

    private fun buildLandmarkPlaza(
        mb: MeshBuilder,
        colliders: MutableList<AabbCollider>,
        city: CityId,
        cx: Float, cz: Float,
    ) {
        // Marble/sandstone courtyard
        mb.flatPlane(cx, 0.30f, cz, 38f, 38f, 0.90f, 0.86f, 0.78f, 1f)
        when (city.landmarkType) {
            "mazar" -> {
                // Mazar-e-Quaid iconic white marble cube + glowing dome!
                mb.box(cx, 2.2f, cz, 22f, 3.8f, 22f, 0.94f, 0.95f, 0.96f)
                mb.box(cx, 9.5f, cz, 14f, 11f, 14f, 0.96f, 0.97f, 0.98f)
                mb.box(cx, 9.5f, cz + 7.1f, 4.5f, 7.5f, 0.4f, 0.12f, 0.22f, 0.24f, 0.86f)
                mb.dome(cx, 15.0f, cz, 7.2f, 0.95f, 6, 14, 0.98f, 0.98f, 1.0f, 0.86f)
                mb.cylinderY(cx, 21.8f, cz, 0.45f, 0.12f, 3.2f, 8, 0.98f, 0.82f, 0.20f, 0.55f)
                colliders.add(AabbCollider(cx - 8f, cx + 8f, cz - 8f, cz + 8f))
            }
            "minar" -> {
                // Minar-e-Pakistan towering floral minaret on emerald lawn!
                mb.flatPlane(cx, 0.32f, cz, 34f, 34f, 0.16f, 0.56f, 0.32f, 1f)
                mb.cylinderY(cx, 0.35f, cz, 7.5f, 5.5f, 2.4f, 12, 0.88f, 0.84f, 0.78f)
                mb.cylinderY(cx, 2.75f, cz, 4.2f, 2.0f, 20f, 10, 0.96f, 0.95f, 0.92f)
                mb.cylinderY(cx, 22.75f, cz, 2.8f, 1.4f, 16f, 10, 0.98f, 0.92f, 0.82f, 0.86f)
                mb.dome(cx, 38.7f, cz, 2.2f, 1.2f, 5, 10, 0.98f, 0.82f, 0.24f, 0.55f)
                colliders.add(AabbCollider(cx - 6.5f, cx + 6.5f, cz - 6.5f, cz + 6.5f))
            }
            "faisal" -> {
                // Faisal Mosque angular white tent & 4 soaring pencil minarets!
                mb.box(cx, 1.5f, cz, 24f, 2.4f, 24f, 0.92f, 0.94f, 0.94f)
                mb.pyramid(cx, 2.7f, cz, 20f, 20f, 21f, 0.97f, 0.98f, 0.99f)
                for (mx in listOf(-12f, 12f)) {
                    for (mz in listOf(-12f, 12f)) {
                        mb.cylinderY(cx + mx, 2.5f, cz + mz, 0.95f, 0.60f, 34f, 8, 0.96f, 0.98f, 0.98f)
                        mb.box(cx + mx, 36.8f, cz + mz, 1.0f, 1.6f, 1.0f, 0.98f, 0.82f, 0.20f, 0.55f)
                    }
                }
                colliders.add(AabbCollider(cx - 10f, cx + 10f, cz - 10f, cz + 10f))
            }
            "khyber" -> {
                // Bab-e-Khyber terracotta sandstone arch gate (driveable right through!)
                mb.box(cx - 8f, 7f, cz, 6f, 14f, 5f, 0.78f, 0.58f, 0.36f)
                mb.box(cx + 8f, 7f, cz, 6f, 14f, 5f, 0.78f, 0.58f, 0.36f)
                mb.box(cx, 13.5f, cz, 22f, 4.2f, 5.2f, 0.84f, 0.66f, 0.42f)
                mb.box(cx, 16.0f, cz, 23f, 0.9f, 5.6f, 0.96f, 0.80f, 0.38f)
                colliders.add(AabbCollider(cx - 11f, cx - 5f, cz - 2.6f, cz + 2.6f))
                colliders.add(AabbCollider(cx + 5f, cx + 11f, cz - 2.6f, cz + 2.6f))
            }
            "shrine" -> {
                // Multan blue-and-turquoise glazed tile Sufi tomb
                mb.cylinderY(cx, 0.35f, cz, 10.5f, 10.5f, 9f, 8, 0.16f, 0.54f, 0.78f)
                mb.cylinderY(cx, 9.35f, cz, 7.6f, 7.6f, 5f, 8, 0.86f, 0.64f, 0.42f)
                mb.dome(cx, 14.3f, cz, 7.2f, 1.0f, 6, 12, 0.14f, 0.72f, 0.90f, 0.86f)
                mb.cylinderY(cx, 21.6f, cz, 0.4f, 0.1f, 3.0f, 8, 0.98f, 0.82f, 0.22f, 0.55f)
                colliders.add(AabbCollider(cx - 8.5f, cx + 8.5f, cz - 8.5f, cz + 8.5f))
            }
            else -> {
                // Hyderabad Pacco Qillo fortified citadel & wind-catchers
                mb.box(cx, 6f, cz, 20f, 11f, 18f, 0.78f, 0.46f, 0.38f)
                for (mx in listOf(-8f, 8f)) {
                    for (mz in listOf(-7f, 7f)) {
                        mb.cylinderY(cx + mx, 0.35f, cz + mz, 2.8f, 2.5f, 14f, 10, 0.72f, 0.40f, 0.32f)
                        mb.dome(cx + mx, 14.3f, cz + mz, 2.6f, 0.8f, 4, 8, 0.22f, 0.74f, 0.82f)
                    }
                }
                mb.box(cx, 13.5f, cz, 6f, 4f, 6f, 0.90f, 0.78f, 0.56f, 0.86f)
                colliders.add(AabbCollider(cx - 10f, cx + 10f, cz - 9f, cz + 9f))
            }
        }
    }

    private fun addStreetLamp(mb: MeshBuilder, x: Float, z: Float) {
        mb.box(x, 3.4f, z, 0.26f, 6.8f, 0.26f, 0.18f, 0.22f, 0.22f)
        mb.box(x, 6.85f, z, 0.90f, 0.28f, 0.90f, 1.0f, 0.92f, 0.56f, 0.84f)
    }

    private fun addPalmOrTree(mb: MeshBuilder, x: Float, z: Float, isPalm: Boolean) {
        if (isPalm) {
            mb.cylinderY(x, 0.28f, z, 0.40f, 0.26f, 6.8f, 6, 0.48f, 0.34f, 0.20f)
            mb.pyramid(x, 6.6f, z, 4.6f, 4.6f, 2.0f, 0.16f, 0.56f, 0.28f)
            mb.pyramid(x, 7.2f, z, 3.6f, 3.6f, 1.5f, 0.22f, 0.66f, 0.32f)
        } else {
            mb.cylinderY(x, 0.28f, z, 0.44f, 0.34f, 4.2f, 6, 0.44f, 0.28f, 0.16f)
            mb.dome(x, 4.0f, z, 2.8f, 1.15f, 4, 8, 0.16f, 0.52f, 0.26f)
        }
    }
}
