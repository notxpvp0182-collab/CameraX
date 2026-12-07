package com.notxgamer.camerax.ui

import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class MediaEntry(val uri: Uri, val video: Boolean, val name: String)

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var reload by remember { mutableStateOf(0) }
    var selected by remember { mutableStateOf<MediaEntry?>(null) }

    LaunchedEffect(reload) {
        items = withContext(Dispatchers.IO) {
            val out = ArrayList<MediaEntry>()
            val q = MediaStore.Files.getContentUri("external")
            val proj = arrayOf(
                MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.MEDIA_TYPE,
                MediaStore.MediaColumns.DISPLAY_NAME
            )
            val sel = "(${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?) AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
            runCatching {
                ctx.contentResolver.query(q, proj, sel, arrayOf("1", "3", "%CameraX%"), "${MediaStore.MediaColumns.DATE_ADDED} DESC")?.use { c ->
                    while (c.moveToNext()) {
                        val id = c.getLong(0); val video = c.getInt(1) == 3
                        val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                        out.add(MediaEntry(ContentUris.withAppendedId(base, id), video, c.getString(2) ?: ""))
                    }
                }
            }
            out
        }
    }

    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        selected = null; reload++
    }

    fun delete(e: MediaEntry) {
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                val sender = MediaStore.createDeleteRequest(ctx.contentResolver, listOf(e.uri)).intentSender
                deleteLauncher.launch(IntentSenderRequest.Builder(sender).build())
            } else {
                ctx.contentResolver.delete(e.uri, null, null); selected = null; reload++
            }
        } catch (t: Throwable) {
            Toast.makeText(ctx, "Delete failed", Toast.LENGTH_SHORT).show()
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black).statusBarsPadding()) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            GlassButton("←") { onClose() }
            Text("Gallery (${items.size})", color = Color.White, fontSize = 18.sp)
            if (selected != null) GlassButton("🗑") { delete(selected!!) } else Box(Modifier.padding(22.dp))
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No photos or videos yet", color = Color.White.copy(alpha = 0.6f))
            }
        } else {
            LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(items, key = { it.uri.toString() }) { e ->
                    val thumb by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, e.uri) {
                        value = withContext(Dispatchers.IO) {
                            runCatching { ctx.contentResolver.loadThumbnail(e.uri, Size(256, 256), null).asImageBitmap() }.getOrNull()
                        }
                    }
                    Box(
                        Modifier.aspectRatio(1f).background(Color(0xFF1C1C1E))
                            .combinedClickable(
                                onClick = {
                                    if (selected != null) selected = if (selected == e) null else e
                                    else try {
                                        ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(e.uri, if (e.video) "video/*" else "image/*")
                                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                    } catch (t: Throwable) { Toast.makeText(ctx, "No app to open this file", Toast.LENGTH_SHORT).show() }
                                },
                                onLongClick = { selected = e }
                            )
                    ) {
                        thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        if (e.video) Text("▶", color = Color.White, fontSize = 14.sp, modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
                        if (selected == e) Box(Modifier.fillMaxSize().background(Color(0x66FFD60A)))
                    }
                }
            }
        }
    }
}

suspend fun loadLatestThumb(ctx: android.content.Context): androidx.compose.ui.graphics.ImageBitmap? = withContext(Dispatchers.IO) {
    runCatching {
        val q = MediaStore.Files.getContentUri("external")
        val proj = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.MEDIA_TYPE)
        val sel = "(${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?) AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
        ctx.contentResolver.query(q, proj, sel, arrayOf("1", "3", "%CameraX%"), "${MediaStore.MediaColumns.DATE_ADDED} DESC, ${MediaStore.Files.FileColumns._ID} DESC")?.use { c ->
            if (c.moveToFirst()) {
                val base = if (c.getInt(1) == 3) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                ctx.contentResolver.loadThumbnail(ContentUris.withAppendedId(base, c.getLong(0)), Size(160, 160), null).asImageBitmap()
            } else null
        }
    }.getOrNull()
}
