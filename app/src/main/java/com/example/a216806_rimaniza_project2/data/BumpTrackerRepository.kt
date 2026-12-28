package com.example.a216806_rimaniza_project2.data

import kotlinx.coroutines.flow.Flow

// REPOSITORY = orang tengah antara ViewModel dengan DAO.
// ViewModel tak kenal Room langsung, dia panggil function kat sini je.
interface BumpTrackerRepository {

    // Akaun
    fun getUserStream(email: String): Flow<UserEntity?>
    suspend fun getUser(email: String): UserEntity?
    suspend fun insertUser(user: UserEntity): Long
    suspend fun updateUser(user: UserEntity)

    // Session (siapa login)
    suspend fun getSession(): SessionEntity?
    suspend fun saveSession(email: String)
    suspend fun clearSession()

    // Health log
    fun getLogsStream(email: String): Flow<List<HealthLogEntity>>
    suspend fun insertLog(log: HealthLogEntity)
    suspend fun updateLog(log: HealthLogEntity)
    suspend fun deleteLog(id: Int)

    // Checklist
    fun getChecklistStream(email: String): Flow<List<ChecklistEntity>>
    suspend fun insertChecklistItem(item: ChecklistEntity)
    suspend fun updateChecklistItem(item: ChecklistEntity)
    suspend fun deleteChecklistItem(id: Int)
    suspend fun resetChecklist(email: String)
    suspend fun countTasksInCategory(category: String): Int

    // Kategori checklist (admin urus)
    fun getChecklistCategoriesStream(): Flow<List<ChecklistCategoryEntity>>
    suspend fun insertChecklistCategory(category: ChecklistCategoryEntity): Long
    suspend fun deleteChecklistCategory(name: String)

    // Favorites
    fun getFavoritesStream(email: String): Flow<List<FavoriteEntity>>
    suspend fun addFavorite(email: String, articleId: String)
    suspend fun removeFavorite(email: String, articleId: String)

    // Journal
    fun getJournalStream(email: String): Flow<List<JournalEntity>>
    suspend fun insertJournal(entry: JournalEntity)

    // Berat
    fun getWeightsStream(email: String): Flow<List<WeightEntity>>
    suspend fun insertWeight(weight: WeightEntity)

    // Admin: artikel, semua user, semua favorite, semua log
    fun getArticlesStream(): Flow<List<ArticleEntity>>
    suspend fun insertArticle(article: ArticleEntity)
    suspend fun deleteArticle(id: String)
    fun getAllUsersStream(): Flow<List<UserEntity>>
    fun getAllFavoritesStream(): Flow<List<FavoriteEntity>>
    fun getAllLogsStream(): Flow<List<HealthLogEntity>>

    // Simptom & topik (admin urus)
    fun getSymptomsStream(): Flow<List<SymptomEntity>>
    suspend fun insertSymptom(symptom: SymptomEntity): Long
    suspend fun deleteSymptom(name: String)
    fun getTopicsStream(): Flow<List<TopicEntity>>
    suspend fun insertTopic(topic: TopicEntity): Long
    suspend fun deleteTopic(name: String)

    // PROJECT 2: hospital yang user simpan
    fun getSavedHospitalsStream(email: String): Flow<List<SavedHospitalEntity>>
    suspend fun saveHospital(hospital: SavedHospitalEntity): Long
    suspend fun deleteSavedHospital(email: String, osmId: Long)

    // PROJECT 2: post Community yang user save
    fun getSavedPostsStream(email: String): Flow<List<SavedPostEntity>>
    suspend fun savePost(post: SavedPostEntity): Long
    suspend fun deleteSavedPost(email: String, postId: String)

    // PROJECT 2: Bump Diary (camera)
    fun getBumpPhotosStream(email: String): Flow<List<BumpPhotoEntity>>
    suspend fun insertBumpPhoto(photo: BumpPhotoEntity): Long
    suspend fun deleteBumpPhoto(id: Int)

    // PROJECT 2: Fall Detection (accelerometer)
    fun getFallEventsStream(email: String): Flow<List<FallEventEntity>>
    suspend fun insertFallEvent(event: FallEventEntity): Long
}

