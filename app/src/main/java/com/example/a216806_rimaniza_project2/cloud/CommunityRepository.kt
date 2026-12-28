package com.example.a216806_rimaniza_project2.cloud

// PROJECT 2: CLOUD (Firebase Firestore) - Community macam social media
// Data COMMUNITY dikongsi dengan SEMUA user, jadi simpan kat cloud, bukan dalam phone.
//   Room      = data peribadi (appointment, hospital simpan, post yang di-save) -> dalam phone
//   Firestore = data awam (post, like, komen dari semua ibu)                   -> server Google
//
// Struktur dalam Firestore:
//   community_posts (collection)
//     └─ {postId} (document)
//          authorName, authorEmail, type, text, hospitalName, createdAt,
//          likedBy: ["a@gmail.com", "b@gmail.com"],   <- senarai email yang like
//          commentCount: 3
//          └─ comments (subcollection)
//               └─ {commentId} { authorName, authorEmail, text, createdAt }

import com.example.a216806_rimaniza_project2.CommunityPost
import com.example.a216806_rimaniza_project2.PostComment
import com.example.a216806_rimaniza_project2.data.awaitResult
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

interface CommunityRepository {
    val isAvailable: Boolean
    fun getPostsStream(): Flow<List<CommunityPost>>
    fun getCommentsStream(postId: String): Flow<List<PostComment>>
    suspend fun addPost(post: CommunityPost)
    suspend fun deletePost(postId: String)
    suspend fun setLike(postId: String, email: String, liked: Boolean)
    suspend fun addComment(postId: String, comment: PostComment)
    suspend fun deleteComment(postId: String, commentId: String)
}

private const val POSTS = "community_posts"
private const val COMMENTS = "comments"

class FirestoreCommunityRepository(
    private val firestore: FirebaseFirestore?   // null = Firebase belum setup
) : CommunityRepository {

    override val isAvailable: Boolean get() = firestore != null

    private fun requireDb(): FirebaseFirestore =
        firestore ?: throw IllegalStateException("Firebase is not set up yet.")

    // ---------- BACA POST (real-time) ----------
    // addSnapshotListener dipanggil SETIAP KALI data kat cloud berubah
    // (post baru, orang like, orang komen). callbackFlow tukar callback tu jadi Flow.
    override fun getPostsStream(): Flow<List<CommunityPost>> = callbackFlow {
        val db = firestore
        if (db == null) {
            close(IllegalStateException("Firebase is not set up yet."))
            return@callbackFlow
        }
        val registration = db.collection(POSTS)
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .limit(50)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents.orEmpty().map { it.toPost() })
            }
        // Bila screen tak dengar lagi, buang listener (jimat data & bateri).
        awaitClose { registration.remove() }
    }

    // ---------- BACA KOMEN satu post (real-time) ----------
    override fun getCommentsStream(postId: String): Flow<List<PostComment>> = callbackFlow {
        val db = firestore
        if (db == null) {
            close(IllegalStateException("Firebase is not set up yet."))
            return@callbackFlow
        }
        val registration = db.collection(POSTS).document(postId).collection(COMMENTS)
            .orderBy("createdAt", Query.Direction.ASCENDING)   // komen lama dulu, macam IG/FB
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val comments = snapshot?.documents.orEmpty().map { doc ->
                    PostComment(
                        id = doc.id,
                        authorName = doc.getString("authorName").orEmpty(),
                        authorEmail = doc.getString("authorEmail").orEmpty(),
                        text = doc.getString("text").orEmpty(),
                        createdAt = doc.getLong("createdAt") ?: 0L
                    )
                }
                trySend(comments)
            }
        awaitClose { registration.remove() }
    }

    // ---------- TAMBAH POST ----------
    override suspend fun addPost(post: CommunityPost) {
        val data = hashMapOf(
            "authorName" to post.authorName,
            "authorEmail" to post.authorEmail,
            "type" to post.type,
            "text" to post.text,
            "hospitalName" to post.hospitalName,
            "createdAt" to post.createdAt,
            "likedBy" to emptyList<String>(),
            "commentCount" to 0
        )
        requireDb().collection(POSTS).add(data).awaitResult()   // Firestore bagi ID sendiri
    }

    override suspend fun deletePost(postId: String) {
        requireDb().collection(POSTS).document(postId).delete().awaitResult()
    }

    // ---------- LIKE / UNLIKE ----------
    // arrayUnion  = tambah email dalam senarai likedBy (kalau belum ada)
    // arrayRemove = buang email dari senarai likedBy
    // Seorang user cuma boleh like sekali, sebab email tak boleh ada dua kali dalam array.
    override suspend fun setLike(postId: String, email: String, liked: Boolean) {
        val change = if (liked) FieldValue.arrayUnion(email) else FieldValue.arrayRemove(email)
        requireDb().collection(POSTS).document(postId).update("likedBy", change).awaitResult()
    }

    // ---------- KOMEN ----------
    // Batch: dua perubahan berlaku SERENTAK (dua-dua jadi atau dua-dua gagal):
    //   1) tambah document komen   2) commentCount + 1
    override suspend fun addComment(postId: String, comment: PostComment) {
        val db = requireDb()
        val postRef = db.collection(POSTS).document(postId)
        val commentRef = postRef.collection(COMMENTS).document()   // ID baru
        val data = hashMapOf(
            "authorName" to comment.authorName,
            "authorEmail" to comment.authorEmail,
            "text" to comment.text,
            "createdAt" to comment.createdAt
        )
        db.runBatch { batch ->
            batch.set(commentRef, data)
            batch.update(postRef, "commentCount", FieldValue.increment(1))
        }.awaitResult()
    }

    override suspend fun deleteComment(postId: String, commentId: String) {
        val db = requireDb()
        val postRef = db.collection(POSTS).document(postId)
        db.runBatch { batch ->
            batch.delete(postRef.collection(COMMENTS).document(commentId))
            batch.update(postRef, "commentCount", FieldValue.increment(-1))
        }.awaitResult()
    }
}

// Tukar document Firestore jadi CommunityPost.
// Post lama yang takde likedBy / commentCount dapat nilai default (kosong / 0).
private fun DocumentSnapshot.toPost(): CommunityPost = CommunityPost(
    id = id,
    authorName = getString("authorName").orEmpty(),
    authorEmail = getString("authorEmail").orEmpty(),
    type = getString("type") ?: "Tip",
    text = getString("text").orEmpty(),
    hospitalName = getString("hospitalName").orEmpty(),
    createdAt = getLong("createdAt") ?: 0L,
    likedBy = (get("likedBy") as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
    commentCount = getLong("commentCount")?.toInt() ?: 0
)
