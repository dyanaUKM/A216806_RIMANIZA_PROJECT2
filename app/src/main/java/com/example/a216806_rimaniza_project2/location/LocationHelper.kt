package com.example.a216806_rimaniza_project2.location

// PROJECT 2: SENSOR GPS (Location)
// Ambil latitude & longitude semasa guna Fused Location Provider dari Google Play services.
// "Fused" = dia gabungkan GPS satelit, Wi-Fi dan network untuk dapat lokasi paling tepat & cepat.

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.example.a216806_rimaniza_project2.data.awaitResult
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource

class LocationHelper(private val context: Context) {

    private val client = LocationServices.getFusedLocationProviderClient(context)

    // Check kebenaran lokasi (Fine / Coarse)
    fun hasPermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    // Check khusus kebenaran Lokasi Tepat (ACCESS_FINE_LOCATION)
    fun hasFinePermission(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED

    // Check sama ada suis GPS fizikal dihidupkan di telefon
    fun isGpsEnabled(): Boolean {
        val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        return locationManager?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true ||
                locationManager?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true
    }

    /**
     * Minta lokasi TERKINI & PALING TEPAT dari sensor GPS.
     * 1. Guna Priority.PRIORITY_HIGH_ACCURACY (cip GPS satelit).
     * 2. Elak guna data cache lama (maxUpdateAge 5 saat).
     * 3. Jika sensor memerlukan masa untuk kunci satelit, fallback ke lastLocation yang baru.
     */
    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(): Location? {
        if (!hasPermission()) return null

        // Utamakan permohonan lokasi segar dari cip GPS
        val request = CurrentLocationRequest.Builder()
            .setPriority(Priority.PRIORITY_HIGH_ACCURACY)   // Paksa guna cip GPS fizikal
            .setMaxUpdateAgeMillis(5_000)                    // Terima data tidak lebih 5 saat
            .setDurationMillis(15_000)                       // Beri masa GPS mengunci satelit hingga 15 saat
            .build()

        val cts = CancellationTokenSource()
        val current = client.getCurrentLocation(request, cts.token).awaitResult()

        if (current != null) return current

        // Fallback: Jika sensor GPS belum mengunci satelit, ambil lastLocation
        val last = client.lastLocation.awaitResult()
        return last
    }
}