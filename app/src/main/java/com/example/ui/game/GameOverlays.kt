package com.example.ui.game

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.MissionRecordDoc
import com.example.data.MultiplayerRacerDoc
import com.example.game.i18n.AppLanguage
import com.example.game.i18n.GameStrings
import com.example.game.model.CityId
import com.example.game.model.MissionCatalog
import com.example.game.model.MissionSpec
import com.example.game.model.RadioStation
import com.example.game.model.TimePreset
import com.example.game.model.VehicleId
import com.example.ui.theme.EmeraldBorder
import com.example.ui.theme.EmeraldDeep
import com.example.ui.theme.EmeraldSurface
import com.example.ui.theme.EmeraldVoid
import com.example.ui.theme.MarigoldGold
import com.example.ui.theme.MultanCyan
import com.example.ui.theme.PakGreen
import com.example.ui.theme.PakGreenBright
import com.example.ui.theme.SandText
import com.example.ui.theme.ScrimDark
import com.example.ui.theme.TruckCrimson
import kotlin.math.sin

@Composable
fun GameOverlayHost(
    overlay: ActiveOverlay,
    strings: GameStrings,
    currentCity: CityId,
    currentVehicle: VehicleId,
    currentLanguage: AppLanguage,
    radioStation: RadioStation,
    muted: Boolean,
    autoCycleEnabled: Boolean,
    callsign: String,
    activeRoomId: String,
    missionRecords: List<MissionRecordDoc>,
    racers: List<MultiplayerRacerDoc>,
    onClose: () -> Unit,
    onSelectCity: (CityId) -> Unit,
    onSelectVehicle: (VehicleId) -> Unit,
    onStartMission: (MissionSpec) -> Unit,
    onSelectRadio: (RadioStation) -> Unit,
    onToggleMute: () -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTimePreset: (TimePreset) -> Unit,
    onAutoCycleChange: (Boolean) -> Unit,
    onSaveCallsign: (String) -> Unit,
    onSignOut: () -> Unit,
) {
    if (overlay == ActiveOverlay.NONE) return

    BackHandler(onBack = onClose)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ScrimDark)
            .clickable(onClick = onClose)
            .padding(18.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = EmeraldDeep,
            border = BorderStroke(1.5.dp, EmeraldBorder),
            tonalElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 580.dp)
                .heightIn(max = 620.dp)
                .clickable(enabled = false, onClick = {}),
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                val (icon, title) = when (overlay) {
                    ActiveOverlay.CITIES -> Icons.Rounded.LocationCity to strings.cities
                    ActiveOverlay.GARAGE -> Icons.Rounded.DirectionsCar to strings.garage
                    ActiveOverlay.MISSIONS -> Icons.Rounded.Flag to strings.missions
                    ActiveOverlay.RADIO -> Icons.Rounded.Radio to strings.radio
                    ActiveOverlay.MULTIPLAYER -> Icons.Rounded.Groups to strings.multiplayer
                    ActiveOverlay.SETTINGS -> Icons.Rounded.Language to strings.settings
                    ActiveOverlay.NONE -> Icons.Rounded.Close to ""
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(icon, contentDescription = null, tint = MarigoldGold, modifier = Modifier.size(26.dp))
                        Text(title, style = MaterialTheme.typography.headlineMedium, color = MarigoldGold)
                    }
                    IconButton(onClick = onClose, modifier = Modifier.testTag("overlay_close")) {
                        Icon(Icons.Rounded.Close, contentDescription = strings.close, tint = Color.White)
                    }
                }
                Spacer(Modifier.height(12.dp))

                when (overlay) {
                    ActiveOverlay.CITIES -> CitiesPanel(strings, currentCity, onSelectCity)
                    ActiveOverlay.GARAGE -> GaragePanel(strings, currentVehicle, onSelectVehicle)
                    ActiveOverlay.MISSIONS -> MissionsPanel(strings, missionRecords, onStartMission)
                    ActiveOverlay.RADIO -> RadioPanel(strings, radioStation, muted, onSelectRadio, onToggleMute)
                    ActiveOverlay.MULTIPLAYER -> MultiplayerPanel(strings, activeRoomId, callsign, racers, onSaveCallsign)
                    ActiveOverlay.SETTINGS -> SettingsPanel(
                        strings, currentLanguage, autoCycleEnabled,
                        onSelectLanguage, onSelectTimePreset, onAutoCycleChange, onSignOut
                    )
                    ActiveOverlay.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun CitiesPanel(
    strings: GameStrings,
    currentCity: CityId,
    onSelectCity: (CityId) -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(CityId.entries) { city ->
            val active = city == currentCity
            Surface(
                onClick = { onSelectCity(city) },
                shape = RoundedCornerShape(16.dp),
                color = if (active) EmeraldSurface else EmeraldVoid,
                border = BorderStroke(1.5.dp, if (active) MarigoldGold else EmeraldBorder),
                modifier = Modifier.fillMaxWidth().testTag("city_item_${city.key}"),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            modifier = Modifier
                                .size(width = 6.dp, height = 38.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(Color(city.primaryColor))
                        )
                        Column {
                            Text(
                                strings.cityNames[city.key] ?: city.key,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                            Text(
                                "${strings.roomLabel}: ${city.defaultRoom}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SandText,
                            )
                        }
                    }
                    if (active) {
                        Text(strings.active, style = MaterialTheme.typography.labelLarge, color = PakGreenBright)
                    } else {
                        Text(strings.travelHere, style = MaterialTheme.typography.labelLarge, color = MarigoldGold)
                    }
                }
            }
        }
    }
}

