package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.*
import com.example.engine.GameState
import com.example.ui.theme.*
import kotlin.math.atan2

@Composable
fun TacticalHUD(
    gameState: GameState,
    onMove: (dx: Float, dy: Float) -> Unit,
    onAim: (angle: Float, isFiring: Boolean) -> Unit,
    onAimRelease: () -> Unit,
    onToggleStance: () -> Unit,
    onSwapWeapon: () -> Unit,
    onReload: () -> Unit,
    onThrowGadget: () -> Unit,
    onPauseToggle: () -> Unit,
    onToggleTacticalOverlay: () -> Unit = {},
    onToggleAutoAim: () -> Unit = {},
    onToggleFogOfWar: () -> Unit = {},
    onTriggerSonarScan: () -> Unit = {},
    onTriggerHazardInteraction: () -> Unit = {},
    modifier: Modifier = Modifier,
    perfLine: String = "",
    memoryLine: String = ""
) {
    val player = gameState.player
    var showDetails by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier.fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(6.dp)
            .testTag("tactical_hud_root")
    ) {
        val wide = maxWidth >= 480.dp
        val short = maxHeight < 380.dp
        val buttonSize = 48.dp
        val stickSize = minOf(
            if (short) 94.dp else 112.dp,
            ((maxWidth - buttonSize * 2 - 22.dp) / 2).coerceAtLeast(44.dp)
        )

        // The world remains visible between two small HUD strips.
        Column(
            modifier = Modifier.fillMaxWidth().align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    modifier = Modifier.weight(1f),
                    color = VoidDark.copy(alpha = 0.84f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        Text(gameState.currentMission.sectorName, color = NanoCyan, fontSize = 11.sp,
                            fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(gameState.currentMission.bountyTargetName, color = TextPrimary, fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Box {
                    HudAction(Icons.Default.Grid4x4, "TACTICS", "tactical_details_button", NanoCyan, buttonSize) {
                        showDetails = true
                    }
                    DropdownMenu(expanded = showDetails, onDismissRequest = { showDetails = false }) {
                        DropdownMenuItem(
                            text = { Text("Grid: ${if (gameState.isTacticalGridOverlayEnabled) "ON" else "OFF"}") },
                            onClick = { onToggleTacticalOverlay(); showDetails = false },
                            modifier = Modifier.testTag("tactical_grid_toggle")
                        )
                        DropdownMenuItem(
                            text = { Text("Fog: ${if (gameState.isFogOfWarEnabled) "${gameState.explorationPercentage.toInt()}%" else "OFF"}") },
                            onClick = { onToggleFogOfWar(); showDetails = false },
                            modifier = Modifier.testTag("fog_of_war_toggle")
                        )
                        DropdownMenuItem(
                            text = { Text("Aim: ${player.autoAimMode.name}") },
                            onClick = { onToggleAutoAim(); showDetails = false },
                            modifier = Modifier.testTag("autoaim_mode_toggle")
                        )
                        HorizontalDivider()
                        gameState.objectives.forEach { objective ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(objective.title, color = objectiveColor(objective.status))
                                        Text("${objective.status.name}  ${objectiveProgress(objective)}", fontSize = 11.sp)
                                    }
                                },
                                onClick = {},
                                enabled = false
                            )
                        }
                        HorizontalDivider()
                        Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text("Stealth: ${gameState.stealthEval.status.name}", color = Color(gameState.stealthEval.statusColorHex))
                            Text("Audio: ${gameState.audioState.category.label} · ${gameState.audioState.tempoBpm} BPM")
                            Text("DAG: ${gameState.uniqueDagNodes}/${gameState.totalDagNodes} nodes")
                            Text("LOD: ${gameState.lod0Count}/${gameState.lod1Count}/${gameState.lod2Count}")
                            Text("Overlay sites: ${gameState.voronoiDiagram?.sites?.size ?: 0}")
                            if (perfLine.isNotEmpty()) Text(perfLine)
                            if (memoryLine.isNotEmpty()) Text(memoryLine, fontSize = 11.sp)
                        }
                    }
                }
                HudAction(Icons.Default.Pause, "PAUSE", "pause_button", TextPrimary, buttonSize, onPauseToggle)
            }

            val objective = gameState.objectives.firstOrNull { it.isPrimary && it.status == ObjectiveStatus.IN_PROGRESS }
                ?: gameState.objectives.firstOrNull { it.status == ObjectiveStatus.IN_PROGRESS }
                ?: gameState.objectives.firstOrNull()
            if (objective != null) {
                val completed = gameState.objectives.count { it.status == ObjectiveStatus.COMPLETED }
                Surface(
                    modifier = Modifier.fillMaxWidth().testTag("objective_manager_hud"),
                    color = VoidDark.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Row(
                        Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(objective.title, color = objectiveColor(objective.status), fontSize = 12.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(" ${objectiveProgress(objective)}  $completed/${gameState.objectives.size}",
                            color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 3.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(gameState.stealthEval.status.name, color = Color(gameState.stealthEval.statusColorHex),
                    fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.testTag("tactical_stealth_pill"))
                Text(perfLine, color = TextSecondary, fontSize = 10.sp, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(start = 4.dp))
            }
            gameState.activeObjectiveToast?.let {
                Text(it, modifier = Modifier.background(VoidDark.copy(alpha = 0.85f)).padding(4.dp),
                    color = NanoCyan, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth().align(Alignment.BottomCenter),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            gameState.hazardInteractionPrompt?.let { prompt ->
                Surface(
                    onClick = onTriggerHazardInteraction,
                    modifier = Modifier.fillMaxWidth(if (wide) 0.65f else 1f)
                        .heightIn(min = 44.dp).testTag("hazard_interact_button"),
                    shape = RoundedCornerShape(8.dp),
                    color = VoidDark.copy(alpha = 0.9f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Color(prompt.type.baseColorHex))
                ) {
                    Row(Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = Color(prompt.type.baseColorHex),
                            modifier = Modifier.size(18.dp))
                        Text(prompt.actionName, modifier = Modifier.padding(start = 6.dp).weight(1f),
                            color = TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("TRIGGER", color = Color(prompt.type.baseColorHex), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (player.isCoverFlanked || player.isBehindCover || player.isCoverSnapped) {
                Text(
                    if (player.isCoverFlanked) "EXPOSED FLANK!" else
                        "${player.activeCoverBuffTitle ?: player.stance.name} · HIT ${(player.incomingHitProbability * 100).toInt()}%",
                    color = if (player.isCoverFlanked) LaserRed else NaniteGreen,
                    fontSize = 11.sp, maxLines = 1,
                    modifier = Modifier.background(VoidDark.copy(alpha = 0.75f)).padding(horizontal = 6.dp)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(if (wide) 0.78f else 1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    color = VoidDark.copy(alpha = 0.84f), shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        VitalBar("HP", player.health, player.maxHealth, NaniteGreen)
                        VitalBar("SHIELD", player.nanoShield, player.maxNanoShield, NanoCyan)
                    }
                }
                Surface(
                    onClick = onSwapWeapon,
                    modifier = Modifier.widthIn(min = 84.dp, max = 128.dp).heightIn(min = 48.dp).testTag("ammo_card"),
                    color = VoidDark.copy(alpha = 0.9f), shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
                ) {
                    Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (player.isReloading) "RELOAD" else "${player.currentAmmo}/${player.activeWeapon.magSize}",
                            fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary, maxLines = 1)
                        Text(player.activeWeapon.name, color = NanoCyan, fontSize = 10.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            val stanceLabel = when {
                player.isCoverSnapped && player.coverHeight == CoverHeight.LOW -> "VAULT"
                player.isCoverSnapped -> "LOCK"
                player.isBehindCover -> "COVER"
                else -> player.stance.name
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Joystick(size = stickSize, testTagStr = "move_joystick", accentColor = NanoCyan,
                    onMove = onMove, onRelease = { onMove(0f, 0f) })
                // Two-by-two buttons fit even on a 320 dp portrait screen.
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        HudAction(Icons.Default.Shield, stanceLabel, "stance_button",
                            if (player.isCoverSnapped) NaniteGreen else NanoCyan, buttonSize, onToggleStance)
                        HudAction(Icons.Default.Sensors, "SONAR", "sonar_scan_button", NanoCyan, buttonSize, onTriggerSonarScan)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        HudAction(Icons.Default.Refresh, "RELOAD", "reload_button", HazardYellow, buttonSize, onReload)
                        HudAction(Icons.Default.Bolt, "GADGET", "gadget_button", PlasmaPink, buttonSize, onThrowGadget)
                    }
                }
                Joystick(size = stickSize, testTagStr = "aim_joystick", accentColor = LaserRed,
                    onMove = { dx, dy -> onAim(atan2(dy, dx), dx * dx + dy * dy > 0.16f) },
                    onRelease = onAimRelease)
            }
        }
    }
}

@Composable
private fun HudAction(icon: ImageVector, label: String, tag: String, tint: Color, size: Dp, onClick: () -> Unit) {
    Surface(
        onClick = onClick, modifier = Modifier.size(size).testTag(tag),
        color = VoidDark.copy(alpha = 0.88f), shape = RoundedCornerShape(10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, tint.copy(alpha = 0.7f))
    ) {
        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center) {
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(20.dp))
            Text(label, color = tint, fontSize = 8.sp, fontWeight = FontWeight.Bold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
private fun VitalBar(label: String, current: Float, maximum: Float, tint: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = TextSecondary, fontSize = 10.sp, modifier = Modifier.width(44.dp))
        LinearProgressIndicator(progress = { (current / maximum.coerceAtLeast(1f)).coerceIn(0f, 1f) },
            modifier = Modifier.weight(1f).height(5.dp), color = tint, trackColor = SlateCard)
        Text(current.toInt().toString(), color = tint, fontSize = 11.sp, modifier = Modifier.width(25.dp))
    }
}

private fun objectiveColor(status: ObjectiveStatus): Color = when (status) {
    ObjectiveStatus.COMPLETED -> NaniteGreen
    ObjectiveStatus.FAILED -> LaserRed
    ObjectiveStatus.IN_PROGRESS -> NanoCyan
    ObjectiveStatus.NOT_STARTED -> TextMuted
}

private fun objectiveProgress(objective: MissionObjective): String = when {
    objective.timerRemainingSec != null && objective.status == ObjectiveStatus.IN_PROGRESS ->
        "${objective.timerRemainingSec?.toInt()}s"
    objective.requiredProgress > 1 -> "${objective.currentProgress}/${objective.requiredProgress}"
    else -> ""
}
