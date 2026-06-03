package com.nugst.vocinotes

import android.Manifest
import android.app.Activity
import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cached
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.material3.MaterialTheme.colorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import kotlinx.coroutines.delay
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            var isDarkTheme by remember { mutableStateOf(true) }
            val currentColors = if (isDarkTheme) darkColorScheme() else lightColorScheme()

            val view = LocalView.current
            if (!view.isInEditMode) {
                SideEffect {
                    val window = (view.context as Activity).window
                    val insetsController = WindowCompat.getInsetsController(window, view)

                    window.statusBarColor = currentColors.background.toArgb()
                    window.navigationBarColor = currentColors.background.toArgb()

                    insetsController.isAppearanceLightStatusBars = !isDarkTheme
                    insetsController.isAppearanceLightNavigationBars = !isDarkTheme
                }
            }

            MaterialTheme(colorScheme = currentColors) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = colorScheme.background
                ) {
                    Box(modifier = Modifier.fillMaxSize().systemBarsPadding()) {
                        VocinotesApp(
                            isDarkTheme = isDarkTheme,
                            onThemeToggle = { isDarkTheme = !isDarkTheme }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun VocinotesApp(isDarkTheme: Boolean, onThemeToggle: () -> Unit) {
    val context = LocalContext.current
    val audioController = remember { AudioController(context) }

    var isRecording by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var showTrash by remember { mutableStateOf(false) }

    var savedFiles: List<File> by remember { mutableStateOf(audioController.getFiles()) }
    var trashFiles: List<File> by remember { mutableStateOf(audioController.getTrashFiles()) }
    var fileToRename by remember { mutableStateOf<File?>(null) }
    var hasPermission by remember { mutableStateOf(false) }

    var recordingSeconds by remember { mutableStateOf(0) }

    var searchQuery by remember { mutableStateOf("") }
    var trashSearchQuery by remember { mutableStateOf("") }

    val filteredFiles = savedFiles.filter { file ->
        file.name.contains(searchQuery, ignoreCase = true)
    }

    val filteredTrashFiles = trashFiles.filter { file ->
        file.name.contains(trashSearchQuery, ignoreCase = true)
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording) {
                delay(1000L)
                recordingSeconds++
            }
        }
    }

    val minutes = recordingSeconds / 60
    val seconds = recordingSeconds % 60
    val stopwatchDisplay = String.format(Locale.getDefault(), "%02d:%02d", minutes, seconds)

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted -> hasPermission = granted }
    )

    LaunchedEffect(Unit) {
        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    if (!hasPermission) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Please allow audio recording to use Vocinotes",
                fontSize = 17.sp
            )
            Button(
                onClick = {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            ) {
                Text("Grant Permission")
            }
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "(If button does not work, go to the settings for\nthis app and turn on mic access.)",
                fontSize = 15.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
        return
    }

    if (showTrash) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = {
                    showTrash = false
                    savedFiles = audioController.getFiles()
                }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Recycle Bin", style = MaterialTheme.typography.headlineMedium)
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = trashSearchQuery,
                onValueChange = { trashSearchQuery = it },
                placeholder = { Text("Search through your recycle bin") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (trashSearchQuery.isNotEmpty()) {
                        IconButton(onClick = { trashSearchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colorScheme.surfaceVariant,
                    unfocusedContainerColor = colorScheme.surfaceVariant
                )
            )

            if (trashFiles.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Trash is empty.", color = colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {

                    items(filteredTrashFiles) { file ->

                        Card(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(16.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = file.nameWithoutExtension,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1
                                )
                                Row {
                                    IconButton(onClick = {
                                        audioController.restoreFile(file)
                                        trashFiles = audioController.getTrashFiles()
                                        Toast.makeText(context, "Restored", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Default.Restore, contentDescription = "Restore File")
                                    }
                                    IconButton(onClick = {
                                        audioController.permanentlyDeleteFile(file)
                                        trashFiles = audioController.getTrashFiles()
                                        Toast.makeText(context, "Deleted permanently", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Default.DeleteForever, contentDescription = "Delete Forever", tint = colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        return
    }

    if (showSettings) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showSettings = false }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Switch theme", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = { onThemeToggle() }) {
                    Icon(imageVector = Icons.Default.Cached, contentDescription = "Switch theme")
                }
            }

            HorizontalDivider()

            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Recycle bin", style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = {
                    trashFiles = audioController.getTrashFiles()
                    showTrash = true
                }) {
                    Icon(Icons.Default.Delete, contentDescription = "View Trash")
                }
            }

            HorizontalDivider()

            Column(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text("About this app", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Vocinotes is a voice notes app made for a school project. I enjoyed making this app a lot, and learning Kotlin was very fun. I hope you start coding as well!")
            }
        }
        return
    }

    if (isRecording) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Text(
                text = "Recording voice note",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onBackground
            )

            Spacer(modifier = Modifier.height(32.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Recording active",
                    modifier = Modifier.size(40.dp),
                    tint = colorScheme.error
                )

                Button(
                    onClick = {
                        val newlySavedFile = audioController.stopRecording()
                        isRecording = false
                        savedFiles = audioController.getFiles()

                        if (newlySavedFile != null) {
                            fileToRename = newlySavedFile
                        }
                    },
                    modifier = Modifier.size(80.dp),
                    shape = androidx.compose.foundation.shape.CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colorScheme.errorContainer,
                        contentColor = colorScheme.onErrorContainer
                    )
                ) {
                    Icon(
                        imageVector = Icons.Default.Stop,
                        contentDescription = "Stop Recording",
                        modifier = Modifier.size(36.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = stopwatchDisplay,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
                color = colorScheme.onBackground
            )
        }
    } else {

        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Vocinotes", style = MaterialTheme.typography.headlineLarge)
                    IconButton(onClick = { showSettings = true }) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }

                Button(
                    onClick = {
                        audioController.startRecording()
                        isRecording = true
                    }
                ) {
                    Text("Record")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search through your voice notes") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp),
                singleLine = true,
                shape = MaterialTheme.shapes.large,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colorScheme.surfaceVariant,
                    unfocusedContainerColor = colorScheme.surfaceVariant
                )
            )

            LazyColumn(modifier = Modifier.fillMaxSize()) {

                items(filteredFiles) { file ->

                    Card(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        colors = CardDefaults.cardColors(containerColor = colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = file.nameWithoutExtension,
                                modifier = Modifier.weight(1f),
                                maxLines = 1
                            )

                            Row {
                                IconButton(onClick = { audioController.playAudio(file) }) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = "Play button")
                                }
                                IconButton(onClick = { fileToRename = file }) {
                                    Icon(Icons.Default.Edit, contentDescription = "Change name of note")
                                }
                                IconButton(onClick = {
                                    audioController.deleteFile(file)
                                    savedFiles = audioController.getFiles()
                                    Toast.makeText(context, "Moved to trash", Toast.LENGTH_SHORT).show()
                                }) {
                                    Icon(Icons.Default.Delete, contentDescription = "Trash")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    fileToRename?.let { targetFile ->
        var newName by remember(targetFile) { mutableStateOf(targetFile.nameWithoutExtension) }

        AlertDialog(
            onDismissRequest = { fileToRename = null },
            title = { Text("Name your note") },
            text = {
                TextField(
                    value = newName,
                    onValueChange = { newName = it },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    audioController.renameFile(targetFile, newName)
                    savedFiles = audioController.getFiles()
                    fileToRename = null
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    fileToRename = null
                }) {
                    Text("Cancel")
                }
            }
        )
    }
}

class AudioController(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var currentRecordedFile: File? = null

    private val timeFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())

    fun startRecording() {
        val notesDir = File(context.filesDir, "notes")
        if (!notesDir.exists()) notesDir.mkdir()

        val fileName = "Vocinote_${timeFormat.format(Date())}.m4a"
        val outputFile = File(notesDir, fileName)

        currentRecordedFile = outputFile

        recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(context)
        } else {
            @Suppress("DEPRECATION") MediaRecorder()
        }.apply {
            setAudioSource(MediaRecorder.AudioSource.MIC)
            setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            setOutputFile(outputFile.absolutePath)
            prepare()
            start()
        }
    }

    fun stopRecording(): File? {
        recorder?.apply {
            stop()
            release()
        }
        recorder = null
        return currentRecordedFile
    }

    fun playAudio(file: File) {
        player?.release()
        player = MediaPlayer().apply {
            setDataSource(context, android.net.Uri.fromFile(file))
            prepare()
            start()
        }
    }

    fun getFiles(): List<File> {
        val notesDir = File(context.filesDir, "notes")
        if (!notesDir.exists()) notesDir.mkdir()
        return notesDir.listFiles()?.filter { it.extension == "m4a" }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun getTrashFiles(): List<File> {
        val trashDir = File(context.filesDir, "trash")
        if (!trashDir.exists()) trashDir.mkdir()
        return trashDir.listFiles()?.filter { it.extension == "m4a" }?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    fun deleteFile(file: File) {
        val trashDir = File(context.filesDir, "trash")
        if (!trashDir.exists()) trashDir.mkdir()

        file.renameTo(getUniqueFile(trashDir, file.nameWithoutExtension, "m4a"))
    }

    fun restoreFile(file: File) {
        val notesDir = File(context.filesDir, "notes")
        if (!notesDir.exists()) notesDir.mkdir()

        file.renameTo(getUniqueFile(notesDir, file.nameWithoutExtension, "m4a"))
    }

    fun permanentlyDeleteFile(file: File) {
        file.delete()
    }

    fun renameFile(file: File, newName: String) {
        val parentDir = file.parentFile ?: return
        val newFile = getUniqueFile(parentDir, newName, "m4a")
        file.renameTo(newFile)
    }

    private fun getUniqueFile(directory: File, baseName: String, extension: String): File {
        var file = File(directory, "$baseName.$extension")
        var counter = 1

        while (file.exists()) {
            file = File(directory, "$baseName ($counter).$extension")
            counter++
        }
        return file
    }
}