@Composable
private fun GaragePanel(
    strings: GameStrings,
    currentVehicle: VehicleId,
    onSelectVehicle: (VehicleId) -> Unit,
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(VehicleId.entries) { vehicle ->
            val selected = vehicle == currentVehicle
            Surface(
                onClick = { onSelectVehicle(vehicle) },
                shape = RoundedCornerShape(16.dp),
                color = if (selected) EmeraldSurface else EmeraldVoid,
                border = BorderStroke(1.5.dp, if (selected) vehicle.accentColor else EmeraldBorder),
                modifier = Modifier.fillMaxWidth().testTag("vehicle_item_${vehicle.key}"),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            strings.vehicleNames[vehicle.key] ?: vehicle.key,
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                        Text(
                            text = if (selected) strings.active else "${vehicle.maxSpeedKmh.toInt()} ${strings.kmh}",
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) PakGreenBright else vehicle.accentColor,
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    StatBar(strings.speed, vehicle.speedRating / 10f, vehicle.accentColor)
                    Spacer(Modifier.height(4.dp))
                    StatBar(strings.handling, vehicle.handlingRating / 10f, MultanCyan)
                    Spacer(Modifier.height(4.dp))
                    StatBar(strings.durability, vehicle.durabilityRating / 10f, PakGreen)
                }
            }
        }
    }
}

@Composable
private fun StatBar(label: String, progress: Float, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = SandText, modifier = Modifier.width(72.dp))
        LinearProgressIndicator(
            progress = { progress.coerceIn(0f, 1f) },
            color = color,
            trackColor = Color(0xFF15382B),
            modifier = Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(4.dp)),
        )
    }
}

