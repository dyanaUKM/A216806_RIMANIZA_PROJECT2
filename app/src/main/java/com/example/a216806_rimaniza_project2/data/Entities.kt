package com.example.a216806_rimaniza_project2.data

// ENTITY = satu table dalam database Room.
// Setiap data class kat bawah ni = satu table, setiap objek = satu baris (row).
// Semua table ada ownerEmail supaya data setiap akaun asing-asing.

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.a216806_rimaniza_project2.ChecklistItem
import com.example.a216806_rimaniza_project2.HealthLog
import com.example.a216806_rimaniza_project2.LogType
import com.example.a216806_rimaniza_project2.PregnancyArticle
import com.example.a216806_rimaniza_project2.R
import com.example.a216806_rimaniza_project2.formatDate   // function sedia ada dalam HealthData.kt

// =====================================================
// PROJECT 2: NILAI TEKS UNTUK DATABASE (bukan 0/1)
// Dr minta data dalam Room senang dibaca, bukan binary.
// Contoh: table symptoms tunjuk "Warning sign" / "Common", bukan 1 / 0.
// Cuma isAdmin kekal Boolean (1 = admin, 0 = user biasa), Dr dah terima.
// =====================================================
object DbValues {
    // users.pregnancy
    const val FIRST_BABY = "First baby"
    const val NOT_FIRST_BABY = "Not first baby"

    // users.reminders
    const val REMINDER_ON = "On"
    const val REMINDER_OFF = "Off"

    // health_logs.status
    const val UPCOMING = "Upcoming"     // appointment belum pergi
    const val ATTENDED = "Attended"     // appointment dah pergi
    const val RECORDED = "Recorded"     // log simptom (Health Check)

    // checklist_items.status
    const val PENDING = "Pending"
    const val DONE = "Done"

    // symptoms.severity
    const val COMMON = "Common"
    const val WARNING_SIGN = "Warning sign"

    // users.fallDetection
    const val FALL_ON = "On"
    const val FALL_OFF = "Off"

    // fall_events.response (apa jadi lepas app tanya "Are you okay?")
    const val FALL_OK = "I'm OK"
    const val FALL_CALLED_NOW = "Asked to call contact"
    const val FALL_CALLED = "No response - called contact"
    const val FALL_NO_CONTACT = "No response - no contact set"
}

// ---------- 1. Akaun user + profile ----------
// Email jadi primary key sebab satu email = satu akaun.
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey
    val email: String,
    val name: String,
    val password: String,
    val babyName: String = "",
    val babyGender: String = "I do not know yet",
    // null = user belum set due date sendiri
    val dueDateMillis: Long? = null,
    val pregnancy: String = DbValues.FIRST_BABY,   // "First baby" / "Not first baby"
    val reminders: String = DbValues.REMINDER_OFF, // "On" / "Off"
    val fallDetection: String = DbValues.FALL_ON,  // PROJECT 2: "On" / "Off"
    val emergencyName: String = "",               // PROJECT 2: contoh "Ahmad (husband)"
    val emergencyPhone: String = "",              // PROJECT 2: nombor yang app call bila ibu tak jawab
    val isAdmin: Boolean = false   // 1 = admin, 0 = user biasa (satu-satunya Boolean)
)

// ---------- 2. Health log (appointment & simptom) ----------
// id auto: Room bagi nombor sendiri (1, 2, 3...) bila insert.
@Entity(tableName = "health_logs")
data class HealthLogEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val ownerEmail: String,
    val type: String,          // "Appointment" atau "Symptom"
    val title: String,
    val dateMillis: Long,
    val dateText: String = formatDate(dateMillis),   // auto isi tarikh boleh baca, contoh "25 Dec 2026"
    val place: String = "",
    val time: String = "",
    val symptoms: String = "", // simptom disambung guna "|" sebab Room tak simpan List terus
    val notes: String = "",
    val status: String = DbValues.UPCOMING   // "Upcoming" / "Attended" / "Recorded"
)

// ---------- 3. Checklist ----------
// Task yang USER tambah sendiri. id auto, category = kumpulan yang user pilih.
@Entity(tableName = "checklist_items")
data class ChecklistEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val ownerEmail: String,
    val taskName: String,
    val category: String,
    val status: String = DbValues.PENDING    // "Pending" / "Done"
)

// ---------- 4. Favorites ----------
@Entity(tableName = "favorites", primaryKeys = ["ownerEmail", "articleId"])
data class FavoriteEntity(
    val ownerEmail: String,
    val articleId: String,
    val savedAt: Long = System.currentTimeMillis()
)

// ---------- 5. Personal note / journal ----------
@Entity(tableName = "journal_entries")
data class JournalEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val ownerEmail: String,
    val note: String,
    val date: String,
    val time: String,
    val createdAt: Long = System.currentTimeMillis()
)

// ---------- 6. Berat ----------
@Entity(tableName = "weights")
data class WeightEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val ownerEmail: String,
    val kilograms: Double,
    val recordedAt: Long = System.currentTimeMillis()
)

// ---------- 8. Artikel admin ----------
// Semua artikel yang ADMIN upload disimpan dalam table ni.
@Entity(tableName = "articles")
data class ArticleEntity(
    @PrimaryKey
    val id: String,              // contoh "admin_1700000000000"
    val category: String,
    val title: String,
    val body: String,
    val imageUri: String? = null, // gambar yang admin pilih (disalin ke storage app)
    val createdAt: Long = System.currentTimeMillis()
)

