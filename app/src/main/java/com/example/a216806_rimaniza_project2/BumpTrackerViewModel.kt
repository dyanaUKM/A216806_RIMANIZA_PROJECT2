package com.example.a216806_rimaniza_project2

// SATU ViewModel untuk semua screen.
// LAB 5: data simpan dalam Room melalui Repository. Tutup app & buka balik, data masih ada.
// PROJECT 2: tambah Web API (hospital terdekat), sensor GPS, Firebase Firestore (Community)
//            dan Firebase Authentication (login & register).
//
// Aliran: UI -> ViewModel -> Repository -> DAO -> Room (SQLite)
//         UI <- StateFlow  <- Flow      <- DAO (auto update bila table berubah)

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.a216806_rimaniza_project2.cloud.AuthRepository
import com.example.a216806_rimaniza_project2.cloud.CommunityRepository
import com.example.a216806_rimaniza_project2.data.BumpTrackerRepository
import com.example.a216806_rimaniza_project2.data.HospitalRepository
import com.example.a216806_rimaniza_project2.data.SavedHospitalEntity
import com.example.a216806_rimaniza_project2.data.SavedPostEntity
import com.example.a216806_rimaniza_project2.data.DbValues
import com.example.a216806_rimaniza_project2.data.BumpPhotoEntity
import com.example.a216806_rimaniza_project2.data.isWarningSign
import com.example.a216806_rimaniza_project2.location.LocationHelper
import com.example.a216806_rimaniza_project2.data.ArticleEntity
import com.example.a216806_rimaniza_project2.data.ChecklistCategoryEntity
import com.example.a216806_rimaniza_project2.data.ChecklistEntity
import com.example.a216806_rimaniza_project2.data.FavoriteEntity
import com.example.a216806_rimaniza_project2.data.HealthLogEntity
import com.example.a216806_rimaniza_project2.data.JournalEntity
import com.example.a216806_rimaniza_project2.data.SymptomEntity
import com.example.a216806_rimaniza_project2.data.TopicEntity
import com.example.a216806_rimaniza_project2.data.UserEntity
import com.example.a216806_rimaniza_project2.data.WeightEntity
import com.example.a216806_rimaniza_project2.data.toArticle
import com.example.a216806_rimaniza_project2.data.toChecklistItem
import com.example.a216806_rimaniza_project2.data.toEntity
import com.example.a216806_rimaniza_project2.data.toHealthLog
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

