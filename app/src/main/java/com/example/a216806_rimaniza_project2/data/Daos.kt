package com.example.a216806_rimaniza_project2.data

// DAO (Data Access Object) = senarai benda yang boleh buat kat table.
// Kita tulis interface je, Room yang generate kod SQL sebenar masa compile (guna KSP).
//
// suspend fun  = jalan dalam coroutine, tak block UI.
// Flow<...>    = bila data dalam table berubah, Flow hantar data baru sendiri.
// insert return Long (ID baris baru, atau -1 kalau IGNORE). update/delete return Int (berapa baris kena).

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    // IGNORE: kalau email dah wujud, tak masuk dan return -1.
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(user: UserEntity): Long

    @Update
    suspend fun update(user: UserEntity): Int

    @Query("SELECT * FROM users ORDER BY name")
    fun getAll(): Flow<List<UserEntity>>

    // Untuk login: cari sekali je.
    @Query("SELECT * FROM users WHERE email = :email")
    suspend fun getUser(email: String): UserEntity?

    // Untuk UI: dengar perubahan akaun yang tengah login.
    @Query("SELECT * FROM users WHERE email = :email")
    fun getUserStream(email: String): Flow<UserEntity?>
}

@Dao
interface HealthLogDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(log: HealthLogEntity): Long

    @Update
    suspend fun update(log: HealthLogEntity): Int

    @Query("DELETE FROM health_logs WHERE id = :id")
    suspend fun deleteById(id: Int): Int

    @Query("SELECT * FROM health_logs ORDER BY dateMillis DESC")
    fun getAll(): Flow<List<HealthLogEntity>>

    // Log user ni je, yang terbaru kat atas.
    @Query("SELECT * FROM health_logs WHERE ownerEmail = :email ORDER BY dateMillis DESC")
    fun getAllFor(email: String): Flow<List<HealthLogEntity>>
}

@Dao
interface ChecklistDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(item: ChecklistEntity): Long

    @Update
    suspend fun update(item: ChecklistEntity): Int

    @Query("DELETE FROM checklist_items WHERE id = :id")
    suspend fun deleteById(id: Int): Int

    @Query("SELECT * FROM checklist_items WHERE ownerEmail = :email ORDER BY id")
    fun getAllFor(email: String): Flow<List<ChecklistEntity>>

    // Berapa task (semua user) guna kategori ni. Untuk elak padam kategori yang masih dipakai.
    @Query("SELECT COUNT(*) FROM checklist_items WHERE category = :category")
    suspend fun countInCategory(category: String): Int

    // Butang Reset: semua task user ni jadi belum siap.
    @Query("UPDATE checklist_items SET status = 'Pending' WHERE ownerEmail = :email")
    suspend fun resetFor(email: String): Int
}

@Dao
interface FavoriteDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(favorite: FavoriteEntity): Long

    @Query("DELETE FROM favorites WHERE ownerEmail = :email AND articleId = :articleId")
    suspend fun delete(email: String, articleId: String): Int

    @Query("SELECT * FROM favorites ORDER BY savedAt DESC")
    fun getAll(): Flow<List<FavoriteEntity>>

    // Bila admin padam artikel, buang semua favorite artikel tu.
    @Query("DELETE FROM favorites WHERE articleId = :articleId")
    suspend fun deleteByArticle(articleId: String): Int

    @Query("SELECT * FROM favorites WHERE ownerEmail = :email ORDER BY savedAt DESC")
    fun getAllFor(email: String): Flow<List<FavoriteEntity>>
}

@Dao
interface JournalDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(entry: JournalEntity): Long

    @Query("SELECT * FROM journal_entries ORDER BY createdAt DESC")
    fun getAll(): Flow<List<JournalEntity>>

    @Query("SELECT * FROM journal_entries WHERE ownerEmail = :email ORDER BY createdAt DESC")
    fun getAllFor(email: String): Flow<List<JournalEntity>>
}

