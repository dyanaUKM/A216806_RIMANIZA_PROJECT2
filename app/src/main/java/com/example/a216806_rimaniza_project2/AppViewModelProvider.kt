package com.example.a216806_rimaniza_project2

import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory

// ViewModel kita perlukan repository dalam constructor,
// jadi kita kena bagi "factory" untuk cipta ViewModel tu.
// PROJECT 2: tambah repository Web API, Firestore dan helper GPS.
object AppViewModelProvider {
    val Factory = viewModelFactory {
        initializer {
            val container = bumpTrackerApplication().container
            BumpTrackerViewModel(
                repository = container.bumpTrackerRepository,
                hospitalRepository = container.hospitalRepository,
                communityRepository = container.communityRepository,
                locationHelper = container.locationHelper
            )
        }
    }
}

// Ambil objek Application daripada CreationExtras.
fun CreationExtras.bumpTrackerApplication(): BumpTrackerApplication =
    (this[AndroidViewModelFactory.APPLICATION_KEY] as BumpTrackerApplication)
