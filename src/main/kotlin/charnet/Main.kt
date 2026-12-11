package charnet

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

// ---------------------------------------------------------------- Palette

val TAN = Color(0xFFD9BC94)
val BROWN = Color(0xFF3E2C2C)
val PAPER = Color(0xFFF1ECE6)
val CREAM = Color(0xFFFDF6E9)
val ROSE = Color(0xFFE9B7A8)
val ROSE_SOFT = Color(0xFFF7E1D8)

// Bullet-journal page: warm oat paper, brown dot grid, slightly darker edges.
private val JOURNAL_PAPER = Color(0xFFF0E6D0)
private val JOURNAL_EDGE = Color(0xFFC9AE82)
private val JOURNAL_DOT = Color(0xFF5A4030)

enum class Screen { Room, Notebook, Focus, Break, Shop, Stats }

val LocalEquipped = compositionLocalOf<List<String>> { emptyList() }

fun main() = application {
    val state = remember { AppState().also { it.load() } }
    Window(
        onCloseRequest = ::exitApplication,
        title = "Charnet",
        state = rememberWindowState(width = 480.dp, height = 840.dp)
    ) {
        MaterialTheme(
            colorScheme = lightColorScheme(primary = BROWN, onPrimary = TAN, secondary = BROWN),
            typography = appTypography()
        ) {
            App(state)
        }
    }
}

@Composable
fun App(state: AppState) {
    var screen by remember { mutableStateOf(Screen.Room) }
    var session by remember { mutableStateOf(listOf<Int>()) }
    var locked by remember { mutableStateOf(0) }

    CompositionLocalProvider(LocalEquipped provides state.equipped.toList()) {
        Box(Modifier.fillMaxSize()) {
            JournalBackdrop(Modifier.fillMaxSize())
            when (screen) {
                Screen.Room -> RoomScreen(state) { screen = it }
                Screen.Notebook -> NotebookScreen(
                    state,
                    back = { screen = Screen.Room },
                    stats = { screen = Screen.Stats },
                    start = { idx -> session = idx; screen = Screen.Focus }
                )
                Screen.Focus -> FocusScreen(
                    state,
                    session,
                    onDone = { locked = state.finishFocus(session); screen = Screen.Break },
                    onCancel = { screen = Screen.Notebook }
                )
                Screen.Break -> BreakScreen(
                    state, locked, session,
                    onExit = { screen = Screen.Notebook },
                    onContinue = { idx -> session = idx; screen = Screen.Focus }
                )
                Screen.Shop -> ShopScreen(state) { screen = Screen.Room }
                Screen.Stats -> StatsScreen(state) { screen = Screen.Notebook }
            }
        }
    }
}

// ---------------------------------------------------------------- Backdrop

/** Dot-grid page like a bullet journal: oat-coloured paper, soft vignette, evenly spaced dots. */
@Composable
fun JournalBackdrop(modifier: Modifier = Modifier) {
    Box(
        modifier
            .background(JOURNAL_PAPER)
            .drawWithCache {
                val step = 22.dp.toPx()
                val radius = 1.2.dp.toPx()
                val margin = step * 0.75f
                val vignette = Brush.radialGradient(
                    colors = listOf(Color.Transparent, JOURNAL_EDGE.copy(alpha = 0.22f)),
                    center = Offset(size.width / 2f, size.height / 2f),
                    radius = size.maxDimension * 0.78f
                )
                val dot = JOURNAL_DOT.copy(alpha = 0.22f)
                onDrawBehind {
                    drawRect(vignette)
                    var y = margin
                    while (y < size.height) {
                        var x = margin
                        while (x < size.width) {
                            drawCircle(dot, radius, Offset(x, y))
                            x += step
                        }
                        y += step
                    }
                }
            }
    )
}

// ---------------------------------------------------------------- UI helpers

@Composable
fun DarkButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = BROWN, contentColor = TAN,
            disabledContainerColor = DISABLED_BG, disabledContentColor = DISABLED_FG
        )
    ) { Text(text, fontFamily = TitleFont, fontWeight = FontWeight.Black, maxLines = 1) }
}

@Composable
fun SoftButton(text: String, enabled: Boolean = true, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        border = BorderStroke(1.dp, BROWN.copy(alpha = 0.35f)),
        colors = ButtonDefaults.buttonColors(
            containerColor = CREAM, contentColor = BROWN,
            disabledContainerColor = DISABLED_BG, disabledContentColor = DISABLED_FG
        )
    ) { Text(text, fontFamily = TitleFont, fontWeight = FontWeight.Black, maxLines = 1) }
}

