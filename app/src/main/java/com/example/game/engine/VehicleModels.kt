package com.example.game.engine

import com.example.game.model.VehicleId

/**
 * Multi-part 3D stylized models for all iconic Pakistani vehicles + the on-foot player.
 * Forward is +Z, Up is +Y, Right is +X.
 * Note: alpha = 0.85 marks night-glowing windows/trim; alpha = 0.55 marks always-bright headlights/brake lights.
 */
object VehicleModels {

    data class Rig(
        val body: GlMesh,
        val wheel: GlMesh,
        val wheelOffsets: List<Triple<Float, Float, Float>>,
    )

    fun buildAll(): Map<VehicleId, Rig> = mapOf(
        VehicleId.RICKSHAW to buildRickshaw(),
        VehicleId.CHINGCHI to buildChingchi(),
        VehicleId.BUS to buildBus(),
        VehicleId.BIKE to buildBike(),
        VehicleId.TRUCK to buildTruck(),
        VehicleId.THELA to buildThela(),
    )

    fun buildCharacterMesh(): GlMesh {
        val mb = MeshBuilder(1200)
        // Sandals & ankles
        mb.box(-0.14f, 0.08f, 0f, 0.14f, 0.16f, 0.26f, 0.24f, 0.16f, 0.12f)
        mb.box(0.14f, 0.08f, 0f, 0.14f, 0.16f, 0.26f, 0.24f, 0.16f, 0.12f)
        // Shalwar trousers
        mb.box(-0.15f, 0.45f, 0f, 0.22f, 0.62f, 0.24f, 0.90f, 0.92f, 0.90f)
        mb.box(0.15f, 0.45f, 0f, 0.22f, 0.62f, 0.24f, 0.90f, 0.92f, 0.90f)
        // Emerald Kameez tunic + waistcoat accent
        mb.box(0f, 1.05f, 0f, 0.54f, 0.72f, 0.30f, 0.08f, 0.52f, 0.36f)
        mb.box(0f, 1.15f, 0.02f, 0.44f, 0.48f, 0.31f, 0.95f, 0.75f, 0.18f)
        // Arms
        mb.box(-0.35f, 1.08f, 0f, 0.14f, 0.54f, 0.16f, 0.08f, 0.52f, 0.36f)
        mb.box(0.35f, 1.08f, 0f, 0.14f, 0.54f, 0.16f, 0.08f, 0.52f, 0.36f)
        // Head + hair + sunglasses
        mb.box(0f, 1.62f, 0f, 0.34f, 0.34f, 0.32f, 0.78f, 0.56f, 0.40f)
        mb.box(0f, 1.79f, -0.02f, 0.36f, 0.10f, 0.34f, 0.12f, 0.10f, 0.09f)
        mb.box(0f, 1.66f, 0.16f, 0.26f, 0.07f, 0.04f, 0.06f, 0.06f, 0.08f)
        return mb.build()
    }

    private fun buildWheel(radius: Float, width: Float, rimR: Float, rimG: Float, rimB: Float): GlMesh {
        val mb = MeshBuilder(1000)
        mb.wheelX(0f, 0f, 0f, radius, width, 12, 0.13f, 0.14f, 0.15f, rimR, rimG, rimB)
        return mb.build()
    }

