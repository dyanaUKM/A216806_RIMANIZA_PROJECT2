package com.example.a216806_rimaniza_project2.screens

// Settings: akaun (login/logout), profile baby & preferences.
// LAB 5: bila tekan Save, data disimpan dalam Room (table users).

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.core.content.ContextCompat
import com.example.a216806_rimaniza_project2.sensor.FallDetectionService
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.a216806_rimaniza_project2.BumpScreen
import com.example.a216806_rimaniza_project2.BumpTrackerViewModel
import com.example.a216806_rimaniza_project2.PROJECT_NAME
import com.example.a216806_rimaniza_project2.PinkPanel

@Composable
// Settings guna state ViewModel supaya perubahan boleh dilihat di screen lain.
fun SettingsScreen(viewModel: BumpTrackerViewModel, onNavigate: (String) -> Unit) {

    // ---------- Akaun ----------
    PinkPanel {
        Text("My account", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        // currentEmail = null maksudnya guest.
        val email = viewModel.currentEmail
        if (email == null) {
            // Kalau guest
            Text("Log in for the best experience.")
            Button(onClick = { onNavigate(BumpScreen.Login.route) }, modifier = Modifier.fillMaxWidth()) {
                Text("Log in")
            }
            OutlinedButton(onClick = { onNavigate(BumpScreen.Register.route) }, modifier = Modifier.fillMaxWidth()) {
                Text("Create account")
            }
        } else {
            // Kalau dah login
            Text(
                if (viewModel.isAdmin) "Admin • $email" else "Logged in as $email",
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedTextField(
                viewModel.userName,
                { viewModel.userName = it; viewModel.markProfileEdited() },
                label = { Text("Your name") },
                modifier = Modifier.fillMaxWidth()
            )
            if (!viewModel.isAdmin) Text("Pregnancy week: ${viewModel.currentWeek}")
            OutlinedButton(onClick = { viewModel.logout() }, modifier = Modifier.fillMaxWidth()) {
                Text("Log out")
            }
        }
    }

    // Admin takde bahagian baby & preferences
    if (!viewModel.isAdmin) {
        // ---------- Baby ----------
        // Guest tak boleh isi bahagian ni: kotak & radio button jadi disable (kelabu).
        val canEdit = viewModel.isLoggedIn

        PinkPanel {
            Text("My baby", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            OutlinedTextField(
                value = viewModel.babyName,
                onValueChange = { viewModel.babyName = it; viewModel.markProfileEdited() },
                label = { Text("Baby name (optional)") },
                enabled = canEdit,
                modifier = Modifier.fillMaxWidth()
            )
            listOf("Baby boy", "Baby girl", "I do not know yet").forEach { option ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(enabled = canEdit) { viewModel.babyGender = option; viewModel.markProfileEdited() },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(
                        selected = viewModel.babyGender == option,
                        onClick = { viewModel.babyGender = option; viewModel.markProfileEdited() },
                        enabled = canEdit
                    )
                    Text(option)
                }
            }
        }

        // ---------- Preferences ----------
        PinkPanel {
            Text("Preferences", style = MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("It's my first labour", modifier = Modifier.weight(1f))
                Switch(viewModel.firstLabour, onCheckedChange = { viewModel.firstLabour = it })
            }
            HorizontalDivider()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically) {
                Text("Reminders (preference)", modifier = Modifier.weight(1f))
                Switch(viewModel.reminders, onCheckedChange = { viewModel.reminders = it })
            }
            Text("Notifications are not enabled yet.", style = MaterialTheme.typography.bodySmall)

        }
    }

    // ---------- PROJECT 2: Fall Detection + Emergency contact ----------
    if (viewModel.isLoggedIn && !viewModel.isAdmin) {
        FallSafetyPanel(viewModel)
    }

    // ---------- Save ----------
    PinkPanel {
        // Nak save profile kena login dulu. Lepas save, data masuk Room.
        Button(onClick = { if (viewModel.requireLogin()) viewModel.saveProfile() }, modifier = Modifier.fillMaxWidth()) {
            Text("Save Settings")
        }
        if (viewModel.profileSaved) Text("Settings saved.", color = MaterialTheme.colorScheme.primary)
    }

    // Nama projek, teks kecil je kat bawah sekali.
    Text(
        text = PROJECT_NAME,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.fillMaxWidth(),
        textAlign = TextAlign.Center
    )
}

// PROJECT 2: Fall Detection (sensor accelerometer) + emergency contact.
// Kalau ibu jatuh & tak jawab "Are you okay?" dalam 1 minit, app call nombor ni.
@Composable
private fun FallSafetyPanel(viewModel: BumpTrackerViewModel) {
    val context = LocalContext.current

    // Permission yang perlu: notifikasi (Android 13+) & buat panggilan.
    val needed = buildList {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        add(Manifest.permission.CALL_PHONE)
    }
    fun allGranted() = needed.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
    var granted by remember { mutableStateOf(allGranted()) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted = allGranted() }

    PinkPanel {
        Text("🛟 Fall safety", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        Row(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("Fall detection")
                Text(
                    "Works even when the app is closed.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            Switch(viewModel.fallDetection, onCheckedChange = {
                viewModel.fallDetection = it
                viewModel.markProfileEdited()
            })
        }

        HorizontalDivider()

        Text("Emergency contact", fontWeight = FontWeight.Bold)
        Text(
            "If you fall and don't answer within 1 minute, we'll call this person.",
            style = MaterialTheme.typography.bodySmall
        )
        OutlinedTextField(
            value = viewModel.emergencyName,
            onValueChange = { viewModel.emergencyName = it; viewModel.markProfileEdited() },
            label = { Text("Name (e.g. Ahmad, husband)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        val phone = viewModel.emergencyPhone
        val phoneError = phone.isNotBlank() && !viewModel.isValidPhone(phone)
        OutlinedTextField(
            value = phone,
            onValueChange = { viewModel.emergencyPhone = it; viewModel.markProfileEdited() },
            label = { Text("Phone number") },
            placeholder = { Text("0123456789") },
            singleLine = true,
            isError = phoneError,
            supportingText = { if (phoneError) Text("Enter 9 to 15 digits, e.g. 0123456789") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth()
        )
        Text("Tap Save below to keep these settings.", style = MaterialTheme.typography.bodySmall)

        // Minta permission notifikasi & panggilan.
        if (!granted) {
            Button(
                onClick = { permissionLauncher.launch(needed.toTypedArray()) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Allow alerts & calls") }
            Text(
                "Needed to show \"Are you okay?\" and call your contact.",
                style = MaterialTheme.typography.bodySmall
            )
        } else {
            Text("✓ Alerts and calls allowed", style = MaterialTheme.typography.bodySmall)
        }

        // Untuk demo: emulator susah nak "jatuh", jadi butang ni tunjuk apa jadi.
        OutlinedButton(
            onClick = { FallDetectionService.send(context, FallDetectionService.ACTION_TEST_FALL) },
            enabled = viewModel.fallDetection,
            modifier = Modifier.fillMaxWidth()
        ) { Text("Test fall alert") }
    }
}
