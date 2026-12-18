package charnet

import androidx.compose.runtime.*
import java.io.File
import java.net.URLDecoder
import java.net.URLEncoder
import java.time.LocalDate
import java.util.Properties

const val POMODORO_POINTS = 20
const val WIN_BOOST = 0.20 // +20% on the points earned if the mini-game is won

data class Bullet(val text: String, val done: Boolean = false)

/**
 * A project (the "big task"). It is made of small tasks (sessions), stored in [bullets].
 * A new project has 0/0 sessions. Small tasks are only ever crossed off by finishing a pomodoro on
 * them, and the project is done automatically once every one of its small tasks is done.
 */
data class Task(
    val title: String,
    val bullets: List<Bullet> = emptyList()
) {
    val sessions get() = bullets.size
    val done get() = bullets.count { it.done }
    val complete get() = bullets.isNotEmpty() && bullets.all { it.done }
    val remaining get() = sessions - done
}

/** Points at one small task (session): project index + index of the small task inside it. */
data class SubTask(val project: Int, val part: Int)

enum class ItemKind { Decor, Wear, Background }

/** Where a cat accessory is drawn relative to the cat. Wings and the back of capes sit behind. */
enum class Layer { Behind, Front }

data class ShopItem(
    val id: String,
    val name: String,
    val price: Int,
    val kind: ItemKind,
    val file: String,
    val fx: Float = 0.5f,
    val fy: Float = 0.5f,
    val fs: Float = 0.3f,
    val layer: Layer = Layer.Front,
    val slot: String? = null,
    val adjScale: Float = 1f,
    val adjDx: Float = 0f,
    val adjDy: Float = 0f
) {
    val isDecor get() = kind == ItemKind.Decor
    val isWear get() = kind == ItemKind.Wear
    val isBackground get() = kind == ItemKind.Background
}

/** Represents a single decoratable room with its own wallpaper, placed items, positions, sizes, and z-order. */
class RoomData(
    name: String,
    background: String = "background.png"
) {
    var name by mutableStateOf(name)
    var background by mutableStateOf(background)
    val placedIds = mutableStateListOf<String>()
    val positions = mutableStateMapOf<String, Pair<Float, Float>>()
    val sizes = mutableStateMapOf<String, Float>()
    /** Height multiplier on top of the natural aspect ratio (1 = undistorted). Lets items be squished/stretched. */
    val stretches = mutableStateMapOf<String, Float>()
    val order = mutableStateListOf<String>()
}

const val CAT_SHIFT_X = 0.1027f
const val CAT_SHIFT_Y = 0.009f

private const val ACC = "shop/catacessories"

