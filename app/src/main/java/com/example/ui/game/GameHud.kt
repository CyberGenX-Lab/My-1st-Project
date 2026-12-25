package com.example.ui.game

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Highlight
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NightlightRound
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.game.engine.PakStreetEngine
import com.example.game.i18n.GameStrings
import com.example.game.model.HudSnapshot
import com.example.game.model.MissionCompletionEvent
import com.example.game.model.RadioStation
import com.example.game.world.CityBuilder
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldVoid
import com.example.ui.theme.GlassCard
import com.example.ui.theme.GlassDark
import com.example.ui.theme.MarigoldBright
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.MultanCyan
import com.example.ui.theme.PakGreen
import com.example.ui.theme.PakGreenBright
import com.example.ui.theme.SandText
import com.example.ui.theme.TruckCrimson
import com.example.ui.theme.TruckOrange
import kotlin.math.abs

@Composable
fun GameHud(
    hud: HudSnapshot,
    strings: GameStrings,
    cash: Long,
    xp: Long,
    radioStation: RadioStation,
    engine: PakStreetEngine,
    completionEvent: MissionCompletionEvent?,
    toastBanner: String?,
    onOpenOverlay: (ActiveOverlay) -> Unit,
    onHorn: () -> Unit,
    onAbortMission: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        // ─── TOP ROW: Minimap + City/Time | Cash/XP + Quick Nav ───
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            // Left: Radar Minimap & City badge
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                RadarMinimap(
                    hud = hud,
                    onClick = { onOpenOverlay(ActiveOverlay.CITIES) },
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GlassDark,
                        border = BorderStroke(1.dp, EmeraldBorder),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            val isNight = hud.hourOfDay < 6.5f || hud.hourOfDay >= 18.0f
                            Icon(
                                imageVector = if (isNight) Icons.Rounded.NightlightRound else Icons.Rounded.WbSunny,
                                contentDescription = strings.dayNight,
                                tint = if (isNight) MultanCyan else MarigoldGold,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = formatClock(hud.hourOfDay),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                            )
                        }
                    }

                    // Active Radio Pill
                    Surface(
                        onClick = { onOpenOverlay(ActiveOverlay.RADIO) },
                        shape = RoundedCornerShape(12.dp),
                        color = GlassDark,
                        border = BorderStroke(1.dp, radioStation.accent.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("radio_hud_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Radio,
                                contentDescription = strings.radio,
                                tint = radioStation.accent,
                                modifier = Modifier.size(14.dp),
                            )
                            Text(
                                text = radioStation.freqLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Right: Currency + Online badge + Navigation Buttons
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = GlassDark,
                        border = BorderStroke(1.dp, MarigoldGold.copy(alpha = 0.55f)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = "${strings.pkr} $cash",
                                style = MaterialTheme.typography.labelLarge,
                                color = MarigoldGold,
                            )
                            Text(
                                text = "$xp ${strings.xp}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PakGreenBright,
                            )
                        }
                    }

                    // Live multiplayer count chip
                    Surface(
                        onClick = { onOpenOverlay(ActiveOverlay.MULTIPLAYER) },
                        shape = RoundedCornerShape(12.dp),
                        color = GlassDark,
                        border = BorderStroke(1.dp, MultanCyan.copy(alpha = 0.65f)),
                        modifier = Modifier.testTag("multiplayer_chip"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                Icons.Rounded.Groups,
                                contentDescription = strings.multiplayer,
                                tint = MultanCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "${hud.remoteCount + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                            )
                        }
                    }
                }

                // Compact Quick Menu Bar (48dp touch targets!)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = GlassDark,
                    border = BorderStroke(1.dp, EmeraldBorder),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        HudIconButton(Icons.Rounded.Map, strings.cities, "btn_cities") {
                            onOpenOverlay(ActiveOverlay.CITIES)
                        }
                        HudIconButton(Icons.Rounded.DirectionsCar, strings.garage, "btn_garage") {
                            onOpenOverlay(ActiveOverlay.GARAGE)
                        }
                        HudIconButton(Icons.Rounded.Flag, strings.missions, "btn_missions") {
                            onOpenOverlay(ActiveOverlay.MISSIONS)
                        }
                        HudIconButton(Icons.Rounded.Settings, strings.settings, "btn_settings") {
                            onOpenOverlay(ActiveOverlay.SETTINGS)
                        }
                    }
                }
            }
        }

        // ─── ACTIVE MISSION TRACKER BANNER ───
        AnimatedVisibility(
            visible = hud.activeMissionId != null,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 120.dp),
        ) {
            val title = strings.missionTitles[hud.activeMissionTitleKey] ?: ""
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = GlassCard,
                border = BorderStroke(1.5.dp, MarigoldGold),
                modifier = Modifier.testTag("active_mission_banner"),
            ) {
                Row(
                    modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Flag, contentDescription = null, tint = MarigoldGold, modifier = Modifier.size(18.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${strings.checkpoint} ${hud.checkpointIndex + 1}/${hud.totalCheckpoints} • ${hud.waypointDistanceM}m • ${hud.missionTimeLeftSec}${strings.timeLeft}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MarigoldBright,
                        )
                    }
                    IconButton(
                        onClick = onAbortMission,
                        modifier = Modifier.testTag("btn_abort_mission"),
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.cancelMission, tint = TruckCrimson, modifier = Modifier.size(20.dp))
                    }
                }
            }
        }

        // ─── CELEBRATORY MISSION COMPLETE OVERLAY ───
        AnimatedVisibility(
            visible = completionEvent != null,
            enter = fadeIn() + scaleIn(),
            exit = fadeOut() + scaleOut(),
            modifier = Modifier.align(Alignment.Center),
        ) {
            completionEvent?.let { ev ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = GlassCard,
                    border = BorderStroke(2.dp, MarigoldGold),
                    tonalElevation = 10.dp,
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 28.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Icon(Icons.Rounded.EmojiEvents, contentDescription = null, tint = MarigoldGold, modifier = Modifier.size(44.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(strings.missionComplete, style = MaterialTheme.typography.headlineMedium, color = MarigoldGold)
                        Text(
                            strings.missionTitles[ev.titleKey] ?: ev.missionId,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "+${strings.pkr} ${ev.rewardCash}   •   +${ev.rewardXp} ${strings.xp}   •   ${ev.timeSec}s",
                            style = MaterialTheme.typography.labelLarge,
                            color = PakGreenBright,
                        )
                    }
                }
            }
        }

        // Mission failed toast
        AnimatedVisibility(
            visible = toastBanner == "MISSION_FAILED",
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 80.dp),
        ) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = TruckCrimson.copy(alpha = 0.92f),
            ) {
                Text(
                    strings.missionFailed,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        }

        // ─── BOTTOM CONTROLS: Left Steering | Right Speedometer & Pedals ───
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            // Left: Utility row (Cam, Lights, Enter/Exit) + Left/Right Steering
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.Start,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallHudAction(Icons.Rounded.Videocam, strings.camera, false, "btn_camera") {
                        engine.cycleCameraMode()
                    }
                    SmallHudAction(Icons.Rounded.Highlight, strings.lights, hud.headlightsOn, "btn_lights") {
                        engine.toggleHeadlights()
                    }
                    SmallHudAction(
                        icon = if (hud.inVehicle) Icons.Rounded.DirectionsWalk else Icons.Rounded.DirectionsCar,
                        desc = if (hud.inVehicle) strings.exit else strings.enter,
                        active = !hud.inVehicle || hud.nearVehicle != null,
                        tag = "btn_enter_exit",
                    ) {
                        engine.toggleEnterExitVehicle()
                    }
                }

                // Multi-touch Steering Pad
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HoldControlButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        label = "L",
                        activeColor = MarigoldGold,
                        sizeDp = 64,
                        testTag = "btn_steer_left",
                        onPressedChange = { pressed ->
                            engine.input.steer = if (pressed) -1f else if (engine.input.steer < 0f) 0f else engine.input.steer
                        },
                    )
                    HoldControlButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        label = "R",
                        activeColor = MarigoldGold,
                        sizeDp = 64,
                        testTag = "btn_steer_right",
                        onPressedChange = { pressed ->
                            engine.input.steer = if (pressed) 1f else if (engine.input.steer > 0f) 0f else engine.input.steer
                        },
                    )
                }
            }

            // Right: Speedometer + Horn/NOS + Brake/Gas Pedals
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    SmallHudAction(Icons.Rounded.Campaign, strings.horn, false, "btn_horn") {
                        onHorn()
                    }
                    SpeedometerGauge(
                        speedKmh = hud.speedKmh,
                        maxSpeed = hud.vehicle.maxSpeedKmh.toInt(),
                        nitro = hud.nitroFuel,
                        unitLabel = strings.kmh,
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    // NOS Boost hold button
                    HoldControlButton(
                        icon = Icons.Rounded.Bolt,
                        label = strings.boost,
                        activeColor = MultanCyan,
                        sizeDp = 54,
                        testTag = "btn_boost",
                        onPressedChange = { pressed -> engine.input.boost = pressed },
                    )
                    // Brake / Reverse pedal
                    HoldPedalButton(
                        label = "REV",
                        accent = TruckCrimson,
                        widthDp = 58,
                        heightDp = 66,
                        testTag = "btn_brake",
                        onPressedChange = { pressed ->
                            engine.input.throttle = if (pressed) -1f else if (engine.input.throttle < 0f) 0f else engine.input.throttle
                        },
                    )
                    // Gas pedal
                    HoldPedalButton(
                        label = "GAS",
                        accent = PakGreen,
                        widthDp = 68,
                        heightDp = 84,
                        testTag = "btn_gas",
                        onPressedChange = { pressed ->
                            engine.input.throttle = if (pressed) 1f else if (engine.input.throttle > 0f) 0f else engine.input.throttle
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun RadarMinimap(
    hud: HudSnapshot,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = GlassCard,
        border = BorderStroke(1.5.dp, EmeraldBorder),
        modifier = Modifier
            .size(102.dp)
            .testTag("minimap_card"),
    ) {
        Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
            val w = size.width
            val h = size.height
            val cx = w * 0.5f
            val cy = h * 0.5f
            val scale = w / 220f // Radar view radius ~110m

            // Background tint
            drawCircle(
                brush = Brush.radialGradient(listOf(Color(0xFF0E3B2B), Color(0xFF051811))),
                radius = w * 0.5f,
            )

            // City roads relative to player
            for (coord in CityBuilder.ROAD_COORDS) {
                val dx = (coord - hud.playerX) * scale
                val dz = (coord - hud.playerZ) * scale
                if (abs(dx) < w * 0.52f) {
                    drawLine(
                        color = Color(0xFF285E48),
                        start = Offset(cx + dx, 0f),
                        end = Offset(cx + dx, h),
                        strokeWidth = 4f,
                    )
                }
                if (abs(dz) < h * 0.52f) {
                    drawLine(
                        color = Color(0xFF285E48),
                        start = Offset(0f, cy + dz),
                        end = Offset(w, cy + dz),
                        strokeWidth = 4f,
                    )
                }
            }

            // Coins
            for ((cxWorld, czWorld) in hud.minimapCoins) {
                val px = cx + (cxWorld - hud.playerX) * scale
                val py = cy + (czWorld - hud.playerZ) * scale
                if (px in 0f..w && py in 0f..h) {
                    drawCircle(MarigoldGold, radius = 2.6f, center = Offset(px, py))
                }
            }

            // AI Traffic dots
            for ((tx, tz, _) in hud.minimapTraffic) {
                val px = cx + (tx - hud.playerX) * scale
                val py = cy + (tz - hud.playerZ) * scale
                if (px in 0f..w && py in 0f..h) {
                    drawCircle(Color(0x99F8FAFC), radius = 2.4f, center = Offset(px, py))
                }
            }

            // Multiplayer remote players (bright cyan diamonds!)
            for ((rx, rz, _) in hud.minimapRemote) {
                val px = cx + (rx - hud.playerX) * scale
                val py = cy + (rz - hud.playerZ) * scale
                if (px in 0f..w && py in 0f..h) {
                    drawCircle(MultanCyan, radius = 5.0f, center = Offset(px, py))
                }
            }

            // Active mission waypoint beacon
            if (hud.waypointX != null && hud.waypointZ != null) {
                val wx = (cx + (hud.waypointX - hud.playerX) * scale).coerceIn(6f, w - 6f)
                val wy = (cy + (hud.waypointZ - hud.playerZ) * scale).coerceIn(6f, h - 6f)
                drawCircle(MarigoldBright, radius = 6.5f, center = Offset(wx, wy))
                drawCircle(TruckCrimson, radius = 3.5f, center = Offset(wx, wy))
            }

            // Player directional chevron at center
            rotate(degrees = -hud.playerHeadingDeg + 180f, pivot = Offset(cx, cy)) {
                val arrow = Path().apply {
                    moveTo(cx, cy - 8f)
                    lineTo(cx + 6f, cy + 6f)
                    lineTo(cx, cy + 3f)
                    lineTo(cx - 6f, cy + 6f)
                    close()
                }
                drawPath(arrow, color = PakGreenBright)
            }
        }
    }
}

@Composable
private fun SpeedometerGauge(
    speedKmh: Int,
    maxSpeed: Int,
    nitro: Float,
    unitLabel: String,
) {
    Surface(
        shape = CircleShape,
        color = GlassCard,
        border = BorderStroke(1.5.dp, EmeraldBorder),
        modifier = Modifier.size(84.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize().padding(7.dp)) {
                val sweepTotal = 240f
                val frac = (speedKmh.toFloat() / maxOf(1, maxSpeed)).coerceIn(0f, 1.25f)
                drawArc(
                    color = Color(0xFF1A4333),
                    startAngle = 150f,
                    sweepAngle = sweepTotal,
                    useCenter = false,
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                )
                drawArc(
                    brush = Brush.sweepGradient(listOf(PakGreen, MarigoldGold, TruckCrimson)),
                    startAngle = 150f,
                    sweepAngle = (sweepTotal * frac).coerceAtMost(sweepTotal),
                    useCenter = false,
                    style = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round),
                )
                // Inner Nitro ring
                val inset = 9.dp.toPx()
                drawArc(
                    color = MultanCyan.copy(alpha = 0.85f),
                    startAngle = 150f,
                    sweepAngle = sweepTotal * nitro.coerceIn(0f, 1f),
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = Size(size.width - inset * 2f, size.height - inset * 2f),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "$speedKmh",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = unitLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MarigoldGold,
                )
            }
        }
    }
}

