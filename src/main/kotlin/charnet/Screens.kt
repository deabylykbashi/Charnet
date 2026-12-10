package charnet

import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

// ---------------------------------------------------------------- Notebook

@Composable
fun NotebookScreen(state: AppState, back: () -> Unit, stats: () -> Unit, start: (List<Int>) -> Unit) {
    val selected = remember { mutableStateListOf<Int>() }
    var title by remember { mutableStateOf("") }
    var needed by remember { mutableStateOf(1) }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHeader("Notebook", onBack = back) { SoftButton("Stats", onClick = stats) }
        Spacer(Modifier.height(6.dp))
        Surface(
            shape = RoundedCornerShape(999.dp), color = CREAM, shadowElevation = 2.dp,
            border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))
        ) {
            Text(
                fmt(focusSeconds(state)),
                Modifier.padding(horizontal = 26.dp, vertical = 4.dp),
                fontSize = 40.sp, fontWeight = FontWeight.ExtraBold, color = BROWN
            )
        }
        Spacer(Modifier.height(12.dp))

        Card(
            Modifier.weight(1f).fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
            colors = CardDefaults.cardColors(containerColor = PAPER),
            border = BorderStroke(1.dp, BROWN.copy(alpha = 0.25f))
        ) {
            Box(Modifier.fillMaxSize()) {
                AssetImage(
                    fileName = "notebook.jpg",
                    modifier = Modifier.fillMaxSize(),
                    placeholder = "Notebook background",
                    contentScale = ContentScale.Crop
                )
                Box(Modifier.fillMaxSize().background(PAPER.copy(alpha = 0.72f)))

                Column(Modifier.fillMaxSize().padding(14.dp)) {
                    if (state.tasks.isEmpty()) {
                        Text("No tasks yet. Add one below!", color = BROWN.copy(alpha = 0.7f), fontSize = 13.sp)
                    }
                    LazyColumn(Modifier.weight(1f)) {
                        itemsIndexed(state.tasks) { i, t ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(
                                    checked = i in selected,
                                    enabled = !t.complete,
                                    onCheckedChange = { if (it) selected.add(i) else selected.remove(i) }
                                )
                                Text(
                                    t.title, Modifier.weight(1f), color = BROWN,
                                    textDecoration = if (t.complete) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                                )
                                Text("${t.done}/${t.needed}", color = BROWN, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                                TextButton(onClick = { selected.clear(); state.removeTask(i) }) { Text("Remove", color = BROWN, fontSize = 12.sp) }
                            }
                        }
                    }
                    HorizontalDivider(color = BROWN.copy(alpha = 0.2f))
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        OutlinedTextField(
                            value = title, onValueChange = { title = it },
                            placeholder = { Text("+ Add task") }, singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { if (needed > 1) needed-- }) { Text("−", color = BROWN) }
                        Text("$needed", color = BROWN, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { needed++ }) { Text("+", color = BROWN) }
                        DarkButton("Add", enabled = title.isNotBlank()) {
                            state.addTask(title, needed); title = ""; needed = 1
                        }
                    }
                    Text("sessions per task", color = BROWN.copy(alpha = 0.6f), fontSize = 10.sp)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        DarkButton("Start (${selected.size} task(s))", enabled = selected.isNotEmpty()) { start(selected.toList()) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = state.fastTimers, onCheckedChange = { state.fastTimers = it; state.save() })
            Text("Test mode (short timers)", color = BROWN, fontSize = 12.sp)
        }
    }
}

// ---------------------------------------------------------------- Focus (25 min)

