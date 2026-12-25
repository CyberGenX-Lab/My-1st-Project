package com.example

import android.opengl.GLSurfaceView
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.viewinterop.AndroidView
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.GameRepository
import com.example.game.engine.PakStreetRenderer
import com.example.game.i18n.AppLanguage
import com.example.game.i18n.Localization
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.performSafeSignOut
import com.example.ui.game.GameHud
import com.example.ui.game.GameOverlayHost
import com.example.ui.game.GameViewModel
import com.example.ui.game.UiState
import com.example.ui.theme.PakStreetTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PakStreetApp()
        }
    }
}

@Composable
private fun PakStreetApp(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var preAuthLanguage by remember { mutableStateOf(AppLanguage.EN) }

    val user = currentUser
    if (user == null) {
        PakStreetTheme(isRtlScript = preAuthLanguage.isRtl) {
            AuthScreen(
                selectedLanguage = preAuthLanguage,
                onLanguageSelected = { preAuthLanguage = it },
                onAuthSuccess = {},
            )
        }
    } else {
        key(user.uid) {
            PakStreetGameScreen(
                currentUserId = user.uid,
                initialDisplayName = user.displayName ?: "Driver",
                initialLanguage = preAuthLanguage,
            )
        }
    }
}

@Composable
private fun PakStreetGameScreen(
    currentUserId: String,
    initialDisplayName: String,
    initialLanguage: AppLanguage,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: GameViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                GameViewModel(
                    repository = GameRepository(db),
                    currentUserId = currentUserId,
                    initialDisplayName = initialDisplayName,
                    initialLanguage = initialLanguage,
                )
            }
        }
    )

    val language by viewModel.language.collectAsStateWithLifecycle()
    val radioStation by viewModel.radioStation.collectAsStateWithLifecycle()
    val activeOverlay by viewModel.activeOverlay.collectAsStateWithLifecycle()
    val activeRoomId by viewModel.activeRoomId.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val missionsState by viewModel.missionsState.collectAsStateWithLifecycle()
    val racersState by viewModel.racersState.collectAsStateWithLifecycle()
    val completionEvent by viewModel.lastCompletion.collectAsStateWithLifecycle()
    val toastBanner by viewModel.toastBanner.collectAsStateWithLifecycle()
    val muted by viewModel.muted.collectAsStateWithLifecycle()

    val strings = remember(language) { Localization.strings(language) }
    var hudSnapshot by remember { mutableStateOf(viewModel.engine.latestHud) }
    var glViewRef by remember { mutableStateOf<GLSurfaceView?>(null) }

    // Poll engine snapshot smoothly at ~15 Hz without starving the GL thread
    LaunchedEffect(viewModel) {
        while (true) {
            hudSnapshot = viewModel.engine.latestHud
            delay(65L)
        }
    }

    // Properly pause/resume OpenGL & procedural audio with Activity lifecycle
    DisposableEffect(lifecycleOwner, glViewRef) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    glViewRef?.onResume()
                    viewModel.audio.start()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    glViewRef?.onPause()
                    viewModel.audio.stop()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val profile = (profileState as? UiState.Success)?.data
    val missionRecords = (missionsState as? UiState.Success)?.data ?: emptyList()
    val racers = (racersState as? UiState.Success)?.data ?: emptyList()

    PakStreetTheme(isRtlScript = language.isRtl) {
        CompositionLocalProvider(
            LocalLayoutDirection provides if (language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Full-bleed live 3D OpenGL ES 2.0 viewport!
                AndroidView(
                    factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            setEGLContextClientVersion(2)
                            setRenderer(PakStreetRenderer(viewModel.engine))
                            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                            glViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )

                // AlwaysKeep HUD controls LTR so Left/Right steering & Gas/Brake match muscle memory!
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    GameHud(
                        hud = hudSnapshot,
                        strings = strings,
                        cash = (profile?.cash ?: 5000L) + hudSnapshot.missionBonusCash,
                        xp = (profile?.xp ?: 0L) + hudSnapshot.missionBonusXp,
                        radioStation = radioStation,
                        engine = viewModel.engine,
                        completionEvent = completionEvent,
                        toastBanner = toastBanner,
                        onOpenOverlay = { viewModel.openOverlay(it) },
                        onHorn = { viewModel.triggerHorn() },
                        onAbortMission = { viewModel.engine.abortMission() },
                    )
                }

                // Modal Overlays (Cities, Garage, Missions, Radio, Multiplayer, Language/Settings)
                GameOverlayHost(
                    overlay = activeOverlay,
                    strings = strings,
                    currentCity = hudSnapshot.city,
                    currentVehicle = hudSnapshot.vehicle,
                    currentLanguage = language,
                    radioStation = radioStation,
                    muted = muted,
                    autoCycleEnabled = viewModel.engine.autoCycleEnabled,
                    callsign = profile?.callsign ?: initialDisplayName,
                    activeRoomId = activeRoomId,
                    missionRecords = missionRecords,
                    racers = racers,
                    onClose = { viewModel.closeOverlay() },
                    onSelectCity = { viewModel.selectCity(it) },
                    onSelectVehicle = { viewModel.selectVehicle(it) },
                    onStartMission = { viewModel.startMission(it) },
                    onSelectRadio = { viewModel.setRadioStation(it) },
                    onToggleMute = { viewModel.toggleMute() },
                    onSelectLanguage = { viewModel.setLanguage(it) },
                    onSelectTimePreset = { viewModel.setTimePreset(it) },
                    onAutoCycleChange = { viewModel.setAutoCycle(it) },
                    onSaveCallsign = { viewModel.updateCallsign(it) },
                    onSignOut = {
                        performSafeSignOut(
                            credentialManager = credentialManager,
                            scope = scope,
                            onBeforeSignOut = { viewModel.cleanupBeforeSignOut() },
                        )
                    },
                )
            }
        }
    }
}
