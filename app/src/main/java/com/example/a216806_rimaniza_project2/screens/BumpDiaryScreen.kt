package com.example.a216806_rimaniza_project2.screens

// PROJECT 2 - SCREEN BARU: BUMP DIARY (sensor CAMERA)
// Ibu ambil gambar perut setiap minggu. App simpan:
//   - gambar sebagai FAIL dalam folder app (filesDir/bump)
//   - alamat fail + minggu kehamilan + nota dalam ROOM (table bump_photos)
// Timeline tunjuk perubahan perut dari minggu ke minggu.
//
// Kamera dibuka guna ActivityResultContracts.TakePicture():
// app bagi alamat fail kosong (melalui FileProvider), app kamera isi gambar ke dalam fail tu.

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.a216806_rimaniza_project2.BumpPhoto
import com.example.a216806_rimaniza_project2.BumpTrackerViewModel
import com.example.a216806_rimaniza_project2.PinkPanel
import com.example.a216806_rimaniza_project2.formatDate
import com.example.a216806_rimaniza_project2.rememberUriBitmap
import java.io.File

@Composable
fun BumpDiaryScreen(viewModel: BumpTrackerViewModel) {
    val context = LocalContext.current
    val photos by viewModel.bumpPhotos.collectAsState()

    // Fail yang tengah tunggu kamera isi (simpan path sebagai String supaya selamat bila rotate).
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    // Gambar baru yang dah siap diambil, tunggu user tekan Save.
    var newPhotoUri by rememberSaveable { mutableStateOf<String?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var toDelete by remember { mutableStateOf<BumpPhoto?>(null) }

    // ---------- 1) KAMERA ----------
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val path = pendingPath
        if (success && path != null) {
            newPhotoUri = Uri.fromFile(File(path)).toString()
        } else if (path != null) {
            File(path).delete()   // user batal, buang fail kosong
        }
        pendingPath = null
    }

    // ---------- 2) GALERI (pilihan kalau kamera tak ada) ----------
    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) newPhotoUri = copyToBumpFolder(context, uri)
    }

    fun openCamera() {
        val file = newBumpFile(context)
        pendingPath = file.absolutePath
        // FileProvider: bagi app kamera kebenaran sementara untuk tulis ke fail kita.
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        cameraLauncher.launch(uri)
    }

    // ---------- Header ----------
    PinkPanel {
        Text("Week ${viewModel.diaryWeek}", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(
            "Take one photo a week and watch your bump grow.",
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (newPhotoUri == null) {
            Button(
                onClick = { if (viewModel.requireLogin()) openCamera() },
                modifier = Modifier.fillMaxWidth()
            ) { Text("📷 Take this week's photo") }
            OutlinedButton(
                onClick = {
                    if (viewModel.requireLogin()) {
                        galleryLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Choose from gallery") }
        }

        // ---------- Preview gambar baru + nota ----------
        newPhotoUri?.let { uri ->
            PhotoImage(uri, Modifier.fillMaxWidth().height(260.dp))
            OutlinedTextField(
                value = note,
                onValueChange = { note = it; error = null },
                label = { Text("Note (optional)") },
                placeholder = { Text("e.g. Felt the first kick!") },
                isError = error != null,
                supportingText = { Text(error ?: "${note.length}/150") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        Uri.parse(uri).path?.let { File(it).delete() }
                        newPhotoUri = null; note = ""
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Retake") }
                Button(
                    onClick = {
                        error = viewModel.addBumpPhoto(uri, note)
                        if (error == null) { newPhotoUri = null; note = "" }
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("Save") }
            }
        }
    }

    // ---------- Timeline (dari Room) ----------
    Text("My bump timeline", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

    when {
        !viewModel.isLoggedIn -> Text("Log in to start your bump diary.")
        photos.isEmpty() -> Text("No photos yet. Your first one starts the story!")
    }

    photos.forEach { photo ->
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Week ${photo.week}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            formatDate(photo.takenAt),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = { toDelete = photo }) { Text("Delete") }
                }
                PhotoImage(photo.photoPath, Modifier.fillMaxWidth().height(220.dp))
                if (photo.note.isNotBlank()) Text(photo.note)
            }
        }
    }

    // ---------- Sahkan padam ----------
    toDelete?.let { photo ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text("Delete Week ${photo.week} photo?") },
            text = { Text("This can't be undone.") },
            confirmButton = {
                TextButton(onClick = {
                    Uri.parse(photo.photoPath).path?.let { File(it).delete() }   // buang fail gambar
                    viewModel.deleteBumpPhoto(photo)                             // buang rekod Room
                    toDelete = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun PhotoImage(uri: String, modifier: Modifier) {
    val bitmap = rememberUriBitmap(uri)
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = "Bump photo",
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(16.dp))
        )
    } else {
        Box(modifier, contentAlignment = Alignment.Center) { Text("Photo not found") }
    }
}

// Fail baru dalam folder app: filesDir/bump/bump_<masa>.jpg
private fun newBumpFile(context: Context): File {
    val folder = File(context.filesDir, "bump").apply { mkdirs() }
    return File(folder, "bump_${System.currentTimeMillis()}.jpg")
}

// Salin gambar dari galeri ke folder app, supaya gambar tak hilang kalau galeri dipadam.
private fun copyToBumpFolder(context: Context, uri: Uri): String? = runCatching {
    val file = newBumpFile(context)
    context.contentResolver.openInputStream(uri)?.use { input ->
        file.outputStream().use { output -> input.copyTo(output) }
    }
    Uri.fromFile(file).toString()
}.getOrNull()
