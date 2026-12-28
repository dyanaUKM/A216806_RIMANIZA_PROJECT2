package com.example.a216806_rimaniza_project2.network

// PROJECT 2: DATA DARI INTERNET (Web API) - ikut codelab Mars Photos (MarsApiService.kt)
// API: OpenStreetMap Overpass API (percuma, takde API key).
// Kita hantar lokasi user, server pulangkan senarai hospital & klinik dalam bentuk JSON.
//
// Retrofit buat HTTP GET request, kotlinx.serialization tukar JSON jadi OverpassResponse.

import com.example.a216806_rimaniza_project2.model.OverpassResponse
import retrofit2.http.GET
import retrofit2.http.Headers
import retrofit2.http.Query

interface HospitalApiService {
    /**
     * Pulangkan senarai tempat (hospital & klinik). Function ni dipanggil dari coroutine.
     * @GET: request endpoint "api/interpreter" guna HTTP GET.
     * @Query("data"): query Overpass dihantar sebagai ?data=... dalam URL.
     */
    @Headers("User-Agent: BumpTracker/1.0 (UKM student project)")
    @GET("api/interpreter")
    suspend fun getNearbyPlaces(@Query("data") query: String): OverpassResponse
}

// Bina query Overpass: cari hospital & klinik dalam radius (meter) dari lokasi user.
// "nwr" = node, way, relation. "out center;" = bagi koordinat lat/lon & tags untuk semua tempat.
fun buildNearbyQuery(latitude: Double, longitude: Double, radiusMeters: Int): String =
    """
    [out:json][timeout:25];
    (
      nwr["amenity"="hospital"](around:$radiusMeters,$latitude,$longitude);
      nwr["amenity"="clinic"](around:$radiusMeters,$latitude,$longitude);
    );
    out center;
    """.trimIndent()
