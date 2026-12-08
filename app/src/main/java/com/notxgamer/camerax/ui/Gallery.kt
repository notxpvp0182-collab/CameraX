package com.notxgamer.camerax.ui

import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Size
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.notxgamer.camerax.decodeOriented
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class MediaEntry(val uri: Uri, val video: Boolean, val name: String)

private suspend fun queryMedia(ctx: android.content.Context): List<MediaEntry> = withContext(Dispatchers.IO) {
    val out = ArrayList<MediaEntry>()
    val q = MediaStore.Files.getContentUri("external")
    val proj = arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.MEDIA_TYPE, MediaStore.MediaColumns.DISPLAY_NAME)
    val sel = "(${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?) AND ${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ?"
    runCatching {
        ctx.contentResolver.query(q, proj, sel, arrayOf("1", "3", "%CameraX%"), "${MediaStore.MediaColumns.DATE_ADDED} DESC, ${MediaStore.Files.FileColumns._ID} DESC")?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0); val video = c.getInt(1) == 3
                val base = if (video) MediaStore.Video.Media.EXTERNAL_CONTENT_URI else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                out.add(MediaEntry(ContentUris.withAppendedId(base, id), video, c.getString(2) ?: ""))
            }
        }
    }
    out
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(onClose: () -> Unit) {
    val ctx = LocalContext.current
    var items by remember { mutableStateOf<List<MediaEntry>>(emptyList()) }
    var selected by remember { mutableStateOf<Set<Uri>>(emptySet()) }
    var viewer by remember { mutableStateOf<Int?>(null) }
    var editUri by remember { mutableStateOf<Uri?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var lastViewer by remember { mutableIntStateOf(0) }
    var lastEdit by remember { mutableStateOf<Uri?>(null) }
    if (viewer != null) lastViewer = viewer!!
    if (editUri != null) lastEdit = editUri

    LaunchedEffect(reload) { items = queryMedia(ctx) }

    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) {
        selected = emptySet(); viewer = null; reload++
    }
    fun deleteUris(list: List<Uri>) {
        if (list.isEmpty()) return
        try {
            if (Build.VERSION.SDK_INT >= 30) {
                deleteLauncher.launch(IntentSenderRequest.Builder(MediaStore.createDeleteRequest(ctx.contentResolver, list).intentSender).build())
            } else {
                list.forEach { ctx.contentResolver.delete(it, null, null) }
                selected = emptySet(); viewer = null; reload++
            }
        } catch (t: Throwable) { Toast.makeText(ctx, "Delete failed", Toast.LENGTH_SHORT).show() }
    }
    fun share(list: List<Uri>) {
        if (list.isEmpty()) return
        val i = if (list.size == 1) Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, list[0])
        else Intent(Intent.ACTION_SEND_MULTIPLE).putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(list))
        i.type = "*/*"; i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        runCatching { ctx.startActivity(Intent.createChooser(i, "Share").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    BackHandler {
        when {
            editUri != null -> editUri = null
            viewer != null -> viewer = null
            selected.isNotEmpty() -> selected = emptySet()
            else -> onClose()
        }
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                if (selected.isEmpty()) {
                    GlassIconButton(Ic.BACK) { onClose() }
                    Text("Gallery · ${items.size}", color = Color.White, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    GlassPill("Select", false) { if (items.isNotEmpty()) selected = setOf(items[0].uri) }
                } else {
                    GlassIconButton(Ic.CLOSE) { selected = emptySet() }
                    Text("${selected.size} selected", color = Color.White, fontSize = 17.sp, fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GlassPill(if (selected.size == items.size) "None" else "All", false) { selected = if (selected.size == items.size) emptySet() else items.map { it.uri }.toSet() }
                        GlassIconButton(Ic.LINK) { share(selected.toList()) }
                        GlassIconButton(Ic.TRASH) { deleteUris(selected.toList()) }
                    }
                }
            }
            if (items.isEmpty()) Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No photos or videos yet", color = Color.White.copy(alpha = 0.6f))
            } else LazyVerticalGrid(GridCells.Fixed(3), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                items(items, key = { it.uri.toString() }) { e ->
                    val thumb by produceState<ImageBitmap?>(null, e.uri) {
                        value = withContext(Dispatchers.IO) { runCatching { ctx.contentResolver.loadThumbnail(e.uri, Size(256, 256), null).asImageBitmap() }.getOrNull() }
                    }
                    val isSel = e.uri in selected
                    Box(
                        Modifier.aspectRatio(1f).background(Color(0xFF1C1C1E)).combinedClickable(
                            onClick = {
                                if (selected.isNotEmpty()) selected = if (isSel) selected - e.uri else selected + e.uri
                                else viewer = items.indexOf(e)
                            },
                            onLongClick = { selected = selected + e.uri }
                        )
                    ) {
                        thumb?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
                        if (e.video) Text("▶", color = Color.White, fontSize = 14.sp, modifier = Modifier.align(Alignment.BottomStart).padding(6.dp))
                        if (selected.isNotEmpty()) {
                            if (isSel) Box(Modifier.fillMaxSize().background(Color(0x40000000)))
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(6.dp).size(22.dp).clip22(isSel),
                                contentAlignment = Alignment.Center
                            ) { if (isSel) AppIcon(Ic.CHECK, Color.Black, 14.dp) }
                        }
                    }
                }
            }
        }

        androidx.compose.animation.AnimatedVisibility(
            viewer != null,
            enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.scaleIn(initialScale = 0.94f),
            exit = androidx.compose.animation.fadeOut() + androidx.compose.animation.scaleOut(targetScale = 0.94f)
        ) {
            val start = lastViewer
            if (items.isEmpty()) { viewer = null } else {
                val pager = rememberPagerState(initialPage = start.coerceIn(0, items.size - 1)) { items.size }
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    HorizontalPager(pager, Modifier.fillMaxSize()) { page ->
                        val e = items[page]
                        val bmp by produceState<ImageBitmap?>(null, e.uri) {
                            value = withContext(Dispatchers.IO) {
                                runCatching {
                                    if (e.video) ctx.contentResolver.loadThumbnail(e.uri, Size(900, 900), null).asImageBitmap()
                                    else decodeOriented({ ctx.contentResolver.openInputStream(e.uri) }, 1800)?.asImageBitmap()
                                }.getOrNull()
                            }
                        }
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            bmp?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit) }
                            if (e.video) Box(
                                Modifier.size(72.dp).glass(CircleShape).bounceClick {
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(e.uri, "video/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
                                },
                                contentAlignment = Alignment.Center
                            ) { Text("▶", color = Color.White, fontSize = 26.sp) }
                        }
                    }
                    val cur = items.getOrNull(pager.currentPage)
                    Row(Modifier.fillMaxWidth().statusBarsPadding().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        GlassIconButton(Ic.BACK) { viewer = null }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (cur != null && !cur.video) GlassIconButton(Ic.BEAUTY, active = true) { editUri = cur.uri }
                            if (cur != null) GlassIconButton(Ic.LINK) { share(listOf(cur.uri)) }
                            if (cur != null) GlassIconButton(Ic.TRASH) { deleteUris(listOf(cur.uri)) }
                        }
                    }
                    if (cur != null && !cur.video) Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 36.dp)) {
                        GlassPill("Edit & filters", true) { editUri = cur.uri }
                    }
                }
            }
        }

        lastEdit?.let { u ->
            androidx.compose.animation.AnimatedVisibility(
                editUri != null,
                enter = androidx.compose.animation.slideInVertically { it / 3 } + androidx.compose.animation.fadeIn(),
                exit = androidx.compose.animation.slideOutVertically { it / 3 } + androidx.compose.animation.fadeOut()
            ) { EditScreen(u, { editUri = null }, { editUri = null; reload++ }) }
        }
    }
}

private fun Modifier.clip22(sel: Boolean): Modifier =
    this.background(if (sel) Color(0xFFFFD60A) else Color.Transparent, CircleShape).border(2.dp, Color.White, CircleShape)

suspend fun loadLatestThumb(ctx: android.content.Context): ImageBitmap? = withContext(Dispatchers.IO) {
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
