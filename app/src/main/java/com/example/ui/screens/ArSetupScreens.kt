package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.manager.CameraManager
import com.example.model.GameUiState
import com.example.ui.components.ArCameraBackdrop
import com.example.ui.components.StatusPill
import com.example.ui.components.TacticalButton
import com.example.ui.components.TacticalPanel
import com.example.ui.theme.AlphaCyan
import com.example.ui.theme.ArenaVoid
import com.example.ui.theme.BeaconGold
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary

@Composable
fun ArPermissionScreen(
    onPermissionResult: (Boolean) -> Unit,
    onUseSimulatedAr: () -> Unit,
) {
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> onPermissionResult(granted) },
    )

    Box(modifier = Modifier.fillMaxSize()) {
        HeroBackdrop()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center,
        ) {
            TacticalPanel(
                borderColor = AlphaCyan.copy(alpha = 0.7f),
                modifier = Modifier.width(560.dp),
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(
                        imageVector = Icons.Default.CameraAlt,
                        contentDescription = null,
                        tint = AlphaCyan,
                        modifier = Modifier.size(44.dp),
                    )
                    Text("CAMERA & AR SETUP", style = MaterialTheme.typography.headlineLarge, color = InkPrimary)
                    Text(
                        text = "AR Arena uses your rear camera to render animated holographic fighters, cover barriers, and beacons in your real-world room. No camera? Switch seamlessly to Simulated AR.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = InkSecondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        TacticalButton(
                            text = "ENABLE CAMERA",
                            onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                            icon = Icons.Default.CameraAlt,
                            accent = AlphaCyan,
                            testTag = "grant_camera_button",
                        )
                        TacticalButton(
                            text = "SIMULATED AR",
                            onClick = onUseSimulatedAr,
                            icon = Icons.Default.ViewInAr,
                            accent = BeaconGold,
                            filled = false,
                            testTag = "use_sim_ar_button",
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArCalibrationScreen(
    state: GameUiState,
    cameraManager: CameraManager,
    onStreamStateChanged: (Boolean) -> Unit,
    onCameraError: (String) -> Unit,
    onLockAnchor: () -> Unit,
    onSwitchSimulated: () -> Unit,
) {
    val telemetry = state.arTelemetry
    val ready = telemetry.calibrationProgress >= 0.99f

    Box(modifier = Modifier.fillMaxSize()) {
        ArCameraBackdrop(
            cameraManager = cameraManager,
            useSimulatedMode = telemetry.isSimulatedMode,
            hasCameraPermission = telemetry.hasCameraPermission,
            onStreamStateChanged = onStreamStateChanged,
            onCameraError = onCameraError,
        )

        // Animated Leveling Reticle Overlay
        Canvas(modifier = Modifier.fillMaxSize()) {
            val c = Offset(size.width * 0.5f, size.height * 0.48f)
            val r = 68.dp.toPx()
            val accent = if (ready) HealthGreen else AlphaCyan
            drawCircle(accent.copy(alpha = 0.2f), radius = r * 1.18f, center = c, style = Stroke(2.dp.toPx()))
            drawCircle(accent, radius = r, center = c, style = Stroke(3.dp.toPx()))
            drawArc(
                color = if (ready) HealthGreen else BeaconGold,
                startAngle = -90f,
                sweepAngle = 360f * telemetry.calibrationProgress,
                useCenter = false,
                topLeft = Offset(c.x - r - 12f, c.y - r - 12f),
                size = androidx.compose.ui.geometry.Size((r + 12f) * 2f, (r + 12f) * 2f),
                style = Stroke(5.dp.toPx()),
            )
            // Horizon tick line tilted subtly by device roll
            val dx = 95.dp.toPx()
            val tiltY = (telemetry.cameraRollDeg / 45f) * 40.dp.toPx()
            drawLine(accent.copy(alpha = 0.8f), Offset(c.x - dx, c.y - tiltY), Offset(c.x - 24f, c.y), 2.dp.toPx())
            drawLine(accent.copy(alpha = 0.8f), Offset(c.x + 24f, c.y), Offset(c.x + dx, c.y + tiltY), 2.dp.toPx())
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusPill(
                    label = if (telemetry.isSimulatedMode) "SIMULATED AR" else "LIVE CAMERA AR",
                    dotColor = if (telemetry.isSimulatedMode) BeaconGold else HealthGreen,
                    icon = Icons.Default.CenterFocusStrong,
                )
                StatusPill(
                    label = "YAW %.0f°  PITCH %.0f°".format(telemetry.cameraYawDeg, telemetry.cameraPitchDeg),
                    dotColor = AlphaCyan,
                )
            }

            TacticalPanel(
                borderColor = if (ready) HealthGreen else AlphaCyan.copy(alpha = 0.7f),
                backgroundColor = ArenaVoid.copy(alpha = 0.82f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (ready) "SURFACE ANCHOR READY" else "CALIBRATING AR ENVIRONMENT…",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (ready) HealthGreen else InkPrimary,
                        )
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { telemetry.calibrationProgress },
                            color = if (ready) HealthGreen else AlphaCyan,
                            trackColor = Color(0x44FFFFFF),
                            modifier = Modifier.fillMaxWidth(0.92f).height(6.dp),
                        )
                        if (telemetry.cameraErrorMessage != null) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = telemetry.cameraErrorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = BeaconGold,
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (!telemetry.isSimulatedMode) {
                            TacticalButton(
                                text = "SIM AR",
                                onClick = onSwitchSimulated,
                                accent = BeaconGold,
                                filled = false,
                                testTag = "calib_sim_button",
                            )
                        }
                        TacticalButton(
                            text = "LOCK ANCHOR",
                            onClick = onLockAnchor,
                            icon = Icons.Default.CheckCircle,
                            accent = if (ready) HealthGreen else AlphaCyan,
                            testTag = "calib_lock_button",
                        )
                    }
                }
            }
        }
    }
}
