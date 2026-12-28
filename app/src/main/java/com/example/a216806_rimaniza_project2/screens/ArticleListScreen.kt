package com.example.a216806_rimaniza_project2

// Senarai artikel untuk SATU kategori (dibuka dari kad topik kat Home).
// Semua artikel datang dari table articles (admin upload), bukan dari kod.

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun ArticleListScreen(
    category: String,
    viewModel: BumpTrackerViewModel,
    onBack: () -> Unit,
    onOpenArticle: (String) -> Unit
) {
    // Data dari Room (StateFlow -> State), tapis ikut kategori.
    val articles by viewModel.articles.collectAsState()
    val list = articles.filter { it.category == category }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        TextButton(onClick = onBack) { Text("← Back") }
        Text(
            category.replaceFirstChar { it.uppercase() },
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )

        if (list.isEmpty()) Text("No articles here yet. Check back soon!")

        list.forEach { article ->
            Card(onClick = { onOpenArticle(article.id) }, modifier = Modifier.fillMaxWidth()) {
                ArticlePhoto(article)
                Column(Modifier.padding(14.dp)) {
                    Text(article.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Read article →", color = MaterialTheme.colorScheme.primary)
                }
            }
        }
    }
}