    private fun buildRickshaw(): Rig {
        val mb = MeshBuilder(2400)
        // Yellow & emerald lower chassis
        mb.box(0f, 0.52f, -0.10f, 1.38f, 0.42f, 2.20f, 0.98f, 0.76f, 0.08f)
        // Green lower side trim & mudguards
        mb.box(0f, 0.36f, -0.10f, 1.44f, 0.14f, 2.28f, 0.04f, 0.48f, 0.28f)
        mb.box(0f, 0.52f, 1.05f, 0.78f, 0.38f, 0.58f, 0.98f, 0.76f, 0.08f)
        mb.box(0f, 0.40f, 1.30f, 0.42f, 0.18f, 0.36f, 0.04f, 0.48f, 0.28f)
        // Front cowl & windshield frame
        mb.box(0f, 1.05f, 0.88f, 1.18f, 0.74f, 0.22f, 0.04f, 0.48f, 0.28f)
        mb.box(0f, 1.24f, 0.96f, 0.92f, 0.42f, 0.10f, 0.58f, 0.88f, 0.95f, 0.85f)
        // Curved emerald canvas canopy + marigold truck-art crown
        mb.box(0f, 1.72f, -0.12f, 1.40f, 0.20f, 2.22f, 0.03f, 0.44f, 0.26f)
        mb.box(0f, 1.84f, -0.12f, 1.22f, 0.09f, 2.04f, 0.98f, 0.62f, 0.10f)
        // Corner pillars
        mb.box(-0.62f, 1.22f, 0.82f, 0.10f, 0.92f, 0.10f, 0.98f, 0.76f, 0.08f)
        mb.box(0.62f, 1.22f, 0.82f, 0.10f, 0.92f, 0.10f, 0.98f, 0.76f, 0.08f)
        mb.box(-0.62f, 1.22f, -1.12f, 0.12f, 0.96f, 0.16f, 0.04f, 0.48f, 0.28f)
        mb.box(0.62f, 1.22f, -1.12f, 0.12f, 0.96f, 0.16f, 0.04f, 0.48f, 0.28f)
        // Rear panel with colorful truck art stripes
        mb.box(0f, 1.20f, -1.16f, 1.36f, 0.86f, 0.12f, 0.96f, 0.28f, 0.36f)
        mb.box(0f, 1.22f, -1.23f, 0.96f, 0.44f, 0.06f, 0.14f, 0.82f, 0.90f)
        // Seats inside
        mb.box(0f, 0.68f, -0.58f, 1.12f, 0.22f, 0.56f, 0.42f, 0.14f, 0.18f)
        mb.box(0f, 0.70f, 0.32f, 0.44f, 0.20f, 0.40f, 0.18f, 0.18f, 0.20f)
        // Center bright headlight & rear brake lights
        mb.box(0f, 0.82f, 1.35f, 0.28f, 0.22f, 0.10f, 1.0f, 0.96f, 0.72f, 0.55f)
        mb.box(-0.46f, 0.58f, -1.24f, 0.22f, 0.12f, 0.08f, 1.0f, 0.20f, 0.20f, 0.55f)
        mb.box(0.46f, 0.58f, -1.24f, 0.22f, 0.12f, 0.08f, 1.0f, 0.20f, 0.20f, 0.55f)

        return Rig(
            body = mb.build(),
            wheel = buildWheel(0.28f, 0.18f, 0.95f, 0.78f, 0.22f),
            wheelOffsets = listOf(
                Triple(0f, 0.28f, 1.18f),
                Triple(-0.68f, 0.28f, -0.78f),
                Triple(0.68f, 0.28f, -0.78f),
            ),
        )
    }

    private fun buildChingchi(): Rig {
        val mb = MeshBuilder(2400)
        // Motorbike front nose (red + chrome)
        mb.box(0f, 0.62f, 1.30f, 0.40f, 0.44f, 0.84f, 0.90f, 0.16f, 0.24f)
        mb.box(0f, 0.96f, 1.44f, 0.76f, 0.08f, 0.10f, 0.82f, 0.86f, 0.90f)
        mb.box(0f, 0.82f, 1.74f, 0.24f, 0.18f, 0.08f, 1.0f, 0.96f, 0.74f, 0.55f)
        // Rear passenger flatbed frame
        mb.box(0f, 0.46f, -0.35f, 1.56f, 0.24f, 2.50f, 0.14f, 0.28f, 0.58f)
        // Red & gold side benches facing each other
        mb.box(-0.56f, 0.74f, -0.35f, 0.36f, 0.26f, 2.08f, 0.92f, 0.18f, 0.26f)
        mb.box(0.56f, 0.74f, -0.35f, 0.36f, 0.26f, 2.08f, 0.92f, 0.18f, 0.26f)
        // Guard rails
        mb.box(-0.74f, 1.02f, -0.35f, 0.08f, 0.34f, 2.18f, 0.96f, 0.74f, 0.12f)
        mb.box(0.74f, 1.02f, -0.35f, 0.08f, 0.34f, 2.18f, 0.96f, 0.74f, 0.12f)
        // Open canopy roof + vertical poles
        mb.box(0f, 1.80f, -0.25f, 1.62f, 0.14f, 2.75f, 0.12f, 0.32f, 0.68f)
        mb.box(0f, 1.90f, -0.25f, 1.46f, 0.08f, 2.58f, 0.98f, 0.60f, 0.10f)
        for (px in listOf(-0.72f, 0.72f)) {
            for (pz in listOf(0.88f, -1.42f)) {
                mb.box(px, 1.26f, pz, 0.08f, 1.12f, 0.08f, 0.90f, 0.90f, 0.92f)
            }
        }
        // Colorful mudflap rear lights
        mb.box(-0.56f, 0.44f, -1.62f, 0.24f, 0.12f, 0.08f, 1.0f, 0.18f, 0.18f, 0.55f)
        mb.box(0.56f, 0.44f, -1.62f, 0.24f, 0.12f, 0.08f, 1.0f, 0.18f, 0.18f, 0.55f)

        return Rig(
            body = mb.build(),
            wheel = buildWheel(0.32f, 0.18f, 0.90f, 0.90f, 0.94f),
            wheelOffsets = listOf(
                Triple(0f, 0.32f, 1.56f),
                Triple(-0.74f, 0.32f, -1.04f),
                Triple(0.74f, 0.32f, -1.04f),
            ),
        )
    }

