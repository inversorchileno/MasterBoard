package org.masterboard.nativeapp.ui

import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
internal fun VoiceSettings(engine: TextToSpeech, speed: Float, close: () -> Unit, save: (Voice?, Float) -> Unit) {
    val voices = remember(engine) {
        engine.voices.orEmpty().filterNot { TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED in it.features.orEmpty() }
            .sortedWith(compareBy({ it.locale.language != "es" }, { it.isNetworkConnectionRequired }, { it.name }))
    }
    var selected by remember { mutableStateOf(engine.voice) }
    var rate by remember { mutableFloatStateOf(speed) }
    AlertDialog(onDismissRequest = close, title = { Text("Voz y velocidad") }, text = {
        Column {
            Text("Velocidad %.1f×".format(rate))
            Slider(rate, { rate = it }, valueRange = .5f..2f, steps = 14)
            if (voices.isEmpty()) Text("Se usará la voz del sistema.")
            LazyColumn(Modifier.heightIn(max = 280.dp)) {
                items(voices) { voice ->
                    Row(Modifier.fillMaxWidth().clickable { selected = voice }.padding(vertical = 6.dp)) {
                        RadioButton(selected?.name == voice.name, onClick = null)
                        Column(Modifier.padding(start = 8.dp)) {
                            Text(voice.locale.displayName + if (voice.isNetworkConnectionRequired) " · En línea" else "")
                            Text(voice.name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }, confirmButton = { TextButton(onClick = { save(selected, rate) }) { Text("Aplicar") } },
        dismissButton = { TextButton(onClick = close) { Text("Cancelar") } })
}
