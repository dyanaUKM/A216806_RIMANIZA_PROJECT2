package com.example.a216806_rimaniza_project2

// Satu tempat untuk semua data class yang app ni guna.

// Satu task checklist yang USER tambah sendiri (bukan senarai tetap dalam kod).
// id = nombor unik, category = kumpulan yang user pilih.
data class ChecklistItem(
    val id: Int,
    val taskName: String,
    val category: String,
    val isCompleted: Boolean = false
)

// Semua yang Checklist screen perlukan, dah siap dikira dalam ViewModel.
data class ChecklistUiState(
    val groups: List<Pair<String, List<ChecklistItem>>> = emptyList(),
    val completedCount: Int = 0,
    val totalCount: Int = 0,
    val progress: Float = 0f,
    val summary: String = ""
)

// Simpan berat yang user masukkan dan masa dia save.
data class WeightRecord(val kilograms: Double, val recordedAt: Long)

// Simpan note, tarikh dan masa sekali.
data class NoteData(
    val note: String = "",
    val date: String = "",
    val time: String = ""
)

// Setiap artikel ada ID, kategori, tajuk, isi dan gambar.
data class PregnancyArticle(
    val id: String,
    val category: String,
    val title: String,
    val body: String,
    val imageRes: Int,
    val addedByAdmin: Boolean = false,  // true = admin upload (dari Room)
    val imageUri: String? = null        // gambar yang admin pilih
)

// =====================================================
// Tambahan: health log
// =====================================================

// Akaun user. Simpan dalam ViewModel je, takde Room / Firebase.
// Nama baby & due date pun simpan dalam akaun, so bila login balik dia ada lagi.
data class UserAccount(
    val name: String,
    val email: String,
    val password: String,
    val babyName: String = "",
    val dueDateMillis: Long? = null
)

// Ada dua jenis log je: appointment dengan simptom.
enum class LogType(val label: String) {
    Appointment("Appointment"),
    Symptom("Symptom")
}

// Satu rekod dalam "My Records". ownerEmail tu untuk tahu log ni siapa punya.
data class HealthLog(
    val id: Int,
    val ownerEmail: String,
    val type: LogType,
    val title: String,
    val dateMillis: Long,
    val place: String = "",
    val time: String = "",
    val symptoms: List<String> = emptyList(),
    val notes: String = "",
    val isDone: Boolean = false
)

// Satu pilihan simptom. Kalau isWarningSign = true, maksudnya kena call klinik cepat.
data class SymptomOption(
    val name: String,
    val isWarningSign: Boolean
)

// Error untuk setiap kotak dalam borang appointment. null = takde error.
data class AppointmentErrors(
    val title: String? = null,
    val place: String? = null,
    val date: String? = null,
    val time: String? = null
) {
    val isValid: Boolean
        get() = title == null && place == null && date == null && time == null
}

// Susunan senarai My Records.
enum class RecordSort(val label: String) {
    Newest("Newest"),
    Oldest("Oldest")
}

// Profile user yang admin tengok (dikira dalam ViewModel dari table users, health_logs, favorites).
data class AdminUserProfile(
    val name: String,
    val email: String,
    val babyName: String,
    val dueDateMillis: Long?,
    val recordCount: Int,
    val favoriteCount: Int
)

// Kad topik kat Home: nama topik + gambar artikel terbaru (kalau ada).
data class TopicCard(
    val name: String,
    val imageUri: String?
)

// =====================================================
// PROJECT 2
// =====================================================

// Satu hospital/klinik. Datang dari Web API (live) atau dari Room (yang user simpan).
data class Hospital(
    val osmId: Long,
    val name: String,
    val type: String,             // "Hospital" atau "Clinic"
    val phone: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceKm: Double? = null // null kalau belum tahu lokasi user
)

// Keadaan screen Nearby Hospitals (ikut codelab: sealed interface MarsUiState).
// Screen guna "when" untuk papar ikut keadaan: Idle / Loading / Success / Error.
sealed interface HospitalUiState {
    object Idle : HospitalUiState                                   // belum cari lagi
    data class Loading(val message: String) : HospitalUiState       // tengah cari lokasi / panggil API
    data class Success(
        val hospitals: List<Hospital>,
        val latitude: Double,
        val longitude: Double
    ) : HospitalUiState
    data class Error(val message: String) : HospitalUiState
}

// Satu post dalam Community (simpan dalam Firebase Firestore, semua user nampak).
data class CommunityPost(
    val id: String = "",
    val authorName: String,
    val authorEmail: String,
    val type: String,             // "Tip", "Question" atau "Hospital review"
    val text: String,
    val hospitalName: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val likedBy: List<String> = emptyList(),   // email semua user yang like post ni
    val commentCount: Int = 0
) {
    val likeCount: Int get() = likedBy.size
}

// Satu komen bawah post (subcollection "comments" dalam Firestore).
data class PostComment(
    val id: String = "",
    val authorName: String,
    val authorEmail: String,
    val text: String,
    val createdAt: Long = System.currentTimeMillis()
)

// Satu gambar dalam Bump Diary (sensor camera).
data class BumpPhoto(
    val id: Int,
    val week: Int,
    val photoPath: String,
    val note: String,
    val takenAt: Long
)

// Satu rekod Fall Detection (sensor accelerometer).
data class FallEvent(
    val id: Int,
    val response: String,   // "I'm OK" / "Needed help" / "No response"
    val happenedAt: Long
)
