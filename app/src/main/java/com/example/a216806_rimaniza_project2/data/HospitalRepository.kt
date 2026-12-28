package com.example.a216806_rimaniza_project2.data

// PROJECT 2: Repository untuk data dari INTERNET (ikut codelab: MarsPhotosRepository).
// ViewModel panggil getNearbyHospitals(), repository panggil Retrofit,
// lepas tu tukar data mentah dari API jadi senarai Hospital yang kemas, siap dengan jarak.

import com.example.a216806_rimaniza_project2.Hospital
import com.example.a216806_rimaniza_project2.network.HospitalApiService
import com.example.a216806_rimaniza_project2.network.buildNearbyQuery
import com.example.a216806_rimaniza_project2.model.OverpassResponse
import retrofit2.HttpException
import java.io.IOException
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

interface HospitalRepository {
    suspend fun getNearbyHospitals(latitude: Double, longitude: Double, radiusMeters: Int): List<Hospital>
}

// "Network" sebab data datang dari internet (macam NetworkMarsPhotosRepository).
class NetworkHospitalRepository(
    private val hospitalApiServices: List<HospitalApiService>   // server utama + server ganti
) : HospitalRepository {

    override suspend fun getNearbyHospitals(
        latitude: Double, longitude: Double, radiusMeters: Int
    ): List<Hospital> {
        // 1) Panggil API (internet). Cuba server pertama; kalau gagal, cuba server seterusnya.
        val query = buildNearbyQuery(latitude, longitude, radiusMeters)
        var lastError: Exception? = null
        var response: OverpassResponse? = null
        for (service in hospitalApiServices) {
            try {
                response = service.getNearbyPlaces(query)
                break                       // berjaya, tak perlu cuba server lain
            } catch (e: IOException) {      // takde internet / server lambat (timeout)
                lastError = e
            } catch (e: HttpException) {    // server sibuk (contoh error 429 / 504)
                lastError = e
            }
        }
        if (response == null) throw lastError ?: IOException("No server available")

        // 2) Tukar setiap HospitalPlace (bentuk API) jadi Hospital (bentuk app).
        return response.elements.mapNotNull { element ->
            val tags = element.tags
            val name = tags["name"] ?: tags["name:en"] ?: return@mapNotNull null   // tak ada nama, skip
            // Node ada lat/lon terus. Bangunan (way) guna titik tengah (center).
            val lat = element.lat ?: element.center?.lat ?: return@mapNotNull null
            val lon = element.lon ?: element.center?.lon ?: return@mapNotNull null

            Hospital(
                osmId = element.id,
                name = name,
                type = if (tags["amenity"] == "hospital") "Hospital" else "Clinic",
                phone = tags["phone"] ?: tags["contact:phone"] ?: "",
                address = listOfNotNull(tags["addr:street"], tags["addr:city"], tags["addr:postcode"])
                    .joinToString(", "),
                latitude = lat,
                longitude = lon,
                distanceKm = distanceKm(latitude, longitude, lat, lon)
            )
        }
            // 3) Buang yang sama (kadang API bagi dua kali), susun paling dekat dulu.
            .distinctBy { it.osmId }
            .sortedBy { it.distanceKm }
            .take(20)
    }
}

// CALCULATION: jarak antara dua titik atas bumi (formula Haversine), dalam km.
fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
    val earthRadiusKm = 6371.0
    val dLat = Math.toRadians(lat2 - lat1)
    val dLon = Math.toRadians(lon2 - lon1)
    val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
    return earthRadiusKm * 2 * atan2(sqrt(a), sqrt(1 - a))
}