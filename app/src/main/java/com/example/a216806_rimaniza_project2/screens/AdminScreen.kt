package com.example.a216806_rimaniza_project2.screens

// Screen ADMIN:
// - Articles: urus topik + upload artikel + tengok berapa orang save
// - Symptoms: urus simptom untuk Health Check
// - Checklist: urus kategori checklist
// - Users: tengok profile user
// Dua screen ni guna rangka BumpMenuScreen yang sama (tajuk + bottom bar) macam user biasa.

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import android.net.Uri
import java.io.File
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.a216806_rimaniza_project2.ArticlePhoto
import com.example.a216806_rimaniza_project2.BumpTrackerViewModel
import com.example.a216806_rimaniza_project2.rememberUriBitmap
import com.example.a216806_rimaniza_project2.PinkPanel
import com.example.a216806_rimaniza_project2.PregnancyArticle
import com.example.a216806_rimaniza_project2.formatDate

// ================= ADMIN: ARTIKEL =================
@Composable
fun AdminArticlesScreen(viewModel: BumpTrackerViewModel, onOpenArticle: (String) -> Unit) {
    // Isi borang (sementara, belum publish) simpan dalam screen.
    var title by rememberSaveable { mutableStateOf("") }
    // Topik dari Room (admin tambah kat bahagian atas page ni).
    val topics by viewModel.topics.collectAsState()
    var category by rememberSaveable { mutableStateOf("") }
    var body by rememberSaveable { mutableStateOf("") }
    var imageUri by rememberSaveable { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var deleteTarget by remember { mutableStateOf<PregnancyArticle?>(null) }

    // Buka Photo Picker (galeri). Tak perlu permission. Dapat Uri gambar yang dipilih.
    // Gambar disalin ke storage app, supaya masih boleh dibuka lepas app ditutup (Room simpan path je).
    val context = LocalContext.current
    val pickImage = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) imageUri = copyImageToApp(context, uri)
    }

    // Input topik (sementara) untuk tambah topik baru.
    var topicInput by rememberSaveable { mutableStateOf("") }
    var topicError by remember { mutableStateOf<String?>(null) }

    // ---------- Topik artikel (jadi kad kat Home) ----------
    PinkPanel {
        Text("Article topics", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = topicInput,
                onValueChange = { topicInput = it; topicError = null },
                label = { Text("New topic") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                topicError = viewModel.addTopic(topicInput)
                if (topicError == null) topicInput = ""
            }) { Text("Add") }
        }
        topicError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (topics.isEmpty()) Text("No topics yet.")
        topics.forEach { name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name.replaceFirstChar { it.uppercase() }, modifier = Modifier.weight(1f))
                TextButton(onClick = { viewModel.deleteTopic(name) }) { Text("✕") }
            }
        }
    }

    // ---------- Upload artikel baru ----------
    PinkPanel {
        Text("Upload new article", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = title,
            onValueChange = { title = it; error = null },
            label = { Text("Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Pilih kategori. Artikel keluar bawah topik ni kat Home.
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (topics.isEmpty()) Text("Add a topic above first.")
            topics.forEach { cat ->
                FilterChip(
                    selected = category == cat,
                    onClick = { category = cat },
                    label = { Text(cat.replaceFirstChar { it.uppercase() }) }
                )
            }
        }

        OutlinedTextField(
            value = body,
            onValueChange = { body = it; error = null },
            label = { Text("Content") },
            minLines = 4,
            modifier = Modifier.fillMaxWidth()
        )

        // Gambar artikel (optional). Takde gambar -> guna gambar default ikut kategori.
        val preview = imageUri?.let { rememberUriBitmap(it) }
        if (preview != null) {
            Image(
                bitmap = preview,
                contentDescription = "Selected image",
                modifier = Modifier.fillMaxWidth().height(160.dp),
                contentScale = ContentScale.Crop
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = {
                pickImage.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text(if (imageUri == null) "Add image" else "Change image") }
            if (imageUri != null) {
                TextButton(onClick = { imageUri = null }) { Text("Remove") }
            }
        }

        error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

        Button(
            onClick = {
                // ViewModel check & simpan. Berjaya -> kosongkan borang.
                error = if (category.isBlank()) "Pick a topic." else viewModel.addArticle(title, category, body, imageUri)
                if (error == null) { title = ""; body = ""; imageUri = null }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Publish") }
    }

    // ---------- Artikel yang admin upload + berapa orang save ----------
    // Data dari Room (StateFlow -> State)
    val mine by viewModel.adminArticles.collectAsState()
    val saveCounts by viewModel.saveCounts.collectAsState()
    Text(
        "My articles (${mine.size})",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold
    )
    if (mine.isEmpty()) Text("No articles uploaded yet.")

    mine.forEach { article ->
        Card(modifier = Modifier.fillMaxWidth()) {
            ArticlePhoto(article)
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    article.category.uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(article.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "★ Saved by ${saveCounts[article.id] ?: 0} user(s)",
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { onOpenArticle(article.id) }) { Text("View") }
                    OutlinedButton(onClick = { deleteTarget = article }) { Text("Delete") }
                }
            }
        }
    }

    // Dialog sahkan padam
    deleteTarget?.let { article ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete this article?") },
            text = { Text("\"${article.title}\" will be removed for all users.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteArticle(article.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } }
        )
    }
}

// ================= ADMIN: SIMPTOM =================
@Composable
fun AdminSymptomsScreen(viewModel: BumpTrackerViewModel) {
    val symptoms by viewModel.symptoms.collectAsState()

    var symptomInput by rememberSaveable { mutableStateOf("") }
    var isWarning by rememberSaveable { mutableStateOf(false) }
    var symptomError by remember { mutableStateOf<String?>(null) }

    // ---------- Simptom untuk Health Check ----------
    PinkPanel {
        Text("Symptoms", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = symptomInput,
            onValueChange = { symptomInput = it; symptomError = null },
            label = { Text("New symptom") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Warning sign", modifier = Modifier.weight(1f))
            Switch(checked = isWarning, onCheckedChange = { isWarning = it })
        }
        symptomError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        Button(onClick = {
            symptomError = viewModel.addSymptom(symptomInput, isWarning)
            if (symptomError == null) { symptomInput = ""; isWarning = false }
        }, modifier = Modifier.fillMaxWidth()) { Text("Add symptom") }

        if (symptoms.isEmpty()) Text("No symptoms yet.")
        symptoms.forEach { symptom ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    (if (symptom.isWarningSign) "⚠ " else "") + symptom.name,
                    color = if (symptom.isWarningSign) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { viewModel.deleteSymptom(symptom.name) }) { Text("✕") }
            }
        }
    }
}

// ================= ADMIN: KATEGORI CHECKLIST =================
@Composable
fun AdminChecklistScreen(viewModel: BumpTrackerViewModel) {
    val categories by viewModel.checklistCategories.collectAsState()
    var input by rememberSaveable { mutableStateOf("") }
    var inputError by remember { mutableStateOf<String?>(null) }

    PinkPanel {
        Text("Checklist categories", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it; inputError = null },
                label = { Text("New category") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = {
                inputError = viewModel.addChecklistCategory(input)
                if (inputError == null) input = ""
            }) { Text("Add") }
        }
        inputError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        if (categories.isEmpty()) Text("No categories yet.")
        categories.forEach { name ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(name, modifier = Modifier.weight(1f))
                TextButton(onClick = { viewModel.deleteChecklistCategory(name) }) { Text("✕") }
            }
        }
    }
}

// ================= ADMIN: PROFILE USER =================
@Composable
fun AdminUsersScreen(viewModel: BumpTrackerViewModel) {
    val users by viewModel.userProfiles.collectAsState()

    Text(
        "Registered users (${users.size})",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold
    )
    if (users.isEmpty()) Text("No users yet.")

    users.forEach { user ->
        PinkPanel {
            Text(user.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(user.email, color = MaterialTheme.colorScheme.primary)
            Text("Baby name: ${user.babyName.ifBlank { "-" }}")
            Text("Due date: ${user.dueDateMillis?.let { formatDate(it) } ?: "Not set"}")
            Text("Records: ${user.recordCount}  •  Favorites: ${user.favoriteCount}")
        }
    }
}

// Salin gambar dari galeri ke folder app. Return alamat fail (file://...), null kalau gagal.
private fun copyImageToApp(context: Context, uri: Uri): String? = runCatching {
    val folder = File(context.filesDir, "articles").apply { mkdirs() }
    val file = File(folder, "img_${System.currentTimeMillis()}.jpg")
    context.contentResolver.openInputStream(uri)?.use { input ->
        file.outputStream().use { output -> input.copyTo(output) }
    }
    Uri.fromFile(file).toString()
}.getOrNull()
