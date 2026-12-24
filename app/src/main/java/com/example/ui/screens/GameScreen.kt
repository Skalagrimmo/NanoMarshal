package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.os.Debug
import android.util.Log
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.Mission
import com.example.data.repository.GameRepository
import com.example.data.repository.PlayerProfile
import com.example.engine.GameEngine
import com.example.ui.components.TacticalHUD
import com.example.ui.components.VoxelCanvas
import com.example.ui.theme.*
import com.example.ui.viewmodel.GameViewModel
import kotlin.math.roundToInt

@Composable
fun GameScreen(
    mission: Mission,
    profile: PlayerProfile,
    repository: GameRepository,
    viewModel: GameViewModel? = null,
    onExitGame: () -> Unit,
    modifier: Modifier = Modifier
) {
    val engine = remember(mission.id) { GameEngine(mission) }
    val gameState by engine.gameState.collectAsState()

    var isPaused by remember { mutableStateOf(false) }
    var isRestarting by remember { mutableStateOf(false) }
    var retryError by remember { mutableStateOf<String?>(null) }
    var perfLine by remember { mutableStateOf("UPS -- | CPU -- ms") }
    var memoryLine by remember { mutableStateOf(memorySummary(engine)) }
    val isGameOver = gameState.isGameOver
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var isForeground by remember(lifecycle) {
        mutableStateOf(lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }

    fun stopInput() {
        engine.handlePlayerMoveInput(0f, 0f)
        engine.handlePlayerAimInput(engine.gameState.value.player.rawInputAngle, false)
    }
    fun togglePause() {
        if (!isPaused) stopInput()
        isPaused = !isPaused
    }
    BackHandler(enabled = !isGameOver && !isPaused && !isRestarting) { togglePause() }

    DisposableEffect(engine, lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> isForeground = true
                Lifecycle.Event.ON_PAUSE -> {
                    stopInput()
                    isForeground = false
                    engine.audioManager.stopEngine()
                }
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            engine.close()
        }
    }
    val isPlaying = isForeground && !isPaused && !isGameOver && !isRestarting && retryError == null
    DisposableEffect(engine, isPlaying) {
        if (isPlaying) engine.audioManager.startEngine() else engine.audioManager.stopEngine()
        onDispose { engine.audioManager.stopEngine() }
    }
    LaunchedEffect(engine, isRestarting) {
        if (isRestarting) {
            // Let Compose drop the old Canvas/HUD and its input before rebuilding the world.
            withFrameNanos { }
            withFrameNanos { }
            Log.i("NanoMarshalPerf", "RETRY rebuild: ${memorySummary(engine)}")
            try {
                engine.initMission()
                isPaused = false
                perfLine = "UPS -- | CPU -- ms"
                memoryLine = memorySummary(engine)
                Log.i("NanoMarshalPerf", "RETRY after: $memoryLine")
            } catch (e: Exception) {
                Log.e("NanoMarshalPerf", "Mission retry failed", e)
                retryError = e.javaClass.simpleName + ": " + (e.message ?: "Restart failed")
            } finally {
                isRestarting = false
            }
        }
    }

    // Synchronize with the display instead of sleeping an extra 16 ms after update.
    // The update time is measured separately from rendering and frame cadence.
    LaunchedEffect(engine, isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var lastFrame = withFrameNanos { it }
        var sampleStart = lastFrame
        var updates = 0
        var totalCpuNs = 0L
        var peakCpuNs = 0L
        var logWindow = 0
        while (!engine.gameState.value.isGameOver) {
            val frame = withFrameNanos { it }
            val elapsedMs = ((frame - lastFrame) / 1_000_000L).coerceIn(1L, 50L)
            lastFrame = frame
            val start = System.nanoTime()
            engine.update(elapsedMs)
            val cpu = System.nanoTime() - start
            updates++
            totalCpuNs += cpu
            peakCpuNs = maxOf(peakCpuNs, cpu)
            val windowNs = frame - sampleStart
            if (windowNs >= 1_000_000_000L) {
                val ups = (updates * 1_000_000_000.0 / windowNs).roundToInt()
                val mean = totalCpuNs / (updates * 1_000_000.0)
                perfLine = "UPS $ups | CPU ${"%.1f".format(java.util.Locale.US, mean)} /${peakCpuNs / 1_000_000}ms"
                memoryLine = memorySummary(engine)
                if (++logWindow % 2 == 0) Log.i("NanoMarshalPerf", "$perfLine | $memoryLine")
                updates = 0
                totalCpuNs = 0
                peakCpuNs = 0
                sampleStart = frame
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(VoidDark)
            .testTag("game_screen_root")
    ) {
        // Release the render tree during defeat / restart, rather than drawing the old
        // world behind the modal. Pause keeps a still view but removes live controls.
        if (!isRestarting && !isGameOver && retryError == null) {
            VoxelCanvas(
                gameState = gameState,
                terrain = engine.terrain,
                modifier = Modifier.fillMaxSize()
            )
        }
        // 2. Tactical HUD Overlay
        if (isPlaying) TacticalHUD(
            gameState = gameState,
            onMove = { dx, dy -> engine.handlePlayerMoveInput(dx, dy) },
            onAim = { angle, isFiring -> engine.handlePlayerAimInput(angle, isFiring) },
            onAimRelease = { engine.handlePlayerAimInput(engine.gameState.value.player.rawInputAngle, false) },
            onToggleStance = { engine.toggleStance() },
            onSwapWeapon = { engine.swapWeapon() },
            onReload = { engine.reloadWeapon() },
            onThrowGadget = {
                val p = gameState.player
                val targetX = p.x + kotlin.math.cos(p.aimAngle) * 180f
                val targetY = p.y + kotlin.math.sin(p.aimAngle) * 180f
                engine.throwGadget(targetX, targetY)
            },
            onPauseToggle = { togglePause() },
            onToggleTacticalOverlay = { engine.toggleTacticalOverlay() },
            onToggleAutoAim = { engine.toggleAutoAimMode() },
            onToggleFogOfWar = { engine.toggleFogOfWar() },
            onTriggerSonarScan = { engine.triggerReconSonarScan() },
            onTriggerHazardInteraction = { engine.triggerHazardInteraction() },
            perfLine = perfLine,
            memoryLine = memoryLine
        )

        // 3. Pause Dialog Overlay
        if (isPaused) {
            AlertDialog(
                onDismissRequest = { isPaused = false },
                title = { Text("MISSION PAUSED", color = NanoCyan, fontWeight = FontWeight.Bold) },
                text = { Text("Sector: ${mission.sectorName}\nTarget: ${mission.bountyTargetName}") },
                confirmButton = {
                    Button(onClick = { isPaused = false }, colors = ButtonDefaults.buttonColors(containerColor = NanoCyan)) {
                        Text("RESUME MISSION", color = VoidDark, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    OutlinedButton(onClick = onExitGame) {
                        Text("ABORT MISSION", color = LaserRed)
                    }
                },
                containerColor = SlateSurface
            )
        }

        // 4. Mission Victory Modal
        val (victoryRecorded, setVictoryRecorded) = remember { mutableStateOf(false) }
        if (gameState.isVictory && !victoryRecorded) {
            LaunchedEffect(victoryRecorded) {
                if (viewModel != null) {
                    viewModel.recordMissionVictory(
                        missionId = mission.id,
                        stars = 3,
                        creditsEarned = mission.rewardCredits,
                        coresEarned = mission.rewardCores
                    )
                } else {
                    repository.recordMissionVictory(
                        missionId = mission.id,
                        stars = 3,
                        creditsEarned = mission.rewardCredits,
                        coresEarned = mission.rewardCores
                    )
                }
                setVictoryRecorded(true)
            }
        }

        if (gameState.isVictory) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidDark.copy(alpha = 0.9f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .testTag("victory_modal"),
                    shape = RoundedCornerShape(20.dp),
                    color = SlateSurface,
                    border = androidx.compose.foundation.BorderStroke(2.dp, NaniteGreen)
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(imageVector = Icons.Default.MilitaryTech, contentDescription = "Victory", tint = NaniteGreen, modifier = Modifier.size(56.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = "BOUNTY SECURED!", color = NaniteGreen, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        Text(text = "${mission.bountyTargetName} eliminated", color = TextSecondary, fontSize = 13.sp)

                        Spacer(modifier = Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "REWARD CREDITS", color = TextMuted, fontSize = 11.sp)
                                Text(text = "+${mission.rewardCredits} CR", color = HazardYellow, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(text = "NANITE CORES", color = TextMuted, fontSize = 11.sp)
                                Text(text = "+${mission.rewardCores} CORES", color = NanoCyan, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            }
                        }

                        Spacer(modifier = Modifier.height(20.dp))

                        Button(
                            onClick = onExitGame,
                            modifier = Modifier.fillMaxWidth().height(48.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NaniteGreen),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(text = "RETURN TO STARSHIP BASE", color = VoidDark, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        if (isRestarting) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = NanoCyan)
                Spacer(Modifier.height(12.dp))
                Text("RESTARTING MISSION", color = TextPrimary)
            }
        }

        // 5. Game Over Modal
        if (!isRestarting && ((gameState.isGameOver && !gameState.isVictory) || retryError != null)) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(VoidDark.copy(alpha = 0.9f))
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth(0.9f)
                        .testTag("game_over_modal"),
                    shape = RoundedCornerShape(20.dp),
                    color = SlateSurface,
                    border = androidx.compose.foundation.BorderStroke(2.dp, LaserRed)
                ) {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()).padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(imageVector = Icons.Default.Dangerous, contentDescription = "Defeat", tint = LaserRed, modifier = Modifier.size(56.dp))
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(text = "MARSHAL KILLED IN ACTION", color = LaserRed, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                        Text(text = retryError ?: "Cybernetic suit critical breach", color = TextSecondary, fontSize = 13.sp)
                        Text(memoryLine, color = TextMuted, fontSize = 10.sp)

                        Spacer(modifier = Modifier.height(20.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            OutlinedButton(
                                onClick = onExitGame,
                                modifier = Modifier.weight(1f).height(48.dp),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("ABORT", color = TextPrimary)
                            }

                            Button(
                                onClick = {
                                    Log.i("NanoMarshalPerf", "RETRY before: ${memorySummary(engine)}")
                                    engine.prepareRetry()
                                    retryError = null
                                    isRestarting = true
                                },
                                modifier = Modifier.weight(1f).height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = LaserRed),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Text("RETRY", color = Color.White, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Java and native heap estimates, not a claim of total process RAM. */
private fun memorySummary(engine: GameEngine): String {
    val runtime = Runtime.getRuntime()
    val mib = 1024L * 1024L
    val heap = (runtime.totalMemory() - runtime.freeMemory()) / mib
    val heapMax = runtime.maxMemory() / mib
    val native = Debug.getNativeHeapAllocatedSize() / mib
    val state = engine.gameState.value
    return "Heap $heap/${heapMax}MiB · native ${native}MiB · FX ${state.particles.size} · lights ${state.dynamicLights.size} · bullets ${state.bullets.size}"
}