@OptIn(ExperimentalCoroutinesApi::class)
class BumpTrackerViewModel(
    private val repository: BumpTrackerRepository,          // Room (data peribadi)
    private val hospitalRepository: HospitalRepository,     // Web API (internet)
    private val communityRepository: CommunityRepository,   // Firebase Firestore (cloud)
    private val locationHelper: LocationHelper,             // Sensor GPS
    private val authRepository: AuthRepository              // Firebase Auth (login & register)
) : ViewModel() {

    // ===== Snackbar =====
    var userMessage by mutableStateOf<String?>(null)
        private set

    fun messageShown() { userMessage = null }

    // Untuk mesej dari luar ViewModel (contoh: shake detector dalam MainActivity).
    fun showMessage(message: String) { userMessage = message }

    // ===== Login / Register / Guest =====
    // Email yang tengah login. null = guest.
    var currentEmail by mutableStateOf<String?>(null)
        private set
    val isLoggedIn get() = currentEmail != null

    // Tukar currentEmail jadi Flow. Login/logout -> semua data bawah tukar ikut akaun.
    private val emailFlow: Flow<String?> = snapshotFlow { currentEmail }

    // Ambik data user ni dari Room. Guest dapat nilai kosong.
    private fun <T> forUser(empty: T, query: (String) -> Flow<T>): Flow<T> =
        emailFlow.flatMapLatest { email -> if (email == null) flowOf(empty) else query(email) }

    val currentUser: StateFlow<UserEntity?> =
        forUser<UserEntity?>(null) { repository.getUserStream(it) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // true kalau yang login ni admin (dari kolum isAdmin dalam table users).
    var isAdmin by mutableStateOf(false)
        private set

    var showLoginPrompt by mutableStateOf(false)
        private set

    // Guest cuba buat benda yang kena login -> keluar dialog.
    fun requireLogin(): Boolean {
        if (!isLoggedIn) showLoginPrompt = true
        return isLoggedIn
    }

    fun dismissLoginPrompt() { showLoginPrompt = false }

    // PROJECT 2: LOGIN guna FIREBASE AUTH.
    // 1) Firebase semak email + password kat server.
    // 2) Kalau betul, ambil profile (nama, isAdmin, emergency contact) dari Room.
    // Result hantar balik guna onResult (null = berjaya).
    fun login(email: String, password: String, onResult: (String?) -> Unit) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank() || password.isBlank()) return onResult("Please enter your email and password.")
        viewModelScope.launch {
            // --- 1) Firebase Auth ---
            val error = authRepository.signIn(cleanEmail, password)
            if (error != null) {
                onResult(error)   // contoh: "Incorrect email or password."
                return@launch
            }

            // --- 2) Room: profile user ---
            // Akaun ada dalam Firebase tapi takde dalam phone ni (contoh: install baru)?
            // Buat profile baru dalam Room supaya app boleh simpan data dia.
            var user = repository.getUser(cleanEmail)
            if (user == null) {
                user = UserEntity(email = cleanEmail, name = cleanEmail.substringBefore("@"), password = "")
                repository.insertUser(user)
            }
            startSession(user)
            userMessage = if (user.isAdmin) "Logged in as admin" else "Welcome back, ${user.name}!"
            onResult(null)
        }
    }

    // PROJECT 2: SYARAT PASSWORD KUAT (security)
    // Setiap syarat = (ayat untuk screen, lulus atau tak). Screen tunjuk ✓ / ✗ masa user menaip.
    fun passwordChecks(password: String): List<Pair<String, Boolean>> = listOf(
        "At least 8 characters" to (password.length >= 8),
        "One uppercase letter (A-Z)" to password.any { it.isUpperCase() },
        "One lowercase letter (a-z)" to password.any { it.isLowerCase() },
        "One number (0-9)" to password.any { it.isDigit() },
        "One symbol (! @ # $ % & *)" to password.any { !it.isLetterOrDigit() && !it.isWhitespace() },
        "No spaces" to (password.isNotEmpty() && password.none { it.isWhitespace() })
    )

    // Semua syarat lulus = password kuat.
    fun isStrongPassword(password: String): Boolean = passwordChecks(password).all { it.second }

    // Register = akaun USER je. Admin tak register: akaun admin dicipta dalam Firebase Console,
    // dan profile admin (isAdmin = 1) di-seed dalam Room masa database dicipta.
    fun register(
        name: String, email: String, password: String, confirm: String,
        onResult: (String?) -> Unit
    ) {
        val cleanEmail = email.trim().lowercase()
        val error = when {
            name.isBlank() -> "Please enter your name."
            !cleanEmail.contains("@") || !cleanEmail.contains(".") -> "Please enter a valid email."
            !isStrongPassword(password) -> "Password doesn't meet all the requirements below."
            password != confirm -> "Passwords do not match."
            else -> null
        }
        if (error != null) return onResult(error)

        viewModelScope.launch {
            // --- 1) Firebase Auth: cipta akaun (password disimpan kat server Firebase) ---
            val authError = authRepository.register(cleanEmail, password)
            if (authError != null) {
                onResult(authError)   // contoh: "This email is already registered."
                return@launch
            }

            // --- 2) Room: simpan profile. Password TAK disimpan dalam phone (kosong). ---
            val user = UserEntity(email = cleanEmail, name = name.trim(), password = "")
            repository.insertUser(user)
            startSession(repository.getUser(cleanEmail) ?: user)
            userMessage = "Account created. Welcome, ${user.name}!"
            onResult(null)
        }
    }

    // Lepas login: isi borang Settings & simpan session dalam Room.
    private fun startSession(user: UserEntity) {
        currentEmail = user.email
        isAdmin = user.isAdmin
        userName = user.name
        babyName = user.babyName
        babyGender = user.babyGender
        firstLabour = user.pregnancy == DbValues.FIRST_BABY
        reminders = user.reminders == DbValues.REMINDER_ON
        fallDetection = user.fallDetection == DbValues.FALL_ON
        emergencyName = user.emergencyName
        emergencyPhone = user.emergencyPhone
        profileSaved = false
        weekPreviewOffset = 0
        showLoginPrompt = false
        viewModelScope.launch { repository.saveSession(user.email) }
    }

    // Logout: jadi guest. Data dalam Room TAK padam, cuma tak ditunjuk.
    fun logout() {
        currentEmail = null
        isAdmin = false
        authRepository.signOut()   // PROJECT 2: logout dari Firebase Auth juga
        viewModelScope.launch { repository.clearSession() }
        noteInput = ""; newTaskInput = ""; weightInput = ""; kickCount = 0
        recordFilter = null; recordSearch = ""; recordSort = RecordSort.Newest
        userName = ""; babyName = ""; babyGender = "I do not know yet"
        firstLabour = true; reminders = false; fallDetection = true; profileSaved = false
        emergencyName = ""; emergencyPhone = ""
        weekPreviewOffset = 0
        userMessage = "Logged out"
    }

    // ===== Due date & minggu kehamilan =====
    // Due date demo sampai user pilih sendiri (dari Room, tengok init).
    var dueDateMillis by mutableStateOf(daysFromTodayNoon(280))
        private set
    var isDemoDueDate by mutableStateOf(true)
        private set
    private var weekPreviewOffset by mutableStateOf(0)

    val daysUntilDue get() = utcDay(dueDateMillis) - utcDay(System.currentTimeMillis())
    private val pregnancyDays get() = 280L - daysUntilDue

    val calculatedPregnancyWeek get() = (Math.floorDiv(pregnancyDays, 7L) + 1).coerceIn(1L, 40L).toInt()
    val currentWeek get() = (calculatedPregnancyWeek + weekPreviewOffset).coerceIn(1, 40)
    val trimester get() = trimesterOf(calculatedPregnancyWeek)

    fun previousWeek() { if (currentWeek > 1) weekPreviewOffset-- }
    fun nextWeek() { if (currentWeek < 40) weekPreviewOffset++ }

    // Simpan due date dalam table users.
    fun updateDueDate(millis: Long) {
        dueDateMillis = millis
        isDemoDueDate = false
        weekPreviewOffset = 0
        val user = currentUser.value ?: return
        viewModelScope.launch { repository.updateUser(user.copy(dueDateMillis = millis)) }
        userMessage = "Due date updated"
    }

    val dueDateText get() = formatDate(dueDateMillis)

    // Contoh "6 Nov - 12 Nov". Minggu 1 mula 280 hari sebelum due.
    val weekDateRange: String
        get() {
            val start = Calendar.getInstance().apply {
                timeInMillis = dueDateMillis
                add(Calendar.DAY_OF_YEAR, -280 + (currentWeek - 1) * 7)
            }
            val end = (start.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 6) }
            val f = SimpleDateFormat("d MMM", Locale.ENGLISH)
            return "${f.format(start.time)} - ${f.format(end.time)}"
        }

    // Lebihan hari dalam minggu (0-6). Masa preview minggu lain, kira 0.
    private val extraDays get() = if (weekPreviewOffset == 0) Math.floorMod(pregnancyDays, 7L) else 0L
    val gestationalAgeText get() = "${currentWeek - 1}w ${extraDays}d"
    val pregnancyDayText get() = "Day ${(currentWeek - 1) * 7 + extraDays + 1}"

    // Calendar: tarikh ni trimester berapa? null = luar kehamilan.
    fun trimesterForDate(millis: Long): Int? {
        val day = 280L - (utcDay(dueDateMillis) - utcDay(millis))
        return if (day in 0L..279L) trimesterOf((day / 7 + 1).toInt()) else null
    }

    private fun utcDay(millis: Long): Long {
        val local = Calendar.getInstance().apply { timeInMillis = millis }
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(local.get(Calendar.YEAR), local.get(Calendar.MONTH), local.get(Calendar.DAY_OF_MONTH))
        }
        return utc.timeInMillis / 86_400_000L
    }

    // ===== Health logs - table health_logs =====
    val myLogs: StateFlow<List<HealthLog>> =
        forUser(emptyList()) { repository.getLogsStream(it) }
            .map { list -> list.map { it.toHealthLog() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val nextAppointment: StateFlow<HealthLog?> =
        myLogs.map { logs ->
            logs.filter { it.type == LogType.Appointment && !it.isDone && it.dateMillis >= startOfToday() }
                .minByOrNull { it.dateMillis }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun findLog(id: Int) = myLogs.value.find { it.id == id }

    // Add (editId = null) atau Edit. Check setiap kotak dulu.
    // Return errors: kalau isValid, maksudnya dah simpan.
    fun saveAppointment(
        editId: Int?, title: String, place: String, dateMillis: Long, time: String, notes: String
    ): AppointmentErrors {
        val email = currentEmail ?: return AppointmentErrors(title = "Please log in first")
        val errors = AppointmentErrors(
            title = if (title.isBlank()) "Enter the appointment name" else null,
            place = if (place.isBlank()) "Enter the clinic or hospital" else null,
            date = if (editId == null && dateMillis < startOfToday()) "Date cannot be in the past" else null,
            time = if (time.isBlank()) "Pick a time" else null
        )
        if (!errors.isValid) return errors

        if (editId == null) {
            viewModelScope.launch {
                repository.insertLog(
                    HealthLogEntity(
                        ownerEmail = email, type = LogType.Appointment.name, title = title.trim(),
                        dateMillis = dateMillis, place = place.trim(), time = time, notes = notes.trim()
                    )
                )
            }
            userMessage = "Appointment saved"
        } else {
            val old = findLog(editId) ?: return errors
            viewModelScope.launch {
                repository.updateLog(
                    old.copy(title = title.trim(), place = place.trim(), dateMillis = dateMillis,
                        time = time, notes = notes.trim()).toEntity()
                )
            }
            userMessage = "Appointment updated"
        }
        return errors
    }

    fun addSymptomLog(symptoms: List<String>, dateMillis: Long, notes: String): String? {
        val email = currentEmail ?: return "Please log in first."
        if (symptoms.isEmpty()) return "Please tick at least one symptom."
        viewModelScope.launch {
            repository.insertLog(
                HealthLogEntity(
                    ownerEmail = email, type = LogType.Symptom.name, title = "Symptom log",
                    dateMillis = dateMillis, symptoms = symptoms.joinToString("|"), notes = notes.trim(),
                    status = DbValues.RECORDED
                )
            )
        }
        userMessage = "Symptom log saved"
        return null
    }

    fun toggleAppointmentDone(id: Int) {
        val log = findLog(id) ?: return
        viewModelScope.launch { repository.updateLog(log.copy(isDone = !log.isDone).toEntity()) }
        userMessage = if (log.isDone) "Marked as not attended" else "Marked as attended"
    }

    fun deleteLog(id: Int) {
        viewModelScope.launch { repository.deleteLog(id) }
        userMessage = "Record deleted"
    }

    // ===== My Records: filter, carian & susunan =====
    var recordFilter by mutableStateOf<LogType?>(null)   // null = All
    var recordSort by mutableStateOf(RecordSort.Newest)
    var recordSearch by mutableStateOf("")

    // Gabung data Room + pilihan user. Mana-mana berubah, senarai update sendiri.
    val shownRecords: StateFlow<List<HealthLog>> =
        combine(myLogs, snapshotFlow { Triple(recordFilter, recordSort, recordSearch.trim()) }) { logs, (filter, sort, q) ->
            val list = logs
                .filter { filter == null || it.type == filter }
                .filter { log ->
                    q.isEmpty() || log.title.contains(q, true) || log.place.contains(q, true) ||
                            log.notes.contains(q, true) || log.symptoms.any { it.contains(q, true) }
                }
            if (sort == RecordSort.Newest) list.sortedByDescending { it.dateMillis }
            else list.sortedBy { it.dateMillis }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ===== Personal note - table journal_entries =====
    var noteInput by mutableStateOf("")
        private set

    fun updateNote(newNote: String) { noteInput = newNote }

    // Note terbaru user ni.
    val savedJournal: StateFlow<NoteData> =
        forUser(emptyList()) { repository.getJournalStream(it) }
            .map { list -> list.firstOrNull()?.let { NoteData(it.note, it.date, it.time) } ?: NoteData() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, NoteData())

    fun saveJournal(date: String, time: String) {
        val email = currentEmail ?: return
        if (noteInput.isBlank()) { userMessage = "Write something first"; return }
        val text = noteInput.trim()
        viewModelScope.launch { repository.insertJournal(JournalEntity(ownerEmail = email, note = text, date = date, time = time)) }
        noteInput = ""
        userMessage = "Note saved"
    }

    // ===== Checklist (task dari input user) - table checklist_items =====
    // Kategori checklist dari Room (table checklist_categories). Admin yang tambah.
    // User pilih kategori guna chip, sama macam projek.
    val checklistCategories: StateFlow<List<String>> =
        repository.getChecklistCategoriesStream().map { list -> list.map { it.name } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    var newTaskInput by mutableStateOf("")
    var newTaskCategory by mutableStateOf("")

    private val checklistItems: StateFlow<List<ChecklistItem>> =
        forUser(emptyList()) { repository.getChecklistStream(it) }
            .map { list -> list.map { it.toChecklistItem() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Semua kiraan checklist buat sekali kat sini.
    val checklistUiState: StateFlow<ChecklistUiState> =
        combine(checklistItems, checklistCategories) { items, categories ->
            val done = items.count { it.isCompleted }
            val total = items.size
            ChecklistUiState(
                // Kumpul ikut kategori, buang kumpulan yang kosong.
                groups = categories
                    .map { cat -> cat to items.filter { it.category == cat } }
                    .filter { it.second.isNotEmpty() },
                completedCount = done,
                totalCount = total,
                progress = if (total > 0) done.toFloat() / total else 0f,
                summary = if (total == 0) "No tasks yet" else "$done of $total completed"
            )
        }.stateIn(viewModelScope, SharingStarted.Eagerly, ChecklistUiState())

    fun addChecklistTask() {
        if (!requireLogin()) return
        val email = currentEmail ?: return
        val name = newTaskInput.trim()
        val category = newTaskCategory
        userMessage = when {
            name.isBlank() -> "Type a task first"
            category.isBlank() -> "Pick a category"
            checklistItems.value.any { it.taskName.equals(name, true) } -> "Task already exists"
            else -> {
                viewModelScope.launch {
                    repository.insertChecklistItem(ChecklistEntity(ownerEmail = email, taskName = name, category = category))
                }
                newTaskInput = ""
                "Task added"
            }
        }
    }

    fun toggleChecklistItem(id: Int) {
        if (!requireLogin()) return
        val email = currentEmail ?: return
        val item = checklistItems.value.find { it.id == id } ?: return
        viewModelScope.launch {
            repository.updateChecklistItem(
                ChecklistEntity(
                    id = item.id, ownerEmail = email, taskName = item.taskName, category = item.category,
                    status = if (item.isCompleted) DbValues.PENDING else DbValues.DONE   // tukar status
                )
            )
        }
    }

    fun deleteChecklistItem(id: Int) {
        if (!requireLogin()) return
        viewModelScope.launch { repository.deleteChecklistItem(id) }
        userMessage = "Task deleted"
    }

    fun resetChecklist() {
        if (!requireLogin()) return
        val email = currentEmail ?: return
        viewModelScope.launch { repository.resetChecklist(email) }
    }

    // ===== Profile / Settings - table users =====
    var userName by mutableStateOf("")
    var babyName by mutableStateOf("")
    var babyGender by mutableStateOf("I do not know yet")
    var firstLabour by mutableStateOf(true)
    var reminders by mutableStateOf(false)
    var fallDetection by mutableStateOf(true)   // PROJECT 2: on/off Fall Detection
    var emergencyName by mutableStateOf("")     // PROJECT 2: emergency contact
    var emergencyPhone by mutableStateOf("")

    // Nombor telefon sah: 9-15 digit, boleh mula dengan +. Contoh 0123456789 / +60123456789
    fun isValidPhone(phone: String): Boolean = Regex("^\\+?[0-9]{9,15}$").matches(phone.replace(" ", "").replace("-", ""))

    var profileSaved by mutableStateOf(false)
        private set

    // Diisi dari Room (tengok init).
    var savedUserName by mutableStateOf("")
        private set
    var savedBabyName by mutableStateOf("")
        private set

    fun saveProfile() {
        val user = currentUser.value ?: return
        val phone = emergencyPhone.replace(" ", "").replace("-", "")
        if (phone.isNotEmpty() && !isValidPhone(phone)) {
            userMessage = "Emergency phone number is not valid"
            return
        }
        val updated = user.copy(
            name = userName.trim().ifBlank { user.name }, babyName = babyName.trim(),
            babyGender = babyGender,
            pregnancy = if (firstLabour) DbValues.FIRST_BABY else DbValues.NOT_FIRST_BABY,
            reminders = if (reminders) DbValues.REMINDER_ON else DbValues.REMINDER_OFF,
            fallDetection = if (fallDetection) DbValues.FALL_ON else DbValues.FALL_OFF,
            emergencyName = emergencyName.trim(),
            emergencyPhone = phone
        )
        userName = updated.name
        profileSaved = true
        viewModelScope.launch { repository.updateUser(updated) }
        userMessage = "Settings saved"
    }

    fun markProfileEdited() { profileSaved = false }

    // ===== Tools: berat (Room) & tendangan (memori) =====
    var weightInput by mutableStateOf("")

    val weightRecords: StateFlow<List<WeightRecord>> =
        forUser(emptyList()) { repository.getWeightsStream(it) }
            .map { list -> list.map { WeightRecord(it.kilograms, it.recordedAt) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val latestWeight: StateFlow<Double?> =
        weightRecords.map { it.lastOrNull()?.kilograms }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    // Beza berat terkini dengan yang pertama.
    val weightChange: StateFlow<Double?> =
        weightRecords.map { if (it.size >= 2) it.last().kilograms - it.first().kilograms else null }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun saveWeight() {
        val email = currentEmail ?: return
        val kg = weightInput.toDoubleOrNull()
        if (kg == null || kg <= 0 || kg >= 500) { userMessage = "Enter a weight between 1 and 499 kg"; return }
        viewModelScope.launch { repository.insertWeight(WeightEntity(ownerEmail = email, kilograms = kg)) }
        weightInput = ""
        userMessage = "Weight saved"
    }

    var kickCount by mutableStateOf(0)
        private set
    fun addKick() { kickCount++ }
    fun resetKicks() { kickCount = 0 }

    // ===== Favorites - table favorites =====
    val favoriteIds: StateFlow<Set<String>> =
        forUser(emptyList()) { repository.getFavoritesStream(it) }
            .map { list -> list.map { it.articleId }.toSet() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    fun toggleFavorite(id: String) {
        val email = currentEmail ?: return
        val isFav = id in favoriteIds.value
        viewModelScope.launch {
            if (isFav) repository.removeFavorite(email, id) else repository.addFavorite(email, id)
        }
        userMessage = if (isFav) "Removed from Favorites" else "Added to Favorites"
    }

    // ===== Artikel =====
    // SEMUA artikel datang dari table articles (admin upload). Takde artikel tetap dalam kod.
    // Topik artikel (table topics). Admin tambah sendiri.
    val topics: StateFlow<List<String>> =
        repository.getTopicsStream().map { list -> list.map { it.name } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val articles: StateFlow<List<PregnancyArticle>> =
        repository.getArticlesStream()
            .map { list -> list.map { it.toArticle() } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun findArticle(id: String) = articles.value.find { it.id == id }

    // Kad topik kat Home: gambar = gambar artikel terbaru dalam topik tu (kalau ada).
    val topicCards: StateFlow<List<TopicCard>> =
        combine(topics, articles) { names, list ->
            names.map { name ->
                TopicCard(name, list.firstOrNull { it.category == name && it.imageUri != null }?.imageUri)
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // ===== Simptom (table symptoms) =====
    val symptoms: StateFlow<List<SymptomOption>> =
        repository.getSymptomsStream().map { list -> list.map { SymptomOption(it.name, it.isWarningSign) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Nama simptom yang tanda bahaya. Screen guna untuk cari warning.
    val warningNames: StateFlow<Set<String>> =
        symptoms.map { list -> list.filter { it.isWarningSign }.map { it.name }.toSet() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptySet())

    // ===== Admin =====
    // Semua favorite dari SEMUA user, untuk kira berapa orang save.
    private val allFavorites: StateFlow<List<FavoriteEntity>> =
        repository.getAllFavoritesStream()
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // articleId -> berapa user save. Contoh: {"admin_1" = 2}
    val saveCounts: StateFlow<Map<String, Int>> =
        allFavorites.map { list -> list.groupingBy { it.articleId }.eachCount() }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // Artikel yang admin upload je.
    val adminArticles: StateFlow<List<PregnancyArticle>> =
        articles.map { list -> list.filter { it.addedByAdmin } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Profile semua user biasa + bilangan rekod & favorite setiap satu.
    val userProfiles: StateFlow<List<AdminUserProfile>> =
        combine(
            repository.getAllUsersStream(),
            repository.getAllLogsStream(),
            allFavorites
        ) { users, logs, favs ->
            users.filter { !it.isAdmin }.map { u ->
                AdminUserProfile(
                    name = u.name,
                    email = u.email,
                    babyName = u.babyName,
                    dueDateMillis = u.dueDateMillis,
                    recordCount = logs.count { it.ownerEmail == u.email },
                    favoriteCount = favs.count { it.ownerEmail == u.email }
                )
            }
        }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Upload artikel baru -> insert dalam table articles. null = berjaya.
    fun addArticle(title: String, category: String, body: String, imageUri: String?): String? {
        if (!isAdmin) return "Admin only."
        when {
            title.isBlank() -> return "Enter a title."
            body.trim().length < 20 -> return "Article must be at least 20 characters."
            articles.value.any { it.title.equals(title.trim(), true) } -> return "This title already exists."
        }
        val entity = ArticleEntity(
            id = "admin_${System.currentTimeMillis()}",
            category = category,
            title = title.trim(),
            body = body.trim(),
            imageUri = imageUri
        )
        viewModelScope.launch { repository.insertArticle(entity) }
        userMessage = "Article published"
        return null
    }

    fun deleteArticle(id: String) {
        if (!isAdmin) return
        viewModelScope.launch { repository.deleteArticle(id) }
        userMessage = "Article deleted"
    }

    // ----- Admin: topik -----
    fun addTopic(name: String): String? {
        if (!isAdmin) return "Admin only."
        val clean = name.trim().lowercase()
        if (clean.isBlank()) return "Enter a topic name."
        if (clean in topics.value) return "Topic already exists."
        viewModelScope.launch { repository.insertTopic(TopicEntity(name = clean)) }
        userMessage = "Topic added"
        return null
    }

    // Tak boleh padam topik yang masih ada artikel.
    fun deleteTopic(name: String) {
        if (!isAdmin) return
        if (articles.value.any { it.category == name }) {
            userMessage = "Delete the articles in this topic first"
            return
        }
        viewModelScope.launch { repository.deleteTopic(name) }
        userMessage = "Topic deleted"
    }

    // ----- Admin: kategori checklist -----
    fun addChecklistCategory(name: String): String? {
        if (!isAdmin) return "Admin only."
        val clean = name.trim()
        if (clean.isBlank()) return "Enter a category name."
        if (checklistCategories.value.any { it.equals(clean, true) }) return "Category already exists."
        viewModelScope.launch { repository.insertChecklistCategory(ChecklistCategoryEntity(name = clean)) }
        userMessage = "Category added"
        return null
    }

    // Tak boleh padam kategori yang masih ada task user.
    fun deleteChecklistCategory(name: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            if (repository.countTasksInCategory(name) > 0) {
                userMessage = "Users still have tasks in this category"
            } else {
                repository.deleteChecklistCategory(name)
                userMessage = "Category deleted"
            }
        }
    }

    // ----- Admin: simptom -----
    fun addSymptom(name: String, isWarningSign: Boolean): String? {
        if (!isAdmin) return "Admin only."
        val clean = name.trim()
        if (clean.isBlank()) return "Enter a symptom."
        if (symptoms.value.any { it.name.equals(clean, true) }) return "Symptom already exists."
        viewModelScope.launch { repository.insertSymptom(
            SymptomEntity(clean, if (isWarningSign) DbValues.WARNING_SIGN else DbValues.COMMON)
        ) }
        userMessage = "Symptom added"
        return null
    }

    fun deleteSymptom(name: String) {
        if (!isAdmin) return
        viewModelScope.launch { repository.deleteSymptom(name) }
        userMessage = "Symptom deleted"
    }

    // =====================================================
    // PROJECT 2: HOSPITAL TERDEKAT (Sensor GPS + Web API + Room)
    // =====================================================

    // Keadaan screen (macam marsUiState dalam codelab Mars Photos).
    // mutableStateOf: bila nilai bertukar, screen yang baca terus recompose.
    var hospitalUiState: HospitalUiState by mutableStateOf(HospitalUiState.Idle)
        private set

    // Radius carian dalam km. Screen boleh tukar (5 / 10 / 20 km).
    var searchRadiusKm by mutableStateOf(10)
        private set

    fun updateSearchRadius(km: Int) { searchRadiusKm = km }

    // Screen panggil ni lepas user bagi permission lokasi.
    // 1) Sensor GPS bagi latitude/longitude  2) Web API cari hospital  3) papar ikut jarak
    fun findNearbyHospitals() {
        viewModelScope.launch {
            // --- 1) SENSOR GPS ---
            hospitalUiState = HospitalUiState.Loading("Getting your location…")
            val location = try {
                locationHelper.getCurrentLocation()
            } catch (e: Exception) {
                null
            }
            if (location == null) {
                hospitalUiState = HospitalUiState.Error("Can't get your location. Turn on Location and try again.")
                return@launch
            }

            // --- 2) WEB API (try/catch macam getMarsPhotos() dalam codelab) ---
            hospitalUiState = HospitalUiState.Loading("Searching hospitals near you…")
            hospitalUiState = try {
                val hospitals = hospitalRepository.getNearbyHospitals(
                    latitude = location.latitude,
                    longitude = location.longitude,
                    radiusMeters = searchRadiusKm * 1000
                )
                if (hospitals.isEmpty()) {
                    HospitalUiState.Error("No hospitals found within $searchRadiusKm km. Try a bigger radius.")
                } else {
                    HospitalUiState.Success(hospitals, location.latitude, location.longitude)
                }
            } catch (e: IOException) {
                // Takde internet. Hospital yang disimpan (Room) masih boleh guna.
                HospitalUiState.Error("No internet connection. Your saved hospitals still work below.")
            } catch (e: HttpException) {
                // Server bagi error (contoh 429 = terlalu banyak request, 504 = server sibuk).
                HospitalUiState.Error("Map server is busy (error ${e.code()}). Please try again.")
            } catch (e: SerializationException) {
                // JSON dari server tak sama bentuk dengan data class kita.
                HospitalUiState.Error("Couldn't read the map data. Please try again.")
            }
        }
    }

    // --- 3) ROOM: hospital yang user simpan (boleh buka tanpa internet) ---
    val savedHospitals: StateFlow<List<Hospital>> =
        forUser(emptyList()) { repository.getSavedHospitalsStream(it) }
            .map { list ->
                list.map {
                    Hospital(it.osmId, it.name, it.type, it.phone, it.address, it.latitude, it.longitude)
                }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun isHospitalSaved(osmId: Long): Boolean = savedHospitals.value.any { it.osmId == osmId }

    fun toggleSaveHospital(hospital: Hospital) {
        val email = currentEmail ?: return
        val alreadySaved = isHospitalSaved(hospital.osmId)
        viewModelScope.launch {
            if (alreadySaved) {
                repository.deleteSavedHospital(email, hospital.osmId)
            } else {
                repository.saveHospital(
                    SavedHospitalEntity(
                        ownerEmail = email,
                        osmId = hospital.osmId,
                        name = hospital.name,
                        type = hospital.type,
                        phone = hospital.phone,
                        address = hospital.address,
                        latitude = hospital.latitude,
                        longitude = hospital.longitude
                    )
                )
            }
        }
        userMessage = if (alreadySaved) "Removed from saved hospitals" else "Hospital saved (works offline)"
    }

    // =====================================================
    // PROJECT 2: COMMUNITY (Firebase Firestore + Room) - macam social media
    //   Post, Like, Komen -> Firestore (semua user nampak)
    //   Save (bookmark)    -> Room (peribadi, boleh baca tanpa internet)
    // =====================================================

    val isCommunityAvailable: Boolean get() = communityRepository.isAvailable

    var communityError by mutableStateOf<String?>(null)
        private set

    // Post dari SEMUA user, real-time dari cloud.
    val communityPosts: StateFlow<List<CommunityPost>> =
        communityRepository.getPostsStream()
            .catch { error ->
                communityError = error.message ?: "Can't load community posts."
                emit(emptyList())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    // ---------- Buat post ----------
    // null = berjaya, kalau tak return mesej error untuk bawah kotak.
    fun postToCommunity(type: String, text: String, hospitalName: String = ""): String? {
        val email = currentEmail ?: return "Please log in first."
        val cleanText = text.trim()
        when {
            !communityRepository.isAvailable -> return "Community is not set up yet."
            cleanText.length < 5 -> return "Write at least 5 characters."
            cleanText.length > 300 -> return "Keep it under 300 characters."
        }
        val post = CommunityPost(
            authorName = savedUserName.ifBlank { "Mum" },
            authorEmail = email,
            type = type,
            text = cleanText,
            hospitalName = hospitalName
        )
        viewModelScope.launch {
            try {
                communityRepository.addPost(post)
                userMessage = "Shared with the community"
            } catch (e: Exception) {
                userMessage = "Couldn't post. Check your internet."
            }
        }
        return null
    }

    // User boleh padam post dia sendiri je.
    fun canDeletePost(post: CommunityPost): Boolean = post.authorEmail == currentEmail

    fun deletePost(post: CommunityPost) {
        if (!canDeletePost(post)) return
        viewModelScope.launch {
            try {
                communityRepository.deletePost(post.id)
                userMessage = "Post deleted"
            } catch (e: Exception) {
                userMessage = "Couldn't delete. Check your internet."
            }
        }
    }

    // ---------- Like ----------
    fun isLikedByMe(post: CommunityPost): Boolean {
        val email = currentEmail ?: return false
        return email in post.likedBy
    }

    fun toggleLike(post: CommunityPost) {
        val email = currentEmail ?: return
        val like = email !in post.likedBy   // belum like -> like, dah like -> unlike
        viewModelScope.launch {
            try {
                communityRepository.setLike(post.id, email, like)
            } catch (e: Exception) {
                userMessage = "Couldn't update like. Check your internet."
            }
        }
    }

    // ---------- Save / bookmark (ROOM) ----------
    val savedPosts: StateFlow<List<CommunityPost>> =
        forUser(emptyList()) { repository.getSavedPostsStream(it) }
            .map { list ->
                list.map {
                    CommunityPost(
                        id = it.postId,
                        authorName = it.authorName,
                        authorEmail = "",
                        type = it.type,
                        text = it.text,
                        hospitalName = it.hospitalName,
                        createdAt = it.createdAt
                    )
                }
            }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    fun isPostSaved(postId: String): Boolean = savedPosts.value.any { it.id == postId }

    fun toggleSavePost(post: CommunityPost) {
        val email = currentEmail ?: return
        val alreadySaved = isPostSaved(post.id)
        viewModelScope.launch {
            if (alreadySaved) {
                repository.deleteSavedPost(email, post.id)
            } else {
                repository.savePost(
                    SavedPostEntity(
                        ownerEmail = email,
                        postId = post.id,
                        authorName = post.authorName,
                        type = post.type,
                        text = post.text,
                        hospitalName = post.hospitalName,
                        createdAt = post.createdAt
                    )
                )
            }
        }
        userMessage = if (alreadySaved) "Removed from saved" else "Post saved (works offline)"
    }

    // ---------- Komen ----------
    // Screen Post Detail panggil ni untuk dengar komen satu post (real-time).
    fun commentsFor(postId: String): Flow<List<PostComment>> =
        communityRepository.getCommentsStream(postId).catch { emit(emptyList()) }

    // null = berjaya
    fun addComment(postId: String, text: String): String? {
        val email = currentEmail ?: return "Please log in first."
        val cleanText = text.trim()
        when {
            !communityRepository.isAvailable -> return "Community is not set up yet."
            cleanText.isEmpty() -> return "Write a comment first."
            cleanText.length > 200 -> return "Keep it under 200 characters."
        }
        val comment = PostComment(
            authorName = savedUserName.ifBlank { "Mum" },
            authorEmail = email,
            text = cleanText
        )
        viewModelScope.launch {
            try {
                communityRepository.addComment(postId, comment)
            } catch (e: Exception) {
                userMessage = "Couldn't send comment. Check your internet."
            }
        }
        return null
    }

    fun canDeleteComment(comment: PostComment): Boolean = comment.authorEmail == currentEmail

    fun deleteComment(postId: String, comment: PostComment) {
        if (!canDeleteComment(comment)) return
        viewModelScope.launch {
            try {
                communityRepository.deleteComment(postId, comment.id)
                userMessage = "Comment deleted"
            } catch (e: Exception) {
                userMessage = "Couldn't delete. Check your internet."
            }
        }
    }

    // =====================================================
    // PROJECT 2: FALL DETECTION (sensor accelerometer)
    // Sensor jalan dalam FallDetectionService (walaupun app tutup).
    // Service yang simpan rekod dalam Room. ViewModel cuma baca rekod untuk dipapar.
    // =====================================================

    val fallEvents: StateFlow<List<FallEvent>> =
        forUser(emptyList()) { repository.getFallEventsStream(it) }
            .map { list -> list.map { FallEvent(it.id, it.response, it.happenedAt) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // =====================================================
    // PROJECT 2: BUMP DIARY (sensor camera)
    // Gambar disimpan sebagai fail, Room simpan alamat fail + minggu + nota.
    // =====================================================

    val bumpPhotos: StateFlow<List<BumpPhoto>> =
        forUser(emptyList()) { repository.getBumpPhotosStream(it) }
            .map { list -> list.map { BumpPhoto(it.id, it.week, it.photoPath, it.note, it.takenAt) } }
            .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    // Minggu kehamilan sebenar (bukan minggu yang user tengah preview kat Home).
    val diaryWeek: Int get() = calculatedPregnancyWeek

    // null = berjaya
    fun addBumpPhoto(photoPath: String, note: String): String? {
        val email = currentEmail ?: return "Please log in first."
        if (note.length > 150) return "Keep the note under 150 characters."
        viewModelScope.launch {
            repository.insertBumpPhoto(
                BumpPhotoEntity(ownerEmail = email, week = diaryWeek, photoPath = photoPath, note = note.trim())
            )
        }
        userMessage = "Week $diaryWeek photo saved"
        return null
    }

    fun deleteBumpPhoto(photo: BumpPhoto) {
        viewModelScope.launch { repository.deleteBumpPhoto(photo.id) }
        userMessage = "Photo deleted"
    }

    // ===== Init =====
    init {
        // (a) Data akaun dalam Room berubah -> update nama & due date kat skrin.
        viewModelScope.launch {
            currentUser.collect { user ->
                savedUserName = user?.name.orEmpty()
                savedBabyName = user?.babyName.orEmpty()
                dueDateMillis = user?.dueDateMillis ?: daysFromTodayNoon(280)
                isDemoDueDate = user?.dueDateMillis == null
            }
        }

        // (b) Buka balik app: kalau tadi ada yang login, terus masuk akaun tu.
        // PROJECT 2: Firebase Auth pun mesti masih login akaun yang sama.
        viewModelScope.launch {
            repository.getSession()?.let { session ->
                if (authRepository.currentEmail == session.email) {
                    repository.getUser(session.email)?.let { startSession(it) }
                } else {
                    repository.clearSession()   // Firebase dah logout -> kena login semula
                }
            }
        }
    }
}