// "Offline" sebab semua data simpan dalam phone (Room), sama macam codelab Inventory.
class OfflineBumpTrackerRepository(
    private val userDao: UserDao,
    private val healthLogDao: HealthLogDao,
    private val checklistDao: ChecklistDao,
    private val favoriteDao: FavoriteDao,
    private val journalDao: JournalDao,
    private val weightDao: WeightDao,
    private val sessionDao: SessionDao,
    private val articleDao: ArticleDao,
    private val symptomDao: SymptomDao,
    private val topicDao: TopicDao,
    private val checklistCategoryDao: ChecklistCategoryDao,
    private val savedHospitalDao: SavedHospitalDao,
    private val savedPostDao: SavedPostDao,
    private val bumpPhotoDao: BumpPhotoDao,
    private val fallEventDao: FallEventDao
) : BumpTrackerRepository {

    override fun getUserStream(email: String): Flow<UserEntity?> = userDao.getUserStream(email)
    override suspend fun getUser(email: String): UserEntity? = userDao.getUser(email)
    override suspend fun insertUser(user: UserEntity): Long = userDao.insert(user)
    override suspend fun updateUser(user: UserEntity) { userDao.update(user) }

    override suspend fun getSession(): SessionEntity? = sessionDao.get()
    override suspend fun saveSession(email: String) { sessionDao.save(SessionEntity(email = email)) }
    override suspend fun clearSession() { sessionDao.clear() }

    override fun getLogsStream(email: String): Flow<List<HealthLogEntity>> = healthLogDao.getAllFor(email)
    override suspend fun insertLog(log: HealthLogEntity) { healthLogDao.insert(log) }
    override suspend fun updateLog(log: HealthLogEntity) { healthLogDao.update(log) }
    override suspend fun deleteLog(id: Int) { healthLogDao.deleteById(id) }

    override fun getChecklistStream(email: String): Flow<List<ChecklistEntity>> = checklistDao.getAllFor(email)
    override suspend fun insertChecklistItem(item: ChecklistEntity) { checklistDao.insert(item) }
    override suspend fun updateChecklistItem(item: ChecklistEntity) { checklistDao.update(item) }
    override suspend fun deleteChecklistItem(id: Int) { checklistDao.deleteById(id) }
    override suspend fun resetChecklist(email: String) { checklistDao.resetFor(email) }
    override suspend fun countTasksInCategory(category: String): Int = checklistDao.countInCategory(category)

    override fun getChecklistCategoriesStream(): Flow<List<ChecklistCategoryEntity>> = checklistCategoryDao.getAll()
    override suspend fun insertChecklistCategory(category: ChecklistCategoryEntity): Long = checklistCategoryDao.insert(category)
    override suspend fun deleteChecklistCategory(name: String) { checklistCategoryDao.delete(name) }

    override fun getFavoritesStream(email: String): Flow<List<FavoriteEntity>> = favoriteDao.getAllFor(email)
    override suspend fun addFavorite(email: String, articleId: String) {
        favoriteDao.insert(FavoriteEntity(ownerEmail = email, articleId = articleId))
    }
    override suspend fun removeFavorite(email: String, articleId: String) { favoriteDao.delete(email, articleId) }

    override fun getJournalStream(email: String): Flow<List<JournalEntity>> = journalDao.getAllFor(email)
    override suspend fun insertJournal(entry: JournalEntity) { journalDao.insert(entry) }

    override fun getWeightsStream(email: String): Flow<List<WeightEntity>> = weightDao.getAllFor(email)
    override suspend fun insertWeight(weight: WeightEntity) { weightDao.insert(weight) }

    override fun getArticlesStream(): Flow<List<ArticleEntity>> = articleDao.getAll()
    override suspend fun insertArticle(article: ArticleEntity) { articleDao.insert(article) }
    // Padam artikel + favorite yang berkaitan.
    override suspend fun deleteArticle(id: String) {
        articleDao.deleteById(id)
        favoriteDao.deleteByArticle(id)
    }
    override fun getAllUsersStream(): Flow<List<UserEntity>> = userDao.getAll()
    override fun getAllFavoritesStream(): Flow<List<FavoriteEntity>> = favoriteDao.getAll()
    override fun getAllLogsStream(): Flow<List<HealthLogEntity>> = healthLogDao.getAll()

    override fun getSymptomsStream(): Flow<List<SymptomEntity>> = symptomDao.getAll()
    override suspend fun insertSymptom(symptom: SymptomEntity): Long = symptomDao.insert(symptom)
    override suspend fun deleteSymptom(name: String) { symptomDao.delete(name) }
    override fun getTopicsStream(): Flow<List<TopicEntity>> = topicDao.getAll()
    override suspend fun insertTopic(topic: TopicEntity): Long = topicDao.insert(topic)
    override suspend fun deleteTopic(name: String) { topicDao.delete(name) }

    override fun getSavedHospitalsStream(email: String): Flow<List<SavedHospitalEntity>> =
        savedHospitalDao.getAllFor(email)
    override suspend fun saveHospital(hospital: SavedHospitalEntity): Long = savedHospitalDao.insert(hospital)
    override suspend fun deleteSavedHospital(email: String, osmId: Long) { savedHospitalDao.delete(email, osmId) }

    override fun getSavedPostsStream(email: String): Flow<List<SavedPostEntity>> = savedPostDao.getAllFor(email)
    override suspend fun savePost(post: SavedPostEntity): Long = savedPostDao.insert(post)
    override suspend fun deleteSavedPost(email: String, postId: String) { savedPostDao.delete(email, postId) }

    override fun getBumpPhotosStream(email: String): Flow<List<BumpPhotoEntity>> = bumpPhotoDao.getAllFor(email)
    override suspend fun insertBumpPhoto(photo: BumpPhotoEntity): Long = bumpPhotoDao.insert(photo)
    override suspend fun deleteBumpPhoto(id: Int) { bumpPhotoDao.delete(id) }

    override fun getFallEventsStream(email: String): Flow<List<FallEventEntity>> = fallEventDao.getAllFor(email)
    override suspend fun insertFallEvent(event: FallEventEntity): Long = fallEventDao.insert(event)
}
