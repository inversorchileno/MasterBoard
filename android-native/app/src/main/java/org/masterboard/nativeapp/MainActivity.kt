package org.masterboard.nativeapp

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import org.masterboard.nativeapp.ui.workspaceColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.launch
import org.masterboard.nativeapp.data.AudioRecorderEngine
import org.masterboard.nativeapp.data.PdfPageRenderer
import org.masterboard.nativeapp.data.PreferencesStore
import org.masterboard.nativeapp.data.UbzRepository
import org.masterboard.nativeapp.model.BoardDocument
import org.masterboard.nativeapp.model.BoardPage
import org.masterboard.nativeapp.model.RecentProjectInfo
import org.masterboard.nativeapp.ui.StartHubScreen
import org.masterboard.nativeapp.ui.WorkspaceScreen

class MainActivity : ComponentActivity() {
    var deleteSelection:(()->Boolean)?=null
    override fun dispatchKeyEvent(event:android.view.KeyEvent):Boolean {
        if(event.keyCode==android.view.KeyEvent.KEYCODE_FORWARD_DEL &&
            event.action==android.view.KeyEvent.ACTION_DOWN && event.repeatCount==0 &&
            deleteSelection?.invoke()==true) return true
        return super.dispatchKeyEvent(event)
    }


    private lateinit var repository: UbzRepository
    private lateinit var pdfRenderer: PdfPageRenderer
    private lateinit var prefsStore: PreferencesStore
    private lateinit var audioEngine: AudioRecorderEngine

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableImmersiveFullscreen()

        repository = UbzRepository(applicationContext)
        pdfRenderer = PdfPageRenderer(applicationContext)
        prefsStore = PreferencesStore(applicationContext)
        audioEngine = AudioRecorderEngine(applicationContext)

        setContent {
            var themeMode by remember { mutableStateOf(prefsStore.themeMode) }
            val colors = workspaceColors(themeMode)
            val scheme = if (colors.isLight) lightColorScheme() else darkColorScheme()
            MaterialTheme(colorScheme = scheme.copy(
                surface = colors.panel, surfaceVariant = colors.tile,
                onSurface = colors.text, onSurfaceVariant = colors.text,
                background = colors.bar, onBackground = colors.text
            )) {
                val scope = rememberCoroutineScope()
                var recentProjects by remember { mutableStateOf<List<RecentProjectInfo>>(emptyList()) }
                var openDocs by remember { mutableStateOf<List<BoardDocument>?>(null) }

                fun refreshRecents() {
                    scope.launch {
                        recentProjects = repository.listRecentProjects(10)
                    }
                }

                LaunchedEffect(Unit) {
                    refreshRecents()
                }

                suspend fun openPdfUri(uri: Uri) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION
                        )
                    }
                    val count = pdfRenderer.open(uri)
                    val firstSize = pdfRenderer.pageSize(uri, 0)
                    val pages = (0 until count).map { idx ->
                        BoardPage(
                            index = idx,
                            width = firstSize.first,
                            height = firstSize.second,
                            pdfPageIndex = idx
                        )
                    }
                    val doc = BoardDocument(
                        name = queryDisplayName(uri),
                        pdfUri = uri,
                        pages = pages.ifEmpty { listOf(BoardPage(0)) }
                    )
                    openDocs = (openDocs ?: emptyList()) + doc
                }

                val pdfPicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri ->
                    if (uri != null) {
                        scope.launch { openPdfUri(uri) }
                    }
                }

                if (openDocs == null) {
                    StartHubScreen(
                        recentProjects = recentProjects,
                        onCreateProject = { rawName ->
                            val file = repository.newProjectFile(rawName)
                            val doc = BoardDocument(
                                name = file.nameWithoutExtension,
                                ubzPath = file.absolutePath,
                                pages = listOf(BoardPage(index = 0))
                            )
                            scope.launch {
                                repository.saveDocument(doc)
                                openDocs = listOf(doc)
                            }
                        },
                        onOpenProject = { info ->
                            scope.launch {
                                repository.loadDocument(info.filePath).onSuccess { loaded ->
                                    openDocs = listOf(loaded)
                                }
                            }
                        },
                        onDeleteProject = { info ->
                            scope.launch {
                                repository.deleteProject(info.filePath)
                                refreshRecents()
                            }
                        },
                        onOpenPdf = {
                            pdfPicker.launch(arrayOf("application/pdf"))
                        }
                    )
                } else {
                    WorkspaceScreen(
                        initialDocs = openDocs!!,
                        repository = repository,
                        pdfRenderer = pdfRenderer,
                        prefsStore = prefsStore,
                        themeMode = themeMode,
                        colors = colors,
                        onThemeChange = { themeMode = it; prefsStore.themeMode = it },
                        audioEngine = audioEngine,
                        onReturnToHub = {
                            openDocs = null
                            refreshRecents()
                        },
                        onRequestOpenPdf = {
                            pdfPicker.launch(arrayOf("application/pdf"))
                        }
                    )
                }
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        audioEngine.release()
        pdfRenderer.close()
    }

    private fun enableImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun queryDisplayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val name = c.getString(0)
                if (!name.isNullOrBlank()) return name.removeSuffix(".pdf")
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.removeSuffix(".pdf") ?: "Documento PDF"
    }
}
