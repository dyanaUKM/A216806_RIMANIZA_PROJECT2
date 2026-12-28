package com.example.a216806_rimaniza_project2.screens

// PROJECT 2: Dialog "Are you okay?" bila app TERBUKA masa jatuh dikesan.
// Kira undur & getar dikawal oleh FallDetectionService (sama dengan notifikasi),
// dialog ni cuma papar nombor dan hantar butang balik ke service.

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun FallAlertDialog(
    secondsLeft: Int,
    contactName: String?,   // null = belum set emergency contact
    onOkay: () -> Unit,
    onCallNow: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { },   // tak boleh tutup dengan tekan luar, mesti pilih
        title = { Text("Are you okay?", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("It looks like you may have fallen.")
                Text(
                    "$secondsLeft",
                    style = MaterialTheme.typography.displayMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    if (contactName != null) "If you don't respond, we'll call $contactName."
                    else "No emergency contact yet. Add one in Settings so we can call someone for you.",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        },
        confirmButton = {
            Button(onClick = onOkay) { Text("I'm OK") }
        },
        dismissButton = {
            if (contactName != null) {
                OutlinedButton(onClick = onCallNow) { Text("Call now") }
            }
        }
    )
}
