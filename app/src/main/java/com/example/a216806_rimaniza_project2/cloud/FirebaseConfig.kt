package com.example.a216806_rimaniza_project2.cloud

// PROJECT 2: SETTING FIREBASE
// Isi 3 nilai ni dari Firebase Console (tengok PANDUAN_PROJECT2.md, bahagian Firebase).
// Semua ada dalam fail google-services.json yang Firebase bagi:
//   API_KEY    -> "current_key"
//   APP_ID     -> "mobilesdk_app_id"
//   PROJECT_ID -> "project_id"
//
// Kenapa tak guna plugin google-services? Kita initialize Firebase sendiri dalam kod
// (FirebaseApp.initializeApp). Hasil sama, tapi kurang masalah versi Gradle.
//
// Firebase dalam app ni:
//   Firestore -> Community (post, like, komen)
//   Auth      -> Login & Register (email + password)

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

object FirebaseConfig {
    const val API_KEY = "AIzaSyBFjXvO-qSAeqqUtSR6bvCJwhq8xf2PaT0"
    const val APP_ID = "1:976254187812:android:16c3b7d6040b2214055bb1"
    const val PROJECT_ID = "bumptracker-d4311"

    // Dah isi ke belum? Kalau belum, Community tunjuk mesej "Firebase not set up".
    val isConfigured: Boolean
        get() = !API_KEY.startsWith("PASTE") && !APP_ID.startsWith("PASTE") && !PROJECT_ID.startsWith("PASTE")

    // Initialize Firebase SEKALI je. Firestore dan Auth kongsi FirebaseApp yang sama.
    // Return false kalau Firebase belum di-setup.
    private fun initApp(context: Context): Boolean {
        if (!isConfigured) return false
        if (FirebaseApp.getApps(context).isEmpty()) {
            val options = FirebaseOptions.Builder()
                .setApiKey(API_KEY)
                .setApplicationId(APP_ID)
                .setProjectId(PROJECT_ID)
                .build()
            FirebaseApp.initializeApp(context, options)
        }
        return true
    }

    // Firestore untuk Community. null kalau Firebase belum di-setup.
    fun createFirestore(context: Context): FirebaseFirestore? =
        if (initApp(context)) FirebaseFirestore.getInstance() else null

    // PROJECT 2: Firebase Auth untuk Login & Register. null kalau Firebase belum di-setup.
    fun createAuth(context: Context): FirebaseAuth? =
        if (initApp(context)) FirebaseAuth.getInstance() else null
}
