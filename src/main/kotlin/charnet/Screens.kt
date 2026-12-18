package charnet

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.roundToInt

private val MOSS = Color(0xFF55762A)
private val SAGE = Color(0xFF78934A)
private val CREAM_WARM = Color(0xFFFDF8EE)
private val BLUSH_SOFT = Color(0xFFF9EAE1)
private val SAND_TRACK = Color(0xFFE6D5B8)
private val DELETE_RED = Color(0xFFB5362F)

// ---------------------------------------------------------------- Notebook

@Composable
private fun SessionPips(done: Int, needed: Int) {
    if (needed > 10) return
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(needed) { n ->
            Box(
                Modifier.size(9.dp).clip(CircleShape)
                    .background(if (n < done) SAGE else Color.Transparent)
                    .border(1.5.dp, if (n < done) SAGE else BROWN.copy(alpha = 0.35f), CircleShape)
            )
        }
    }
}

@Composable
private fun TaskCard(
    index: Int,
    task: Task,
    state: AppState,
    open: Boolean,
    selectedPart: Int?,
    onToggleOpen: () -> Unit,
    onSelectPart: (Int) -> Unit,
    onBulletRemoved: (Int) -> Unit,
    onRemove: () -> Unit
) {
    var bulletText by remember { mutableStateOf("") }
    val shape = RoundedCornerShape(16.dp)

    Surface(
        shape = shape,
        color = if (task.complete) CREAM.copy(alpha = 0.82f) else Color.White.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, BROWN.copy(alpha = if (open) 0.42f else 0.2f)),
        shadowElevation = 0.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 6.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // The project itself can never be picked: only its small tasks can.
                Column(
                    Modifier
                        .weight(1f)
                        .clickable(onClick = onToggleOpen)
                        .padding(vertical = 4.dp, horizontal = 8.dp)
                ) {
                    Text(
                        task.title,
                        color = BROWN,
                        fontFamily = TitleFont,
                        fontWeight = FontWeight.Black,
                        fontSize = 15.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        textDecoration = if (task.complete) TextDecoration.LineThrough else null
                    )
                    Spacer(Modifier.height(3.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SessionPips(task.done, task.sessions)
                        Text(
                            "${task.done}/${task.sessions} ${if (task.sessions == 1) "session" else "sessions"}",
                            fontSize = 11.sp,
                            color = BROWN.copy(alpha = 0.72f),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                Box(
                    Modifier
                        .clip(CircleShape)
                        .clickable(onClick = onToggleOpen)
                        .padding(8.dp)
                ) { Glyph(if (open) IconKind.ChevronDown else IconKind.ChevronRight, BROWN, 16.dp) }
            }

            if (open) {
                HorizontalDivider(color = BROWN.copy(alpha = 0.15f), modifier = Modifier.padding(vertical = 4.dp))
                if (task.bullets.isEmpty()) {
                    Text(
                        "No sessions yet. Add one below to be able to start a pomodoro.",
                        color = BROWN.copy(alpha = 0.6f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
                task.bullets.forEachIndexed { j, b ->
                    Row(
                        Modifier.fillMaxWidth()
                            .then(if (!b.done) Modifier.clickable { onSelectPart(j) } else Modifier),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (b.done) {
                            // Crossed off automatically after a finished pomodoro; can't be toggled by hand.
                            Checkbox(checked = true, onCheckedChange = null, enabled = false)
                        } else {
                            RadioButton(selected = selectedPart == j, onClick = { onSelectPart(j) })
                        }
                        Text(
                            b.text,
                            Modifier.weight(1f),
                            color = BROWN,
                            fontSize = 13.sp,
                            textDecoration = if (b.done) TextDecoration.LineThrough else null
                        )
                        if (state.canRemoveBullet(index, j)) {
                            Box(
                                Modifier
                                    .clip(CircleShape)
                                    .clickable { if (state.removeBullet(index, j)) onBulletRemoved(j) }
                                    .padding(8.dp)
                            ) { Glyph(IconKind.Close, DELETE_RED.copy(alpha = 0.8f), 12.dp) }
                        } else {
                            // Keeps the row aligned; the last unfinished small task can't be deleted.
                            Spacer(Modifier.size(36.dp))
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp, start = 4.dp, end = 4.dp)
                ) {
                    OutlinedTextField(
                        value = bulletText,
                        onValueChange = { bulletText = it },
                        placeholder = { Text("Add session", fontSize = 13.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    RoundIconButton(IconKind.Plus, enabled = bulletText.isNotBlank()) {
                        if (bulletText.isNotBlank()) {
                            state.addBullet(index, bulletText)
                            bulletText = ""
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth().padding(top = 8.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onRemove)
                            .padding(8.dp)
                    ) { Glyph(IconKind.Trash, DELETE_RED, 22.dp) }
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, trailing: String? = null, open: Boolean? = null, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(top = 6.dp, bottom = 2.dp, start = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text.uppercase(),
            fontSize = 11.sp,
            fontFamily = TitleFont,
            fontWeight = FontWeight.Black,
            color = BROWN.copy(alpha = 0.65f),
            letterSpacing = 1.sp
        )
        Spacer(Modifier.weight(1f))
        if (trailing != null) {
            Text(trailing, fontSize = 11.sp, color = BROWN.copy(alpha = 0.6f), modifier = Modifier.padding(end = 6.dp))
        }
        if (open != null) {
            Glyph(if (open) IconKind.ChevronDown else IconKind.ChevronRight, BROWN.copy(alpha = 0.6f), 12.dp, Modifier.padding(end = 6.dp))
        }
    }
}

/** Keeps a selection pointing at the same small task after small task [part] of [project] is deleted. */
private fun SubTask.afterRemoving(project: Int, part: Int): SubTask? = when {
    this.project != project || this.part < part -> this
    this.part == part -> null
    else -> SubTask(this.project, this.part - 1)
}

@Composable
fun NotebookScreen(state: AppState, back: () -> Unit, stats: () -> Unit, start: (SubTask) -> Unit) {
    var picked by remember { mutableStateOf<SubTask?>(null) }
    // Only one unfinished small task can be selected at a time.
    val selected = picked?.takeIf { state.tasks.getOrNull(it.project)?.bullets?.getOrNull(it.part)?.done == false }
    var title by remember { mutableStateOf("") }
    var openIdx by remember { mutableStateOf<Int?>(null) }
    var showDone by remember { mutableStateOf(false) }

    val todo = state.tasks.withIndex().filter { !it.value.complete }
    val done = state.tasks.withIndex().filter { it.value.complete }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHeader("Notebook", onBack = back) { RoundIconButton(IconKind.Chart, onClick = stats) }
        Spacer(Modifier.height(6.dp))
        Text(
            fmt(focusSeconds(state)),
            fontSize = 40.sp,
            fontFamily = TitleFont,
            fontWeight = FontWeight.Black,
            color = BROWN
        )
        Spacer(Modifier.height(12.dp))

        Card(
            Modifier.weight(1f).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            colors = CardDefaults.cardColors(containerColor = PAPER),
            border = BorderStroke(1.dp, BROWN.copy(alpha = 0.25f))
        ) {
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val cardAspect = maxWidth / maxHeight.coerceAtLeast(1.dp)
                AssetImage(
                    fileName = "notebook.jpg",
                    modifier = Modifier.fillMaxSize(),
                    placeholder = "Notebook background",
                    contentScale = if (cardAspect > 1.2f) ContentScale.FillWidth else ContentScale.Crop
                )
                Box(Modifier.fillMaxSize().background(PAPER.copy(alpha = 0.78f)))

                Column(Modifier.fillMaxSize().padding(12.dp)) {
                    LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (todo.isNotEmpty()) {
                            item { SectionLabel("To do", "${todo.size}") }
                            items(todo, key = { "t${it.index}_${it.value.title}" }) { iv ->
                                TaskCard(
                                    index = iv.index,
                                    task = iv.value,
                                    state = state,
                                    open = openIdx == iv.index,
                                    selectedPart = selected?.takeIf { it.project == iv.index }?.part,
                                    onToggleOpen = { openIdx = if (openIdx == iv.index) null else iv.index },
                                    onSelectPart = { j ->
                                        val sub = SubTask(iv.index, j)
                                        picked = if (picked == sub) null else sub
                                    },
                                    onBulletRemoved = { j -> picked = picked?.afterRemoving(iv.index, j) },
                                    onRemove = { picked = null; openIdx = null; state.removeTask(iv.index) }
                                )
                            }
                        }
                        if (done.isNotEmpty()) {
                            item {
                                SectionLabel(
                                    "Done",
                                    "${done.size}",
                                    open = showDone,
                                    onClick = { showDone = !showDone }
                                )
                            }
                            if (showDone) {
                                items(done, key = { "d${it.index}_${it.value.title}" }) { iv ->
                                    TaskCard(
                                        index = iv.index,
                                        task = iv.value,
                                        state = state,
                                        open = openIdx == iv.index,
                                        selectedPart = null,
                                        onToggleOpen = { openIdx = if (openIdx == iv.index) null else iv.index },
                                        onSelectPart = {},
                                        onBulletRemoved = { j -> picked = picked?.afterRemoving(iv.index, j) },
                                        onRemove = { picked = null; openIdx = null; state.removeTask(iv.index) }
                                    )
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = BROWN.copy(alpha = 0.2f), modifier = Modifier.padding(top = 6.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                placeholder = { Text("Project title") },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            DarkButton("Add", enabled = title.isNotBlank()) {
                                state.addTask(title)
                                title = ""
                                openIdx = state.tasks.lastIndex
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        DarkButton(
            "Start",
            enabled = selected != null
        ) { selected?.let(start) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = state.fastTimers, onCheckedChange = { state.fastTimers = it; state.save() })
            Text("Test mode (short timers)", color = BROWN, fontSize = 12.sp)
        }
    }
}

// ---------------------------------------------------------------- Focus (25 min)

@Composable
fun FocusScreen(state: AppState, session: SubTask, onDone: () -> Unit, onCancel: () -> Unit) {
    val total = remember { focusSeconds(state) }
    var left by remember { mutableStateOf(total) }
    LaunchedEffect(Unit) {
        while (left > 0) {
            delay(1000)
            left--
        }
        onDone()
    }
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        PointsPill(state.points)
        Spacer(Modifier.height(10.dp))
        Text(fmt(left), fontSize = 64.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN)
        LinearProgressIndicator(
            progress = { 1f - left.toFloat() / total.coerceAtLeast(1) },
            modifier = Modifier.width(240.dp).height(8.dp).clip(RoundedCornerShape(999.dp)),
            color = BROWN,
            trackColor = CREAM.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(16.dp))
        CatView(state.equipped.toList(), Modifier.height(290.dp))
        Spacer(Modifier.height(12.dp))
        Panel(Modifier.widthIn(min = 220.dp, max = 360.dp)) {
            Column(
                Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Text("Working on", fontSize = 11.sp, color = BROWN.copy(alpha = 0.6f))
                val project = state.tasks.getOrNull(session.project)
                val part = project?.bullets?.getOrNull(session.part)
                if (project != null && part != null) {
                    Text(
                        part.text,
                        color = BROWN,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        project.title,
                        color = BROWN.copy(alpha = 0.65f),
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        SoftButton("Give up", onClick = onCancel)
    }
}

// ---------------------------------------------------------------- Break (5 min mini-game)

/** Lets a mini-game attach a line of detail (e.g. the answer) to the result screen. */
val LocalGameDetail = compositionLocalOf<MutableState<String?>> { mutableStateOf<String?>(null) }

@Composable
fun BreakScreen(
    state: AppState,
    locked: Int,
    session: SubTask?,
    onExit: () -> Unit,
    onContinue: (SubTask) -> Unit
) {
    val game = remember { GAMES.random() }
    var left by remember { mutableStateOf(breakSeconds(state)) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    val detail = remember { mutableStateOf<String?>(null) }
    val bonus = (locked * WIN_BOOST).roundToInt()
    // Next unfinished small task of the same project, if there is one.
    val nextSub = session?.let { sub ->
        val next = state.tasks.getOrNull(sub.project)?.bullets?.indexOfFirst { !it.done } ?: -1
        if (next >= 0) SubTask(sub.project, next) else null
    }

    LaunchedEffect(result) {
        while (left > 0 && result == null) {
            delay(1000)
            left--
        }
    }

    val finish: (Boolean) -> Unit = { won ->
        if (result == null) {
            result = won
            state.recordGame(game.name, won)
            if (won) state.addPoints(bonus)
        }
    }

    val giveUp: () -> Unit = {
        if (result == null) {
            finish(false)
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(fmt(left), fontSize = 34.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN)
        Spacer(Modifier.height(4.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier.align(Alignment.CenterStart).width(116.dp),
                shape = RoundedCornerShape(999.dp),
                color = CREAM,
                border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))
            ) {
                Row(
                    Modifier.padding(vertical = 4.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Glyph(IconKind.Paw, PAW_YELLOW, 14.dp)
                    Spacer(Modifier.width(4.dp))
                    Text("$locked", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BROWN)
                }
            }
            Text(game.name, fontSize = 15.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN)
            Surface(
                modifier = Modifier.align(Alignment.CenterEnd).width(116.dp),
                shape = RoundedCornerShape(999.dp),
                color = ROSE_SOFT,
                border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))
            ) {
                Text(
                    "win +${(WIN_BOOST * 100).roundToInt()}%",
                    Modifier.padding(vertical = 4.dp),
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = BROWN
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        val gameShape = RoundedCornerShape(22.dp)
        Box(
            Modifier.weight(1f).fillMaxWidth()
                .shadow(8.dp, gameShape)
                .clip(gameShape)
                .background(Color(0xFFF3E5CC))
                .border(3.dp, BROWN, gameShape)
        ) {
            CompositionLocalProvider(LocalGameDetail provides detail) {
                game.content(left <= 0 || result != null, finish)
            }
            result?.let { won ->
                ResultOverlay(
                    title = if (won) "You won" else "You lost",
                    points = if (won) locked + bonus else locked,
                    detail = detail.value
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (result == null) {
            SoftButton("End game", onClick = giveUp)
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (nextSub != null) {
                    SoftButton("Back to notebook", onClick = onExit)
                    DarkButton("Next session") { onContinue(nextSub) }
                } else {
                    DarkButton("Back to notebook", onClick = onExit)
                }
            }
        }
    }
}

@Composable
private fun ResultOverlay(title: String, points: Int, detail: String?) {
    Box(
        Modifier.fillMaxSize()
            .background(BROWN.copy(alpha = 0.35f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Box(Modifier.size(210.dp).graphicsLayer { rotationZ = -2f }) {
            Box(Modifier.fillMaxSize().offset(4.dp, 5.dp).background(BROWN.copy(alpha = 0.2f)))
            Column(
                Modifier.fillMaxSize().background(NOTE_BUTTER).padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(title, fontSize = 20.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Glyph(IconKind.Paw, PAW_YELLOW, 34.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("+$points", fontSize = 48.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN)
                }
                if (detail != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(detail, fontSize = 13.sp, color = BROWN, textAlign = TextAlign.Center)
                }
            }
            Tape(TAPE_SAGE, -3f, Modifier.align(Alignment.TopCenter).offset(y = (-9).dp))
        }
    }
}

// ---------------------------------------------------------------- Shop

private val COIN_GOLD = Color(0xFFE0A93B)

@Composable
private fun ShopButton(text: String, enabled: Boolean, filled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.fillMaxWidth().height(34.dp),
        shape = RoundedCornerShape(12.dp),
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
        border = if (filled) null else BorderStroke(1.dp, BROWN.copy(alpha = 0.35f)),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (filled) BROWN else CREAM,
            contentColor = if (filled) TAN else BROWN,
            disabledContainerColor = if (filled) BROWN.copy(alpha = 0.3f) else CREAM.copy(alpha = 0.5f),
            disabledContentColor = if (filled) TAN.copy(alpha = 0.8f) else BROWN.copy(alpha = 0.4f)
        )
    ) { Text(text, fontFamily = TitleFont, fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1) }
}

@Composable
fun ShopScreen(state: AppState, back: () -> Unit) {
    var tab by remember { mutableStateOf(ItemKind.Decor) }
    var notice by remember { mutableStateOf<String?>(null) }
    val tabs = listOf(ItemKind.Decor to "Decor", ItemKind.Wear to "Outfits", ItemKind.Background to "Walls")
    val shown = SHOP.filter { it.kind == tab }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2200)
            notice = null
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            ScreenHeader("Closet", onBack = back) { PointsPill(state.points) }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                tabs.forEach { (kind, label) ->
                    val on = tab == kind
                    Box(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (on) BROWN else CREAM)
                            .border(1.dp, BROWN.copy(alpha = if (on) 1f else 0.25f), RoundedCornerShape(14.dp))
                            .clickable { tab = kind }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (on) TAN else BROWN, fontFamily = TitleFont, fontWeight = FontWeight.Black, fontSize = 13.sp)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyVerticalGrid(
                GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp)
            ) {
                items(shown, key = { it.id }) { item ->
                    val qty = state.quantityOwned(item.id)
                    val owned = qty > 0
                    val wearing = item.id in state.equipped
                    val isEquippedBg = item.isBackground && state.selectedBackground == item.file
                    val canAfford = state.points >= item.price
                    val label = when {
                        item.isBackground -> "wall"
                        item.isWear -> item.slot ?: "accessory"
                        else -> "decor"
                    }

                    Box(Modifier.padding(top = 6.dp)) {
                        Panel(Modifier.fillMaxWidth(), color = if (owned) CREAM else PAPER) {
                            Column(Modifier.padding(8.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(
                                    Modifier.fillMaxWidth().height(92.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                ) {
                                    if (item.isBackground) {
                                        AssetImage(item.file, Modifier.fillMaxSize(), item.name, ContentScale.Crop)
                                    } else {
                                        TrimmedAsset(item.file, Modifier.fillMaxSize().padding(8.dp), item.name)
                                    }
                                    if (owned) {
                                        Box(
                                            Modifier.align(Alignment.TopEnd).padding(5.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                                .background(if (item.isDecor) BROWN else SAGE)
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                if (item.isDecor) "×$qty" else "Owned",
                                                color = if (item.isDecor) TAN else Color.White,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(5.dp))
                                Text(
                                    item.name,
                                    fontSize = 12.sp,
                                    color = BROWN,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(label, fontSize = 10.sp, color = BROWN.copy(alpha = 0.6f))
                                    if (item.price > 0 && (item.isDecor || !owned)) {
                                        Text("  ·  ", fontSize = 10.sp, color = BROWN.copy(alpha = 0.35f))
                                        Box(Modifier.size(8.dp).clip(CircleShape).background(COIN_GOLD))
                                        Spacer(Modifier.width(3.dp))
                                        Text(
                                            "${item.price}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = if (canAfford) BROWN else DELETE_RED
                                        )
                                    }
                                }
                                Spacer(Modifier.height(5.dp))

                                when {
                                    item.isDecor -> ShopButton(
                                        text = if (owned) "Buy another" else "Buy · ${item.price}",
                                        enabled = canAfford
                                    ) {
                                        if (state.buy(item)) {
                                            val total = state.quantityOwned(item.id)
                                            notice = if (total > 1) "Bought another ${item.name} (you own $total)"
                                            else "Bought ${item.name} — placed in your room"
                                        }
                                    }
                                    item.isWear && !owned -> ShopButton("Buy · ${item.price}", canAfford) {
                                        if (state.buy(item)) notice = "Bought ${item.name}"
                                    }
                                    item.isWear -> ShopButton(if (wearing) "Take off" else "Wear", true, filled = !wearing) {
                                        state.toggleOutfit(item.id)
                                    }
                                    item.isBackground && !owned -> ShopButton("Buy · ${item.price}", canAfford) {
                                        if (state.buy(item)) notice = "Bought ${item.name} — applied to this room"
                                    }
                                    else -> ShopButton(if (isEquippedBg) "Active" else "Use", !isEquippedBg, filled = !isEquippedBg) {
                                        state.selectBackground(item)
                                    }
                                }
                            }
                        }
                        val tapes = listOf(TAPE_SAGE, TAPE_SKY, TAPE_LILAC)
                        Tape(
                            tapes[item.id.hashCode().mod(tapes.size)], -4f,
                            Modifier.align(Alignment.TopCenter).offset(y = (-6).dp).height(12.dp), width = 40
                        )
                    }
                }
            }
        }
        notice?.let { msg ->
            Panel(Modifier.align(Alignment.BottomCenter).padding(16.dp), color = CREAM) {
                Text(msg, Modifier.padding(horizontal = 14.dp, vertical = 9.dp), color = BROWN, fontSize = 12.sp)
            }
        }
    }
}

// ---------------------------------------------------------------- Stats (bullet-journal styling)

private val J_PAGE = Color(0xFFFBF3DF)
private val J_PAGE_ROSE = Color(0xFFFBEBE0)
private val TAPE_ROSE = Color(0xFFE7A9A0)
private val TAPE_SAGE = Color(0xFFB4CB94)
private val TAPE_LILAC = Color(0xFFC9B8E0)
private val TAPE_SKY = Color(0xFFA6C8D8)
private val NOTE_BUTTER = Color(0xFFFBE9A6)
private val NOTE_ROSE = Color(0xFFF8D3CB)
private val NOTE_SAGE = Color(0xFFDCE8C4)

/** Faint dot grid printed on a page, like the inside of a dotted notebook. */
private fun Modifier.dotGrid(step: Float = 16f, alpha: Float = 0.16f): Modifier = drawBehind {
    val gap = step.dp.toPx()
    val r = 0.9.dp.toPx()
    val c = BROWN.copy(alpha = alpha)
    var y = gap
    while (y < size.height) {
        var x = gap
        while (x < size.width) {
            drawCircle(c, r, Offset(x, y))
            x += gap
        }
        y += gap
    }
}

/** A strip of washi tape, slightly crooked. */
@Composable
fun Tape(color: Color, tilt: Float, modifier: Modifier = Modifier, width: Int = 64) {
    Box(
        modifier
            .width(width.dp).height(18.dp)
            .graphicsLayer { rotationZ = tilt }
            .background(color.copy(alpha = 0.85f))
            .drawBehind {
                val gap = 7.dp.toPx()
                var x = gap
                while (x < size.width) {
                    drawLine(Color.White.copy(alpha = 0.35f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.5.dp.toPx())
                    x += gap
                }
            }
    )
}

/** Paper page with ink outline, a hard offset shadow and optional washi tape on top. */
@Composable
private fun JournalCard(
    modifier: Modifier = Modifier,
    tape: Color? = null,
    tapeTilt: Float = -2f,
    paper: Color = J_PAGE,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(6.dp)
    Box(modifier.padding(top = if (tape != null) 10.dp else 0.dp, end = 4.dp, bottom = 4.dp)) {
        Box(Modifier.matchParentSize().offset(4.dp, 4.dp).background(BROWN.copy(alpha = 0.16f), shape))
        Column(
            Modifier.fillMaxWidth()
                .clip(shape)
                .background(paper)
                .dotGrid()
                .border(1.5.dp, BROWN.copy(alpha = 0.6f), shape),
            content = content
        )
        if (tape != null) Tape(tape, tapeTilt, Modifier.align(Alignment.TopCenter).offset(y = (-10).dp))
    }
}

/** Heading with a coloured underline. */
@Composable
private fun JournalHeading(text: String, marker: Color = TAPE_LILAC, fontSize: Int = 16) {
    Box(
        Modifier.drawBehind {
            val y = size.height
            drawLine(
                marker, Offset(0f, y), Offset(size.width, y),
                strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round
            )
        }
    ) {
        Text(text, fontSize = fontSize.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN)
    }
}

@Composable
private fun DashedRule(alpha: Float = 0.35f, modifier: Modifier = Modifier) {
    Box(
        modifier.fillMaxWidth().height(2.dp).drawBehind {
            drawLine(
                BROWN.copy(alpha = alpha), Offset(0f, 1.dp.toPx()), Offset(size.width, 1.dp.toPx()),
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()))
            )
        }
    )
}

/** Ten little boxes you colour in, like a habit tracker. */
@Composable
private fun TrackerBoxes(fraction: Float, fill: Color, boxes: Int = 10) {
    val filled = (fraction.coerceIn(0f, 1f) * boxes).roundToInt()
    val shape = RoundedCornerShape(3.dp)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        repeat(boxes) { n ->
            val on = n < filled
            Box(
                Modifier.weight(1f).height(12.dp).clip(shape)
                    .background(if (on) fill else Color.Transparent)
                    .border(1.dp, BROWN.copy(alpha = if (on) 0.55f else 0.3f), shape)
            )
        }
    }
}

@Composable
fun StatsScreen(state: AppState, back: () -> Unit) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()
    val streak = state.streak()
    val totalGames = state.gameStats.values.sumOf { it.first }
    val totalWins = state.gameStats.values.sumOf { it.second }
    val winRate = if (totalGames == 0) 0 else (totalWins * 100 / totalGames)
    val bestStreak = run {
        var best = 0
        var current = 0
        var previous: LocalDate? = null
        state.activeDays.sorted().forEach { day ->
            val prev = previous
            current = if (prev != null && day == prev.plusDays(1)) current + 1 else 1
            best = maxOf(best, current)
            previous = day
        }
        best
    }
    val focusHours = state.pomodoros * 25 / 60
    val focusMinutes = state.pomodoros * 25 % 60

    Box(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .widthIn(max = 660.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ScreenHeader("Statistics", onBack = back, backIcon = IconKind.Back) {
                JournalHeading("$streak day streak", TAPE_ROSE, 12)
            }

            Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatSummaryCard(
                    label = "Focus",
                    value = "${state.pomodoros}",
                    sub = "sessions",
                    tint = NOTE_BUTTER,
                    tape = TAPE_ROSE,
                    tilt = -1.5f,
                    modifier = Modifier.weight(1f)
                )
                StatSummaryCard(
                    label = "Time",
                    value = "${focusHours}h ${focusMinutes}m",
                    sub = "focused",
                    tint = NOTE_ROSE,
                    tape = TAPE_SKY,
                    tilt = 1f,
                    modifier = Modifier.weight(1f)
                )
                StatSummaryCard(
                    label = "Points",
                    value = "${state.points}",
                    sub = "",
                    paw = true,
                    tint = NOTE_SAGE,
                    tape = TAPE_LILAC,
                    tilt = -0.8f,
                    modifier = Modifier.weight(1f)
                )
            }

            JournalCard(Modifier.fillMaxWidth().padding(top = 8.dp), tape = TAPE_ROSE, tapeTilt = -2.5f) {
                Column(Modifier.padding(14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        JournalHeading("Calendar")
                        if (month != YearMonth.now()) {
                            TextButton(
                                onClick = { month = YearMonth.now() },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Today", color = MOSS, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                        }
                    }

                    Row(
                        Modifier.padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        TextButton(
                            onClick = { month = month.minusMonths(1) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Glyph(IconKind.ChevronLeft, BROWN, 16.dp)
                        }
                        Text(
                            "${month.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${month.year}",
                            fontFamily = TitleFont,
                            fontWeight = FontWeight.Black,
                            fontSize = 15.sp,
                            color = BROWN,
                            modifier = Modifier.width(150.dp),
                            textAlign = TextAlign.Center
                        )
                        TextButton(
                            onClick = { month = month.plusMonths(1) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Glyph(IconKind.ChevronRight, BROWN, 16.dp)
                        }
                    }

                    Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su").forEach {
                            Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                Text(
                                    it,
                                    textAlign = TextAlign.Center,
                                    fontSize = 10.sp,
                                    fontFamily = TitleFont,
                                    fontWeight = FontWeight.Black,
                                    color = BROWN.copy(alpha = 0.55f)
                                )
                            }
                        }
                    }
                    DashedRule(0.25f, Modifier.padding(bottom = 4.dp))

                    val offset = month.atDay(1).dayOfWeek.value - 1
                    val cells = List(offset) { 0 } + (1..month.lengthOfMonth()).toList()
                    cells.chunked(7).forEach { week ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            for (i in 0 until 7) {
                                val d = week.getOrNull(i) ?: 0
                                val date = if (d > 0) month.atDay(d) else null
                                val active = date != null && date in state.activeDays
                                val isToday = date == today
                                val ring = when {
                                    d == 0 -> 0f
                                    isToday -> 0.85f
                                    active -> 0.55f
                                    else -> 0.2f
                                }
                                Box(
                                    Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(if (active) SAGE else Color.Transparent)
                                        .border(if (isToday) 2.dp else 1.dp, BROWN.copy(alpha = ring), CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (d > 0) {
                                        Text(
                                            d.toString(),
                                            fontSize = 12.sp,
                                            fontWeight = if (active || isToday) FontWeight.Bold else FontWeight.Normal,
                                            color = if (active) Color.White else BROWN
                                        )
                                    }
                                }
                            }
                        }
                    }

                    DashedRule(0.25f, Modifier.padding(vertical = 8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${state.activeDays.size} active day(s) · Best $bestStreak d", fontSize = 12.sp, color = BROWN)
                        Text("${state.totalTasksCompleted} tasks done", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BROWN)
                    }
                }
            }

            JournalCard(Modifier.fillMaxWidth().padding(top = 8.dp), tape = TAPE_SAGE, tapeTilt = 2f) {
                Column(Modifier.padding(14.dp)) {
                    // name, progress so far, target
                    val milestones = listOf(
                        Triple("First focus session", state.pomodoros, 1),
                        Triple("10 focus sessions", state.pomodoros, 10),
                        Triple("50 focus sessions", state.pomodoros, 50),
                        Triple("5 tasks finished", state.totalTasksCompleted, 5),
                        Triple("5 mini-games played", totalGames, 5),
                        Triple("5 mini-games won", totalWins, 5),
                        Triple("7-day streak", bestStreak, 7)
                    )
                    val unlockedCount = milestones.count { it.second >= it.third }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        JournalHeading("Milestones", TAPE_SAGE)
                        Text("$unlockedCount of ${milestones.size}", fontSize = 12.sp, color = BROWN.copy(alpha = 0.65f))
                    }
                    Spacer(Modifier.height(6.dp))

                    milestones.forEachIndexed { idx, (name, progress, target) ->
                        val unlocked = progress >= target
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(10.dp).clip(CircleShape)
                                    .background(if (unlocked) MOSS else Color.Transparent)
                                    .border(1.dp, if (unlocked) MOSS else BROWN.copy(alpha = 0.4f), CircleShape)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(name, Modifier.weight(1f), color = BROWN, fontSize = 13.sp)
                            Text(
                                if (unlocked) "Done" else "$progress / $target",
                                fontSize = 12.sp,
                                color = if (unlocked) MOSS else BROWN.copy(alpha = 0.6f)
                            )
                        }
                        if (idx < milestones.lastIndex) HorizontalDivider(color = BROWN.copy(alpha = 0.12f))
                    }
                }
            }

            JournalCard(Modifier.fillMaxWidth().padding(top = 8.dp), tape = TAPE_SKY, tapeTilt = -1.5f) {
                Column(Modifier.padding(14.dp)) {
                    JournalHeading("Mini-games", TAPE_SKY)
                    Spacer(Modifier.height(6.dp))
                    Text("$totalWins wins / $totalGames games · $winRate% win rate", fontSize = 12.sp, color = BROWN)
                    Spacer(Modifier.height(8.dp))
                    GAMES.forEach { g ->
                        val (played, won) = state.gameStats[g.name] ?: (0 to 0)
                        val rate = if (played == 0) 0 else won * 100 / played
                        Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(g.name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BROWN)
                                Text("$won / $played · $rate%", fontSize = 11.sp, color = BROWN)
                            }
                            Spacer(Modifier.height(4.dp))
                            TrackerBoxes(rate / 100f, SAGE)
                        }
                    }
                }
            }

            JournalCard(Modifier.fillMaxWidth().padding(top = 8.dp), tape = TAPE_LILAC, tapeTilt = 2.5f, paper = J_PAGE_ROSE) {
                Column(Modifier.padding(14.dp)) {
                    JournalHeading("Daily goal", TAPE_ROSE)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Finish one focus session today to keep your streak. Current streak: $streak day(s).",
                        fontSize = 12.sp,
                        color = BROWN
                    )
                    Spacer(Modifier.height(10.dp))
                    val giftProgress = minOf(streak, 7)
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        repeat(7) { n ->
                            val on = n < giftProgress
                            Box(
                                Modifier.size(28.dp).clip(CircleShape)
                                    .background(if (on) MOSS else Color.Transparent)
                                    .border(1.5.dp, BROWN.copy(alpha = if (on) 0.7f else 0.35f), CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (on) Glyph(IconKind.Close, Color.White, 12.dp)
                                else Text("${n + 1}", fontSize = 10.sp, color = BROWN.copy(alpha = 0.45f))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        when {
                            state.giftClaimed -> "7-day reward claimed. It is in your room."
                            state.giftAvailable -> "Your 7-day reward is ready."
                            else -> "$giftProgress / 7 days to the reward"
                        },
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = BROWN
                    )
                    if (state.giftAvailable) {
                        Spacer(Modifier.height(8.dp))
                        DarkButton("Claim reward") { state.claimGift() }
                    }
                    Spacer(Modifier.height(10.dp))
                    SoftButton("Test: claim 7-day reward now") { state.grantSevenDayReward() }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }
}

/** Sticky-note style summary: square corners, a strip of tape and a slight tilt. */
@Composable
private fun StatSummaryCard(
    label: String,
    value: String,
    sub: String,
    tint: Color,
    tape: Color,
    tilt: Float,
    modifier: Modifier = Modifier,
    paw: Boolean = false
) {
    val shape = RoundedCornerShape(3.dp)
    Box(modifier.graphicsLayer { rotationZ = tilt }.padding(top = 9.dp, end = 3.dp, bottom = 3.dp)) {
        Box(Modifier.matchParentSize().offset(3.dp, 3.dp).background(BROWN.copy(alpha = 0.16f), shape))
        Column(
            Modifier.fillMaxWidth()
                .clip(shape)
                .background(tint)
                .border(1.dp, BROWN.copy(alpha = 0.4f), shape)
                .padding(horizontal = 10.dp, vertical = 12.dp)
        ) {
            Text(
                label.uppercase(), fontSize = 10.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black,
                color = BROWN.copy(alpha = 0.7f), letterSpacing = 1.sp
            )
            Spacer(Modifier.height(2.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (paw) {
                    Glyph(IconKind.Paw, PAW_YELLOW, 18.dp)
                    Spacer(Modifier.width(5.dp))
                }
                Text(value, fontSize = 20.sp, fontFamily = TitleFont, fontWeight = FontWeight.Black, color = BROWN, maxLines = 1)
            }
            if (sub.isNotEmpty()) Text(sub, fontSize = 10.sp, color = BROWN.copy(alpha = 0.7f))
        }
        Tape(tape, -4f, Modifier.align(Alignment.TopCenter).offset(y = (-9).dp), width = 44)
    }
}