val SHOP = listOf(
    // ---- Room decor (assets/shop/) ----
    ShopItem("frameblack", "Black Frame", 80, ItemKind.Decor, "shop/frameblack.png", 0.24f, 0.27f, 0.34f),
    ShopItem("frameblue", "Blue Frame", 80, ItemKind.Decor, "shop/frameblue.png", 0.76f, 0.27f, 0.34f),
    ShopItem("framegreen", "Green Frame", 80, ItemKind.Decor, "shop/framegreen.png", 0.50f, 0.20f, 0.30f),
    ShopItem("framemauve", "Mauve Frame", 80, ItemKind.Decor, "shop/framemauve.png", 0.22f, 0.52f, 0.30f),
    ShopItem("frameorange", "Orange Frame", 80, ItemKind.Decor, "shop/frameorange.png", 0.78f, 0.52f, 0.30f),
    ShopItem("bug", "Blue Bug", 65, ItemKind.Decor, "shop/bug.png", 0.17f, 0.80f, 0.20f),
    ShopItem("teddy", "Jester Teddy", 110, ItemKind.Decor, "shop/teddy.png", 0.83f, 0.78f, 0.26f),
    ShopItem("chidori", "Anime Figure", 90, ItemKind.Decor, "shop/chidori.png", 0.80f, 0.40f, 0.24f),
    ShopItem("window", "Gothic Window", 130, ItemKind.Decor, "shop/window.png", 0.50f, 0.32f, 0.36f),
    ShopItem("shelf", "White Bookshelf", 140, ItemKind.Decor, "shop/shelf.png", 0.18f, 0.58f, 0.26f),
    ShopItem("books1", "Crimson Books", 55, ItemKind.Decor, "shop/Books1.png", 0.18f, 0.35f, 0.16f),
    ShopItem("books2", "Violet Books", 55, ItemKind.Decor, "shop/Books2.png", 0.18f, 0.48f, 0.16f),
    ShopItem("books3", "Plum Books", 55, ItemKind.Decor, "shop/books3.png", 0.18f, 0.61f, 0.16f),
    ShopItem("plant", "Monstera Plant", 95, ItemKind.Decor, "shop/plant.png", 0.84f, 0.66f, 0.28f),
    ShopItem("kirby", "Kirby Plush", 105, ItemKind.Decor, "shop/Kirby.png", 0.24f, 0.76f, 0.20f),
    ShopItem("mishmish", "Temple Cat Painting", 150, ItemKind.Decor, "shop/mishmish.png", 0.50f, 0.30f, 0.34f),
    ShopItem("spiderpunk", "Superhero Poster", 150, ItemKind.Decor, "shop/spiderpunk.jpg", 0.74f, 0.32f, 0.30f),

    // ---- Cat wear, listed back-to-front (assets/shop/catacessories/) ----
    ShopItem("wingblue", "Frost Wings", 220, ItemKind.Wear, "$ACC/wingblue.png", layer = Layer.Behind, slot = "wings"),
    ShopItem("wingpurple", "Violet Wings", 220, ItemKind.Wear, "$ACC/wingpurple.png", layer = Layer.Behind, slot = "wings"),
    ShopItem("wingred", "Ruby Wings", 220, ItemKind.Wear, "$ACC/wingred.png", layer = Layer.Behind, slot = "wings"),
    ShopItem("capevamp", "Vampire Cape (back)", 190, ItemKind.Wear, "$ACC/capevamp.png", layer = Layer.Behind, slot = "cape"),
    ShopItem("capebase", "Cloak", 150, ItemKind.Wear, "$ACC/capebase.png", slot = "cloak"),
    ShopItem("scarf", "Red Scarf", 100, ItemKind.Wear, "$ACC/scarf.png", slot = "neck"),
    ShopItem("boyscout", "Scout Neckerchief", 80, ItemKind.Wear, "$ACC/boyscout.png", slot = "neck"),
    ShopItem("tux", "Tux Brooch", 90, ItemKind.Wear, "$ACC/tux.png", slot = "neck"),
    ShopItem("bowtie", "Bow Tie", 60, ItemKind.Wear, "$ACC/bowtie.png", slot = "neck"),
    ShopItem("beard", "Fluffy Beard", 90, ItemKind.Wear, "$ACC/beard.png", slot = "chin"),
    ShopItem("teeth", "Tiny Fangs", 45, ItemKind.Wear, "$ACC/teeth.png", slot = "mouth"),
    ShopItem("piercings", "Piercings", 85, ItemKind.Wear, "$ACC/piercings.png"),
    ShopItem("pirate", "Eye Patch", 75, ItemKind.Wear, "$ACC/pirate.png", slot = "eyes"),
    ShopItem("smart", "Round Glasses", 110, ItemKind.Wear, "$ACC/smart.png", slot = "eyes"),
    ShopItem("gojo", "Dark Shades", 120, ItemKind.Wear, "$ACC/gojo.png", slot = "eyes", adjScale = 1.7f, adjDy = -0.025f),
    ShopItem("gentleman", "Monocle", 130, ItemKind.Wear, "$ACC/gentleman.png", slot = "eyes"),
    ShopItem("bow", "Purple Bow", 70, ItemKind.Wear, "$ACC/bow.png", slot = "ear"),
    ShopItem("horns", "Little Horns", 130, ItemKind.Wear, "$ACC/horns.png", slot = "hat"),
    ShopItem("halo", "Halo", 140, ItemKind.Wear, "$ACC/halo.png", slot = "hat"),
    ShopItem("crown", "Crown", 160, ItemKind.Wear, "$ACC/crown.png", slot = "hat", adjScale = 0.62f, adjDy = -0.176f),
    ShopItem("santahat", "Santa Hat", 120, ItemKind.Wear, "$ACC/santahat.png", slot = "hat"),

    // ---- Room backgrounds (notebook.jpg is strictly for the To-Do list, not a wallpaper) ----
    ShopItem("bg_cozy", "Cozy Wallpaper", 0, ItemKind.Background, "background.png"),
)

