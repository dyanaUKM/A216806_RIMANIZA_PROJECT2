package com.example.a216806_rimaniza_project2.model

// PROJECT 2: bentuk JSON dari Web API (sama konsep dengan MarsPhoto dalam codelab).
// @Serializable: kotlinx.serialization tukar JSON jadi object Kotlin secara automatik.
//
// Contoh JSON dari Overpass API:
// {
//   "elements": [
//     { "type": "node", "id": 123, "lat": 2.97, "lon": 101.72,
//       "tags": { "name": "Hospital Serdang", "amenity": "hospital", "phone": "+603..." } }
//   ]
// }

import kotlinx.serialization.Serializable

@Serializable
data class OverpassResponse(
    val elements: List<HospitalPlace> = emptyList()
)

// Satu tempat (hospital/klinik). Nama class ikut gaya codelab (MarsPhoto -> HospitalPlace).
@Serializable
data class HospitalPlace(
    val id: Long,
    val lat: Double? = null,          // ada kalau tempat tu satu titik (node)
    val lon: Double? = null,
    val center: Center? = null,       // ada kalau tempat tu bangunan (way/relation)
    val tags: Map<String, String> = emptyMap()
)

@Serializable
data class Center(
    val lat: Double,
    val lon: Double
)
