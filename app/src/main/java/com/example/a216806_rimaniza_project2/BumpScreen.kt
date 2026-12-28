package com.example.a216806_rimaniza_project2

// Nama projek ni keluar kecil-kecil kat bawah Settings (VSR nak nama projek nampak).
// Format: NoMatrik_Nama_Instructor
const val PROJECT_NAME = "A216806_RIMANIZA_Project2"

// Semua nama route kita kumpul kat sini, macam cara enum dalam codelab.
enum class BumpScreen(val route: String) {
    // Bahagian akaun
    Login("login"),
    Register("register"),

    // Menu utama (yang ada bottom bar)
    Home("home"),
    Calendar("calendar"),
    Tools("tools"),
    Checklists("checklists"),
    Settings("settings"),

    // Screen health log
    HealthCheck("health_check"),
    Records("records"),
    AddLog("add_log"),
    LogDetail("log_detail"),

    // Bahagian artikel
    Favorites("favorites"),
    Article("article"),
    ArticleList("article_list"),   // senarai artikel ikut kategori (dari kad topik Home)

    // PROJECT 2: screen baru
    Hospitals("hospitals"),        // SOS: hospital terdekat (GPS + Web API + Room)
    Community("community"),        // tips & review dari semua ibu (Firebase Firestore)
    PostDetail("post_detail"),
    BumpDiary("bump_diary"),       // gambar perut setiap minggu (sensor camera)     // satu post + komen. Route penuh: "post_detail/{postId}"

    // Screen admin (bottom bar sendiri: Articles, Symptoms, Checklist, Users, Settings)
    AdminArticles("admin_articles"),
    AdminSymptoms("admin_symptoms"),   // admin urus simptom Health Check
    AdminChecklist("admin_checklist"), // admin urus kategori checklist
    AdminUsers("admin_users");

    // Article ada ID sendiri, jadi route dia ada bahagian tambahan.
    fun articleRoute(id: String): String = "${Article.route}/$id"

    // Contoh "article_list/nutrition"
    fun articleListRoute(category: String): String = "${ArticleList.route}/$category"

    // Sama macam artikel: "log_detail/3" maksudnya buka log ID 3.
    fun logDetailRoute(id: Int): String = "${LogDetail.route}/$id"

    // PROJECT 2: buka satu post Community, contoh "post_detail/Ab12Cd".
    fun postDetailRoute(postId: String): String = "${PostDetail.route}/$postId"

    // Edit appointment guna screen AddLog yang sama: "add_log?logId=3".
    // Tanda ? maksudnya argument ni OPTIONAL (takde = mode tambah baru).
    fun editLogRoute(id: Int): String = "${AddLog.route}?logId=$id"
}