    private fun buildBus(): Rig {
        val mb = MeshBuilder(3000)
        // Lower teal/emerald painted W-11 coach body
        mb.box(0f, 0.96f, 0f, 2.56f, 1.22f, 8.20f, 0.06f, 0.54f, 0.48f)
        // Gold & crimson horizontal decorative stripes
        mb.box(0f, 1.12f, 0f, 2.62f, 0.22f, 8.24f, 0.98f, 0.76f, 0.10f)
        mb.box(0f, 0.72f, 0f, 2.62f, 0.16f, 8.24f, 0.94f, 0.24f, 0.32f)
        // Upper window band (glowing softly at night!)
        mb.box(0f, 2.02f, 0f, 2.54f, 0.96f, 8.08f, 0.96f, 0.86f, 0.56f, 0.85f)
        // White-cyan roof & pillars
        mb.box(0f, 2.68f, 0f, 2.58f, 0.40f, 8.26f, 0.92f, 0.96f, 0.98f)
        for (pz in listOf(-3.2f, -1.6f, 0f, 1.6f, 3.2f)) {
            mb.box(-1.29f, 2.02f, pz, 0.10f, 0.98f, 0.22f, 0.06f, 0.48f, 0.44f)
            mb.box(1.29f, 2.02f, pz, 0.10f, 0.98f, 0.22f, 0.06f, 0.48f, 0.44f)
        }
        // Roof luggage rack with colorful bundles
        mb.box(0f, 2.98f, -0.45f, 2.10f, 0.26f, 5.20f, 0.22f, 0.24f, 0.26f)
        mb.box(-0.42f, 3.22f, -1.10f, 0.90f, 0.36f, 1.25f, 0.96f, 0.36f, 0.22f)
        mb.box(0.45f, 3.20f, 0.55f, 0.96f, 0.34f, 1.40f, 0.14f, 0.68f, 0.92f)
        // Decorative front crown & bumper
        mb.box(0f, 2.98f, 4.02f, 2.38f, 0.34f, 0.24f, 0.98f, 0.62f, 0.10f)
        mb.box(0f, 0.48f, 4.18f, 2.60f, 0.28f, 0.24f, 0.90f, 0.92f, 0.94f)
        // Headlights & tail lights
        mb.box(-0.88f, 0.88f, 4.12f, 0.42f, 0.26f, 0.10f, 1.0f, 0.96f, 0.72f, 0.55f)
        mb.box(0.88f, 0.88f, 4.12f, 0.42f, 0.26f, 0.10f, 1.0f, 0.96f, 0.72f, 0.55f)
        mb.box(-0.92f, 0.92f, -4.12f, 0.38f, 0.24f, 0.10f, 1.0f, 0.16f, 0.20f, 0.55f)
        mb.box(0.92f, 0.92f, -4.12f, 0.38f, 0.24f, 0.10f, 1.0f, 0.16f, 0.20f, 0.55f)

        return Rig(
            body = mb.build(),
            wheel = buildWheel(0.46f, 0.30f, 0.95f, 0.76f, 0.20f),
            wheelOffsets = listOf(
                Triple(-1.24f, 0.46f, 2.65f),
                Triple(1.24f, 0.46f, 2.65f),
                Triple(-1.24f, 0.46f, -2.55f),
                Triple(1.24f, 0.46f, -2.55f),
            ),
        )
    }

