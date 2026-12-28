package com.example.a216806_rimaniza_project2

import android.app.Application
import com.example.a216806_rimaniza_project2.data.AppContainer
import com.example.a216806_rimaniza_project2.data.AppDataContainer

// Class ni hidup selama app berjalan (lebih lama dari Activity).
// Jadi container (dan database) tak hilang bila screen rotate / Activity recreate.
// JANGAN LUPA daftar dalam AndroidManifest.xml: android:name=".BumpTrackerApplication"
class BumpTrackerApplication : Application() {

    lateinit var container: AppContainer

    override fun onCreate() {
        super.onCreate()
        container = AppDataContainer(this)
    }
}