@Composable
fun MiniButton(text: String, bg: Color = BROWN, fg: Color = TAN, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = fg, fontSize = 11.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, maxLines = 1) }
}

/** Flat, solid colors for disabled controls (no transparency, so no muddy shadows). */
val DISABLED_BG = Color(0xFFE6D5B8)
val DISABLED_FG = Color(0xFF3E2C2C).copy(alpha = 0.4f)

@Composable
fun RoundIconButton(icon: IconKind, bg: Color = BROWN, tint: Color = TAN, enabled: Boolean = true, onClick: () -> Unit) {
    Box(
        Modifier.size(38.dp)
            .then(if (enabled) Modifier.shadow(3.dp, CircleShape) else Modifier)
            .clip(CircleShape)
            .background(if (enabled) bg else DISABLED_BG)
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier),
        contentAlignment = Alignment.Center
    ) { Glyph(icon, if (enabled) tint else DISABLED_FG, 20.dp) }
}

@Composable
fun MiniIconButton(icon: IconKind, bg: Color = BROWN, tint: Color = TAN, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) { Glyph(icon, tint, 14.dp) }
}

@Composable
fun Panel(
    modifier: Modifier = Modifier,
    color: Color = CREAM,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = color,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, BROWN.copy(alpha = 0.16f))
    ) { Column(content = content) }
}

@Composable
fun PointsPill(points: Int) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = CREAM,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BROWN.copy(alpha = 0.2f))
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(IconKind.Paw, PAW_YELLOW, 18.dp)
            Spacer(Modifier.width(6.dp))
            Text("$points", fontWeight = FontWeight.ExtraBold, color = BROWN, fontSize = 14.sp)
        }
    }
}

@Composable
fun ScreenHeader(title: String, onBack: (() -> Unit)? = null, backIcon: IconKind = IconKind.Home, trailing: @Composable RowScope.() -> Unit = {}) {
    Box(Modifier.fillMaxWidth().height(44.dp)) {
        if (onBack != null) Box(Modifier.align(Alignment.CenterStart)) { RoundIconButton(backIcon, onClick = onBack) }
        Text(
            title, Modifier.align(Alignment.Center),
            fontSize = 22.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN
        )
        Row(Modifier.align(Alignment.CenterEnd), verticalAlignment = Alignment.CenterVertically, content = trailing)
    }
}

fun fmt(s: Int) = "%02d : %02d".format(s / 60, s % 60)

// ---------------------------------------------------------------- Asset loading

class LoadedAsset(val bitmap: ImageBitmap, private val trimSpecks: Boolean = false) {
    val bounds: IntRect by lazy { opaqueBounds(bitmap) }
    val aspect: Float get() = bounds.width.toFloat() / bounds.height.coerceAtLeast(1)

