package com.example.a216806_rimaniza_project2.screens

// PROJECT 2 - SCREEN BARU: COMMUNITY (macam social media)
// Ibu boleh POST tip / soalan, LIKE, KOMEN, dan SAVE post orang lain.
//   Post, like, komen -> Firebase Firestore (semua user nampak, real-time)
//   Save              -> Room (peribadi, boleh baca tanpa internet)
// Guest boleh baca je. Nak post / like / komen / save kena login.

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.a216806_rimaniza_project2.BumpScreen
import com.example.a216806_rimaniza_project2.BumpTrackerViewModel
import com.example.a216806_rimaniza_project2.CommunityPost
import com.example.a216806_rimaniza_project2.PinkPanel
import com.example.a216806_rimaniza_project2.formatDate

private val postTypes = listOf("Tip", "Question")

@Composable
fun CommunityScreen(viewModel: BumpTrackerViewModel, onNavigate: (String) -> Unit) {
    // collectAsState: setiap kali Firestore / Room hantar data baru, screen lukis semula.
    val posts by viewModel.communityPosts.collectAsState()
    val saved by viewModel.savedPosts.collectAsState()

    // Tab: semua post (Firestore) atau post yang saya save (Room).
    var showSaved by rememberSaveable { mutableStateOf(false) }

    // Input borang: sementara, simpan dalam screen je.
    var type by rememberSaveable { mutableStateOf("Tip") }
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    // Firebase belum setup / tak boleh connect.
    if (!viewModel.isCommunityAvailable) {
        CommunityInfoCard("Community is not connected yet. Firebase needs to be set up.")
    } else {
        viewModel.communityError?.let { CommunityInfoCard("Can't load posts: $it") }
    }

    // ---------- Tulis post ----------
    PinkPanel {
        Text("Share with other mums", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            postTypes.forEach { option ->
                FilterChip(
                    selected = type == option,
                    onClick = { type = option },
                    label = { Text(if (option == "Tip") "💡 Tip" else "❓ Question") }
                )
            }
        }

        OutlinedTextField(
            value = text,
            onValueChange = { text = it; error = null },
            label = { Text(if (type == "Tip") "Your tip" else "Your question") },
            placeholder = { Text(if (viewModel.isLoggedIn) "" else "Log in to share") },
            enabled = viewModel.isLoggedIn,   // guest boleh baca je
            isError = error != null,
            supportingText = { Text(error ?: "${text.length}/300") },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (viewModel.requireLogin()) {
                    error = viewModel.postToCommunity(type, text)
                    if (error == null) text = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Post") }
    }

    // ---------- Tab: All / Saved ----------
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !showSaved,
            onClick = { showSaved = false },
            label = { Text("All posts") }
        )
        FilterChip(
            selected = showSaved,
            onClick = { if (viewModel.requireLogin()) showSaved = true },
            label = { Text("🔖 Saved (${saved.size})") }
        )
    }

    // Post yang di-save: kalau masih ada kat cloud, guna versi terkini (like/komen terbaru).
    // Kalau takde internet, guna salinan dalam Room.
    val list = if (showSaved) saved.map { copy -> posts.find { it.id == copy.id } ?: copy } else posts

    if (list.isEmpty()) {
        Text(if (showSaved) "No saved posts yet. Tap 🔖 Save on a post." else "No posts yet. Be the first to share!")
    }

    list.forEach { post ->
        PostCard(
            post = post,
            isLiked = viewModel.isLikedByMe(post),
            isSaved = saved.any { it.id == post.id },
            canDelete = viewModel.canDeletePost(post),
            onLike = { if (viewModel.requireLogin()) viewModel.toggleLike(post) },
            onComment = { onNavigate(BumpScreen.PostDetail.postDetailRoute(post.id)) },
            onSave = { if (viewModel.requireLogin()) viewModel.toggleSavePost(post) },
            onDelete = { viewModel.deletePost(post) },
            onOpen = { onNavigate(BumpScreen.PostDetail.postDetailRoute(post.id)) }
        )
    }
}

// Kad satu post. Diguna dalam Community DAN Post Detail.
@Composable
fun PostCard(
    post: CommunityPost,
    isLiked: Boolean,
    isSaved: Boolean,
    canDelete: Boolean,
    onLike: () -> Unit,
    onComment: () -> Unit,
    onSave: () -> Unit,
    onDelete: () -> Unit,
    onOpen: (() -> Unit)? = null    // null = kad tak boleh tekan (dalam Post Detail)
) {
    var confirmDelete by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable { onOpen() } else Modifier),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {

            // ---------- Header: gambar profil, nama, tarikh ----------
            Row(verticalAlignment = Alignment.CenterVertically) {
                Avatar(post.authorName)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(post.authorName, fontWeight = FontWeight.Bold)
                    Text(
                        "${typeLabel(post.type)}  •  ${formatDate(post.createdAt)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (canDelete) {
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete") }
                }
            }

            // ---------- Isi post ----------
            if (post.hospitalName.isNotBlank()) {
                Text("🏥 ${post.hospitalName}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            Text(post.text)

            HorizontalDivider()

            // ---------- Butang: Like, Komen, Save ----------
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TextButton(onClick = onLike) {
                    Text(
                        "${if (isLiked) "♥" else "♡"} ${post.likeCount}",
                        color = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onComment) {
                    Text("💬 ${post.commentCount}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onSave) {
                    Text(
                        if (isSaved) "🔖 Saved" else "🔖 Save",
                        color = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this post?") },
            text = { Text("Everyone will stop seeing it.") },
            confirmButton = {
                TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } }
        )
    }
}

// Bulatan dengan huruf pertama nama (macam gambar profil).
@Composable
fun Avatar(name: String) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(
            name.firstOrNull()?.uppercase() ?: "?",
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

private fun typeLabel(type: String): String = when (type) {
    "Question" -> "❓ Question"
    "Hospital review" -> "🏥 Hospital review"
    else -> "💡 Tip"
}

@Composable
fun CommunityInfoCard(message: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Text(message, modifier = Modifier.padding(16.dp))
    }
}