    private fun buildBike(): Rig {
        val mb = MeshBuilder(1800)
        // Sleek cafe/modified 125 frame in burnt orange & black
        mb.box(0f, 0.62f, 0f, 0.26f, 0.34f, 1.38f, 0.16f, 0.16f, 0.18f)
        // Glossy modified fuel tank
        mb.box(0f, 0.88f, 0.26f, 0.38f, 0.26f, 0.62f, 0.98f, 0.36f, 0.14f)
        // Gold racing stripe on tank
        mb.box(0f, 1.02f, 0.26f, 0.18f, 0.04f, 0.60f, 0.98f, 0.84f, 0.18f)
        // Long seat
        mb.box(0f, 0.78f, -0.34f, 0.30f, 0.12f, 0.74f, 0.12f, 0.12f, 0.14f)
        // Chrome side exhaust
        mb.box(0.22f, 0.40f, -0.30f, 0.10f, 0.12f, 1.15f, 0.88f, 0.90f, 0.94f)
        // Handlebars & front fork
        mb.box(0f, 1.04f, 0.72f, 0.82f, 0.08f, 0.08f, 0.86f, 0.88f, 0.92f)
        mb.box(0f, 0.68f, 0.82f, 0.22f, 0.68f, 0.10f, 0.82f, 0.86f, 0.90f)
        // Bright round-style headlight & tail light
        mb.box(0f, 0.88f, 0.96f, 0.22f, 0.20f, 0.10f, 1.0f, 0.96f, 0.74f, 0.55f)
        mb.box(0f, 0.74f, -0.96f, 0.18f, 0.10f, 0.08f, 1.0f, 0.18f, 0.20f, 0.55f)
        // Rider silhouette in shalwar kameez leaning forward
        mb.box(0f, 1.24f, -0.10f, 0.40f, 0.54f, 0.28f, 0.08f, 0.58f, 0.40f)
        mb.box(0f, 1.62f, 0.02f, 0.28f, 0.28f, 0.28f, 0.96f, 0.76f, 0.14f) // Helmet

        return Rig(
            body = mb.build(),
            wheel = buildWheel(0.33f, 0.14f, 0.96f, 0.72f, 0.16f),
            wheelOffsets = listOf(
                Triple(0f, 0.33f, 0.84f),
                Triple(0f, 0.33f, -0.78f),
            ),
        )
    }

    private fun buildTruck(): Rig {
        val mb = MeshBuilder(3200)
        // Iconic Pakistani Bedford Jingle Truck!
        // Lower wooden/painted chassis
        mb.box(0f, 0.72f, 0f, 2.50f, 0.44f, 7.20f, 0.18f, 0.16f, 0.20f)
        // Engine hood (emerald & marigold)
        mb.box(0f, 1.28f, 2.75f, 1.72f, 0.78f, 1.56f, 0.06f, 0.58f, 0.36f)
        mb.box(0f, 1.68f, 2.75f, 1.64f, 0.12f, 1.52f, 0.98f, 0.78f, 0.10f)
        // Chrome radiator grille
        mb.box(0f, 1.22f, 3.55f, 1.28f, 0.58f, 0.12f, 0.90f, 0.92f, 0.94f)
        // Driver cab
        mb.box(0f, 1.88f, 1.50f, 2.38f, 1.56f, 1.54f, 0.94f, 0.22f, 0.34f)
        // Windshield (night glow)
        mb.box(0f, 2.02f, 2.28f, 2.04f, 0.58f, 0.10f, 0.62f, 0.92f, 0.98f, 0.85f)
        // Towering ornate Truck-Art CROWN ("Taj") above the cab!
        mb.box(0f, 3.06f, 1.98f, 2.56f, 0.98f, 0.62f, 0.98f, 0.76f, 0.10f)
        mb.box(0f, 3.48f, 2.02f, 2.12f, 0.36f, 0.58f, 0.12f, 0.78f, 0.88f)
        mb.pyramid(0f, 3.66f, 2.02f, 1.60f, 0.52f, 0.52f, 0.96f, 0.22f, 0.36f)
        // Bright neon crown bulbs
        mb.box(-0.92f, 3.08f, 2.32f, 0.20f, 0.20f, 0.08f, 0.20f, 1.0f, 0.92f, 0.55f)
        mb.box(0f, 3.24f, 2.32f, 0.24f, 0.24f, 0.08f, 1.0f, 0.92f, 0.22f, 0.55f)
        mb.box(0.92f, 3.08f, 2.32f, 0.20f, 0.20f, 0.08f, 1.0f, 0.32f, 0.62f, 0.55f)
        // Huge brightly paneled cargo bed (green, orange, cyan, gold truck art panels!)
        mb.box(0f, 2.18f, -1.52f, 2.66f, 2.56f, 4.30f, 0.08f, 0.52f, 0.38f)
        mb.box(0f, 2.30f, -1.52f, 2.72f, 0.92f, 3.92f, 0.98f, 0.42f, 0.14f)
        mb.box(0f, 1.48f, -1.52f, 2.72f, 0.42f, 4.02f, 0.14f, 0.78f, 0.90f)
        mb.box(0f, 3.16f, -1.52f, 2.72f, 0.38f, 4.02f, 0.98f, 0.80f, 0.12f)
        // Rear bumper & glowing neon trim
        mb.box(0f, 0.62f, 3.68f, 2.62f, 0.32f, 0.26f, 0.98f, 0.78f, 0.12f)
        mb.box(-0.92f, 1.02f, 3.56f, 0.38f, 0.28f, 0.12f, 1.0f, 0.96f, 0.72f, 0.55f)
        mb.box(0.92f, 1.02f, 3.56f, 0.38f, 0.28f, 0.12f, 1.0f, 0.96f, 0.72f, 0.55f)
        mb.box(-0.98f, 0.98f, -3.70f, 0.38f, 0.24f, 0.10f, 1.0f, 0.18f, 0.20f, 0.55f)
        mb.box(0.98f, 0.98f, -3.70f, 0.38f, 0.24f, 0.10f, 1.0f, 0.18f, 0.20f, 0.55f)

        return Rig(
            body = mb.build(),
            wheel = buildWheel(0.50f, 0.34f, 0.96f, 0.62f, 0.14f),
            wheelOffsets = listOf(
                Triple(-1.26f, 0.50f, 2.48f),
                Triple(1.26f, 0.50f, 2.48f),
                Triple(-1.26f, 0.50f, -2.10f),
                Triple(1.26f, 0.50f, -2.10f),
            ),
        )
    }