    private fun opaqueBounds(bmp: ImageBitmap): IntRect {
        val w = bmp.width
        val h = bmp.height
        val px = IntArray(w * h)
        bmp.readPixels(px, 0, 0, w, h, 0, w)
        if (trimSpecks) removeSpecks(px, w, h)
        var minX = w
        var minY = h
        var maxX = -1
        var maxY = -1
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until w) {
                if ((px[row + x] ushr 24) > 12) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }
        return if (maxX < 0) IntRect(0, 0, w, h) else IntRect(minX, minY, maxX + 1, maxY + 1)
    }

    /** Blanks small stray blobs (under 10% of the biggest shape) so they don't count towards the bounds. */
    private fun removeSpecks(px: IntArray, w: Int, h: Int) {
        val seen = BooleanArray(px.size)
        val blobs = mutableListOf<IntArray>()
        val queue = IntArray(px.size)
        for (start in px.indices) {
            if (seen[start] || (px[start] ushr 24) <= 12) continue
            seen[start] = true
            queue[0] = start
            var head = 0
            var tail = 1
            while (head < tail) {
                val p = queue[head++]
                for (dy in -1..1) for (dx in -1..1) {
                    val x = p % w + dx
                    val y = p / w + dy
                    if (x < 0 || y < 0 || x >= w || y >= h) continue
                    val n = y * w + x
                    if (!seen[n] && (px[n] ushr 24) > 12) {
                        seen[n] = true
                        queue[tail++] = n
                    }
                }
            }
            blobs.add(queue.copyOf(tail))
        }
        val biggest = blobs.maxOfOrNull { it.size } ?: return
        blobs.filter { it.size * 10 < biggest }.forEach { blob -> blob.forEach { px[it] = 0 } }
    }

    fun palette(max: Int = 3): List<Pair<Color, Float>> {
        val w = bitmap.width
        val h = bitmap.height
        val px = IntArray(w * h)
        bitmap.readPixels(px, 0, 0, w, h, 0, w)
        val counts = IntArray(512)
        val sr = LongArray(512)
        val sg = LongArray(512)
        val sb = LongArray(512)
        var total = 0
        var i = 0
        while (i < px.size) {
            val p = px[i]
            if ((p ushr 24) > 128) {
                val r = (p shr 16) and 0xFF
                val g = (p shr 8) and 0xFF
                val b = p and 0xFF
                val idx = ((r shr 5) shl 6) or ((g shr 5) shl 3) or (b shr 5)
                counts[idx]++
                sr[idx] += r.toLong()
                sg[idx] += g.toLong()
                sb[idx] += b.toLong()
                total++
            }
            i += 3
        }
        if (total == 0) return emptyList()
        fun avg(idx: Int) = Triple(
            (sr[idx] / counts[idx]).toInt(), (sg[idx] / counts[idx]).toInt(), (sb[idx] / counts[idx]).toInt()
        )
        fun dist(a: Triple<Int, Int, Int>, b: Triple<Int, Int, Int>) =
            Math.abs(a.first - b.first) + Math.abs(a.second - b.second) + Math.abs(a.third - b.third)

        val ranked = counts.indices.filter { counts[it] > 0 }.sortedByDescending { counts[it] }
        val chosen = mutableListOf<Int>()
        for (idx in ranked) {
            if (chosen.size >= max) break
            if (counts[idx] * 100 / total < 4) break
            val c = avg(idx)
            if (chosen.none { dist(avg(it), c) < 110 }) chosen.add(idx)
        }
        if (chosen.isEmpty()) return emptyList()
        val share = IntArray(chosen.size)
        for (idx in ranked) {
            val c = avg(idx)
            val nearest = chosen.indices.minByOrNull { dist(avg(chosen[it]), c) } ?: continue
            share[nearest] += counts[idx]
        }
        return chosen.indices.map { n ->
            val (r, g, b) = avg(chosen[n])
            Color(r, g, b) to share[n].toFloat() / total
        }.sortedByDescending { it.second }
    }
}


object Assets {
    private const val MAX_SIDE = 1100
    private val root = File("assets")
    private val cache = HashMap<String, LoadedAsset?>()

    private fun readBytes(name: String): ByteArray? {
        // First try loading from the JAR/classpath
        val resourcePath = "assets/$name"

        val resource = object {}.javaClass.classLoader
            .getResourceAsStream(resourcePath)

        if (resource != null) {
            return resource.use { it.readBytes() }
        }

        // Fallback for running directly from IntelliJ
        val file = File(root, name)

        if (file.isFile) {
            return file.readBytes()
        }

        return null
    }

    fun has(name: String): Boolean {
        return readBytes(name) != null
    }

    fun load(name: String): LoadedAsset? {
        if (cache.containsKey(name)) return cache[name]

        val loaded = read(name)
        cache[name] = loaded

        return loaded
    }

    private fun read(name: String): LoadedAsset? {
        val bytes = readBytes(name) ?: return null

        return runCatching {
            val src = org.jetbrains.skia.Image.makeFromEncoded(bytes)

            val scale = minOf(
                1f,
                MAX_SIDE.toFloat() / maxOf(src.width, src.height)
            )

            val img = if (scale >= 1f) src else runCatching {
                val tw = (src.width * scale).roundToInt().coerceAtLeast(1)
                val th = (src.height * scale).roundToInt().coerceAtLeast(1)

                val surface =
                    org.jetbrains.skia.Surface.makeRasterN32Premul(tw, th)

                surface.canvas.drawImageRect(
                    src,
                    org.jetbrains.skia.Rect.makeWH(
                        src.width.toFloat(),
                        src.height.toFloat()
                    ),
                    org.jetbrains.skia.Rect.makeWH(
                        tw.toFloat(),
                        th.toFloat()
                    ),
                    org.jetbrains.skia.FilterMipmap(
                        org.jetbrains.skia.FilterMode.LINEAR,
                        org.jetbrains.skia.MipmapMode.LINEAR
                    ),
                    null,
                    true
                )

                surface.makeImageSnapshot()
            }.getOrDefault(src)

            LoadedAsset(img.toComposeImageBitmap(), trimSpecks = name == "shop/books3.png")
        }.getOrNull()
    }
}

