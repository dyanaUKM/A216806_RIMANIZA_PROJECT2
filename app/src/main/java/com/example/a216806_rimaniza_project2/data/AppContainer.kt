package com.example.a216806_rimaniza_project2.data

import android.content.Context
import com.example.a216806_rimaniza_project2.cloud.AuthRepository
import com.example.a216806_rimaniza_project2.cloud.CommunityRepository
import com.example.a216806_rimaniza_project2.cloud.FirebaseAuthRepository
import com.example.a216806_rimaniza_project2.cloud.FirebaseConfig
import com.example.a216806_rimaniza_project2.cloud.FirestoreCommunityRepository
import com.example.a216806_rimaniza_project2.location.LocationHelper
import com.example.a216806_rimaniza_project2.network.HospitalApiService
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory

// APP CONTAINER = tempat sediakan semua repository untuk seluruh app.
// Dalam codelab ni dipanggil "manual dependency injection".
//
// PROJECT 2: sekarang ada 4 sumber data:
//   1) Room       -> bumpTrackerRepository  (data peribadi, offline)
//   2) Web API    -> hospitalRepository     (data live dari internet)
//   3) Firestore  -> communityRepository    (data awam kat cloud)
//   4) Sensor GPS -> locationHelper         (lokasi semasa)
//   5) Firebase Auth -> authRepository      (login & register)
interface AppContainer {
    val bumpTrackerRepository: BumpTrackerRepository
    val hospitalRepository: HospitalRepository
    val communityRepository: CommunityRepository
    val locationHelper: LocationHelper
    val authRepository: AuthRepository
}

class AppDataContainer(private val context: Context) : AppContainer {

    // ---------- 1) Room ----------
    // by lazy: database buka bila kali pertama perlu je.
    override val bumpTrackerRepository: BumpTrackerRepository by lazy {
        val db = BumpTrackerDatabase.getDatabase(context)
        OfflineBumpTrackerRepository(
            userDao = db.userDao(),
            healthLogDao = db.healthLogDao(),
            checklistDao = db.checklistDao(),
            favoriteDao = db.favoriteDao(),
            journalDao = db.journalDao(),
            weightDao = db.weightDao(),
            sessionDao = db.sessionDao(),
            articleDao = db.articleDao(),
            symptomDao = db.symptomDao(),
            topicDao = db.topicDao(),
            checklistCategoryDao = db.checklistCategoryDao(),
            savedHospitalDao = db.savedHospitalDao(),
            savedPostDao = db.savedPostDao(),
            bumpPhotoDao = db.bumpPhotoDao(),
            fallEventDao = db.fallEventDao()
        )
    }

    // ---------- 2) Web API (Retrofit) - sama macam DefaultAppContainer dalam codelab Mars Photos ----------
    // Server Overpass percuma kadang-kadang sibuk / lambat. Jadi kita sediakan 2 server:
    // kalau server pertama gagal, repository cuba server kedua (mirror, data sama).
    private val baseUrls = listOf(
        "https://overpass-api.de/",
        "https://overpass.kumi.systems/"
    )

    // ignoreUnknownKeys: JSON dari API ada banyak field lain yang kita tak guna, abaikan je.
    private val json = Json { ignoreUnknownKeys = true }

    // OkHttp = enjin HTTP bawah Retrofit. Default tunggu 10 saat je, tapi carian hospital
    // boleh ambil masa lebih lama, jadi kita bagi sampai 40 saat.
    private val okHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    /**
     * Guna Retrofit builder untuk bina object retrofit dengan converter kotlinx.serialization.
     * Satu Retrofit service untuk setiap server.
     */
    private val retrofitServices: List<HospitalApiService> by lazy {
        baseUrls.map { url ->
            Retrofit.Builder()
                .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
                .baseUrl(url)
                .client(okHttpClient)
                .build()
                .create(HospitalApiService::class.java)
        }
    }

    override val hospitalRepository: HospitalRepository by lazy {
        NetworkHospitalRepository(retrofitServices)
    }

    // ---------- 3) Firebase Firestore ----------
    override val communityRepository: CommunityRepository by lazy {
        FirestoreCommunityRepository(FirebaseConfig.createFirestore(context))
    }

    // ---------- 4) Sensor GPS ----------
    override val locationHelper: LocationHelper by lazy { LocationHelper(context) }

    // ---------- 5) Firebase Authentication ----------
    override val authRepository: AuthRepository by lazy {
        FirebaseAuthRepository(FirebaseConfig.createAuth(context))
    }
}