    private fun buildThela(): Rig {
        val mb = MeshBuilder(2400)
        // Wooden Pakistani Food Cart (Chai / Chaat / Bun Kabab Thela!)
        mb.box(0f, 0.66f, 0f, 1.48f, 0.42f, 2.46f, 0.56f, 0.34f, 0.18f)
        // Painted lower panel with festive red/yellow trim
        mb.box(0f, 0.54f, 0f, 1.54f, 0.18f, 2.52f, 0.92f, 0.22f, 0.28f)
        // Push handles at rear
        mb.box(-0.56f, 0.96f, -1.42f, 0.08f, 0.08f, 0.58f, 0.78f, 0.62f, 0.38f)
        mb.box(0.56f, 0.96f, -1.42f, 0.08f, 0.08f, 0.58f, 0.78f, 0.62f, 0.38f)
        // Stainless steel counter top
        mb.box(0f, 0.92f, 0f, 1.58f, 0.08f, 2.56f, 0.84f, 0.86f, 0.88f)
        // Steaming Chai Samovar/Pot + bright Chaat trays
        mb.cylinderY(-0.34f, 0.96f, 0.46f, 0.22f, 0.18f, 0.46f, 10, 0.88f, 0.70f, 0.26f)
        mb.box(0.32f, 1.06f, 0.44f, 0.46f, 0.20f, 0.46f, 0.98f, 0.52f, 0.16f)
        mb.box(0.30f, 1.04f, -0.34f, 0.48f, 0.16f, 0.58f, 0.28f, 0.78f, 0.32f)
        mb.box(-0.32f, 1.04f, -0.36f, 0.44f, 0.16f, 0.48f, 0.98f, 0.84f, 0.18f)
        // Tall corner poles supporting colorful striped umbrella awning
        for (px in listOf(-0.68f, 0.68f)) {
            for (pz in listOf(-1.12f, 1.12f)) {
                mb.box(px, 1.52f, pz, 0.07f, 1.18f, 0.07f, 0.82f, 0.84f, 0.86f)
            }
        }
        // Striped festive roof awning
        mb.box(0f, 2.14f, 0f, 1.88f, 0.14f, 2.86f, 0.96f, 0.22f, 0.32f)
        mb.box(0f, 2.22f, 0f, 1.54f, 0.10f, 2.46f, 0.98f, 0.80f, 0.14f)
        mb.pyramid(0f, 2.26f, 0f, 1.72f, 2.66f, 0.38f, 0.06f, 0.58f, 0.40f)
        // Warm glowing gas lantern hanging at front!
        mb.box(0f, 1.84f, 1.02f, 0.22f, 0.28f, 0.22f, 1.0f, 0.94f, 0.58f, 0.55f)
        mb.box(0f, 0.72f, 1.28f, 0.26f, 0.18f, 0.08f, 1.0f, 0.95f, 0.66f, 0.55f)

        return Rig(
            body = mb.build(),
            wheel = buildWheel(0.36f, 0.12f, 0.86f, 0.56f, 0.24f),
            wheelOffsets = listOf(
                Triple(-0.80f, 0.36f, 0.78f),
                Triple(0.80f, 0.36f, 0.78f),
                Triple(-0.80f, 0.36f, -0.78f),
                Triple(0.80f, 0.36f, -0.78f),
            ),
        )
    }
}