@Composable
private fun MissingArt(fileName: String, label: String, modifier: Modifier) {
    Box(modifier.background(Color(0xFFE8D8BD)), contentAlignment = Alignment.Center) {
        Text(
            "$label\nadd assets/$fileName", color = BROWN, fontSize = 10.sp,
            textAlign = TextAlign.Center, modifier = Modifier.padding(4.dp)
        )
    }
}

@Composable
fun AssetImage(
    fileName: String,
    modifier: Modifier = Modifier,
    placeholder: String,
    contentScale: ContentScale = ContentScale.Crop,
    alignment: Alignment = Alignment.Center
) {
    val asset = remember(fileName) { Assets.load(fileName) }
    if (asset != null) {
        Image(
            bitmap = asset.bitmap,
            contentDescription = placeholder,
            modifier = modifier,
            contentScale = contentScale,
            alignment = alignment,
            filterQuality = FilterQuality.Medium
        )
    } else {
        MissingArt(fileName, placeholder, modifier)
    }
}

@Composable
fun TrimmedAsset(fileName: String, modifier: Modifier = Modifier, placeholder: String = "", fill: Boolean = false) {
    val asset = remember(fileName) { Assets.load(fileName) }
    if (asset == null) {
        MissingArt(fileName, placeholder, modifier)
        return
    }
    val b = asset.bounds
    Canvas(modifier) {
        val scale = minOf(size.width / b.width, size.height / b.height)
        val dw = if (fill) size.width.roundToInt().coerceAtLeast(1) else (b.width * scale).roundToInt().coerceAtLeast(1)
        val dh = if (fill) size.height.roundToInt().coerceAtLeast(1) else (b.height * scale).roundToInt().coerceAtLeast(1)
        drawImage(
            image = asset.bitmap,
            srcOffset = IntOffset(b.left, b.top),
            srcSize = IntSize(b.width, b.height),
            dstOffset = IntOffset(((size.width - dw) / 2f).roundToInt(), ((size.height - dh) / 2f).roundToInt()),
            dstSize = IntSize(dw, dh),
            filterQuality = FilterQuality.Medium
        )
    }
}

@Composable
fun CatFace(modifier: Modifier = Modifier) {
    val asset = remember { Assets.load("cat.png") }
    if (asset == null) {
        MissingArt("cat.png", "Cat", modifier)
        return
    }
    Canvas(modifier) {
        val bw = asset.bitmap.width
        val bh = asset.bitmap.height
        val side = (bw * 0.62f).roundToInt()
        drawImage(
            image = asset.bitmap,
            srcOffset = IntOffset((bw * 0.082f).roundToInt(), (bh * 0.145f).roundToInt()),
            srcSize = IntSize(side, side),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            filterQuality = FilterQuality.Medium
        )
    }
}

// ---------------------------------------------------------------- Cat

@Composable
fun CatView(equipped: Collection<String>, modifier: Modifier = Modifier) {
    val worn = SHOP.filter { it.isWear && it.id in equipped }
    Box(modifier.aspectRatio(0.75f)) {
        worn.filter { it.layer == Layer.Behind }.forEach { WornLayer(it) }
        AssetImage(
            "cat.png",
            Modifier.fillMaxSize().graphicsLayer {
                translationX = size.width * CAT_SHIFT_X
                translationY = size.height * CAT_SHIFT_Y
            },
            "Cat", ContentScale.Fit
        )
        worn.filter { it.layer == Layer.Front }.forEach { WornLayer(it) }
    }
}

@Composable
private fun WornLayer(item: ShopItem) {
    val adjusted = item.adjScale != 1f || item.adjDx != 0f || item.adjDy != 0f
    if (!adjusted) {
        AssetImage(item.file, Modifier.fillMaxSize(), item.name, ContentScale.Fit)
        return
    }
    val origin = remember(item.file) {
        Assets.load(item.file)?.let { a ->
            TransformOrigin(
                (a.bounds.left + a.bounds.right) / 2f / a.bitmap.width,
                (a.bounds.top + a.bounds.bottom) / 2f / a.bitmap.height
            )
        } ?: TransformOrigin.Center
    }
    AssetImage(
        item.file,
        Modifier.fillMaxSize().graphicsLayer {
            transformOrigin = origin
            scaleX = item.adjScale
            scaleY = item.adjScale
            translationX = size.width * item.adjDx
            translationY = size.height * item.adjDy
        },
        item.name, ContentScale.Fit
    )
}