@Dao
interface WeightDao {
    @Insert
    suspend fun insert(weight: WeightEntity): Long

    // Lama ke baru, supaya first = berat pertama, last = terkini.
    @Query("SELECT * FROM weights WHERE ownerEmail = :email ORDER BY recordedAt")
    fun getAllFor(email: String): Flow<List<WeightEntity>>
}

@Dao
interface SessionDao {
    // REPLACE: login akaun lain, baris lama diganti.
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun save(session: SessionEntity): Long

    @Query("SELECT * FROM session WHERE id = 0")
    suspend fun get(): SessionEntity?

    @Query("DELETE FROM session")
    suspend fun clear(): Int
}

@Dao
interface ArticleDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(article: ArticleEntity): Long

    @Query("DELETE FROM articles WHERE id = :id")
    suspend fun deleteById(id: String): Int

    @Query("SELECT * FROM articles ORDER BY createdAt DESC")
    fun getAll(): Flow<List<ArticleEntity>>
}

@Dao
interface SymptomDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(symptom: SymptomEntity): Long

    @Query("DELETE FROM symptoms WHERE name = :name")
    suspend fun delete(name: String): Int

    @Query("SELECT * FROM symptoms ORDER BY severity, name")
    fun getAll(): Flow<List<SymptomEntity>>
}

@Dao
interface TopicDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(topic: TopicEntity): Long

    @Query("DELETE FROM topics WHERE name = :name")
    suspend fun delete(name: String): Int

    @Query("SELECT * FROM topics ORDER BY createdAt")
    fun getAll(): Flow<List<TopicEntity>>
}

@Dao
interface ChecklistCategoryDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(category: ChecklistCategoryEntity): Long

    @Query("DELETE FROM checklist_categories WHERE name = :name")
    suspend fun delete(name: String): Int

    @Query("SELECT * FROM checklist_categories ORDER BY createdAt")
    fun getAll(): Flow<List<ChecklistCategoryEntity>>
}

// PROJECT 2: hospital yang user simpan (offline).
@Dao
interface SavedHospitalDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(hospital: SavedHospitalEntity): Long

    @Query("DELETE FROM saved_hospitals WHERE ownerEmail = :email AND osmId = :osmId")
    suspend fun delete(email: String, osmId: Long): Int

    @Query("SELECT * FROM saved_hospitals WHERE ownerEmail = :email ORDER BY savedAt DESC")
    fun getAllFor(email: String): Flow<List<SavedHospitalEntity>>
}

// PROJECT 2: post Community yang user save (bookmark).
@Dao
interface SavedPostDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(post: SavedPostEntity): Long

    @Query("DELETE FROM saved_posts WHERE ownerEmail = :email AND postId = :postId")
    suspend fun delete(email: String, postId: String): Int

    @Query("SELECT * FROM saved_posts WHERE ownerEmail = :email ORDER BY savedAt DESC")
    fun getAllFor(email: String): Flow<List<SavedPostEntity>>
}

// PROJECT 2: Bump Diary (gambar perut setiap minggu).
@Dao
interface BumpPhotoDao {
    @Insert
    suspend fun insert(photo: BumpPhotoEntity): Long

    @Query("DELETE FROM bump_photos WHERE id = :id")
    suspend fun delete(id: Int): Int

    @Query("SELECT * FROM bump_photos WHERE ownerEmail = :email ORDER BY week DESC, takenAt DESC")
    fun getAllFor(email: String): Flow<List<BumpPhotoEntity>>
}

// PROJECT 2: rekod Fall Detection.
@Dao
interface FallEventDao {
    @Insert
    suspend fun insert(event: FallEventEntity): Long

    @Query("SELECT * FROM fall_events WHERE ownerEmail = :email ORDER BY happenedAt DESC")
    fun getAllFor(email: String): Flow<List<FallEventEntity>>
}
