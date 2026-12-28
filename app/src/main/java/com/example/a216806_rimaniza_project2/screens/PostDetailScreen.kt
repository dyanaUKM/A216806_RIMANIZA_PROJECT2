package com.example.a216806_rimaniza_project2.screens

// PROJECT 2 - SCREEN BARU: POST DETAIL (komen)
// Buka bila tekan satu post / butang 💬 dalam Community.
// Route: "post_detail/{postId}" -> postId dihantar melalui navigation argument.
// Komen datang dari subcollection Firestore, real-time (komen orang lain keluar terus).

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.a216806_rimaniza_project2.BumpTrackerViewModel
import com.example.a216806_rimaniza_project2.PinkPanel
import com.example.a216806_rimaniza_project2.PostComment
import com.example.a216806_rimaniza_project2.formatDate

@Composable
fun PostDetailScreen(
    viewModel: BumpTrackerViewModel,
    postId: String,
    onBack: () -> Unit
) {
    val posts by viewModel.communityPosts.collectAsState()
    val saved by viewModel.savedPosts.collectAsState()

    // remember(postId): buat Flow sekali je untuk post ni, jangan buat baru setiap recompose.
    val comments by remember(postId) { viewModel.commentsFor(postId) }.collectAsState(initial = emptyList())

    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    // Cari post: versi live (Firestore) dulu, kalau takde guna yang disimpan (Room).
    val post = posts.find { it.id == postId } ?: saved.find { it.id == postId }

    if (post == null) {
        Text("This post is no longer available.")
        return
    }

    PostCard(
        post = post,
        isLiked = viewModel.isLikedByMe(post),
        isSaved = saved.any { it.id == post.id },
        canDelete = viewModel.canDeletePost(post),
        onLike = { if (viewModel.requireLogin()) viewModel.toggleLike(post) },
        onComment = { },
        onSave = { if (viewModel.requireLogin()) viewModel.toggleSavePost(post) },
        onDelete = { viewModel.deletePost(post); onBack() }
    )

    // ---------- Tulis komen ----------
    PinkPanel {
        Text("Comments (${comments.size})", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        OutlinedTextField(
            value = text,
            onValueChange = { text = it; error = null },
            label = { Text("Write a comment") },
            placeholder = { Text(if (viewModel.isLoggedIn) "" else "Log in to comment") },
            enabled = viewModel.isLoggedIn,
            isError = error != null,
            supportingText = { Text(error ?: "${text.length}/200") },
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = {
                if (viewModel.requireLogin()) {
                    error = viewModel.addComment(postId, text)
                    if (error == null) text = ""
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Send") }
    }

    // ---------- Senarai komen ----------
    if (comments.isEmpty()) {
        Text("No comments yet. Start the conversation!")
    }
    comments.forEach { comment ->
        CommentRow(
            comment = comment,
            canDelete = viewModel.canDeleteComment(comment),
            onDelete = { viewModel.deleteComment(postId, comment) }
        )
    }
}

@Composable
private fun CommentRow(comment: PostComment, canDelete: Boolean, onDelete: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
            Avatar(comment.authorName)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(comment.authorName, fontWeight = FontWeight.Bold)
                Text(comment.text)
                Text(
                    formatDate(comment.createdAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (canDelete) {
                TextButton(onClick = onDelete) { Text("Delete") }
            }
        }
    }
}
