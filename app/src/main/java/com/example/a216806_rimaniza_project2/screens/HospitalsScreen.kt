package com.example.a216806_rimaniza_project2.screens

// PROJECT 2 - SCREEN BARU: NEARBY HOSPITALS (SOS)
// Bila ibu ada tanda bahaya, dia perlu sampai hospital CEPAT.
//   1) Sensor GPS -> dapat lokasi ibu
//   2) Web API    -> cari hospital & klinik terdekat (OpenStreetMap), susun ikut jarak
//   3) Room       -> simpan hospital pilihan, boleh buka walaupun takde internet
//   4) Firestore  -> kongsi review hospital ke Community
//
// Susun atur (ringkas, gaya sama macam Community):
//   [ Bar merah kecemasan: Call 999 ]
//   [ Cari: radius 5/10/20 km + butang cari ]
//   [ Chip: Nearby | 🔖 Saved ]
//   [ Senarai kad hospital ]
// Guest pun boleh cari hospital (kecemasan), tapi nak simpan / review kena login.

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.a216806_rimaniza_project2.BumpTrackerViewModel
import com.example.a216806_rimaniza_project2.Hospital
import com.example.a216806_rimaniza_project2.HospitalUiState
import com.example.a216806_rimaniza_project2.PinkPanel
import java.util.Locale

@Composable
fun HospitalsScreen(viewModel: BumpTrackerViewModel) {
    val context = LocalContext.current
    val uiState = viewModel.hospitalUiState
    val saved by viewModel.savedHospitals.collectAsState()

    var showSaved by rememberSaveable { mutableStateOf(false) }   // tab: Nearby / Saved
    var permissionDenied by remember { mutableStateOf(false) }
    var reviewTarget by remember { mutableStateOf<Hospital?>(null) }

    // RUNTIME PERMISSION: Android minta kebenaran user dulu sebelum app boleh guna GPS.
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) {
            permissionDenied = false
            viewModel.findNearbyHospitals()
        } else {
            permissionDenied = true
        }
    }

    fun startSearch() {
        showSaved = false
        if (hasLocationPermission(context)) {
            viewModel.findNearbyHospitals()
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
            )
        }
    }

    // Buka screen & dah ada permission -> terus cari, tak payah tekan butang.
    LaunchedEffect(Unit) {
        if (uiState is HospitalUiState.Idle && hasLocationPermission(context)) viewModel.findNearbyHospitals()
    }

    // ---------- 1) Bar kecemasan (kecil, satu baris) ----------
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("🚨 Emergency?", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(
                    "Bleeding, severe pain or baby not moving",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
            Button(
                onClick = { dial(context, "999") },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) { Text("Call 999") }
        }
    }

    // ---------- 2) Cari ----------
    PinkPanel {
        Text("Find care near you", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Within", style = MaterialTheme.typography.bodyMedium)
            listOf(5, 10, 20).forEach { km ->
                FilterChip(
                    selected = viewModel.searchRadiusKm == km,
                    onClick = { viewModel.updateSearchRadius(km) },
                    label = { Text("$km km") }
                )
            }
        }

        Button(
            onClick = { startSearch() },
            enabled = uiState !is HospitalUiState.Loading,
            modifier = Modifier.fillMaxWidth()
        ) { Text("📍 Search near me") }

        if (permissionDenied) {
            Text("Allow location to find hospitals near you.", color = MaterialTheme.colorScheme.error)
        }
    }

    // ---------- 3) Pilih senarai: Nearby | Saved (sama macam tab dalam Community) ----------
    val nearbyCount = (uiState as? HospitalUiState.Success)?.hospitals?.size ?: 0
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(
            selected = !showSaved,
            onClick = { showSaved = false },
            label = { Text("Nearby ($nearbyCount)") }
        )
        FilterChip(
            selected = showSaved,
            onClick = { if (viewModel.requireLogin()) showSaved = true },
            label = { Text("🔖 Saved (${saved.size})") }
        )
    }

    // ---------- 4) Senarai ----------
    if (!showSaved) {
        // Result dari Web API (ikut codelab: when (marsUiState) { ... })
        when (uiState) {
            is HospitalUiState.Idle -> HintText("Tap Search near me to see hospitals and clinics around you.")
            is HospitalUiState.Loading -> LoadingRow(uiState.message)
            is HospitalUiState.Error -> ErrorCard(uiState.message, onRetry = { startSearch() })
            is HospitalUiState.Success -> {
                Text(
                    "📍 Your location: %.4f, %.4f".format(Locale.US, uiState.latitude, uiState.longitude),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                uiState.hospitals.forEach { hospital ->
                    HospitalCard(
                        hospital = hospital,
                        isSaved = saved.any { it.osmId == hospital.osmId },
                        onCall = { dial(context, hospital.phone) },
                        onDirections = { openDirections(context, hospital) },
                        onSave = { if (viewModel.requireLogin()) viewModel.toggleSaveHospital(hospital) },
                        onReview = { if (viewModel.requireLogin()) reviewTarget = hospital }
                    )
                }
            }
        }
    } else {
        // Hospital yang disimpan (Room) - boleh buka tanpa internet
        when {
            !viewModel.isLoggedIn -> HintText("Log in to save hospitals.")
            saved.isEmpty() -> HintText("No saved hospitals yet. Tap 🔖 Save on a hospital. Saved ones work offline.")
            else -> saved.forEach { hospital ->
                HospitalCard(
                    hospital = hospital,
                    isSaved = true,
                    onCall = { dial(context, hospital.phone) },
                    onDirections = { openDirections(context, hospital) },
                    onSave = { viewModel.toggleSaveHospital(hospital) },
                    onReview = { reviewTarget = hospital }
                )
            }
        }
    }

    // ---------- Dialog review -> Firestore ----------
    reviewTarget?.let { hospital ->
        ReviewDialog(
            hospitalName = hospital.name,
            onSubmit = { text -> viewModel.postToCommunity("Hospital review", text, hospital.name) },
            onDismiss = { reviewTarget = null }
        )
    }
}