// ---------------------------------------------------------------- Room

private class Geo(val w: Dp, val h: Dp, val x: Dp, val y: Dp)

private fun geometry(state: AppState, item: ShopItem, roomW: Dp, roomH: Dp): Geo {
    val aspect = Assets.load(item.file)?.aspect ?: 1f
    val (fx, fy) = state.itemPosition(item)
    val w = roomW * state.itemScale(item)
    val h = w / aspect * state.itemStretch(item)
    return Geo(w, h, roomW * fx - w / 2, roomH * fy - h / 2)
}

@Composable
fun RoomScreen(state: AppState, go: (Screen) -> Unit) {
    val density = LocalDensity.current
    var selectedId by remember(state.currentRoomIndex) { mutableStateOf<String?>(null) }
    var showNewRoomDialog by remember { mutableStateOf(false) }
    var newRoomName by remember { mutableStateOf("") }
    var wardrobeTab by remember { mutableStateOf(0) } // 0 = Outfits, 1 = Stowed Decor

    // The 7-day reward: the note appears first, then the reward shows up in the room.
    LaunchedEffect(state.giftNotice) {
        if (state.giftNotice) {
            kotlinx.coroutines.delay(1200)
            if (state.freeCopies(GIFT.id) > 0) {
                state.placeInActiveRoom(GIFT.id)
                state.save()
            }
        }
    }

    val placed = state.placedDecor()
    val decorGroups = state.ownedCounts.filterValues { it > 0 }
        .mapNotNull { (id, n) -> itemById(id)?.takeIf { it.isDecor }?.let { it to n } }
    val selected = placed.firstOrNull { it.id == selectedId }
    val wearable = SHOP.filter { it.isWear && it.id in state.owned }

    if (showNewRoomDialog) {
        AlertDialog(
            onDismissRequest = { showNewRoomDialog = false },
            title = { Text("New room", fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN) },
            text = {
                OutlinedTextField(
                    value = newRoomName,
                    onValueChange = { newRoomName = it },
                    placeholder = { Text("Room name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp)
                )
            },
            confirmButton = {
                DarkButton("Create") {
                    state.addRoom(newRoomName)
                    newRoomName = ""
                    selectedId = null
                    showNewRoomDialog = false
                }
            },
            dismissButton = {
                SoftButton("Cancel") { showNewRoomDialog = false }
            }
        )
    }

    BoxWithConstraints(
        Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        val isWideWindow = maxWidth > 640.dp

        Column(
            Modifier
                .fillMaxHeight()
                .then(if (isWideWindow) Modifier.widthIn(max = 580.dp) else Modifier.fillMaxWidth()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                CharnetTitle()
                Text(
                    LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.ENGLISH)),
                    Modifier.padding(bottom = 10.dp),
                    fontSize = 13.sp, color = BROWN.copy(alpha = 0.65f)
                )
            }

            // Room selector strip (+ New Room & Delete Room)
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                LazyRow(
                    Modifier.weight(1f, fill = false),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    itemsIndexed(state.rooms) { idx, room ->
                        val active = idx == state.currentRoomIndex
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (active) CREAM else Color.Transparent)
                                .border(1.dp, BROWN.copy(alpha = if (active) 0.3f else 0.12f), RoundedCornerShape(999.dp))
                                .clickable {
                                    selectedId = null
                                    state.switchRoom(idx)
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                room.name,
                                color = BROWN.copy(alpha = if (active) 1f else 0.55f),
                                fontSize = 12.sp,
                                fontFamily = TitleFont,
                                fontWeight = FontWeight.Black,
                                maxLines = 1
                            )
                            if (active && state.rooms.size > 1) {
                                Glyph(
                                    IconKind.Close, BROWN.copy(alpha = 0.45f), 12.dp,
                                    Modifier.clickable {
                                        selectedId = null
                                        state.deleteRoom(idx)
                                    }
                                )
                            }
                        }
                    }
                }
                MiniIconButton(IconKind.Plus, bg = Color.Transparent, tint = BROWN.copy(alpha = 0.6f)) {
                    newRoomName = "Room ${state.rooms.size + 1}"
                    showNewRoomDialog = true
                }
            }

            if (state.giftNotice) {
                // Pink sticky note with tape. Tap it to dismiss.
                val paw = Color(0xFFE08F85)
                Box(
                    Modifier.fillMaxWidth().padding(top = 16.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        Modifier
                            .widthIn(max = 300.dp)
                            .graphicsLayer { rotationZ = -2f }
                            .clickable { state.giftNotice = false }
                    ) {
                        Box(Modifier.matchParentSize().offset(3.dp, 4.dp).background(BROWN.copy(alpha = 0.16f)))
                        Row(
                            Modifier.fillMaxWidth()
                                .background(Color(0xFFF8D3CB))
                                .padding(horizontal = 16.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Glyph(IconKind.Paw, paw, 18.dp)
                            Text(
                                "Here is your seven day reward",
                                Modifier.weight(1f).padding(horizontal = 10.dp),
                                fontFamily = TitleFont, fontWeight = FontWeight.Black,
                                fontSize = 15.sp, color = BROWN, textAlign = TextAlign.Center
                            )
                            Glyph(IconKind.Paw, paw, 18.dp)
                        }
                        Tape(Color(0xFFB4CB94), 3f, Modifier.align(Alignment.TopCenter).offset(y = (-9).dp), width = 48)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            val roomShape = RoundedCornerShape(8.dp)
            Box(
                Modifier
                    .weight(1f)
                    .then(if (isWideWindow) Modifier.aspectRatio(0.85f) else Modifier.fillMaxWidth())
            ) {
                Box(Modifier.matchParentSize().offset(4.dp, 4.dp).background(BROWN.copy(alpha = 0.14f), roomShape))
                BoxWithConstraints(
                    Modifier
                        .fillMaxSize()
                        .clip(roomShape)
                        .background(Color(0xFFF3E5CC))
                        .border(1.5.dp, BROWN.copy(alpha = 0.6f), roomShape)
                ) {
                    val w = maxWidth
                    val h = maxHeight
                    val roomPxW = with(density) { w.toPx() }.coerceAtLeast(1f)
                    val roomPxH = with(density) { h.toPx() }.coerceAtLeast(1f)

                    AssetImage(
                        fileName = state.selectedBackground,
                        modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures { selectedId = null } },
                        placeholder = "Room background",
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.BottomCenter
                    )

                    placed.forEach { item ->
                        key("${state.currentRoomIndex}_${item.id}") {
                            RoomItem(state, item, w, h, roomPxW, roomPxH, item.id == selectedId) { selectedId = item.id }
                        }
                    }

                    CatView(
                        state.equipped.toList(),
                        Modifier.align(Alignment.BottomCenter).offset(y = h * 0.06f).fillMaxHeight(0.8f)
                    )

                    if (selected != null) {
                        key("${state.currentRoomIndex}_handle_${selected.id}") { ResizeHandle(state, selected, w, h, roomPxW) }
                        Panel(Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(10.dp)) {
                            Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp).heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    selected.name, Modifier.weight(1f), fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN,
                                    fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    MiniIconButton(IconKind.Minus) { state.resizeItem(selected.id, state.itemScale(selected) * 0.9f, persist = true) }
                                    MiniIconButton(IconKind.Plus) { state.resizeItem(selected.id, state.itemScale(selected) * 1.1f, persist = true) }
                                    MiniButton("Front") { state.bringToFront(selected.id) }
                                    MiniButton("Back") { state.sendToBack(selected.id) }
                                    MiniIconButton(IconKind.Trash, bg = Color(0xFFB5362F), tint = Color.White) {
                                        val id = selected.id
                                        selectedId = null
                                        state.removeFromActiveRoom(id)
                                    }
                                }
                            }
                        }
                    }
                }

            }

            Spacer(Modifier.height(12.dp))
            Surface(
                Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(8.dp),
                color = CREAM,
                border = BorderStroke(1.dp, BROWN.copy(alpha = 0.35f))
            ) {
                Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        WardrobeTabs(
                            labels = listOf("Outfits" to wearable.size, "Decor" to decorGroups.sumOf { it.second }),
                            selected = wardrobeTab,
                            onSelect = { wardrobeTab = it }
                        )
                        ShopPill { go(Screen.Shop) }
                    }
                    Spacer(Modifier.height(4.dp))
                    if (wardrobeTab == 0) {
                        if (wearable.isEmpty()) {
                            Text("None yet", color = BROWN.copy(alpha = 0.6f), fontSize = 12.sp)
                        } else {
                            LazyRow(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(wearable, key = { it.id }) { o -> WearChip(o, o.id in state.equipped) { state.toggleOutfit(o.id) } }
                            }
                        }
                    } else {
                        if (decorGroups.isEmpty()) {
                            Text("None yet", color = BROWN.copy(alpha = 0.6f), fontSize = 12.sp)
                        } else {
                            LazyRow(Modifier.fillMaxWidth().height(72.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(decorGroups, key = { it.first.id }) { group ->
                                    val d = group.first
                                    val hereIds = state.activeRoom.placedIds.filter { baseItemId(it) == d.id }
                                    WearChip(d, hereIds.isNotEmpty(), count = group.second) {
                                        if (state.freeCopies(d.id) > 0) {
                                            selectedId = state.placeInActiveRoom(d.id)
                                        } else if (hereIds.isNotEmpty()) {
                                            val last = hereIds.last()
                                            if (selectedId == last) selectedId = null
                                            state.removeFromActiveRoom(last)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            DarkButton("Get to work", modifier = Modifier.fillMaxWidth()) { go(Screen.Notebook) }
        }
    }
}

/** App name with a hand-drawn underline sitting just under the letters. */
@Composable
private fun CharnetTitle() {
    var baseline by remember { mutableStateOf(0f) }
    Text(
        "Charnet",
        Modifier.drawBehind {
            val w = size.width
            val y = baseline + 4.dp.toPx()
            val line = Path().apply {
                moveTo(2.dp.toPx(), y)
                cubicTo(w * 0.3f, y + 3.dp.toPx(), w * 0.65f, y + 3.dp.toPx(), w - 2.dp.toPx(), y - 1.dp.toPx())
            }
            drawPath(line, BROWN, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
            val x = w + 6.dp.toPx()
            val u = 1.dp.toPx()
            val heart = Path().apply {
                moveTo(x, y + 3 * u)
                cubicTo(x - 8 * u, y - 3 * u, x - 3 * u, y - 9 * u, x, y - 4 * u)
                cubicTo(x + 3 * u, y - 9 * u, x + 8 * u, y - 3 * u, x, y + 3 * u)
            }
            drawPath(heart, Color(0xFFD98C80))
        },
        fontSize = 40.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN,
        onTextLayout = { baseline = it.firstBaseline }
    )
}

/** Segmented switch for the wardrobe panel: a soft track with a raised pill under the active tab. */
@Composable
private fun WardrobeTabs(labels: List<Pair<String, Int>>, selected: Int, onSelect: (Int) -> Unit) {
    val track = RoundedCornerShape(999.dp)
    Row(
        Modifier
            .clip(track)
            .background(PAPER)
            .border(1.dp, BROWN.copy(alpha = 0.14f), track)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        labels.forEachIndexed { i, (label, count) ->
            val on = i == selected
            Row(
                Modifier
                    .clip(track)
                    .background(if (on) BROWN else Color.Transparent)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    label,
                    fontFamily = TitleFont, fontWeight = FontWeight.Black, fontSize = 12.sp,
                    color = if (on) TAN else BROWN.copy(alpha = 0.6f)
                )
                Text(
                    "$count",
                    fontSize = 11.sp,
                    color = if (on) TAN.copy(alpha = 0.75f) else BROWN.copy(alpha = 0.4f)
                )
            }
        }
    }
}

/** Shop entry point that sits beside the owned items. */
@Composable
private fun ShopPill(onClick: () -> Unit) {
    val shape = RoundedCornerShape(999.dp)
    Row(
        Modifier
            .shadow(2.dp, shape)
            .clip(shape)
            .background(CREAM)
            .border(1.dp, BROWN.copy(alpha = 0.35f), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Glyph(IconKind.Cart, BROWN, 16.dp)
    }
}

@Composable
private fun WearChip(item: ShopItem, on: Boolean, count: Int = 1, onClick: () -> Unit) {
    Column(Modifier.width(64.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(54.dp)) {
            Box(
                Modifier.size(50.dp).align(Alignment.BottomStart)
                    .clip(RoundedCornerShape(14.dp))
                    .background(PAPER)
                    .border(if (on) 2.dp else 1.dp, if (on) BROWN else BROWN.copy(alpha = 0.2f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onClick)
                    .padding(6.dp)
            ) { TrimmedAsset(item.file, Modifier.fillMaxSize(), item.name) }
            val tapes = listOf(Color(0xFFB4CB94), Color(0xFFA6C8D8), Color(0xFFC9B8E0))
            Tape(
                tapes[item.id.hashCode().mod(tapes.size)], -6f,
                Modifier.align(Alignment.TopCenter).offset(x = (-2).dp).height(9.dp), width = 26
            )
            if (count > 1) {
                Box(
                    Modifier.align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(999.dp))
                        .background(BROWN)
                        .border(1.5.dp, CREAM, RoundedCornerShape(999.dp))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) { Text("×$count", color = TAN, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold) }
            }
        }
        Text(item.name, fontSize = 9.sp, color = BROWN, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}

@Composable
private fun RoomItem(
    state: AppState, item: ShopItem, roomW: Dp, roomH: Dp,
    roomPxW: Float, roomPxH: Float, selected: Boolean, onSelect: () -> Unit
) {
    val g = geometry(state, item, roomW, roomH)
    val (fx, fy) = state.itemPosition(item)
    val currentFx by rememberUpdatedState(fx)
    val currentFy by rememberUpdatedState(fy)
    val currentFs by rememberUpdatedState(state.itemScale(item))

    Box(
        Modifier
            .offset(x = g.x, y = g.y)
            .size(g.w, g.h)
            .then(
                if (selected) Modifier.border(1.5.dp, BROWN.copy(alpha = 0.6f), RoundedCornerShape(10.dp)) else Modifier
            )
            .pointerInput(item.id) { detectTapGestures(onTap = { onSelect() }) }
            .pointerInput(item.id) {
                detectDragGestures(
                    onDragStart = { onSelect() },
                    onDragEnd = { state.save() },
                    onDragCancel = { state.save() }
                ) { change, dragAmount ->
                    change.consume()
                    state.moveItem(item.id, currentFx + dragAmount.x / roomPxW, currentFy + dragAmount.y / roomPxH)
                }
            }
            .pointerInput(item.id) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Scroll) {
                            val dy = event.changes.first().scrollDelta.y
                            state.resizeItem(item.id, currentFs * (1f - dy * 0.06f), persist = false)
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            }
    ) {
        TrimmedAsset(item.file, Modifier.fillMaxSize(), item.name, fill = true)
    }
}

@Composable
private fun ResizeHandle(state: AppState, item: ShopItem, roomW: Dp, roomH: Dp, roomPxW: Float) {
    val g = geometry(state, item, roomW, roomH)
    val aspect = Assets.load(item.file)?.aspect ?: 1f
    val currentFs by rememberUpdatedState(state.itemScale(item))
    val currentStretch by rememberUpdatedState(state.itemStretch(item))
    val currentAspect by rememberUpdatedState(aspect)

    // Corner: resize keeping the current shape
    Box(
        Modifier
            .offset(x = g.x + g.w - 12.dp, y = g.y + g.h - 12.dp)
            .size(24.dp)
            .shadow(3.dp, CircleShape)
            .clip(CircleShape)
            .background(BROWN)
            .border(2.dp, CREAM, CircleShape)
            .pointerInput(item.id) {
                detectDragGestures(
                    onDragEnd = { state.save() },
                    onDragCancel = { state.save() }
                ) { change, drag ->
                    change.consume()
                    val delta = (drag.x + drag.y * currentAspect / currentStretch) / 2f / roomPxW
                    state.resizeItem(item.id, currentFs + delta)
                }
            }
    )

    // Right edge: squish / expand horizontally
    Box(
        Modifier
            .offset(x = g.x + g.w - 6.dp, y = g.y + g.h / 2 - 14.dp)
            .size(12.dp, 28.dp)
            .shadow(3.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(ROSE)
            .border(2.dp, BROWN, RoundedCornerShape(6.dp))
            .pointerInput(item.id) {
                detectDragGestures(
                    onDragEnd = { state.save() },
                    onDragCancel = { state.save() }
                ) { change, drag ->
                    change.consume()
                    state.stretchWidth(item, currentFs + drag.x / roomPxW)
                }
            }
    )

    // Bottom edge: squish / expand vertically
    Box(
        Modifier
            .offset(x = g.x + g.w / 2 - 14.dp, y = g.y + g.h - 6.dp)
            .size(28.dp, 12.dp)
            .shadow(3.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp))
            .background(ROSE)
            .border(2.dp, BROWN, RoundedCornerShape(6.dp))
            .pointerInput(item.id) {
                detectDragGestures(
                    onDragEnd = { state.save() },
                    onDragCancel = { state.save() }
                ) { change, drag ->
                    change.consume()
                    val naturalHeightPx = (roomPxW * currentFs / currentAspect).coerceAtLeast(1f)
                    state.stretchHeight(item.id, currentStretch + drag.y / naturalHeightPx)
                }
            }
    )
}