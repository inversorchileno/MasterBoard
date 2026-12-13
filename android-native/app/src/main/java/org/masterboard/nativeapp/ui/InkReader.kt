package org.masterboard.nativeapp.ui

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.vision.digitalink.*
import org.masterboard.nativeapp.model.StrokeItem

internal class InkReader {
    private val model = DigitalInkRecognitionModel.builder(
        requireNotNull(DigitalInkRecognitionModelIdentifier.fromLanguageTag("es"))
    ).build()
    private val client = DigitalInkRecognition.getClient(DigitalInkRecognizerOptions.builder(model).build())

    fun prepare(done: (Boolean) -> Unit) {
        RemoteModelManager.getInstance().download(model, DownloadConditions.Builder().build())
            .addOnCompleteListener { done(it.isSuccessful) }
    }

    fun read(lines: List<StrokeItem>, done: (String?) -> Unit) {
        val ink = Ink.builder()
        for (line in lines) {
            val stroke = Ink.Stroke.builder()
            line.points.forEach { stroke.addPoint(Ink.Point.create(it.x, it.y)) }
            ink.addStroke(stroke.build())
        }
        client.recognize(ink.build()).addOnCompleteListener {
            done(if (it.isSuccessful) it.result.candidates.firstOrNull()?.text else null)
        }
    }

    fun close() = client.close()
}