// Kad hospital - SAMA gaya dengan kad post Community:
//  (🏥)  Nama hospital
//        Hospital  •  2.3 km
//  Alamat / telefon
//  ──────────────────────────────
//  📞 Call   🧭 Directions   ✍ Review   🔖 Save
@Composable
private fun HospitalCard(
    hospital: Hospital,
    isSaved: Boolean,
    onCall: () -> Unit,
    onDirections: () -> Unit,
    onSave: () -> Unit,
    onReview: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {

            // ---------- Header: ikon bulat, nama, jenis + jarak ----------
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(if (hospital.type == "Hospital") "🏥" else "🩺")
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        hospital.name,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val distance = hospital.distanceKm?.let { "  •  %.1f km".format(Locale.US, it) }.orEmpty()
                    Text(
                        "${hospital.type}$distance",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // ---------- Isi: alamat & telefon ----------
            if (hospital.address.isNotBlank()) {
                Text(hospital.address, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            Text(
                if (hospital.phone.isNotBlank()) "☎ ${hospital.phone}" else "No phone number listed",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider()

            // ---------- Butang: Call, Directions, Review, Save ----------
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Padding kecil supaya 4 butang muat sebaris dalam phone kecil.
                val tight = PaddingValues(horizontal = 6.dp)
                // Takde nombor telefon dalam OpenStreetMap -> butang Call disable.
                TextButton(onClick = onCall, enabled = hospital.phone.isNotBlank(), contentPadding = tight) {
                    Text("📞 Call")
                }
                TextButton(onClick = onDirections, contentPadding = tight) {
                    Text("🧭 Directions", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onReview, contentPadding = tight) {
                    Text("✍ Review", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                TextButton(onClick = onSave, contentPadding = tight) {
                    Text(
                        if (isSaved) "🔖 Saved" else "🔖 Save",
                        color = if (isSaved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun HintText(message: String) {
    Text(
        message,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 8.dp)
    )
}

@Composable
private fun LoadingRow(message: String) {
    Row(
        modifier = Modifier.padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
        Text(message)
    }
}

@Composable
private fun ErrorCard(message: String, onRetry: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(message, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            TextButton(onClick = onRetry) { Text("Retry") }
        }
    }
}

@Composable
private fun ReviewDialog(
    hospitalName: String,
    onSubmit: (String) -> String?,   // return null = berjaya
    onDismiss: () -> Unit
) {
    var text by rememberSaveable { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review $hospitalName") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it; error = null },
                label = { Text("Your experience") },
                isError = error != null,
                supportingText = { Text(error ?: "Shared with all mums in Community") },
                minLines = 3
            )
        },
        confirmButton = {
            TextButton(onClick = {
                error = onSubmit(text)
                if (error == null) onDismiss()
            }) { Text("Share") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ---------- Helper ----------

private fun hasLocationPermission(context: Context): Boolean =
    ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

// Buka app Phone dengan nombor siap ditaip (ACTION_DIAL tak perlukan permission).
private fun dial(context: Context, phone: String) {
    val number = phone.split(";").first().trim()   // OpenStreetMap kadang simpan 2 nombor "a;b"
    if (number.isBlank()) return
    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))) }
}

// Buka Google Maps (atau browser) dengan arah ke hospital.
private fun openDirections(context: Context, hospital: Hospital) {
    val uri = Uri.parse(
        "https://www.google.com/maps/dir/?api=1&destination=${hospital.latitude},${hospital.longitude}"
    )
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
}