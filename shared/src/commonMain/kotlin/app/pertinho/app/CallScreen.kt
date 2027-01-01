package app.pertinho.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val Backdrop = Color(0xFF241420)
private val Red = Color(0xFFD0453B)
private val Green = Color(0xFF2E9E6B)

@Composable
fun CallScreen(model: AppModel, call: Call) {
    val calls = model.calls
    val answer = rememberCallPermission(call.video, calls::answer) { model.notify(model.strings.callPermission) }
    if (call.phase == CallPhase.RINGING) Ringing()
    KeepScreenOn()
    OnBack { calls.hangUp() }

    Box(Modifier.fillMaxSize().background(Backdrop)) {
        val engine = call.engine
        val showVideo = call.video && engine != null && call.phase == CallPhase.ACTIVE
        if (showVideo) CallVideo(engine, local = false, Modifier.fillMaxSize())

        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            if (!showVideo) {
                Spacer(Modifier.weight(.6f))
                ProfilePhoto(model, call.match.profile, Modifier.size(160.dp), round = true)
                Spacer(Modifier.height(24.dp))
            }
            Text(call.match.profile.name, color = Color.White, style = MaterialTheme.typography.headlineMedium)
            Text(status(call), color = Color.White.copy(alpha = .8f), style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.weight(1f))
            if (call.video && call.camera && engine != null) {
                CallVideo(
                    engine, local = true,
                    Modifier.align(Alignment.End).padding(bottom = 20.dp).size(108.dp, 156.dp).clip(RoundedCornerShape(16.dp)),
                )
            }
            if (call.phase == CallPhase.RINGING) {
                Row(horizontalArrangement = Arrangement.spacedBy(72.dp)) {
                    CallButton(Icons.Filled.CallEnd, t.decline, Red, size = 72, showLabel = true, onClick = calls::hangUp)
                    CallButton(if (call.video) Icons.Filled.Videocam else Icons.Filled.Call, t.answer, Green, size = 72, showLabel = true, onClick = answer)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Toggle(call.microphone, Icons.Filled.Mic, Icons.Filled.MicOff, t.microphone, calls::toggleMicrophone)
                    Toggle(call.speaker, Icons.AutoMirrored.Filled.VolumeUp, Icons.AutoMirrored.Filled.VolumeOff, t.speaker, calls::toggleSpeaker)
                    if (call.video) {
                        Toggle(call.camera, Icons.Filled.Videocam, Icons.Filled.VideocamOff, t.camera, calls::toggleCamera)
                        CallButton(Icons.Filled.Cameraswitch, t.flipCamera, Color.White.copy(alpha = .2f), onClick = calls::flipCamera)
                    }
                    CallButton(Icons.Filled.CallEnd, t.hangUp, Red, size = 64, onClick = calls::hangUp)
                }
            }
        }
    }
}

@Composable
private fun status(call: Call): String = when (call.phase) {
    CallPhase.RINGING -> if (call.video) t.incomingVideo else t.incomingVoice
    CallPhase.CALLING -> t.calling
    CallPhase.CONNECTING -> t.connecting
    CallPhase.ACTIVE -> {
        var seconds by remember(call.id) { mutableIntStateOf(0) }
        LaunchedEffect(call.id) { while (true) { delay(1000); seconds++ } }
        "${(seconds / 60).toString().padStart(2, '0')}:${(seconds % 60).toString().padStart(2, '0')}"
    }
}

@Composable
private fun Toggle(on: Boolean, onIcon: ImageVector, offIcon: ImageVector, label: String, onClick: () -> Unit) = CallButton(
    if (on) onIcon else offIcon, label,
    if (on) Color.White.copy(alpha = .2f) else Color.White, if (on) Color.White else Backdrop, onClick = onClick,
)

@Composable
private fun CallButton(
    icon: ImageVector, label: String, color: Color, content: Color = Color.White, size: Int = 52, showLabel: Boolean = false, onClick: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FilledIconButton(onClick, Modifier.size(size.dp), colors = IconButtonDefaults.filledIconButtonColors(color, content)) {
            Icon(icon, label, Modifier.size((size / 2).dp))
        }
        if (showLabel) Text(label, color = Color.White)
    }
}
