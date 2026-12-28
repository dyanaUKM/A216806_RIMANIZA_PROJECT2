
package com.example.a216806_rimaniza_project2.screens

// HOME MENU: tunjuk minggu, shortcut ke ciri utama, dengan appointment seterusnya.

import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import com.example.a216806_rimaniza_project2.BumpScreen
import com.example.a216806_rimaniza_project2.BumpTrackerViewModel
import com.example.a216806_rimaniza_project2.HealthLog
import com.example.a216806_rimaniza_project2.PinkPanel
import com.example.a216806_rimaniza_project2.TopicCard
import com.example.a216806_rimaniza_project2.components.*
import com.example.a216806_rimaniza_project2.formatDate

@Composable
fun HomeScreen(
    viewModel: BumpTrackerViewModel,
    onNavigate: (String) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = 40.dp,
                    bottom = 110.dp
                )
        ) {
            HeaderSection(
                currentWeek = viewModel.currentWeek,
                dateRange = viewModel.weekDateRange,
                onPreviousWeek = {
                    viewModel.previousWeek()
                },
                onNextWeek = {
                    viewModel.nextWeek()
                }
            )

            val topicCards by viewModel.topicCards.collectAsState()
            WelcomeMessageCard(
                topics = topicCards,
                userName = viewModel.savedUserName,
                currentWeek = viewModel.currentWeek,
                // Kad topik buka SENARAI artikel kategori tu (artikel dari admin, simpan dalam Room).
                onOpenArticle = { category ->
                    onNavigate(
                        BumpScreen.ArticleList.articleListRoute(category)
                    )
                }
            )

            OfferBanner()

            BabyCardRow(
                currentWeek = viewModel.currentWeek,
                babyName = viewModel.savedBabyName,
                dueDateText = viewModel.dueDateText,
                gestationalAgeText = viewModel.gestationalAgeText,
                pregnancyDayText = viewModel.pregnancyDayText
            )

            // ===== PROJECT 1: kad tambahan (UI asal kat atas tak usik pun) =====

            // Shortcut ke 3 ciri utama.
            QuickActionsCard(
                onAddLog = {
                    if (viewModel.requireLogin()) onNavigate(BumpScreen.AddLog.route)
                },
                onHealthCheck = {
                    // Guest pun boleh try Health Check.
                    onNavigate(BumpScreen.HealthCheck.route)
                },
                onRecords = {
                    if (viewModel.requireLogin()) onNavigate(BumpScreen.Records.route)
                },
                // PROJECT 2: guest pun boleh buka (kecemasan & baca community).
                onHospitals = { onNavigate(BumpScreen.Hospitals.route) },
                onCommunity = { onNavigate(BumpScreen.Community.route) },
                onBumpDiary = { if (viewModel.requireLogin()) onNavigate(BumpScreen.BumpDiary.route) }
            )

            // Appointment seterusnya, ambik dari My Records (data kongsi guna ViewModel).
            // collectAsState: StateFlow dari Room jadi State, UI update sendiri.
            val next by viewModel.nextAppointment.collectAsState()
            NextAppointmentCard(
                appointment = next,
                isLoggedIn = viewModel.isLoggedIn,
                onClick = {
                    val appointment = next
                    if (appointment != null) {
                        onNavigate(BumpScreen.LogDetail.logDetailRoute(appointment.id))
                    } else if (viewModel.requireLogin()) {
                        onNavigate(BumpScreen.AddLog.route)
                    }
                }
            )

            FeedTitleRow(
                onOpenFavorites = {
                    onNavigate(BumpScreen.Favorites.route)
                }
            )

            val journal by viewModel.savedJournal.collectAsState()
            PersonalNoteCard(
                noteInput = viewModel.noteInput,
                onNoteChange = {
                    viewModel.updateNote(it)
                },
                savedNote = journal.note,
                onSaveNote = { date, time ->
                    // Nak save nota kena login dulu.
                    if (viewModel.requireLogin()) viewModel.saveJournal(date, time)
                },
                savedJournalDate = journal.date,
                savedJournalTime = journal.time,
                enabled = viewModel.isLoggedIn
            )

            // Kiraan checklist dah siap dalam ViewModel
            val checklist by viewModel.checklistUiState.collectAsState()
            ChecklistProgressCard(
                summary = checklist.summary,
                progress = checklist.progress,
                onOpenChecklist = {
                    onNavigate(BumpScreen.Checklists.route)
                }
            )
        }

        BottomBar(
            modifier = Modifier.align(Alignment.BottomCenter),
            selectedRoute = BumpScreen.Home.route,
            onNavigate = onNavigate
        )
    }
}

@Composable
fun WelcomeMessageCard(
    topics: List<TopicCard>,
    userName: String,
    currentWeek: Int,
    onOpenArticle: (String) -> Unit
) {
    Spacer(modifier = Modifier.height(12.dp))

    PinkPanel {
        Text(
            // Guest takde nama, so keluar "Welcome to BumpTracker".
            text = if (userName.isNotBlank()) {
                "Welcome back, $userName! 💗"
            } else {
                "Welcome to BumpTracker! 💗"
            },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )

        InfoCardRow(
            topics = topics,
            onOpenArticle = onOpenArticle
        )
    }
}

// Butang utama. Baris kedua = feature baru Project 2.
@Composable
fun QuickActionsCard(
    onAddLog: () -> Unit,
    onHealthCheck: () -> Unit,
    onRecords: () -> Unit,
    onHospitals: () -> Unit,
    onCommunity: () -> Unit,
    onBumpDiary: () -> Unit
) {
    Spacer(modifier = Modifier.height(12.dp))

    PinkPanel {
        Text(
            text = "Quick actions",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickActionButton("➕\nAppointment", onAddLog, Modifier.weight(1f))
            QuickActionButton("🩺\nHealth check", onHealthCheck, Modifier.weight(1f))
            QuickActionButton("📋\nMy records", onRecords, Modifier.weight(1f))
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            QuickActionButton("🏥\nHospitals", onHospitals, Modifier.weight(1f))
            QuickActionButton("💬\nCommunity", onCommunity, Modifier.weight(1f))
            QuickActionButton("📷\nBump diary", onBumpDiary, Modifier.weight(1f))
        }
    }
}

@Composable
private fun QuickActionButton(label: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            textAlign = TextAlign.Center,
            fontSize = 13.sp
        )
    }
}

// Kad appointment seterusnya. Tekan: buka detail, atau tambah appointment kalau takde lagi.
@Composable
fun NextAppointmentCard(
    appointment: HealthLog?,
    isLoggedIn: Boolean,
    onClick: () -> Unit
) {
    Spacer(modifier = Modifier.height(12.dp))

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "NEXT APPOINTMENT",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (appointment != null) {
                Text(appointment.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${formatDate(appointment.dateMillis)}  •  ${appointment.time}")
                if (appointment.place.isNotBlank()) Text("📍 ${appointment.place}")
                Text("Tap to view details", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
            } else {
                Text(
                    if (isLoggedIn) "No upcoming appointment" else "Track your antenatal visits",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (isLoggedIn) "Tap to add one" else "Log in to add appointments",
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
fun ChecklistProgressCard(
    summary: String,
    progress: Float,
    onOpenChecklist: () -> Unit
) {
    Spacer(modifier = Modifier.height(12.dp))

    PinkPanel {
        Text(
            text = "My Checklist Progress",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = summary,
            style = MaterialTheme.typography.bodyLarge
        )

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.primary
        )

        Button(
            onClick = onOpenChecklist,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("View Checklist")
        }
    }
}
