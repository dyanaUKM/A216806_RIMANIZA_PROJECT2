package com.example.a216806_rimaniza_project2.screens

// CALCULATION / PROCESSING screen:
// 1) Tunjuk minggu, trimester & berapa hari lagi nak due (dikira dalam ViewModel).
// 2) Check simptom yang user tick, cari mana yang bahaya.
// Guest boleh guna, tapi nak save jadi log kena login.

import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.a216806_rimaniza_project2.BumpScreen
import com.example.a216806_rimaniza_project2.BumpTrackerViewModel
import com.example.a216806_rimaniza_project2.PinkPanel
import com.example.a216806_rimaniza_project2.todayNoon

@Composable
fun HealthCheckScreen(
    viewModel: BumpTrackerViewModel,
    onNavigate: (String) -> Unit
) {
    // ---------- Part 1: info kehamilan ----------
    val week = viewModel.calculatedPregnancyWeek
    val daysLeft = viewModel.daysUntilDue

    PinkPanel {
        Text("Week $week  •  Trimester ${viewModel.trimester}", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        LinearProgressIndicator(
            progress = { week / 40f },
            modifier = Modifier.fillMaxWidth()
        )
        Text(
            text = "Due ${viewModel.dueDateText}  •  " + if (daysLeft > 0) "$daysLeft days left" else "Due date reached",
            color = MaterialTheme.colorScheme.primary
        )
    }

    // ---------- Part 2: check simptom ----------
    // Pilihan ni sementara je (belum save), so cukup simpan dalam screen.
    val selected = remember { mutableStateListOf<String>() }
    var hasChecked by remember { mutableStateOf(false) }

    // Senarai simptom & tanda bahaya dari Room (admin urus).
    val symptoms by viewModel.symptoms.collectAsState()
    val warningNames by viewModel.warningNames.collectAsState()

    PinkPanel {
        Text("Symptom check", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

        if (symptoms.isEmpty()) Text("Symptom list coming soon.")

        symptoms.map { it.name }.forEach { name ->
            val checked = name in selected
            fun toggle() {
                if (checked) selected.remove(name) else selected.add(name)
                hasChecked = false
            }
            Row(
                modifier = Modifier.fillMaxWidth().clickable { toggle() },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(checked = checked, onCheckedChange = { toggle() })
                Text(name)
            }
        }

        Button(onClick = { hasChecked = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Check")
        }
    }

    // ---------- Result ----------
    if (hasChecked) {
        // PROCESSING: ambik simptom yang ditick DAN ditanda bahaya oleh admin.
        val warnings = selected.filter { it in warningNames }

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(
                containerColor = if (warnings.isNotEmpty()) MaterialTheme.colorScheme.errorContainer
                else MaterialTheme.colorScheme.primaryContainer
            )
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    warnings.isNotEmpty() -> {
                        Text(
                            "⚠ Contact your clinic now",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        warnings.forEach { Text("• $it", color = MaterialTheme.colorScheme.onErrorContainer) }
                        Text("Emergency: call 999", color = MaterialTheme.colorScheme.onErrorContainer)
                        // PROJECT 2: terus cari hospital terdekat.
                        Button(
                            onClick = { onNavigate(BumpScreen.Hospitals.route) },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            Text("🏥 Find nearest hospital")
                        }
                    }
                    selected.isNotEmpty() -> {
                        Text("No warning signs", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    else -> Text("No symptoms ticked.")
                }

                if (selected.isNotEmpty()) {
                    Button(
                        onClick = {
                            // Nak save kena login. ViewModel simpan jadi log.
                            if (viewModel.requireLogin()) {
                                val error = viewModel.addSymptomLog(selected.toList(), todayNoon(), "Saved from Health Check")
                                if (error == null) onNavigate(BumpScreen.Records.route)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }

    Text(
        "Not a medical diagnosis.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}