@Composable
private fun HudIconButton(
    icon: ImageVector,
    desc: String,
    testTag: String,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        modifier = Modifier.testTag(testTag),
    ) {
        Icon(icon, contentDescription = desc, tint = Color.White, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun SmallHudAction(
    icon: ImageVector,
    desc: String,
    active: Boolean,
    tag: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (active) MarigoldGold else GlassCard,
        border = BorderStroke(1.2.dp, if (active) MarigoldBright else EmeraldBorder),
        modifier = Modifier
            .size(48.dp)
            .testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                icon,
                contentDescription = desc,
                tint = if (active) EmeraldVoid else Color.White,
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun HoldControlButton(
    icon: ImageVector,
    label: String,
    activeColor: Color,
    sizeDp: Int,
    testTag: String,
    onPressedChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(sizeDp.dp)
            .clip(CircleShape)
            .background(if (pressed) activeColor.copy(alpha = 0.88f) else GlassCard)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressedChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressedChange(false)
                }
            }
            .testTag(testTag),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (pressed) EmeraldVoid else Color.White,
            modifier = Modifier.size((sizeDp * 0.52f).dp),
        )
    }
}

@Composable
private fun HoldPedalButton(
    label: String,
    accent: Color,
    widthDp: Int,
    heightDp: Int,
    testTag: String,
    onPressedChange: (Boolean) -> Unit,
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .width(widthDp.dp)
            .height(heightDp.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (pressed) accent
                else accent.copy(alpha = 0.34f)
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onPressedChange(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onPressedChange(false)
                }
            }
            .testTag(testTag),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (pressed) EmeraldVoid else Color.White,
            fontWeight = FontWeight.Bold,
        )
    }
}

private fun formatClock(hourOfDay: Float): String {
    val totalMin = ((hourOfDay % 24f + 24f) % 24f * 60f).toInt()
    val hh = totalMin / 60
    val mm = totalMin % 60
    return String.format("%02d:%02d", hh, mm)
}
