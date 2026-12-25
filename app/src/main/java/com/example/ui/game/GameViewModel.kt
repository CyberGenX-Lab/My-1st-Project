package com.example.ui.game

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameRepository
import com.example.data.MissionRecordDoc
import com.example.data.MultiplayerRacerDoc
import com.example.data.UserProfileDoc
import com.example.game.audio.PakistanAudioEngine
import com.example.game.engine.PakStreetEngine
import com.example.game.i18n.AppLanguage
import com.example.game.model.CityId
import com.example.game.model.MissionCompletionEvent
import com.example.game.model.MissionSpec
import com.example.game.model.RadioStation
import com.example.game.model.RemotePlayerState
import com.example.game.model.TimePreset
import com.example.game.model.VehicleId
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ActiveOverlay {
    NONE,
    CITIES,
    GARAGE,
    MISSIONS,
    RADIO,
    MULTIPLAYER,
    SETTINGS,
}

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModel(
    private val repository: GameRepository,
    private val currentUserId: String,
    initialDisplayName: String,
    initialLanguage: AppLanguage,
) : ViewModel() {

    val engine = PakStreetEngine()
    val audio = PakistanAudioEngine()

    private val _language = MutableStateFlow(initialLanguage)
    val language: StateFlow<AppLanguage> = _language.asStateFlow()

    private val _radioStation = MutableStateFlow(RadioStation.QAWWALI)
    val radioStation: StateFlow<RadioStation> = _radioStation.asStateFlow()

    private val _activeOverlay = MutableStateFlow(ActiveOverlay.NONE)
    val activeOverlay: StateFlow<ActiveOverlay> = _activeOverlay.asStateFlow()

    private val _activeRoomId = MutableStateFlow(CityId.KARACHI.defaultRoom)
    val activeRoomId: StateFlow<String> = _activeRoomId.asStateFlow()

    private val _toastBanner = MutableStateFlow<String?>(null)
    val toastBanner: StateFlow<String?> = _toastBanner.asStateFlow()

    private val _lastCompletion = MutableStateFlow<MissionCompletionEvent?>(null)
    val lastCompletion: StateFlow<MissionCompletionEvent?> = _lastCompletion.asStateFlow()

    private val _muted = MutableStateFlow(false)
    val muted: StateFlow<Boolean> = _muted.asStateFlow()

    private var hasCreatedRacerInRoom = false
    private var hasAppliedInitialProfile = false
    private var localCashBonusSynced = 0
    private var localXpBonusSynced = 0
    private var telemetryJob: Job? = null

    val profileState: StateFlow<UiState<UserProfileDoc?>> = repository.observeProfile(currentUserId)
        .map<UserProfileDoc?, UiState<UserProfileDoc?>> { doc ->
            if (doc != null && !hasAppliedInitialProfile) {
                hasAppliedInitialProfile = true
                _language.value = AppLanguage.fromCode(doc.languageCode)
                val city = CityId.fromKey(doc.selectedCityId)
                val vehicle = VehicleId.fromKey(doc.selectedVehicleId)
                engine.switchCity(city)
                engine.switchVehicle(vehicle)
                _activeRoomId.value = city.defaultRoom
            }
            UiState.Success(doc)
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Profile observation error", fsErr ?: error)
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load driver profile"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val missionsState: StateFlow<UiState<List<MissionRecordDoc>>> = repository.observeMissions(currentUserId)
        .map<List<MissionRecordDoc>, UiState<List<MissionRecordDoc>>> { UiState.Success(it) }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Missions observation error", fsErr ?: error)
            emit(UiState.Error((fsErr ?: error).message ?: "Failed to load mission records"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val racersState: StateFlow<UiState<List<MultiplayerRacerDoc>>> = _activeRoomId
        .flatMapLatest { roomId ->
            repository.observeRoomRacers(roomId)
        }
        .map<List<MultiplayerRacerDoc>, UiState<List<MultiplayerRacerDoc>>> { list ->
            engine.remotePlayers = list.map { doc ->
                RemotePlayerState(
                    userId = doc.userId,
                    callsign = doc.callsign,
                    vehicle = VehicleId.fromKey(doc.vehicleId),
                    city = CityId.fromKey(doc.cityId),
                    x = doc.x.toFloat(),
                    z = doc.z.toFloat(),
                    headingDeg = doc.heading.toFloat(),
                    speedKmh = doc.speed.toFloat(),
                )
            }
            UiState.Success(list)
        }
        .catch { error ->
            val fsErr = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsErr == null && error is CancellationException) throw error
            Log.w(TAG, "Lobby racers observation error", fsErr ?: error)
            emit(UiState.Error((fsErr ?: error).message ?: "Lobby sync unavailable"))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    init {
        viewModelScope.launch {
            repository.ensureProfileExists(
                defaultCallsign = initialDisplayName.ifBlank { "Driver_${currentUserId.take(4)}" },
                defaultLanguage = initialLanguage.code,
            )
        }

        engine.onMissionComplete = { event ->
            _lastCompletion.value = event
            viewModelScope.launch {
                val curProfile = (profileState.value as? UiState.Success)?.data
                val newCash = (curProfile?.cash ?: 5000L) + event.rewardCash
                val newXp = (curProfile?.xp ?: 0L) + event.rewardXp
                val newCount = (curProfile?.completedCount ?: 0L) + 1L
                repository.recordMissionCompletion(
                    missionKey = event.missionId,
                    cityId = event.city.key,
                    timeSec = event.timeSec,
                    reward = event.rewardCash,
                )
                repository.updateProfilePreferences(
                    cash = newCash,
                    xp = newXp,
                    completedCount = newCount,
                )
                delay(4200L)
                if (_lastCompletion.value == event) _lastCompletion.value = null
            }
        }

        engine.onMissionFailed = { _ ->
            _toastBanner.value = "MISSION_FAILED"
            viewModelScope.launch {
                delay(2800L)
                if (_toastBanner.value == "MISSION_FAILED") _toastBanner.value = null
            }
        }

        engine.onCoinCollected = {
            val hud = engine.latestHud
            val deltaCash = hud.missionBonusCash - localCashBonusSynced
            val deltaXp = hud.missionBonusXp - localXpBonusSynced
            if (deltaCash >= 450) {
                localCashBonusSynced = hud.missionBonusCash
                localXpBonusSynced = hud.missionBonusXp
                viewModelScope.launch {
                    val cur = (profileState.value as? UiState.Success)?.data
                    repository.updateProfilePreferences(
                        cash = (cur?.cash ?: 5000L) + deltaCash,
                        xp = (cur?.xp ?: 0L) + deltaXp,
                    )
                }
            }
        }

        audio.start()
        audio.setStation(_radioStation.value)
        startTelemetrySyncLoop()
    }

    private fun startTelemetrySyncLoop() {
        telemetryJob?.cancel()
        telemetryJob = viewModelScope.launch {
            var lastX = Float.NaN
            var lastZ = Float.NaN
            var ticksSinceHeartbeat = 0
            while (true) {
                delay(750L)
                val hud = engine.latestHud
                audio.updateTelemetry(hud.speedKmh.toFloat(), hud.inVehicle)
                val moved = lastX.isNaN() ||
                    kotlin.math.hypot(hud.playerX - lastX, hud.playerZ - lastZ) > 0.7f
                ticksSinceHeartbeat += 1
                if (moved || ticksSinceHeartbeat >= 8) {
                    lastX = hud.playerX
                    lastZ = hud.playerZ
                    ticksSinceHeartbeat = 0
                    val callsign = (profileState.value as? UiState.Success)?.data?.callsign ?: "Driver"
                    val res = repository.publishRacerTelemetry(
                        roomId = _activeRoomId.value,
                        callsign = callsign,
                        vehicleId = hud.vehicle.key,
                        cityId = hud.city.key,
                        x = hud.playerX,
                        z = hud.playerZ,
                        headingDeg = hud.playerHeadingDeg,
                        speedKmh = hud.speedKmh.toFloat(),
                        hasCreatedInRoom = hasCreatedRacerInRoom,
                    )
                    if (res.isSuccess) hasCreatedRacerInRoom = true
                }
            }
        }
    }

    fun openOverlay(overlay: ActiveOverlay) {
        _activeOverlay.value = overlay
    }

    fun closeOverlay() {
        _activeOverlay.value = ActiveOverlay.NONE
    }

    fun setLanguage(lang: AppLanguage) {
        _language.value = lang
        viewModelScope.launch {
            repository.updateProfilePreferences(languageCode = lang.code)
        }
    }

    fun selectCity(city: CityId) {
        val oldRoom = _activeRoomId.value
        engine.switchCity(city)
        val newRoom = city.defaultRoom
        if (oldRoom != newRoom) {
            hasCreatedRacerInRoom = false
            _activeRoomId.value = newRoom
            viewModelScope.launch {
                repository.removeRacerFromRoom(oldRoom)
            }
        }
        viewModelScope.launch {
            repository.updateProfilePreferences(selectedCityId = city.key)
        }
        closeOverlay()
    }

    fun selectVehicle(vehicle: VehicleId) {
        engine.switchVehicle(vehicle)
        viewModelScope.launch {
            repository.updateProfilePreferences(selectedVehicleId = vehicle.key)
        }
        closeOverlay()
    }

    fun startMission(spec: MissionSpec) {
        val oldRoom = _activeRoomId.value
        engine.startMission(spec)
        if (spec.city.defaultRoom != oldRoom) {
            hasCreatedRacerInRoom = false
            _activeRoomId.value = spec.city.defaultRoom
            viewModelScope.launch { repository.removeRacerFromRoom(oldRoom) }
        }
        closeOverlay()
    }

    fun setRadioStation(station: RadioStation) {
        _radioStation.value = station
        audio.setStation(station)
    }

    fun toggleMute() {
        val next = !_muted.value
        _muted.value = next
        audio.setMuted(next)
    }

    fun triggerHorn() {
        audio.playHorn(engine.currentVehicle.hornBaseFreq)
    }

    fun setTimePreset(preset: TimePreset) {
        engine.setTimeHour(preset.hour)
    }

    fun setAutoCycle(enabled: Boolean) {
        engine.autoCycleEnabled = enabled
    }

    fun updateCallsign(newCallsign: String) {
        val clean = newCallsign.trim().take(24)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.updateProfilePreferences(callsign = clean)
        }
    }

    suspend fun cleanupBeforeSignOut() {
        telemetryJob?.cancel()
        audio.stop()
        repository.removeRacerFromRoom(_activeRoomId.value)
    }

    override fun onCleared() {
        telemetryJob?.cancel()
        audio.stop()
        super.onCleared()
    }

    companion object {
        private const val TAG = "GameViewModel"
    }
}