// ---------- 9. Simptom (admin urus) ----------
// Senarai simptom untuk Health Check. severity "Warning sign" -> tanda bahaya.
@Entity(tableName = "symptoms")
data class SymptomEntity(
    @PrimaryKey
    val name: String,
    val severity: String = DbValues.COMMON   // "Common" / "Warning sign"
)

// Senang guna dalam kod: symptom.isWarningSign (bukan kolum database, cuma semakan teks).
val SymptomEntity.isWarningSign: Boolean get() = severity == DbValues.WARNING_SIGN

// ---------- 10. Topik artikel (admin urus) ----------
// Topik ni jadi kad kat Home & pilihan kategori masa upload artikel.
@Entity(tableName = "topics")
data class TopicEntity(
    @PrimaryKey
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

// ---------- 11. Kategori checklist (admin urus) ----------
// Kategori yang user pilih masa tambah task checklist (contoh "Daily care").
@Entity(tableName = "checklist_categories")
data class ChecklistCategoryEntity(
    @PrimaryKey
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

// ---------- 12. PROJECT 2: Hospital yang user simpan ----------
// Data peribadi, simpan dalam phone. Sebab tu boleh buka walaupun takde internet (offline).
// Primary key gabungan: seorang user simpan satu hospital sekali je.
@Entity(tableName = "saved_hospitals", primaryKeys = ["ownerEmail", "osmId"])
data class SavedHospitalEntity(
    val ownerEmail: String,
    val osmId: Long,          // ID tempat tu dalam OpenStreetMap
    val name: String,
    val type: String,         // "Hospital" atau "Clinic"
    val phone: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val savedAt: Long = System.currentTimeMillis()
)

// ---------- 13. PROJECT 2: Post Community yang user SAVE (bookmark) ----------
// Save = peribadi, jadi simpan dalam Room (bukan Firestore). Boleh baca walaupun takde internet.
@Entity(tableName = "saved_posts", primaryKeys = ["ownerEmail", "postId"])
data class SavedPostEntity(
    val ownerEmail: String,
    val postId: String,        // ID document dalam Firestore
    val authorName: String,
    val type: String,
    val text: String,
    val hospitalName: String,
    val createdAt: Long,
    val savedAt: Long = System.currentTimeMillis()
)

// ---------- 14. PROJECT 2: Bump Diary (sensor CAMERA) ----------
// Gambar perut setiap minggu. Gambar sebenar disimpan sebagai fail dalam folder app,
// Room simpan ALAMAT fail tu + minggu kehamilan + nota.
@Entity(tableName = "bump_photos")
data class BumpPhotoEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val ownerEmail: String,
    val week: Int,              // minggu kehamilan masa gambar diambil
    val photoPath: String,      // contoh "file:///data/.../bump/bump_1700000000.jpg"
    val note: String = "",
    val takenAt: Long = System.currentTimeMillis()
)

// ---------- 15. PROJECT 2: Fall Detection (sensor ACCELEROMETER) ----------
// Setiap kali app kesan ibu jatuh, simpan rekod + apa ibu jawab.
@Entity(tableName = "fall_events")
data class FallEventEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val ownerEmail: String,
    val response: String,       // contoh "I'm OK" / "No response - called contact"
    val happenedAt: Long = System.currentTimeMillis()
)

// ---------- 7. Session ----------
// Simpan siapa yang tengah login. Satu baris je (id = 0).
// Sebab ni, buka balik app terus masuk akaun tadi (tak payah login lagi).
@Entity(tableName = "session")
data class SessionEntity(
    @PrimaryKey
    val id: Int = 0,
    val email: String
)

// =====================================================
// Tukar Entity (untuk database) <-> HealthLog (untuk UI)
// =====================================================

fun HealthLogEntity.toHealthLog(): HealthLog = HealthLog(
    id = id,
    ownerEmail = ownerEmail,
    type = LogType.valueOf(type),
    title = title,
    dateMillis = dateMillis,
    place = place,
    time = time,
    symptoms = if (symptoms.isBlank()) emptyList() else symptoms.split("|"),
    notes = notes,
    isDone = status == DbValues.ATTENDED
)

fun HealthLog.toEntity(): HealthLogEntity = HealthLogEntity(
    id = id,
    ownerEmail = ownerEmail,
    type = type.name,
    title = title,
    dateMillis = dateMillis,
    place = place,
    time = time,
    symptoms = symptoms.joinToString("|"),
    notes = notes,
    // Simpan teks yang senang dibaca dalam database.
    status = when {
        type == LogType.Symptom -> DbValues.RECORDED
        isDone -> DbValues.ATTENDED
        else -> DbValues.UPCOMING
    }
)

fun ChecklistEntity.toChecklistItem(): ChecklistItem = ChecklistItem(
    id = id,
    taskName = taskName,
    category = category,
    isCompleted = status == DbValues.DONE
)

// Artikel dari Room -> PregnancyArticle untuk UI.
fun ArticleEntity.toArticle(): PregnancyArticle = PregnancyArticle(
    id = id,
    category = category,
    title = title,
    body = body,
    imageRes = R.drawable.article_tips,   // gambar ganti kalau admin tak upload gambar
    addedByAdmin = true,
    imageUri = imageUri
)