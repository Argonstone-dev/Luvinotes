package com.rustvideoplayer.ui.home

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.image.loadPainter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.list.LazyColumn
import androidx.compose.foundation.lazy.list.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SearchBar
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.blendMode
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.compose.requestSuccess
import coil3.request.ImageRequest
import coil3.transform.CircleCropTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun HomeScreen(onVideoClick: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var isGrid by remember { mutableStateOf(true) }
    val videos by remember { mutableStateOf(listOf<VideoFile>()) }
    val filteredVideos = remember(query, videos) { videos.filter { it.name.lowercase().contains(query.lowercase()) } }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        loadVideos()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.app_name), fontWeight = FontWeight.Medium) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow),
            actions = {
                IconButton(onClick = { isGrid = !isGrid }) {
                    Icon(
                        painter = if (isGrid) 
                            androidx.compose.material.icons.Icons.Filled.ViewList
                        else
                            androidx.compose.material.icons.Icons.Filled.GridView,
                        contentDescription = if (isGrid) "Switch to list" else "Switch to grid"
                    )
                }
                IconButton(onClick = { /* settings */ }) {
                    Icon(androidx.compose.material.icons.Icons.Filled.Settings, contentDescription = "Settings")
                }
            }
        )

        SearchBar(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            text = query,
            onTextChange = { query = it },
            placeholder = { Text("Search videos...") },
            leadingIcon = { Icon(androidx.compose.material.icons.Icons.Filled.Search, contentDescription = null) },
            trailingIcon = { if (query.isNotBlank()) IconButton(onClick = { query = "" }) { Icon(androidx.compose.material.icons.Icons.Filled.Close, contentDescription = "Clear") } },
            colors = androidx.compose.material3.SearchBarDefaults.colors(
                containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest
            )
        )

        if (filteredVideos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No videos found", style = androidx.compose.material3.MaterialTheme.typography.bodyLarge)
            }
        } else if (isGrid) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredVideos) { video ->
                    VideoGridItem(video = video, onClick = { onVideoClick(video.uri) })
                }
            }
        } else {
            LazyColumn(
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filteredVideos) { video ->
                    VideoListItem(video = video, onClick = { onVideoClick(video.uri) })
                }
            }
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    fun VideoGridItem(video: VideoFile, onClick: () -> Unit) {
        Card(
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
            onClick = onClick,
            colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest),
            shape = RoundedCornerShape(16.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(16.dp))) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(video.uri)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.4f)).clip(RoundedCornerShape(16.dp))) {
                    Column(modifier = Modifier.fillMaxSize().padding(8.dp), verticalArrangement = Arrangement.Bottom) {
                        Text(video.name, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis, style = androidx.compose.material3.MaterialTheme.typography.labelLarge, color = Color.White)
                        Text(formatDuration(video.duration), style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }

    @Composable
    fun VideoListItem(video: VideoFile, onClick: () -> Unit) {
        Card(
            modifier = Modifier.fillMaxWidth().fillMaxWidth(),
            onClick = onClick,
            colors = CardDefaults.cardColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerHighest),
            shape = RoundedCornerShape(12.dp)
        ) {
            Row(modifier = Modifier.padding(12.dp).height(90.dp)) {
                AsyncImage(
                    model = ImageRequest.Builder(LocalContext.current)
                        .data(video.uri)
                        .crossfade(true)
                        .build(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(160.dp, 90.dp).clip(RoundedCornerShape(8.dp))
                )
                Column(modifier = Modifier.padding(start = 12.dp).weight(1f), verticalArrangement = Arrangement.Center) {
                    Text(video.name, maxLines = 1, overflow = androidx.compose.ui.text.TextOverflow.Ellipsis, style = androidx.compose.material3.MaterialTheme.typography.titleMedium)
                    Text(formatDuration(video.duration), style = androidx.compose.material3.MaterialTheme.typography.bodySmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(video.folderName, style = androidx.compose.material3.MaterialTheme.typography.labelSmall, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }

    private fun loadVideos() {
        kotlinx.coroutines.Dispatchers.IO.asCoroutineDispatcher().use { dispatcher ->
            kotlinx.coroutines.withContext(dispatcher) {
                val context = LocalContext.current
                val projection = arrayOf(
                    MediaStore.Video.Media._ID,
                    MediaStore.Video.Media.DISPLAY_NAME,
                    MediaStore.Video.Media.DURATION,
                    MediaStore.Video.Media.DATA,
                    MediaStore.Video.Media.WIDTH,
                    MediaStore.Video.Media.HEIGHT,
                    MediaStore.Video.Media.DATE_ADDED
                )
                val uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                } else {
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                }
                val cursor = context.contentResolver.query(uri, projection, null, null, "${MediaStore.Video.Media.DATE_ADDED} DESC")
                val list = mutableListOf<VideoFile>()
                cursor?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(c.getColumnIndexOrThrow(MediaStore.Video.Media._ID))
                        val name = c.getString(c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME))
                        val duration = c.getLong(c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION))
                        val path = c.getString(c.getColumnIndexOrThrow(MediaStore.Video.Media.DATA))
                        val width = c.getInt(c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH))
                        val height = c.getInt(c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT))
                        val uriString = "${MediaStore.Video.Media.EXTERNAL_CONTENT_URI}/$id"
                        val folderName = path?.substringBeforeLast("/")?.substringAfterLast("/") ?: "Unknown"
                        list.add(VideoFile(uriString, name, duration, folderName, width, height))
                    }
                }
                videos.clear()
                videos.addAll(list)
            }
        }
    }

    private fun formatDuration(ms: Long): String {
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return if (hours > 0) "%d:%02d:%02d".format(hours, minutes, seconds) else "%02d:%02d".format(minutes, seconds)
    }

    data class VideoFile(
        val uri: String,
        val name: String,
        val duration: Long,
        val folderName: String,
        val width: Int,
        val height: Int
    )
}