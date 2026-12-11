package org.masterboard.nativeapp.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FiberManualRecord
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import org.masterboard.nativeapp.data.AudioRecorderEngine

/**
 * Native Android audio recorder dialog: asks Android RECORD_AUDIO runtime permission
 * directly via ActivityResultContracts, draws a live green sound wave, and inserts WAV onto the board.
 */
@Composable
fun AudioRecorderDialog(
    engine: AudioRecorderEngine,
    onInsertAudio: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val isRecording by engine.isRecording.collectAsState()
    val isPlaying by engine.isPlaying.collectAsState()
    val level by engine.level.collectAsState()
    val elapsed by engine.elapsedSec.collectAsState()
    var recordedPath by remember { mutableStateOf<String?>(null) }
    var statusText by remember { mutableStateOf("Pulsa Grabar para capturar audio con el micrófono.") }

    val waveSamples = remember { mutableStateListOf<Float>().apply { repeat(80) { add(0f) } } }

    LaunchedEffect(level, isRecording) {
        if (isRecording) {
            waveSamples.removeAt(0)
            waveSamples.add(level)
            statusText = "Grabando... ${elapsed} s"
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            engine.stopRecording()
            engine.stopPlayback()
        }
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (engine.startRecording()) {
                statusText = "Grabando... pulsa Detener para terminar."
            } else {
                statusText = "No se pudo iniciar el micrófono."
            }
        } else {
            statusText = "Permiso de micrófono denegado."
        }
    }

    AlertDialog(
        onDismissRequest = {
            engine.stopRecording()
            engine.stopPlayback()
            onDismiss()
        },
        containerColor = Color(0xFF20242B),
        titleContentColor = Color.White,
        textContentColor = Color(0xFFE2E8F0),
        title = { Text("Grabar audio", fontWeight = FontWeight.Bold, fontSize = 18.sp) },
        text = {
            Column(modifier = Modifier.width(440.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // Live green waveform
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF13161B))
                        .padding(6.dp)
                ) {
                    val midY = size.height * 0.5f
                    val amp = size.height * 0.42f
                    val step = size.width / (waveSamples.size - 1).coerceAtLeast(1)
                    val path = Path().apply {
                        moveTo(0f, midY)
                        waveSamples.forEachIndexed { idx, v ->
                            val signed = if (idx % 2 == 0) v else -v
                            lineTo(idx * step, midY - signed * amp)
                        }
                    }
                    drawPath(
                        path = path,
                        color = if (isRecording) Color(0xFF3FD47A) else Color(0xFF64748B),
                        style = Stroke(width = 2.4f, cap = StrokeCap.Round)
                    )
                }

                // Controls: Record, Stop, Play
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                            if (!hasPerm) {
                                permLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            } else if (engine.startRecording()) {
                                statusText = "Grabando... pulsa Detener para terminar."
                            } else {
                                statusText = "No se pudo iniciar el micrófono."
                            }
                        },
                        enabled = !isRecording && !isPlaying,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFDC2626))
                    ) {
                        Icon(Icons.Default.FiberManualRecord, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Grabar")
                    }

                    Button(
                        onClick = {
                            if (isRecording) {
                                recordedPath = engine.stopRecording()
                                statusText = if (recordedPath != null) "Grabación lista (${elapsed} s)." else "Grabación vacía."
                            } else if (isPlaying) {
                                engine.stopPlayback()
                                statusText = "Reproducción detenida."
                            }
                        },
                        enabled = isRecording || isPlaying,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF475569))
                    ) {
                        Icon(Icons.Default.Stop, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Detener")
                    }

                    Button(
                        onClick = {
                            recordedPath?.let { path ->
                                engine.playFile(path)
                                statusText = "Reproduciendo..."
                            }
                        },
                        enabled = recordedPath != null && !isRecording && !isPlaying,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2F5FA8))
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Escuchar")
                    }
                }

                Text(statusText, color = Color(0xFFCBD5E1), fontSize = 13.sp)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val path = if (isRecording) engine.stopRecording() else recordedPath
                    if (path != null) onInsertAudio(path)
                    onDismiss()
                },
                enabled = recordedPath != null || isRecording,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF16A34A))
            ) { Text("Insertar en página") }
        },
        dismissButton = {
            TextButton(onClick = {
                engine.stopRecording()
                engine.stopPlayback()
                onDismiss()
            }) { Text("Cancelar", color = Color(0xFFCBD5E1)) }
        }
    )
}