@Composable
private fun MissionsPanel(
    strings: GameStrings,
    records: List<MissionRecordDoc>,
    onStartMission: (MissionSpec) -> Unit,
) {
    val recordsByKey = remember(records) { records.associateBy { it.missionKey } }
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(MissionCatalog.all) { mission ->
            val rec = recordsByKey[mission.id]
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EmeraldVoid,
                border = BorderStroke(1.dp, if (rec != null) PakGreen else EmeraldBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                strings.missionTitles[mission.titleKey] ?: mission.id,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                            )
                            Text(
                                "${strings.cityNames[mission.city.key]} • ${strings.vehicleNames[mission.vehicle.key]}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MarigoldGold,
                            )
                        }
                        if (rec != null) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = PakGreenBright, modifier = Modifier.size(16.dp))
                                Text("${strings.bestTime}: ${rec.bestTimeSec}s", style = MaterialTheme.typography.labelSmall, color = PakGreenBright)
                            }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        strings.missionDescs[mission.descKey] ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SandText,
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "${strings.reward}: ${strings.pkr} ${mission.rewardCash} • +${mission.rewardXp} ${strings.xp}",
                            style = MaterialTheme.typography.labelSmall,
                            color = PakGreenBright,
                        )
                        Button(
                            onClick = { onStartMission(mission) },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MarigoldGold, contentColor = EmeraldVoid),
                            modifier = Modifier.testTag("start_mission_${mission.id}"),
                        ) {
                            Text(strings.startMission, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioPanel(
    strings: GameStrings,
    currentStation: RadioStation,
    muted: Boolean,
    onSelect: (RadioStation) -> Unit,
    onToggleMute: () -> Unit,
) {
    val inf = rememberInfiniteTransition(label = "eq")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 6.28f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "eqPhase",
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                if (muted || currentStation == RadioStation.OFF) strings.radioOff else "${strings.nowPlaying}: ${currentStation.freqLabel}",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            IconButton(onClick = onToggleMute, modifier = Modifier.testTag("radio_mute_btn")) {
                Icon(
                    if (muted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    contentDescription = "Mute",
                    tint = if (muted) TruckCrimson else MarigoldGold,
                )
            }
        }

        // Animated equalizer bars
        if (!muted && currentStation != RadioStation.OFF) {
            Row(
                modifier = Modifier.fillMaxWidth().height(36.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.Bottom,
            ) {
                for (i in 0 until 12) {
                    val hFrac = (0.3f + 0.7f * kotlin.math.abs(sin(phase + i * 0.65f))).coerceIn(0.2f, 1f)
                    Box(
                        modifier = Modifier
                            .width(10.dp)
                            .height((32 * hFrac).dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(currentStation.accent)
                    )
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(RadioStation.entries) { station ->
                val active = station == currentStation
                Surface(
                    onClick = { onSelect(station) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (active) EmeraldSurface else EmeraldVoid,
                    border = BorderStroke(1.5.dp, if (active) station.accent else EmeraldBorder),
                    modifier = Modifier.fillMaxWidth().testTag("station_${station.index}"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                strings.radioNames[station.index] ?: station.freqLabel,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                            )
                            Text(station.freqLabel, style = MaterialTheme.typography.labelSmall, color = station.accent)
                        }
                        if (active) {
                            Text(strings.active, style = MaterialTheme.typography.labelLarge, color = station.accent)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MultiplayerPanel(
    strings: GameStrings,
    activeRoomId: String,
    currentCallsign: String,
    racers: List<MultiplayerRacerDoc>,
    onSaveCallsign: (String) -> Unit,
) {
    var draftCallsign by remember(currentCallsign) { mutableStateOf(currentCallsign) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = EmeraldVoid,
            border = BorderStroke(1.dp, MultanCyan.copy(alpha = 0.6f)),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "${strings.lobbySynced} • ${strings.roomLabel}: $activeRoomId",
                style = MaterialTheme.typography.labelLarge,
                color = MultanCyan,
                modifier = Modifier.padding(12.dp),
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = draftCallsign,
                onValueChange = { if (it.length <= 24) draftCallsign = it },
                label = { Text(strings.callsign) },
                singleLine = true,
                modifier = Modifier.weight(1f).testTag("callsign_input"),
            )
            Button(
                onClick = { onSaveCallsign(draftCallsign) },
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MarigoldGold, contentColor = EmeraldVoid),
                modifier = Modifier.height(54.dp).testTag("save_callsign_btn"),
            ) {
                Text(strings.save, style = MaterialTheme.typography.labelLarge)
            }
        }

        Text("${strings.players} (${racers.size + 1})", style = MaterialTheme.typography.titleMedium, color = Color.White)
        if (racers.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = EmeraldVoid,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    strings.noPlayersYet,
                    style = MaterialTheme.typography.bodyMedium,
                    color = SandText,
                    modifier = Modifier.padding(16.dp),
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(racers, key = { it.userId }) { racer ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EmeraldVoid,
                        border = BorderStroke(1.dp, EmeraldBorder),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(racer.callsign, style = MaterialTheme.typography.titleMedium, color = MultanCyan)
                                Text(
                                    strings.vehicleNames[racer.vehicleId] ?: racer.vehicleId,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SandText,
                                )
                            }
                            Text(
                                "${racer.speed.toInt()} ${strings.kmh}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MarigoldGold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsPanel(
    strings: GameStrings,
    currentLanguage: AppLanguage,
    autoCycleEnabled: Boolean,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTimePreset: (TimePreset) -> Unit,
    onAutoCycleChange: (Boolean) -> Unit,
    onSignOut: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(strings.language, style = MaterialTheme.typography.titleMedium, color = Color.White)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            AppLanguage.entries.forEach { lang ->
                val selected = lang == currentLanguage
                FilterChip(
                    selected = selected,
                    onClick = { onSelectLanguage(lang) },
                    label = { Text(lang.nativeName, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MarigoldGold,
                        selectedLabelColor = EmeraldVoid,
                        containerColor = EmeraldVoid,
                        labelColor = SandText,
                    ),
                    modifier = Modifier.testTag("settings_lang_${lang.code}"),
                )
            }
        }

        Text(strings.dayNight, style = MaterialTheme.typography.titleMedium, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                TimePreset.DAWN to strings.dawn,
                TimePreset.NOON to strings.noon,
                TimePreset.SUNSET to strings.sunset,
                TimePreset.NIGHT to strings.night,
            ).forEach { (preset, label) ->
                OutlinedButton(
                    onClick = { onSelectTimePreset(preset) },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("time_${preset.name.lowercase()}"),
                ) {
                    Text(label, color = MarigoldGold)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(strings.autoCycle, style = MaterialTheme.typography.titleMedium, color = Color.White)
            Switch(checked = autoCycleEnabled, onCheckedChange = onAutoCycleChange)
        }

        Spacer(Modifier.height(6.dp))
        Button(
            onClick = onSignOut,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TruckCrimson, contentColor = Color.White),
            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_btn"),
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = strings.signOut, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(strings.signOut, style = MaterialTheme.typography.labelLarge)
        }
    }
}
