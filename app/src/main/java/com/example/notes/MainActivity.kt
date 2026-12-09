package com.example.notes

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            NotesTheme {
                NotesApp()
            }
        }
    }
}

@Composable
fun NotesTheme(darkTheme: Boolean = true, dynamicColor: Boolean = true, content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colorScheme, content = content)
}

private sealed interface Screen {
    object Home : Screen
    data class Editor(val title: String) : Screen
}

@Composable
private fun NotesApp() {
    val context = LocalContext.current
    val store = remember { NoteStore(context) }
    var screen by remember { mutableStateOf<Screen>(Screen.Home) }
    var refreshKey by remember { mutableIntStateOf(0) }
    when (val s = screen) {
        Screen.Home -> HomeScreen(store = store, refreshKey = refreshKey, onOpen = { title -> screen = Screen.Editor(title) }, onCreate = {
            val t = store.createNewNote()
            refreshKey++
            screen = Screen.Editor(t)
        })
        is Screen.Editor -> key(s.title) {
            EditorScreen(store = store, initialTitle = s.title, onBack = {
                refreshKey++
                screen = Screen.Home
            }, onOpenWikilink = { target ->
                val actual = store.ensureNote(target)
                refreshKey++
                screen = Screen.Editor(actual)
            })
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HomeScreen(store: NoteStore, refreshKey: Int, onOpen: (String) -> Unit, onCreate: () -> Unit) {
    var query by remember { mutableStateOf("") }
    val notes = remember(refreshKey, query) {
        store.listNotes().filter { query.isBlank() || it.title.contains(query, true) || it.content.contains(query, true) }
    }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Notes") })
    }, floatingActionButton = {
        FloatingActionButton(onClick = onCreate) {
            Icon(Icons.Filled.Add, contentDescription = "New note")
        }
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp)) {
            OutlinedTextField(value = query, onValueChange = { query = it }, placeholder = { Text("Search notes") }, leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") }, trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear") }
                }
            }, singleLine = true, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp), shape = RoundedCornerShape(24.dp))
            if (notes.isEmpty()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (query.isBlank()) "No notes yet" else "No results found", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        Text("Tap + to create a note.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 80.dp)) {
                    items(notes, key = { it.title }) { note ->
                        Card(modifier = Modifier.fillMaxWidth().clickable { onOpen(note.title) }) {
                            Column(Modifier.padding(16.dp)) {
                                Text(note.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                val snippet = note.content.lineSequence().map { it.trim() }.firstOrNull { it.isNotEmpty() } ?: "Empty note"
                                Text(snippet, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                Text(formatDate(note.modified), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditorScreen(store: NoteStore, initialTitle: String, onBack: () -> Unit, onOpenWikilink: (String) -> Unit) {
    var title by remember { mutableStateOf(initialTitle) }
    var savedTitle by remember { mutableStateOf(initialTitle) }
    var content by remember { mutableStateOf(store.read(initialTitle)) }
    var preview by remember { mutableStateOf(false) }
    var showDelete by remember { mutableStateOf(false) }
    var savedIndicator by remember { mutableStateOf("Saved") }
    var refreshKey by remember { mutableIntStateOf(0) }
    fun flushSave() {
        val ns = store.save(savedTitle, title.ifBlank { "Untitled" }, content)
        savedTitle = ns
        if (ns != title.trim()) title = ns
    }
    BackHandler { flushSave(); onBack() }
    LaunchedEffect(title, content) {
        savedIndicator = "Saving..."
        delay(600)
        val newSaved = store.save(savedTitle, title.ifBlank { "Untitled" }, content)
        savedTitle = newSaved
        if (newSaved != title.trim()) {
            title = newSaved
        }
        savedIndicator = "Saved"
        refreshKey++
    }
    val backlinks = remember(savedTitle, refreshKey) { store.backlinks(savedTitle) }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Edit note", maxLines = 1) }, navigationIcon = {
            IconButton(onClick = { flushSave(); onBack() }) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
        }, actions = {
            IconButton(onClick = { preview = !preview }) {
                Icon(if (preview) Icons.Filled.Edit else Icons.Filled.Visibility, contentDescription = if (preview) "Edit" else "Preview")
            }
            IconButton(onClick = { showDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete note") }
        })
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            TextField(value = title, onValueChange = { title = it }, placeholder = { Text("Title") }, textStyle = MaterialTheme.typography.headlineSmall, modifier = Modifier.fillMaxWidth(), colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent), singleLine = true)
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(if (preview) "Preview - tap wikilinks to follow" else "Markdown - use [[Wikilink]] to link", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(savedIndicator, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            HorizontalDivider()
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (preview) {
                    MarkdownPreview(content = content, onWikilink = { target -> flushSave(); onOpenWikilink(target) }, modifier = Modifier.fillMaxSize())
                } else {
                    OutlinedTextField(value = content, onValueChange = { content = it }, placeholder = { Text("Start writing in Markdown...") }, modifier = Modifier.fillMaxSize().padding(12.dp), textStyle = MaterialTheme.typography.bodyLarge)
                }
            }
            HorizontalDivider()
            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Text("Backlinks", style = MaterialTheme.typography.titleSmall)
                Spacer(Modifier.height(4.dp))
                if (backlinks.isEmpty()) {
                    Text("No backlinks yet. Other notes can link here with [[" + savedTitle + "]].", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(Modifier.heightIn(max = 140.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        backlinks.forEach { note ->
                            TextButton(onClick = { flushSave(); onOpenWikilink(note.title) }, contentPadding = PaddingValues(0.dp)) {
                                Text("[" + "[" + note.title + "]" + "]", style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
            }
        }
    }
    if (showDelete) {
        AlertDialog(onDismissRequest = { showDelete = false }, title = { Text("Delete note?") }, text = { Text("Delete " + savedTitle + "? This cannot be undone.") }, confirmButton = {
            TextButton(onClick = {
                store.delete(savedTitle)
                showDelete = false
                onBack()
            }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        }, dismissButton = {
            TextButton(onClick = { showDelete = false }) { Text("Cancel") }
        })
    }
}

private fun formatDate(millis: Long): String {
    return SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date(millis))
}
