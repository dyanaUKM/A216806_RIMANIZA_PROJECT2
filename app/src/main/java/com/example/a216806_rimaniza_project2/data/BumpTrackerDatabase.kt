package com.example.a216806_rimaniza_project2.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase

// ROOM DATABASE = pintu masuk utama ke database SQLite.
// entities = senarai table (15 table). version naik supaya database dicipta semula & admin di-seed.
@Database(
    entities = [
        UserEntity::class,
        HealthLogEntity::class,
        ChecklistEntity::class,
        FavoriteEntity::class,
        JournalEntity::class,
        WeightEntity::class,
        SessionEntity::class,
        ArticleEntity::class,
        SymptomEntity::class,
        TopicEntity::class,
        ChecklistCategoryEntity::class,
        SavedHospitalEntity::class,     // PROJECT 2
        SavedPostEntity::class,         // PROJECT 2: bookmark post Community
        BumpPhotoEntity::class,         // PROJECT 2: Bump Diary (camera)
        FallEventEntity::class          // PROJECT 2: Fall Detection (accelerometer)
    ],
    version = 14,   // 14: tambah kolum dateText dalam health_logs
    exportSchema = false
)
abstract class BumpTrackerDatabase : RoomDatabase() {

    // Database "include" semua DAO. Room yang buat implementation.
    abstract fun userDao(): UserDao
    abstract fun healthLogDao(): HealthLogDao
    abstract fun checklistDao(): ChecklistDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun journalDao(): JournalDao
    abstract fun weightDao(): WeightDao
    abstract fun sessionDao(): SessionDao
    abstract fun articleDao(): ArticleDao
    abstract fun symptomDao(): SymptomDao
    abstract fun topicDao(): TopicDao
    abstract fun checklistCategoryDao(): ChecklistCategoryDao
    abstract fun savedHospitalDao(): SavedHospitalDao   // PROJECT 2
    abstract fun savedPostDao(): SavedPostDao           // PROJECT 2
    abstract fun bumpPhotoDao(): BumpPhotoDao           // PROJECT 2
    abstract fun fallEventDao(): FallEventDao           // PROJECT 2

    companion object {
        // Callback ni jalan SEKALI je, masa Room cipta database buat kali pertama
        // (lepas install, atau lepas database dibuang & dicipta semula).
        // Admin tak perlu register. Masa login, app semak email, password & isAdmin dalam table users.
        private fun seedAdmin(db: SupportSQLiteDatabase) {
            db.execSQL(
                "INSERT OR IGNORE INTO users " +
                        "(email, name, password, babyName, babyGender, dueDateMillis, pregnancy, reminders, fallDetection, emergencyName, emergencyPhone, isAdmin) " +
                        "VALUES ('admin@bump.com', 'Admin', 'admin123', '', 'I do not know yet', NULL, 'First baby', 'Off', 'Off', '', '', 1)"
            )
        }

        private val seedAdminCallback = object : RoomDatabase.Callback() {
            // Install baru / lepas uninstall: database dicipta kali pertama.
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                seedAdmin(db)
            }

            // Version naik (contoh 13 -> 14): Room buang semua table & buat baru.
            // onCreate TAK jalan dalam kes ni, jadi seed admin kat sini juga.
            override fun onDestructiveMigration(db: SupportSQLiteDatabase) {
                super.onDestructiveMigration(db)
                seedAdmin(db)
            }
        }

        // @Volatile: semua thread nampak nilai Instance yang terkini.
        @Volatile
        private var Instance: BumpTrackerDatabase? = null

        // SINGLETON: satu database je untuk seluruh app.
        // Dah ada? guna yang sama. Belum ada? buat dalam synchronized
        // supaya dua thread tak buat dua database serentak.
        fun getDatabase(context: Context): BumpTrackerDatabase {
            return Instance ?: synchronized(this) {
                Room.databaseBuilder(
                    context,
                    BumpTrackerDatabase::class.java,
                    "bumptracker_database"
                )
                    // Kalau version naik, Room buang table lama & buat baru (ok untuk lab).
                    .fallbackToDestructiveMigration()
                    // INITIAL DATA SEEDING: masukkan akaun admin masa database pertama kali dicipta.
                    .addCallback(seedAdminCallback)
                    .build()
                    .also { Instance = it }
            }
        }
    }
}