@Composable
fun FocusScreen(state: AppState, session: List<Int>, onDone: () -> Unit, onCancel: () -> Unit) {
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
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center
    ) {
        PointsPill(state.points)
        Spacer(Modifier.height(10.dp))
        Text(fmt(left), fontSize = 64.sp, fontWeight = FontWeight.ExtraBold, color = BROWN)
        LinearProgressIndicator(
            progress = { 1f - left.toFloat() / total.coerceAtLeast(1) },
            modifier = Modifier.width(240.dp).height(8.dp).clip(RoundedCornerShape(999.dp)),
            color = BROWN, trackColor = CREAM.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(16.dp))
        CatView(state.equipped.toList(), Modifier.height(290.dp))
        Spacer(Modifier.height(12.dp))
        Panel(Modifier.widthIn(min = 200.dp, max = 360.dp)) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Working on", fontSize = 11.sp, color = BROWN.copy(alpha = 0.6f))
                session.mapNotNull { state.tasks.getOrNull(it) }.forEach {
                    Text(it.title, color = BROWN, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
fun BreakScreen(state: AppState, locked: Int, onExit: () -> Unit) {
    val game = remember { GAMES.random() }
    var left by remember { mutableStateOf(breakSeconds(state)) }
    var result by remember { mutableStateOf<Boolean?>(null) }
    var gaveUp by remember { mutableStateOf(false) }
    val detail = remember { mutableStateOf<String?>(null) }
    val bonus = (locked * WIN_BOOST).roundToInt()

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

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(fmt(left), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = BROWN)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(999.dp), color = CREAM, border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))) {
                Text("$locked pts locked", Modifier.padding(horizontal = 12.dp, vertical = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BROWN)
            }
            Text(game.name, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, color = BROWN)
            Surface(shape = RoundedCornerShape(999.dp), color = ROSE_SOFT, border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))) {
                Text("win +${(WIN_BOOST * 100).roundToInt()}%", Modifier.padding(horizontal = 12.dp, vertical = 4.dp), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BROWN)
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
            // Once a result exists, the game is told time is up so its loops stop.
            CompositionLocalProvider(LocalGameDetail provides detail) {
                game.content(left <= 0 || result != null, finish)
            }
            result?.let { won ->
                ResultOverlay(
                    won = won,
                    title = when {
                        won -> "You won!"
                        gaveUp -> "You gave up"
                        left <= 0 -> "Time's up!"
                        else -> "Not this time"
                    },
                    subtitle = if (won) "+$bonus bonus points" else "Your $locked points are safe.",
                    detail = if (won) null else detail.value,
                    onExit = onExit
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (result == null) {
            Text("Break in progress…", color = BROWN, fontSize = 12.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("Give up") {
                    gaveUp = true
                    finish(false)
                }
                DarkButton("Skip break", onClick = onExit)
            }
        } else {
            DarkButton("Back to notebook", onClick = onExit)
        }
    }
}

@Composable
private fun ResultOverlay(won: Boolean, title: String, subtitle: String, detail: String?, onExit: () -> Unit) {
    Box(
        Modifier.fillMaxSize()
            .background(BROWN.copy(alpha = 0.6f))
            .pointerInput(Unit) { detectTapGestures { } },
        contentAlignment = Alignment.Center
    ) {
        Panel(Modifier.padding(24.dp).widthIn(max = 320.dp), color = if (won) CREAM else PAPER) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(title, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, color = BROWN, textAlign = TextAlign.Center)
                Spacer(Modifier.height(4.dp))
                Surface(shape = RoundedCornerShape(999.dp), color = if (won) ROSE_SOFT else CREAM) {
                    Text(
                        subtitle, Modifier.padding(horizontal = 14.dp, vertical = 5.dp),
                        fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BROWN, textAlign = TextAlign.Center
                    )
                }
                if (!detail.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text(detail, fontSize = 13.sp, color = BROWN.copy(alpha = 0.85f), textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(16.dp))
                DarkButton("Back to notebook", onClick = onExit)
            }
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
    ) { Text(text, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1) }
}

@Composable
fun ShopScreen(state: AppState, back: () -> Unit) {
    var tab by remember { mutableStateOf(ItemKind.Decor) }
    var notice by remember { mutableStateOf<String?>(null) }
    val tabs = listOf(ItemKind.Decor to "Decor", ItemKind.Wear to "Cat wear", ItemKind.Background to "Walls")
    val shown = SHOP.filter { it.kind == tab }

    LaunchedEffect(notice) {
        if (notice != null) {
            delay(2200)
            notice = null
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        ScreenHeader("Shop", onBack = back) { PointsPill(state.points) }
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
                    Text(label, color = if (on) TAN else BROWN, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }
            }
        }

        // Purchase confirmation / hint strip
        Spacer(Modifier.height(8.dp))
        Panel(Modifier.fillMaxWidth().heightIn(min = 34.dp), color = if (notice != null) ROSE_SOFT else CREAM) {
            Box(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.CenterStart) {
                Text(
                    notice ?: when (tab) {
                        ItemKind.Decor -> "Decor can be bought as many times as you like."
                        ItemKind.Wear -> "Your cat can wear one item per slot."
                        ItemKind.Background -> "Pick a wall for the room you're in."
                    },
                    color = BROWN.copy(alpha = if (notice != null) 1f else 0.7f),
                    fontSize = 12.sp,
                    fontWeight = if (notice != null) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
        Spacer(Modifier.height(10.dp))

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

                Panel(Modifier.fillMaxWidth(), color = if (owned) CREAM else PAPER) {
                    Column(Modifier.padding(8.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.fillMaxWidth().height(92.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Brush.verticalGradient(listOf(ROSE_SOFT.copy(alpha = 0.8f), ROSE_SOFT.copy(alpha = 0.35f))))
                        ) {
                            if (item.isBackground) {
                                AssetImage(item.file, Modifier.fillMaxSize(), item.name, ContentScale.Crop)
                            } else {
                                TrimmedAsset(item.file, Modifier.fillMaxSize().padding(8.dp), item.name)
                            }
                            // Owned-count badge (decor can stack; other kinds just show "Owned")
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
                                        fontSize = 10.sp, fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(5.dp))
                        Text(
                            item.name, fontSize = 12.sp, color = BROWN, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(label, fontSize = 10.sp, color = BROWN.copy(alpha = 0.6f))
                            if (item.price > 0 && (item.isDecor || !owned)) {
                                Text("  ·  ", fontSize = 10.sp, color = BROWN.copy(alpha = 0.35f))
                                Box(Modifier.size(8.dp).clip(CircleShape).background(COIN_GOLD))
                                Spacer(Modifier.width(3.dp))
                                Text(
                                    "${item.price}", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                                    color = if (canAfford) BROWN else Color(0xFFB5362F)
                                )
                            }
                        }
                        Spacer(Modifier.height(5.dp))

                        when {
                            // Decor: always buyable, copies stack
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
                            // Wear: buy once, then toggle
                            item.isWear && !owned -> ShopButton("Buy · ${item.price}", canAfford) {
                                if (state.buy(item)) notice = "Bought ${item.name}"
                            }
                            item.isWear -> ShopButton(if (wearing) "Take off" else "Wear", true, filled = !wearing) {
                                state.toggleOutfit(item.id)
                            }
                            // Walls: buy once, then apply to the current room
                            item.isBackground && !owned -> ShopButton("Buy · ${item.price}", canAfford) {
                                if (state.buy(item)) notice = "Bought ${item.name} — applied to this room"
                            }
                            else -> ShopButton(if (isEquippedBg) "Active" else "Use", !isEquippedBg, filled = !isEquippedBg) {
                                state.selectBackground(item)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- Stats

@Composable
fun StatsScreen(state: AppState, back: () -> Unit) {
    var month by remember { mutableStateOf(YearMonth.now()) }
    val today = LocalDate.now()
    val streak = state.streak()
    val totalGames = state.gameStats.values.sumOf { it.first }
    val totalWins = state.gameStats.values.sumOf { it.second }
    val winRate = if (totalGames == 0) 0 else (totalWins * 100 / totalGames)
    val favoriteGame = state.gameStats.entries
        .filter { it.value.first > 0 }
        .maxByOrNull { it.value.second }
        ?.key ?: "Not played yet"
    val bestStreak = run {
        var best = 0
        var current = 0
        var previous: LocalDate? = null
        state.activeDays.sorted().forEach { day ->
            current = if (previous != null && day == previous!!.plusDays(1)) current + 1 else 1
            best = maxOf(best, current)
            previous = day
        }
        best
    }
    val focusHours = state.pomodoros * 25 / 60
    val focusMinutes = state.pomodoros * 25 % 60

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            RoundIconButton("‹", back)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = BLUSH_SOFT,
                border = BorderStroke(1.dp, BROWN.copy(alpha = 0.2f))
            ) {
                Text(
                    "$streak day streak",
                    Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = BROWN
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = CREAM_WARM,
            border = BorderStroke(1.dp, BROWN.copy(alpha = 0.16f))
        ) {
            Text(
                "Cozy Diary",
                Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = MOSS
            )
        }
        Spacer(Modifier.height(4.dp))
        Text("Your little progress", fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, color = BROWN)
        Text("Gentle steps with your kitty", fontSize = 13.sp, color = BROWN.copy(alpha = 0.75f))

        // At-a-glance cards
        Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatSummaryCard(
                label = "Focus",
                value = "${state.pomodoros}",
                sub = "sessions",
                tint = CREAM_WARM,
                modifier = Modifier.weight(1f)
            )
            StatSummaryCard(
                label = "Time",
                value = "${focusHours}h ${focusMinutes}m",
                sub = "focused",
                tint = BLUSH_SOFT,
                modifier = Modifier.weight(1f)
            )
            StatSummaryCard(
                label = "Points",
                value = "${state.points}",
                sub = "treats",
                tint = CREAM_WARM,
                modifier = Modifier.weight(1f)
            )
        }

        // Calendar card
        Card(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CREAM_WARM),
            border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))
        ) {
            Column(Modifier.padding(14.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Cozy calendar", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BROWN)
                    if (month != YearMonth.now()) {
                        TextButton(onClick = { month = YearMonth.now() }) {
                            Text("Today", color = MOSS, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    TextButton(onClick = { month = month.minusMonths(1) }) {
                        Text("‹", color = BROWN, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "${month.month.getDisplayName(TextStyle.SHORT, Locale.ENGLISH)} ${month.year}",
                        fontWeight = FontWeight.Bold,
                        color = BROWN,
                        modifier = Modifier.width(120.dp),
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = { month = month.plusMonths(1) }) {
                        Text("›", color = BROWN, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                }

                Row(Modifier.padding(bottom = 4.dp)) {
                    listOf("Mo", "Tu", "We", "Th", "Fr", "Sa", "Su").forEach {
                        Text(
                            it,
                            Modifier.weight(1f),
                            textAlign = TextAlign.Center,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = BROWN.copy(alpha = 0.6f)
                        )
                    }
                }

                val offset = month.atDay(1).dayOfWeek.value - 1
                val cells = List(offset) { 0 } + (1..month.lengthOfMonth()).toList()
                cells.chunked(7).forEach { week ->
                    Row(Modifier.padding(vertical = 1.dp)) {
                        for (i in 0 until 7) {
                            val d = week.getOrNull(i) ?: 0
                            val date = if (d > 0) month.atDay(d) else null
                            val active = date != null && date in state.activeDays
                            val isToday = date == today
                            Box(
                                Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            active -> SAGE
                                            isToday -> BLUSH_SOFT
                                            else -> Color.Transparent
                                        }
                                    )
                                    .then(
                                        if (isToday && !active) {
                                            Modifier.border(1.5.dp, BROWN.copy(alpha = 0.45f), CircleShape)
                                        } else Modifier
                                    ),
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

                HorizontalDivider(Modifier.padding(vertical = 8.dp), color = BROWN.copy(alpha = 0.12f))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${state.activeDays.size} active day(s) · Best $bestStreak d", fontSize = 12.sp, color = BROWN)
                    Text("${state.totalTasksCompleted} tasks done", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BROWN)
                }
            }
        }

        // Milestones card
        Card(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CREAM_WARM),
            border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))
        ) {
            Column(Modifier.padding(14.dp)) {
                val milestones = listOf(
                    Triple("First steps", state.pomodoros >= 1, "Complete your first focus session"),
                    Triple("Getting focused", state.pomodoros >= 10, "Complete 10 focus sessions"),
                    Triple("Focus champion", state.pomodoros >= 50, "Complete 50 focus sessions"),
                    Triple("Task tamer", state.totalTasksCompleted >= 5, "Finish 5 tasks"),
                    Triple("Game explorer", totalGames >= 5, "Play 5 mini-games"),
                    Triple("Lucky winner", totalWins >= 5, "Win 5 mini-games"),
                    Triple("One-week wonder", bestStreak >= 7, "Stay active 7 days in a row")
                )
                val unlockedCount = milestones.count { it.second }

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Little badges", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BROWN)
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = BLUSH_SOFT
                    ) {
                        Text(
                            "$unlockedCount / ${milestones.size}",
                            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = MOSS
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))

                milestones.forEachIndexed { idx, (name, unlocked, description) ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (unlocked) BLUSH_SOFT else PAPER.copy(alpha = 0.65f))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(14.dp).clip(CircleShape)
                                .background(if (unlocked) SAGE else Color.Transparent)
                                .border(1.5.dp, if (unlocked) SAGE else BROWN.copy(alpha = 0.3f), CircleShape)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.Bold, color = BROWN, fontSize = 13.sp)
                            Text(description, color = BROWN.copy(alpha = 0.72f), fontSize = 11.sp)
                        }
                        if (unlocked) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = SAGE.copy(alpha = 0.22f)
                            ) {
                                Text(
                                    "EARNED",
                                    Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MOSS
                                )
                            }
                        }
                    }
                    if (idx < milestones.lastIndex) {
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
        }

        // Mini-games card
        Card(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = CREAM_WARM),
            border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Playtime corner", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BROWN)
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("$totalWins wins / $totalGames games · $winRate% win rate", fontSize = 12.sp, color = BROWN)
                    Text("Fav: $favoriteGame", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BROWN)
                }
                Spacer(Modifier.height(10.dp))
                GAMES.forEach { g ->
                    val (played, won) = state.gameStats[g.name] ?: (0 to 0)
                    val rate = if (played == 0) 0 else won * 100 / played
                    Column(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(g.name, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = BROWN)
                            Text("$won / $played · $rate%", fontSize = 11.sp, color = BROWN)
                        }
                        Spacer(Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { rate / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                            color = SAGE,
                            trackColor = SAND_TRACK
                        )
                    }
                }
            }
        }

        // Daily challenge card
        Card(
            Modifier.fillMaxWidth().padding(top = 12.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = BLUSH_SOFT),
            border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))
        ) {
            Column(Modifier.padding(14.dp)) {
                Text("Daily treat goal", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = BROWN)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Finish one focus session today to keep your streak cozy. Current streak: $streak day(s).",
                    fontSize = 12.sp,
                    color = BROWN
                )
                Spacer(Modifier.height(8.dp))
                val giftProgress = minOf(streak, 7)
                LinearProgressIndicator(
                    progress = { giftProgress / 7f },
                    modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(999.dp)),
                    color = MOSS,
                    trackColor = SAND_TRACK
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    if (state.giftClaimed) "Your 7-day calendar gift is in your room!"
                    else "$giftProgress / 7 days to unlock your calendar gift",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = BROWN
                )
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun StatSummaryCard(
    label: String,
    value: String,
    sub: String,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = tint),
        border = BorderStroke(1.dp, BROWN.copy(alpha = 0.18f))
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = BROWN.copy(alpha = 0.85f))
            Spacer(Modifier.height(3.dp))
            Text(value, fontSize = 21.sp, fontWeight = FontWeight.ExtraBold, color = BROWN)
            Text(sub, fontSize = 11.sp, color = BROWN.copy(alpha = 0.7f))
        }
    }
}