// Special gift for a 7-day streak (placed in the room like any other decor).
val GIFT = ShopItem("satosugudoodle", "Duo Doodle", 0, ItemKind.Decor, "shop/satosugudoodle.png", 0.72f, 0.30f, 0.26f)

private val ALL_ITEMS = SHOP + GIFT
fun itemById(id: String): ShopItem? {
    val baseId = id.substringBefore('#')
    return ALL_ITEMS.firstOrNull { it.id == baseId }
}

fun baseItemId(instanceOrItemId: String): String = instanceOrItemId.substringBefore('#')

fun focusSeconds(s: AppState) = if (s.fastTimers) 2 else 25 * 60
fun breakSeconds(s: AppState) = 5 * 60

class AppState(
    /** Where progress is saved. Tests pass a temp file so they never touch the real save. */
    private val file: File = File(System.getProperty("user.home"), ".charnet/save.properties")
) {
    var points by mutableStateOf(0)
    var pomodoros by mutableStateOf(0)
    var totalTasksCompleted by mutableStateOf(0)
    var giftClaimed by mutableStateOf(false)
    var giftNotice by mutableStateOf(false)
    var fastTimers by mutableStateOf(false)

    val tasks = mutableStateListOf<Task>()
    val ownedCounts = mutableStateMapOf("bg_cozy" to 1)
    val owned: List<String>
        get() = ownedCounts.filterValues { it > 0 }.keys.toList()
    val equipped = mutableStateListOf<String>()
    val activeDays = mutableStateListOf<LocalDate>()
    val gameStats = mutableStateMapOf<String, Pair<Int, Int>>()

    val rooms = mutableStateListOf(RoomData("Main Room"))
    var currentRoomIndex by mutableStateOf(0)

    val activeRoom: RoomData
        get() = rooms.getOrElse(currentRoomIndex) {
            if (rooms.isEmpty()) rooms.add(RoomData("Main Room"))
            currentRoomIndex = 0
            rooms[0]
        }

    val selectedBackground: String
        get() = activeRoom.background

    val tasksCompleted get() = tasks.count { it.complete }

    fun quantityOwned(itemId: String): Int = ownedCounts[baseItemId(itemId)] ?: 0

    // ---------- Multi-room management ----------
    fun addRoom(name: String) {
        val clean = name.trim().ifEmpty { "Room ${rooms.size + 1}" }
        rooms.add(RoomData(clean, "background.png"))
        currentRoomIndex = rooms.lastIndex
        save()
    }

    fun switchRoom(index: Int) {
        if (index in rooms.indices) {
            currentRoomIndex = index
            save()
        }
    }

    fun renameCurrentRoom(newName: String) {
        val clean = newName.trim()
        if (clean.isNotEmpty()) {
            activeRoom.name = clean
            save()
        }
    }

    fun deleteRoom(index: Int) {
        if (rooms.size <= 1 || index !in rooms.indices) return
        rooms.removeAt(index)
        if (currentRoomIndex >= rooms.size) currentRoomIndex = rooms.lastIndex
        save()
    }

    // ---------- Room items: place / remove / delete / move / resize / layer ----------
    fun itemPosition(instanceId: String, item: ShopItem): Pair<Float, Float> =
        activeRoom.positions[instanceId] ?: activeRoom.positions[item.id] ?: (item.fx to item.fy)

    fun itemPosition(item: ShopItem): Pair<Float, Float> = itemPosition(item.id, item)

    fun itemScale(instanceId: String, item: ShopItem): Float =
        activeRoom.sizes[instanceId] ?: activeRoom.sizes[item.id] ?: item.fs

    fun itemScale(item: ShopItem): Float = itemScale(item.id, item)

    fun itemStretch(item: ShopItem): Float = activeRoom.stretches[item.id] ?: 1f

    /** Squish / expand vertically only. */
    fun stretchHeight(itemId: String, st: Float, persist: Boolean = false) {
        activeRoom.stretches[itemId] = st.coerceIn(0.2f, 4f)
        if (persist) save()
    }

    /** Change the width only, keeping the on-screen height the same. */
    fun stretchWidth(item: ShopItem, newFs: Float) {
        val oldFs = itemScale(item)
        val fs = newFs.coerceIn(0.07f, 1.0f)
        val st = (itemStretch(item) * oldFs / fs).coerceIn(0.2f, 4f)
        activeRoom.sizes[item.id] = fs
        activeRoom.stretches[item.id] = st
    }

    fun moveItem(itemId: String, fx: Float, fy: Float) {
        activeRoom.positions[itemId] = fx.coerceIn(0.02f, 0.98f) to fy.coerceIn(0.02f, 0.98f)
    }

    fun resizeItem(itemId: String, fs: Float, persist: Boolean = false) {
        activeRoom.sizes[itemId] = fs.coerceIn(0.07f, 1.0f)
        if (persist) save()
    }

    fun bringToFront(itemId: String) {
        val r = activeRoom
        r.order.remove(itemId)
        r.order.add(itemId)
        save()
    }

    fun sendToBack(itemId: String) {
        val r = activeRoom
        r.order.remove(itemId)
        r.order.add(0, itemId)
        save()
    }

    private fun nextInstanceId(baseId: String, room: RoomData): String {
        if (baseId !in room.placedIds) return baseId
        var n = 2
        while ("$baseId#$n" in room.placedIds) n++
        return "$baseId#$n"
    }

    /** Owned decor currently placed in the active room, back to front. */
    fun placedDecor(): List<ShopItem> {
        val r = activeRoom
        return r.placedIds
            .filter { id -> quantityOwned(id) > 0 }
            .mapNotNull { id -> itemById(id)?.copy(id = id) }
            .filter { it.isDecor }
            .sortedBy { r.order.indexOf(it.id).let { i -> if (i < 0) Int.MAX_VALUE else i } }
    }

    /** Owned decor copies not placed in any room (stowed in inventory). */
    fun stowedDecor(): List<ShopItem> {
        val result = mutableListOf<ShopItem>()
        for ((baseId, count) in ownedCounts) {
            if (count <= 0) continue
            val base = itemById(baseId)?.takeIf { it.isDecor } ?: continue
            val unplaced = (count - placedCount(baseId)).coerceAtLeast(0)
            repeat(unplaced) {
                result.add(base)
            }
        }
        return result
    }

    /** How many copies of [baseId] are placed across every room (each owned copy can only be in one place). */
    fun placedCount(baseId: String): Int =
        rooms.sumOf { room -> room.placedIds.count { baseItemId(it) == baseId } }

    /** Free (not placed anywhere) copies of an owned decor item. */
    fun freeCopies(baseId: String): Int = (quantityOwned(baseId) - placedCount(baseId)).coerceAtLeast(0)

    /** Places one free copy in the active room and returns the new instance id (or null if none free). */
    fun placeInActiveRoom(itemId: String): String? {
        val baseId = baseItemId(itemId)
        val item = itemById(baseId) ?: return null
        if (!item.isDecor || freeCopies(baseId) <= 0) return null
        val r = activeRoom

        val instId = nextInstanceId(baseId, r)
        r.placedIds.add(instId)
        if (instId !in r.order) {
            if (baseId.startsWith("frame")) r.order.add(0, instId) else r.order.add(instId)
        }
        // Extra copies of the same item are fanned out so they don't land exactly on top of each other.
        if ('#' in instId && instId !in r.positions) {
            val k = (instId.substringAfter('#').toIntOrNull() ?: 2) - 2
            val side = if (k % 2 == 0) 1 else -1
            val ring = k / 2 + 1
            r.positions[instId] = (item.fx + side * 0.09f * ring).coerceIn(0.05f, 0.95f) to
                    (item.fy + 0.04f * ring).coerceIn(0.05f, 0.95f)
        }
        save()
        return instId
    }

    /** Remove a decoration from the current room (keeps it in your inventory). */
    fun removeFromActiveRoom(itemId: String) {
        val r = activeRoom
        r.placedIds.remove(itemId)
        r.order.remove(itemId)
        save()
    }

    /** Permanently delete/sell one owned copy from rooms and inventory (refunds 50% of price). */
    fun deleteOwnedItem(itemId: String) {
        val baseId = baseItemId(itemId)
        val item = itemById(baseId) ?: return
        if (baseId == "bg_cozy") return
        val curCount = quantityOwned(baseId)
        if (curCount <= 0) return

        if (curCount <= 1) {
            ownedCounts.remove(baseId)
            equipped.removeIf { baseItemId(it) == baseId }
            rooms.forEach { r ->
                val matching = r.placedIds.filter { baseItemId(it) == baseId }
                matching.forEach { id ->
                    r.placedIds.remove(id)
                    r.order.remove(id)
                    r.positions.remove(id)
                    r.sizes.remove(id)
                    r.stretches.remove(id)
                }
                if (r.background == item.file) r.background = "background.png"
            }
        } else {
            ownedCounts[baseId] = curCount - 1
            rooms.forEach { r ->
                val matching = r.placedIds.filter { baseItemId(it) == baseId }
                val totalPlacedAcrossRooms = rooms.sumOf { rm -> rm.placedIds.count { baseItemId(it) == baseId } }
                if (totalPlacedAcrossRooms > curCount - 1 && matching.isNotEmpty()) {
                    val toDrop = matching.last()
                    r.placedIds.remove(toDrop)
                    r.order.remove(toDrop)
                    r.positions.remove(toDrop)
                    r.sizes.remove(toDrop)
                    r.stretches.remove(toDrop)
                }
            }
        }

        if (item.price > 0) {
            points += item.price / 2
        }
        save()
    }

    fun resetRoom() {
        val r = activeRoom
        r.positions.clear()
        r.sizes.clear()
        r.stretches.clear()
        r.order.clear()
        r.placedIds.forEach { id ->
            if (baseItemId(id).startsWith("frame")) r.order.add(0, id) else r.order.add(id)
        }
        save()
    }

    fun addTask(title: String) {
        tasks.add(Task(title.trim()))
        save()
    }

    fun removeTask(i: Int) {
        tasks.removeAt(i)
        save()
    }

    fun addBullet(i: Int, text: String) {
        val t = tasks.getOrNull(i) ?: return
        val clean = text.trim()
        if (clean.isEmpty()) return
        // Every small task (session) is one more session for the project.
        // Adding to a finished project reopens it, so take back its completion; finishing it again counts once.
        if (t.complete && totalTasksCompleted > 0) totalTasksCompleted--
        tasks[i] = t.copy(bullets = t.bullets + Bullet(clean))
        save()
    }

    /**
     * A small task can be deleted unless it is the last unfinished one of a project that already has
     * finished ones: deleting it would complete the project without a pomodoro.
     */
    fun canRemoveBullet(i: Int, j: Int): Boolean {
        val t = tasks.getOrNull(i) ?: return false
        val b = t.bullets.getOrNull(j) ?: return false
        return b.done || t.remaining > 1 || t.done == 0
    }

    fun removeBullet(i: Int, j: Int): Boolean {
        val t = tasks.getOrNull(i) ?: return false
        if (!canRemoveBullet(i, j)) return false
        tasks[i] = t.copy(bullets = t.bullets.filterIndexed { k, _ -> k != j })
        save()
        return true
    }

    fun addPoints(n: Int) {
        points += n
        save()
    }

    fun buy(item: ShopItem): Boolean {
        if (points < item.price) return false
        points -= item.price
        val nextCount = quantityOwned(item.id) + 1
        ownedCounts[item.id] = nextCount
        if (item.isDecor) placeInActiveRoom(item.id)
        if (item.isBackground) activeRoom.background = item.file
        save()
        return true
    }

    fun selectBackground(item: ShopItem) {
        if (item.isBackground && quantityOwned(item.id) > 0 && item.file != "notebook.jpg") {
            activeRoom.background = item.file
            save()
        }
    }

    fun toggleOutfit(id: String) {
        val item = itemById(id)?.takeIf { it.isWear } ?: return
        if (id in equipped) {
            equipped.remove(id)
        } else {
            val slot = item.slot
            if (slot != null) equipped.removeAll { other -> itemById(other)?.slot == slot }
            equipped.add(id)
        }
        save()
    }

    /** Finishing a pomodoro is the only way to cross off a small task; the project follows automatically. */
    fun finishFocus(sub: SubTask): Int {
        val old = tasks.getOrNull(sub.project)
        if (old != null && old.bullets.getOrNull(sub.part)?.done == false) {
            val updated = old.copy(
                bullets = old.bullets.mapIndexed { k, b -> if (k == sub.part) b.copy(done = true) else b }
            )
            if (!old.complete && updated.complete) totalTasksCompleted++
            tasks[sub.project] = updated
        }
        pomodoros++
        points += POMODORO_POINTS
        val today = LocalDate.now()
        if (today !in activeDays) activeDays.add(today)
        save()
        return POMODORO_POINTS
    }

    /** True once a 7-day streak is reached and the reward has not been claimed yet. */
    val giftAvailable: Boolean get() = !giftClaimed && streak() >= 7

    /**
     * Claims the 7-day streak reward (from the Statistics screen). The reward is only added to the
     * collection here; the room screen shows the note first and then places it in the room.
     */
    fun claimGift() {
        if (!giftAvailable) return
        giftClaimed = true
        giftNotice = true
        ownedCounts[GIFT.id] = maxOf(quantityOwned(GIFT.id), 1)
        save()
    }

    /**
     * Testing helper: hands out the 7-day streak reward right now, without needing a streak.
     * Safe to press repeatedly: any earlier copy of the gift is removed first, so each press
     * gives exactly one fresh copy placed in the active room.
     */
    fun grantSevenDayReward() {
        deleteOwnedItem(GIFT.id)
        giftClaimed = true
        giftNotice = true
        ownedCounts[GIFT.id] = 1
        save()
    }

    fun recordGame(name: String, won: Boolean) {
        val (p, w) = gameStats[name] ?: (0 to 0)
        gameStats[name] = (p + 1) to (w + if (won) 1 else 0)
        save()
    }

    fun streak(): Int {
        var d = LocalDate.now()
        if (d !in activeDays) d = d.minusDays(1)
        var n = 0
        while (d in activeDays) {
            n++
            d = d.minusDays(1)
        }
        return n
    }

    // ---------- persistence ----------

    fun save() {
        try {
            file.parentFile.mkdirs()
            val p = Properties()
            p["points"] = points.toString()
            p["pomodoros"] = pomodoros.toString()
            p["totalTasksCompleted"] = totalTasksCompleted.toString()
            p["giftClaimed"] = giftClaimed.toString()
            p["fast"] = fastTimers.toString()
            p["owned"] = owned.joinToString(",")
            p["ownedCounts"] = ownedCounts.entries.joinToString(",") { "${it.key}:${it.value}" }
            p["equipped"] = equipped.joinToString(",")
            p["days"] = activeDays.joinToString(",")
            p["tasks"] = tasks.joinToString(";") {
                val bullets = it.bullets.joinToString(",") { b ->
                    "${URLEncoder.encode(b.text, "UTF-8")}:${if (b.done) 1 else 0}"
                }
                "${URLEncoder.encode(it.title, "UTF-8")}|${it.sessions}|${it.done}|$bullets"
            }
            p["stats"] = gameStats.entries.joinToString(",") {
                "${URLEncoder.encode(it.key, "UTF-8")}:${it.value.first}:${it.value.second}"
            }
            p["roomCount"] = rooms.size.toString()
            p["currentRoom"] = currentRoomIndex.toString()
            rooms.forEachIndexed { idx, r ->
                p["room.$idx.name"] = r.name
                p["room.$idx.bg"] = r.background
                p["room.$idx.placed"] = r.placedIds.joinToString(",")
                p["room.$idx.order"] = r.order.joinToString(",")
                p["room.$idx.positions"] = r.positions.entries.joinToString(",") {
                    "${URLEncoder.encode(it.key, "UTF-8")}:${it.value.first}:${it.value.second}"
                }
                p["room.$idx.sizes"] = r.sizes.entries.joinToString(",") {
                    "${URLEncoder.encode(it.key, "UTF-8")}:${it.value}"
                }
                p["room.$idx.stretches"] = r.stretches.entries.joinToString(",") {
                    "${URLEncoder.encode(it.key, "UTF-8")}:${it.value}"
                }
            }
            file.outputStream().use { p.store(it, "Charnet save") }
        } catch (_: Exception) {
        }
    }

    fun load() {
        if (!file.exists()) return
        try {
            val p = Properties()
            file.inputStream().use { p.load(it) }
            points = p.getProperty("points")?.toIntOrNull() ?: points
            pomodoros = p.getProperty("pomodoros")?.toIntOrNull() ?: 0
            totalTasksCompleted = p.getProperty("totalTasksCompleted")?.toIntOrNull() ?: -1
            giftClaimed = p.getProperty("giftClaimed") == "true"
            fastTimers = p.getProperty("fast") == "true"

            val countsRaw = p.getProperty("ownedCounts", "")
            if (countsRaw.isNotBlank()) {
                ownedCounts.clear()
                countsRaw.split(",").forEach { entry ->
                    val parts = entry.split(":")
                    if (parts.size == 2) {
                        val id = parts[0].trim()
                        val qty = parts[1].trim().toIntOrNull() ?: 0
                        if (qty > 0 && itemById(id) != null) {
                            ownedCounts[id] = qty
                        }
                    }
                }
            } else {
                val savedOwned = p.getProperty("owned", "").split(",").filter { it.isNotBlank() && itemById(it) != null }
                if (savedOwned.isNotEmpty()) {
                    ownedCounts.clear()
                    savedOwned.distinct().forEach { id -> ownedCounts[id] = 1 }
                }
            }
            if ((ownedCounts["bg_cozy"] ?: 0) <= 0) ownedCounts["bg_cozy"] = 1
            if (giftClaimed && (ownedCounts[GIFT.id] ?: 0) <= 0) ownedCounts[GIFT.id] = 1

            equipped.addAll(
                p.getProperty("equipped", "").split(",")
                    .filter { id -> id.isNotBlank() && quantityOwned(id) > 0 && itemById(id)?.isWear == true }
            )
            activeDays.addAll(p.getProperty("days", "").split(",").filter { it.isNotBlank() }
                .mapNotNull { runCatching { LocalDate.parse(it) }.getOrNull() })
            p.getProperty("tasks", "").split(";").filter { it.isNotBlank() }.forEach {
                val parts = it.split("|")
                if (parts.size >= 3) {
                    var bullets = parts.getOrNull(3).orEmpty().split(",").filter { b -> b.isNotBlank() }.mapNotNull { b ->
                        val bp = b.split(":")
                        if (bp.size == 2) Bullet(URLDecoder.decode(bp[0], "UTF-8"), bp[1] == "1") else null
                    }
                    if (bullets.isEmpty()) {
                        // Old saves counted sessions with plain numbers; turn them into small tasks.
                        val doneOld = parts[2].toIntOrNull() ?: 0
                        val n = maxOf(parts[1].toIntOrNull() ?: 0, doneOld)
                        bullets = List(n) { k -> Bullet("Session ${k + 1}", k < doneOld) }
                    }
                    tasks.add(Task(URLDecoder.decode(parts[0], "UTF-8"), bullets))
                }
            }
            p.getProperty("stats", "").split(",").filter { it.isNotBlank() }.forEach {
                val parts = it.split(":")
                if (parts.size == 3) gameStats[URLDecoder.decode(parts[0], "UTF-8")] =
                    parts[1].toInt() to parts[2].toInt()
            }
            gameStats.remove("Dino")?.let { old ->
                val cur = gameStats["Cat Dash"] ?: (0 to 0)
                gameStats["Cat Dash"] = (cur.first + old.first) to (cur.second + old.second)
            }

            val count = p.getProperty("roomCount")?.toIntOrNull() ?: 0
            if (count > 0) {
                rooms.clear()
                for (idx in 0 until count) {
                    val rName = p.getProperty("room.$idx.name") ?: "Room ${idx + 1}"
                    var rBg = p.getProperty("room.$idx.bg") ?: "background.png"
                    if (rBg == "notebook.jpg" || !File("assets", rBg).isFile) rBg = "background.png"
                    val r = RoomData(rName, rBg)
                    p.getProperty("room.$idx.placed", "").split(",").filter { it.isNotBlank() }.forEach { id ->
                        if (quantityOwned(id) > 0 && itemById(id)?.isDecor == true) r.placedIds.add(id)
                    }
                    p.getProperty("room.$idx.order", "").split(",").filter { it.isNotBlank() }.forEach { id ->
                        if (id in r.placedIds && id !in r.order) r.order.add(id)
                    }
                    p.getProperty("room.$idx.positions", "").split(",").filter { it.isNotBlank() }.forEach {
                        val parts = it.split(":")
                        if (parts.size == 3) {
                            val id = URLDecoder.decode(parts[0], "UTF-8")
                            val fx = parts[1].toFloatOrNull()
                            val fy = parts[2].toFloatOrNull()
                            if (fx != null && fy != null && itemById(id) != null) r.positions[id] = fx to fy
                        }
                    }
                    p.getProperty("room.$idx.sizes", "").split(",").filter { it.isNotBlank() }.forEach {
                        val parts = it.split(":")
                        if (parts.size == 2) {
                            val id = URLDecoder.decode(parts[0], "UTF-8")
                            val s = parts[1].toFloatOrNull()
                            if (s != null && itemById(id) != null) r.sizes[id] = s.coerceIn(0.07f, 1.0f)
                        }
                    }
                    p.getProperty("room.$idx.stretches", "").split(",").filter { it.isNotBlank() }.forEach {
                        val parts = it.split(":")
                        if (parts.size == 2) {
                            val id = URLDecoder.decode(parts[0], "UTF-8")
                            val st = parts[1].toFloatOrNull()
                            if (st != null && itemById(id) != null) r.stretches[id] = st.coerceIn(0.2f, 4f)
                        }
                    }
                    rooms.add(r)
                }
                currentRoomIndex = (p.getProperty("currentRoom")?.toIntOrNull() ?: 0).coerceIn(0, rooms.lastIndex)
            } else {
                // Migrate legacy single-room save
                val r = rooms[0]
                var bg = p.getProperty("selectedBackground") ?: "background.png"
                if (bg == "notebook.jpg" || !File("assets", bg).isFile) bg = "background.png"
                r.background = bg
                owned.mapNotNull { itemById(it) }.filter { it.isDecor }.forEach { r.placedIds.add(it.id) }
                p.getProperty("order", "").split(",").filter { it.isNotBlank() }.forEach { id ->
                    if (id in r.placedIds && id !in r.order) r.order.add(id)
                }
                r.placedIds.forEach { if (it !in r.order) r.order.add(it) }
                p.getProperty("positions", "").split(",").filter { it.isNotBlank() }.forEach {
                    val parts = it.split(":")
                    if (parts.size == 3) {
                        val fx = parts[1].toFloatOrNull()
                        val fy = parts[2].toFloatOrNull()
                        val id = URLDecoder.decode(parts[0], "UTF-8")
                        if (fx != null && fy != null && itemById(id) != null) r.positions[id] = fx to fy
                    }
                }
                p.getProperty("sizes", "").split(",").filter { it.isNotBlank() }.forEach {
                    val parts = it.split(":")
                    if (parts.size == 2) {
                        val id = URLDecoder.decode(parts[0], "UTF-8")
                        val s = parts[1].toFloatOrNull()
                        if (s != null && itemById(id) != null) r.sizes[id] = s.coerceIn(0.07f, 1.0f)
                    }
                }
            }
            if (totalTasksCompleted < 0) totalTasksCompleted = tasks.count { it.complete }
        } catch (_: Exception) {
        }
    }
}