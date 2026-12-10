package charnet

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import org.jetbrains.skia.Data
import org.jetbrains.skia.Rect
import org.jetbrains.skia.svg.SVGDOM
import java.io.File
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** A mini-game: content(timeUp, onFinish(won)). */
class MiniGame(val name: String, val content: @Composable (Boolean, (Boolean) -> Unit) -> Unit)

val GAMES = listOf(
    MiniGame("Wordle") { t, f -> WordleGame(t, f) },
    MiniGame("Flag Guesser") { t, f -> FlagGame(t, f) },
    MiniGame("Color Matcher") { t, f -> ColorGame(t, f) },
    MiniGame("Pong") { t, f -> PongGame(t, f) },
    MiniGame("Cat Dash") { t, f -> DinoGame(t, f) },
)

private val GAME_CARD_BG = Color(0xFFF6ECDA)
private val GAME_CARD_ALT = Color(0xFFECE0C8)
private val ACCENT_RED = Color(0xFFB5362F)

@Composable
private fun AttemptDots(used: Int, total: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(total) { i ->
            Box(
                Modifier.size(10.dp).clip(CircleShape)
                    .background(if (i < used) ACCENT_RED else BROWN.copy(alpha = 0.18f))
            )
        }
    }
}

@Composable
private fun WrongGuessPill(name: String) {
    Surface(shape = RoundedCornerShape(999.dp), color = ACCENT_RED.copy(alpha = 0.12f)) {
        Text(
            "✗ $name",
            Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
            color = ACCENT_RED, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1
        )
    }
}

// =====================================================================
// 1. WORDLE (Dictionary from Words.kt + Physical & QWERTY Keyboard)
// =====================================================================

private val DICTIONARY_SET = ENGLISH_FIVE_LETTER_WORDS.map { it.uppercase() }.toSet()

private val QWERTY_ROWS = listOf(
    listOf('Q', 'W', 'E', 'R', 'T', 'Y', 'U', 'I', 'O', 'P'),
    listOf('A', 'S', 'D', 'F', 'G', 'H', 'J', 'K', 'L'),
    listOf('Z', 'X', 'C', 'V', 'B', 'N', 'M')
)

/** 2 = right place (green), 1 = wrong place (yellow), 0 = absent (dark) */
private fun evaluate(guess: String, answer: String): List<Int> {
    val res = MutableList(5) { 0 }
    val counts = HashMap<Char, Int>()
    for (i in 0 until 5) {
        if (guess[i] == answer[i]) res[i] = 2 else counts[answer[i]] = (counts[answer[i]] ?: 0) + 1
    }
    for (i in 0 until 5) {
        if (res[i] == 0 && (counts[guess[i]] ?: 0) > 0) {
            res[i] = 1
            counts[guess[i]] = counts[guess[i]]!! - 1
        }
    }
    return res
}

private val GREEN_C = Color(0xFF538D4E)
private val YELLOW_C = Color(0xFFB59F3B)
private val DARK_C = Color(0xFF3A3A3C)
private val EMPTY_C = Color(0xFFE6D5B8)

private fun stateColor(s: Int?) = when (s) {
    2 -> GREEN_C
    1 -> YELLOW_C
    0 -> DARK_C
    else -> EMPTY_C
}

private fun extractLetterFromKeyEvent(event: KeyEvent): Char? {
    val cp = event.utf16CodePoint
    if (cp in 65..90) return cp.toChar()
    if (cp in 97..122) return cp.toChar().uppercaseChar()

    val code = event.key.keyCode
    if (code in 65..90) return code.toInt().toChar()

    val keyName = event.key.toString()
    val match = Regex("Key:\\s*([A-Za-z])").find(keyName)
    if (match != null) return match.groupValues[1].uppercase().first()
    return null
}
@Composable
fun WordleGame(timeUp: Boolean, onFinish: (Boolean) -> Unit) {
    val finish by rememberUpdatedState(onFinish)
    val focus = remember { FocusRequester() }
    val answer = remember(ENGLISH_FIVE_LETTER_WORDS) { ENGLISH_FIVE_LETTER_WORDS.random().uppercase() }
    val guesses = remember { mutableStateListOf<String>() }
    var input by remember { mutableStateOf("") }
    var over by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val detail = LocalGameDetail.current

    LaunchedEffect(Unit) {
        delay(50)
        runCatching { focus.requestFocus() }
    }

    LaunchedEffect(timeUp) {
        if (timeUp && !over) {
            over = true
            detail.value = "The word was $answer"
            finish(false)
        }
    }

    fun submit() {
        if (over) return
        val word = input.trim().uppercase()
        if (word.length != 5) {
            msg = "Enter a 5-letter English word"
            return
        }
        if (word !in DICTIONARY_SET) {
            msg = "\"$word\" is not in the English word list"
            return
        }
        guesses.add(word)
        input = ""
        msg = ""
        if (word == answer) {
            over = true
            finish(true)
        } else if (guesses.size == 8) {
            over = true
            msg = "Out of tries — the word was $answer"
            detail.value = "The word was $answer"
            finish(false)
        }
    }

    fun pushLetter(ch: Char) {
        if (!over && input.length < 5) {
            input += ch
            if (msg.isNotEmpty()) msg = ""
        }
    }

    fun backspace() {
        if (!over && input.isNotEmpty()) {
            input = input.dropLast(1)
            if (msg.isNotEmpty()) msg = ""
        }
    }

    val letterState = HashMap<Char, Int>()
    guesses.forEach { g ->
        evaluate(g, answer).forEachIndexed { i, s ->
            letterState[g[i]] = maxOf(letterState[g[i]] ?: 0, s)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .focusRequester(focus)
            .focusable()
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    runCatching { focus.requestFocus() }
                })
            }
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown || over) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Backspace -> {
                        backspace()
                        true
                    }
                    Key.Enter, Key.NumPadEnter -> {
                        submit()
                        true
                    }
                    else -> {
                        val letter = extractLetterFromKeyEvent(event)
                        if (letter != null) {
                            pushLetter(letter)
                            true
                        } else {
                            false
                        }
                    }
                }
            }
            .padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            "Guess ${minOf(guesses.size + 1, 8)} / 8 · Type A-Z or tap keys",
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            color = BROWN.copy(alpha = 0.8f)
        )
        Spacer(Modifier.height(6.dp))

        for (row in 0 until 8) {
            val g = guesses.getOrNull(row)
            val ev = g?.let { evaluate(it, answer) }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.padding(vertical = 2.dp)) {
                for (col in 0 until 5) {
                    val letter = when {
                        g != null -> g[col].toString()
                        row == guesses.size && col < input.length -> input[col].toString()
                        else -> ""
                    }
                    val tileColor by animateColorAsState(stateColor(ev?.get(col)), tween(350, delayMillis = col * 90))
                    val typing = g == null && letter.isNotEmpty()
                    Box(
                        Modifier
                            .size(34.dp)
                            .shadow(if (ev != null) 2.dp else 0.dp, RoundedCornerShape(7.dp))
                            .clip(RoundedCornerShape(7.dp))
                            .background(tileColor)
                            .border(
                                if (typing) 2.dp else 1.dp,
                                if (typing) BROWN else BROWN.copy(alpha = 0.25f),
                                RoundedCornerShape(7.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            letter,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = if (ev != null) Color.White else BROWN
                        )
                    }
                }
            }
        }

        Spacer(Modifier.weight(1f))
        if (msg.isNotEmpty()) {
            Text(msg, color = ACCENT_RED, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = GAME_CARD_BG,
            border = BorderStroke(1.dp, BROWN.copy(alpha = 0.22f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                Modifier.padding(6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                QWERTY_ROWS.forEachIndexed { rowIdx, keys ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (rowIdx == 2) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(BROWN)
                                    .clickable(enabled = !over) {
                                        runCatching { focus.requestFocus() }
                                        submit()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("GO", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        keys.forEach { ch ->
                            val st = letterState[ch]
                            val keyBg = when (st) {
                                2 -> GREEN_C
                                1 -> YELLOW_C
                                0 -> DARK_C
                                else -> Color(0xFFEAE0CE)
                            }
                            val keyFg = if (st != null) Color.White else BROWN
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(keyBg)
                                    .border(1.dp, BROWN.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                    .clickable(enabled = !over) {
                                        runCatching { focus.requestFocus() }
                                        pushLetter(ch)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(ch.toString(), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = keyFg)
                            }
                        }
                        if (rowIdx == 2) {
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(Color(0xFFDCCBB0))
                                    .clickable(enabled = !over) {
                                        runCatching { focus.requestFocus() }
                                        backspace()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("⌫", color = BROWN, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

// =====================================================================
// 2. FLAG GUESSER (SVG Asset-Backed Flags)
// =====================================================================

data class FlagAsset(
    val name: String,
    val code: String
) {
    val assetPath: String get() = "flags/$code.svg"
}

private val FLAGS = listOf(
    FlagAsset("Andorra", "ad"),
    FlagAsset("United Arab Emirates", "ae"),
    FlagAsset("Afghanistan", "af"),
    FlagAsset("Antigua and Barbuda", "ag"),
    FlagAsset("Anguilla", "ai"),
    FlagAsset("Albania", "al"),
    FlagAsset("Armenia", "am"),
    FlagAsset("Angola", "ao"),
    FlagAsset("Antarctica", "aq"),
    FlagAsset("Argentina", "ar"),
    FlagAsset("American Samoa", "as"),
    FlagAsset("Austria", "at"),
    FlagAsset("Australia", "au"),
    FlagAsset("Aruba", "aw"),
    FlagAsset("Aland Islands", "ax"),
    FlagAsset("Azerbaijan", "az"),
    FlagAsset("Bosnia and Herzegovina", "ba"),
    FlagAsset("Barbados", "bb"),
    FlagAsset("Bangladesh", "bd"),
    FlagAsset("Belgium", "be"),
    FlagAsset("Burkina Faso", "bf"),
    FlagAsset("Bulgaria", "bg"),
    FlagAsset("Bahrain", "bh"),
    FlagAsset("Burundi", "bi"),
    FlagAsset("Benin", "bj"),
    FlagAsset("Saint Barthelemy", "bl"),
    FlagAsset("Bermuda", "bm"),
    FlagAsset("Brunei", "bn"),
    FlagAsset("Bolivia", "bo"),
    FlagAsset("Caribbean Netherlands", "bq"),
    FlagAsset("Brazil", "br"),
    FlagAsset("Bahamas", "bs"),
    FlagAsset("Bhutan", "bt"),
    FlagAsset("Bouvet Island", "bv"),
    FlagAsset("Botswana", "bw"),
    FlagAsset("Belarus", "by"),
    FlagAsset("Belize", "bz"),
    FlagAsset("Canada", "ca"),
    FlagAsset("Cocos Islands", "cc"),
    FlagAsset("DR Congo", "cd"),
    FlagAsset("Central African Republic", "cf"),
    FlagAsset("Republic of the Congo", "cg"),
    FlagAsset("Switzerland", "ch"),
    FlagAsset("Ivory Coast", "ci"),
    FlagAsset("Cook Islands", "ck"),
    FlagAsset("Chile", "cl"),
    FlagAsset("Cameroon", "cm"),
    FlagAsset("China", "cn"),
    FlagAsset("Colombia", "co"),
    FlagAsset("Costa Rica", "cr"),
    FlagAsset("Cuba", "cu"),
    FlagAsset("Cabo Verde", "cv"),
    FlagAsset("Curacao", "cw"),
    FlagAsset("Christmas Island", "cx"),
    FlagAsset("Cyprus", "cy"),
    FlagAsset("Czechia", "cz"),
    FlagAsset("Germany", "de"),
    FlagAsset("Djibouti", "dj"),
    FlagAsset("Denmark", "dk"),
    FlagAsset("Dominica", "dm"),
    FlagAsset("Dominican Republic", "do"),
    FlagAsset("Algeria", "dz"),
    FlagAsset("Ecuador", "ec"),
    FlagAsset("Estonia", "ee"),
    FlagAsset("Egypt", "eg"),
    FlagAsset("Western Sahara", "eh"),
    FlagAsset("Eritrea", "er"),
    FlagAsset("Spain", "es"),
    FlagAsset("Ethiopia", "et"),
    FlagAsset("European Union", "eu"),
    FlagAsset("Finland", "fi"),
    FlagAsset("Fiji", "fj"),
    FlagAsset("Falkland Islands", "fk"),
    FlagAsset("Micronesia", "fm"),
    FlagAsset("Faroe Islands", "fo"),
    FlagAsset("France", "fr"),
    FlagAsset("Gabon", "ga"),
    FlagAsset("England", "gb-eng"),
    FlagAsset("Northern Ireland", "gb-nir"),
    FlagAsset("Scotland", "gb-sct"),
    FlagAsset("Wales", "gb-wls"),
    FlagAsset("United Kingdom", "gb"),
    FlagAsset("Grenada", "gd"),
    FlagAsset("Georgia", "ge"),
    FlagAsset("French Guiana", "gf"),
    FlagAsset("Guernsey", "gg"),
    FlagAsset("Ghana", "gh"),
    FlagAsset("Gibraltar", "gi"),
    FlagAsset("Greenland", "gl"),
    FlagAsset("The Gambia", "gm"),
    FlagAsset("Guinea", "gn"),
    FlagAsset("Guadeloupe", "gp"),
    FlagAsset("Equatorial Guinea", "gq"),
    FlagAsset("Greece", "gr"),
    FlagAsset("South Georgia", "gs"),
    FlagAsset("Guatemala", "gt"),
    FlagAsset("Guam", "gu"),
    FlagAsset("Guinea-Bissau", "gw"),
    FlagAsset("Guyana", "gy"),
    FlagAsset("Hong Kong", "hk"),
    FlagAsset("Heard Island", "hm"),
    FlagAsset("Honduras", "hn"),
    FlagAsset("Croatia", "hr"),
    FlagAsset("Haiti", "ht"),
    FlagAsset("Hungary", "hu"),
    FlagAsset("Indonesia", "id"),
    FlagAsset("Ireland", "ie"),
    FlagAsset("Israel", "il"),
    FlagAsset("Isle of Man", "im"),
    FlagAsset("India", "in"),
    FlagAsset("British Indian Ocean Territory", "io"),
    FlagAsset("Iraq", "iq"),
    FlagAsset("Iran", "ir"),
    FlagAsset("Iceland", "is"),
    FlagAsset("Italy", "it"),
    FlagAsset("Jersey", "je"),
    FlagAsset("Jamaica", "jm"),
    FlagAsset("Jordan", "jo"),
    FlagAsset("Japan", "jp"),
    FlagAsset("Kenya", "ke"),
    FlagAsset("Kyrgyzstan", "kg"),
    FlagAsset("Cambodia", "kh"),
    FlagAsset("Kiribati", "ki"),
    FlagAsset("Comoros", "km"),
    FlagAsset("Saint Kitts and Nevis", "kn"),
    FlagAsset("North Korea", "kp"),
    FlagAsset("South Korea", "kr"),
    FlagAsset("Kuwait", "kw"),
    FlagAsset("Cayman Islands", "ky"),
    FlagAsset("Kazakhstan", "kz"),
    FlagAsset("Laos", "la"),
    FlagAsset("Lebanon", "lb"),
    FlagAsset("Saint Lucia", "lc"),
    FlagAsset("Liechtenstein", "li"),
    FlagAsset("Sri Lanka", "lk"),
    FlagAsset("Liberia", "lr"),
    FlagAsset("Lesotho", "ls"),
    FlagAsset("Lithuania", "lt"),
    FlagAsset("Luxembourg", "lu"),
    FlagAsset("Latvia", "lv"),
    FlagAsset("Libya", "ly"),
    FlagAsset("Morocco", "ma"),
    FlagAsset("Monaco", "mc"),
    FlagAsset("Moldova", "md"),
    FlagAsset("Montenegro", "me"),
    FlagAsset("Saint Martin", "mf"),
    FlagAsset("Madagascar", "mg"),
    FlagAsset("Marshall Islands", "mh"),
    FlagAsset("North Macedonia", "mk"),
    FlagAsset("Mali", "ml"),
    FlagAsset("Myanmar", "mm"),
    FlagAsset("Mongolia", "mn"),
    FlagAsset("Macau", "mo"),
    FlagAsset("Northern Mariana Islands", "mp"),
    FlagAsset("Martinique", "mq"),
    FlagAsset("Mauritania", "mr"),
    FlagAsset("Montserrat", "ms"),
    FlagAsset("Malta", "mt"),
    FlagAsset("Mauritius", "mu"),
    FlagAsset("Maldives", "mv"),
    FlagAsset("Malawi", "mw"),
    FlagAsset("Mexico", "mx"),
    FlagAsset("Malaysia", "my"),
    FlagAsset("Mozambique", "mz"),
    FlagAsset("Namibia", "na"),
    FlagAsset("New Caledonia", "nc"),
    FlagAsset("Niger", "ne"),
    FlagAsset("Norfolk Island", "nf"),
    FlagAsset("Nigeria", "ng"),
    FlagAsset("Nicaragua", "ni"),
    FlagAsset("Netherlands", "nl"),
    FlagAsset("Norway", "no"),
    FlagAsset("Nepal", "np"),
    FlagAsset("Nauru", "nr"),
    FlagAsset("Niue", "nu"),
    FlagAsset("New Zealand", "nz"),
    FlagAsset("Oman", "om"),
    FlagAsset("Panama", "pa"),
    FlagAsset("Peru", "pe"),
    FlagAsset("French Polynesia", "pf"),
    FlagAsset("Papua New Guinea", "pg"),
    FlagAsset("Philippines", "ph"),
    FlagAsset("Pakistan", "pk"),
    FlagAsset("Poland", "pl"),
    FlagAsset("Saint Pierre and Miquelon", "pm"),
    FlagAsset("Pitcairn Islands", "pn"),
    FlagAsset("Puerto Rico", "pr"),
    FlagAsset("Palestine", "ps"),
    FlagAsset("Portugal", "pt"),
    FlagAsset("Palau", "pw"),
    FlagAsset("Paraguay", "py"),
    FlagAsset("Qatar", "qa"),
    FlagAsset("Reunion", "re"),
    FlagAsset("Romania", "ro"),
    FlagAsset("Serbia", "rs"),
    FlagAsset("Russia", "ru"),
    FlagAsset("Rwanda", "rw"),
    FlagAsset("Saudi Arabia", "sa"),
    FlagAsset("Solomon Islands", "sb"),
    FlagAsset("Seychelles", "sc"),
    FlagAsset("Sudan", "sd"),
    FlagAsset("Sweden", "se"),
    FlagAsset("Singapore", "sg"),
    FlagAsset("Saint Helena", "sh"),
    FlagAsset("Slovenia", "si"),
    FlagAsset("Svalbard and Jan Mayen", "sj"),
    FlagAsset("Slovakia", "sk"),
    FlagAsset("Sierra Leone", "sl"),
    FlagAsset("San Marino", "sm"),
    FlagAsset("Senegal", "sn"),
    FlagAsset("Somalia", "so"),
    FlagAsset("Suriname", "sr"),
    FlagAsset("South Sudan", "ss"),
    FlagAsset("Sao Tome and Principe", "st"),
    FlagAsset("El Salvador", "sv"),
    FlagAsset("Sint Maarten", "sx"),
    FlagAsset("Syria", "sy"),
    FlagAsset("Eswatini", "sz"),
    FlagAsset("Turks and Caicos Islands", "tc"),
    FlagAsset("Chad", "td"),
    FlagAsset("French Southern Territories", "tf"),
    FlagAsset("Togo", "tg"),
    FlagAsset("Thailand", "th"),
    FlagAsset("Tajikistan", "tj"),
    FlagAsset("Tokelau", "tk"),
    FlagAsset("Timor-Leste", "tl"),
    FlagAsset("Turkmenistan", "tm"),
    FlagAsset("Tunisia", "tn"),
    FlagAsset("Tonga", "to"),
    FlagAsset("Turkey", "tr"),
    FlagAsset("Trinidad and Tobago", "tt"),
    FlagAsset("Tuvalu", "tv"),
    FlagAsset("Taiwan", "tw"),
    FlagAsset("Tanzania", "tz"),
    FlagAsset("Ukraine", "ua"),
    FlagAsset("Uganda", "ug"),
    FlagAsset("US Minor Outlying Islands", "um"),
    FlagAsset("United States", "us"),
    FlagAsset("Uruguay", "uy"),
    FlagAsset("Uzbekistan", "uz"),
    FlagAsset("Vatican City", "va"),
    FlagAsset("Saint Vincent and the Grenadines", "vc"),
    FlagAsset("Venezuela", "ve"),
    FlagAsset("British Virgin Islands", "vg"),
    FlagAsset("US Virgin Islands", "vi"),
    FlagAsset("Vietnam", "vn"),
    FlagAsset("Vanuatu", "vu"),
    FlagAsset("Wallis and Futuna", "wf"),
    FlagAsset("Samoa", "ws"),
    FlagAsset("Kosovo", "xk"),
    FlagAsset("Yemen", "ye"),
    FlagAsset("Mayotte", "yt"),
    FlagAsset("South Africa", "za"),
    FlagAsset("Zambia", "zm"),
    FlagAsset("Zimbabwe", "zw")
)

private fun readFlagSvgBytes(assetPath: String): ByteArray? {
    val candidates = listOf(
        assetPath,
        "assets/$assetPath",
        "/$assetPath",
        "/assets/$assetPath"
    )
    for (path in candidates) {
        val stream = object {}.javaClass.classLoader?.getResourceAsStream(path.removePrefix("/"))
            ?: object {}.javaClass.getResourceAsStream(if (path.startsWith("/")) path else "/$path")
        if (stream != null) {
            return stream.use { it.readBytes() }
        }
    }
    val fileCandidates = listOf(
        File(assetPath),
        File("assets/$assetPath"),
        File("src/main/assets/$assetPath"),
        File("composeApp/src/commonMain/composeResources/files/$assetPath")
    )
    val found = fileCandidates.firstOrNull { it.exists() && it.isFile }
    return found?.readBytes()
}

@Composable
private fun FlagAssetImage(flag: FlagAsset, modifier: Modifier = Modifier) {
    val svgDom = remember(flag.assetPath) {
        runCatching {
            val bytes = readFlagSvgBytes(flag.assetPath) ?: return@runCatching null
            Data.makeFromBytes(bytes).use { data -> SVGDOM(data) }
        }.getOrNull()
    }

    DisposableEffect(svgDom) {
        onDispose { svgDom?.close() }
    }

    if (svgDom != null) {
        Canvas(modifier) {
            svgDom.setContainerSize(this.size.width, this.size.height)
            drawIntoCanvas { canvas ->
                svgDom.render(canvas.nativeCanvas)
            }
        }
    } else {
        Box(
            modifier.background(GAME_CARD_BG),
            contentAlignment = Alignment.Center
        ) {
            Text(
                flag.code.uppercase(),
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = BROWN
            )
        }
    }
}


// ---- Flag colour breakdown ----

private data class FlagShade(val color: Color, val name: String, val share: Float)

private fun colorName(c: Color): String {
    val mx = maxOf(c.red, c.green, c.blue)
    val mn = minOf(c.red, c.green, c.blue)
    val sat = if (mx == 0f) 0f else (mx - mn) / mx
    if (mx < 0.22f) return "Black"
    if (sat < 0.18f) return if (mx > 0.82f) "White" else "Gray"
    val d = mx - mn
    var hue = when (mx) {
        c.red -> 60f * (((c.green - c.blue) / d) % 6f)
        c.green -> 60f * ((c.blue - c.red) / d + 2f)
        else -> 60f * ((c.red - c.green) / d + 4f)
    }
    if (hue < 0f) hue += 360f
    return when {
        hue < 15f || hue >= 345f -> if (sat < 0.5f && mx > 0.8f) "Pink" else "Red"
        hue < 40f -> if (mx < 0.6f) "Brown" else "Orange"
        hue < 70f -> "Yellow"
        hue < 165f -> "Green"
        hue < 200f -> "Teal"
        hue < 255f -> "Blue"
        hue < 295f -> "Purple"
        else -> "Pink"
    }
}

private val FLAG_PALETTES = HashMap<String, List<FlagShade>>()

/** Renders the flag SVG offscreen and measures how much of it each colour covers. */
private fun flagPalette(flag: FlagAsset): List<FlagShade> = FLAG_PALETTES.getOrPut(flag.code) {
    runCatching {
        val bytes = readFlagSvgBytes(flag.assetPath) ?: return@runCatching emptyList<FlagShade>()
        val dom = Data.makeFromBytes(bytes).use { SVGDOM(it) }
        val w = 300
        val h = 200
        val surface = org.jetbrains.skia.Surface.makeRasterN32Premul(w, h)
        dom.setContainerSize(w.toFloat(), h.toFloat())
        dom.render(surface.canvas)
        dom.close()
        val bmp = surface.makeImageSnapshot().toComposeImageBitmap()
        LoadedAsset(bmp).palette(6)
            .map { (c, share) -> FlagShade(c, colorName(c), share) }
            .groupBy { it.name }
            .map { (name, list) -> FlagShade(list.first().color, name, list.sumOf { it.share.toDouble() }.toFloat()) }
            .sortedByDescending { it.share }
    }.getOrDefault(emptyList())
}

@Composable
private fun FlagColorBar(shades: List<FlagShade>, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(999.dp)
    Row(modifier.clip(shape).border(1.dp, BROWN.copy(alpha = 0.35f), shape)) {
        shades.forEach { Box(Modifier.weight(it.share.coerceAtLeast(0.02f)).fillMaxHeight().background(it.color)) }
    }
}

@Composable
private fun FlagColorLegend(shades: List<FlagShade>) {
    shades.chunked(3).forEach { rowShades ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(vertical = 1.dp)) {
            rowShades.forEach { sh ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(9.dp).clip(CircleShape).background(sh.color).border(1.dp, BROWN.copy(alpha = 0.4f), CircleShape))
                    Spacer(Modifier.width(4.dp))
                    Text("${sh.name} ${(sh.share * 100).roundToInt()}%", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = BROWN)
                }
            }
        }
    }
}

@Composable
private fun WrongGuessRow(name: String) {
    val shades = remember(name) { FLAGS.firstOrNull { it.name == name }?.let { flagPalette(it) } ?: emptyList() }
    Row(
        Modifier.padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        WrongGuessPill(name)
        if (shades.isNotEmpty()) {
            FlagColorBar(shades, Modifier.width(60.dp).height(8.dp))
            Text(
                shades.joinToString(" · ") { "${it.name} ${(it.share * 100).roundToInt()}%" },
                fontSize = 10.sp, color = BROWN.copy(alpha = 0.8f), maxLines = 1
            )
        }
    }
}

@Composable
fun FlagGame(timeUp: Boolean, onFinish: (Boolean) -> Unit) {
    val finish by rememberUpdatedState(onFinish)
    val flag = remember(FLAGS) { FLAGS.random() }
    val wrong = remember { mutableStateListOf<String>() }
    var input by remember { mutableStateOf("") }
    var over by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    val detail = LocalGameDetail.current

    LaunchedEffect(timeUp) {
        if (timeUp && !over) {
            over = true
            detail.value = "It was ${flag.name}"
            finish(false)
        }
    }

    fun guess(text: String) {
        if (over) return
        val match = FLAGS.firstOrNull { it.name.equals(text.trim(), ignoreCase = true) }
        if (match == null) {
            msg = "Pick a country from the suggestions or list"
            return
        }
        msg = ""
        input = ""
        if (match == flag) {
            over = true
            finish(true)
        } else {
            wrong.add(match.name)
            if (wrong.size >= 8) {
                over = true
                msg = "It was ${flag.name}"
                detail.value = "It was ${flag.name}"
                finish(false)
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        AttemptDots(used = wrong.size, total = 8)
        Spacer(Modifier.height(10.dp))

        val flagShape = RoundedCornerShape(14.dp)
        Box(
            Modifier
                .size(250.dp, 158.dp)
                .shadow(8.dp, flagShape)
                .clip(flagShape)
                .background(GAME_CARD_BG)
                .border(3.dp, BROWN, flagShape),
            contentAlignment = Alignment.Center
        ) {
            if (wrong.size >= 1 || over) {
                val radius = if (over) 0 else listOf(28, 22, 16, 11, 7, 4, 2)[(wrong.size - 1).coerceIn(0, 6)]
                FlagAssetImage(flag = flag, modifier = Modifier.fillMaxSize().blur(radius.dp))
            } else {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("?", fontSize = 54.sp, fontWeight = FontWeight.ExtraBold, color = BROWN.copy(alpha = 0.3f))
                    Text("Guess a country to reveal the flag", fontSize = 11.sp, color = BROWN.copy(alpha = 0.65f))
                }
            }
        }

        val shades = remember(flag) { flagPalette(flag) }
        if (shades.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            FlagColorBar(shades, Modifier.width(250.dp).height(10.dp))
            Spacer(Modifier.height(4.dp))
            FlagColorLegend(shades)
        }

        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            wrong.forEach { name -> WrongGuessRow(name) }
        }

        if (msg.isNotEmpty()) {
            Text(msg, color = BROWN, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
        }
        val suggestions = if (input.isBlank() || over) emptyList()
        else FLAGS.filter { it.name.startsWith(input.trim(), ignoreCase = true) && it.name !in wrong }.take(4)
        if (suggestions.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                suggestions.forEach { s ->
                    AssistChip(onClick = { guess(s.name) }, label = { Text(s.name, fontSize = 11.sp) })
                }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                singleLine = true,
                enabled = !over,
                placeholder = { Text("Enter a country", fontSize = 13.sp) },
                modifier = Modifier
                    .weight(1f)
                    .onPreviewKeyEvent {
                        if (it.key == Key.Enter && it.type == KeyEventType.KeyUp) {
                            guess(input)
                            true
                        } else false
                    }
            )
            Spacer(Modifier.width(8.dp))
            DarkButton("Submit", enabled = !over) { guess(input) }
        }
    }
}

// =====================================================================
// 3. COLOR MATCHER (Stricter Perceptual Color Scoring)
// =====================================================================

private fun scoreColorMatch(picked: Color, target: Color): Int {
    val rMean = ((picked.red + target.red) * 0.5f)
    val dr = picked.red - target.red
    val dg = picked.green - target.green
    val db = picked.blue - target.blue

    val weightedSq = (2f + rMean) * dr * dr + 4f * dg * dg + (3f - rMean) * db * db
    val maxWeightedSq = 9f
    val normalizedError = sqrt(weightedSq / maxWeightedSq).coerceIn(0f, 1f)

    val precision = (1f - normalizedError).toDouble().pow(2.4)
    return (precision * 100.0).roundToInt().coerceIn(0, 100)
}

@Composable
fun ColorGame(timeUp: Boolean, onFinish: (Boolean) -> Unit) {
    val finish by rememberUpdatedState(onFinish)
    val targets = remember {
        List(6) { Color(Random.nextInt(35, 225), Random.nextInt(35, 225), Random.nextInt(35, 225)) }
    }
    val scores = remember { mutableStateListOf<Int>() }
    val chosenColors = remember { mutableStateListOf<Color>() }
    var round by remember { mutableStateOf(0) }
    var viewing by remember { mutableStateOf(true) }
    var left by remember { mutableStateOf(12) }
    var hue by remember { mutableStateOf(0f) }
    var saturation by remember { mutableStateOf(0.75f) }
    var value by remember { mutableStateOf(0.85f) }
    var comparing by remember { mutableStateOf(false) }
    var over by remember { mutableStateOf(false) }
    val detail = LocalGameDetail.current

    LaunchedEffect(timeUp) {
        if (timeUp && !over) {
            over = true
            finish(false)
        }
    }
    LaunchedEffect(round, viewing) {
        if (viewing && !over) {
            left = 12
            while (left > 0 && viewing && !over) {
                delay(1000)
                left--
            }
            if (left <= 0) viewing = false
        }
    }

    val picked = Color.hsv(hue.coerceIn(0f, 360f), saturation.coerceIn(0f, 1f), value.coerceIn(0.15f, 1f))

    fun submit() {
        val roundScore = scoreColorMatch(picked, targets[round])
        scores.add(roundScore)
        chosenColors.add(picked)
        comparing = true
    }

    fun continueAfterComparison() {
        if (round == 5) {
            over = true
            detail.value = "Average match: ${scores.average().roundToInt()}% (you needed 75%)"
            finish(scores.average() >= 75.0)
        } else {
            round++
            comparing = false
            viewing = true
            hue = Random.nextFloat() * 360f
            saturation = 0.7f
            value = 0.85f
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("Round ${minOf(round + 1, 6)} / 6", fontSize = 12.sp, color = BROWN, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        when {
            over -> {
                Text("Color comparison", color = BROWN, fontWeight = FontWeight.Bold)
                Text("${scores.sum()} / 600", fontSize = 30.sp, fontWeight = FontWeight.ExtraBold, color = BROWN)
                Spacer(Modifier.height(4.dp))
                scores.forEachIndexed { i, score ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height(22.dp).background(targets[i], RoundedCornerShape(6.dp)))
                            Text("Target", color = BROWN, fontSize = 9.sp)
                        }
                        Text("vs", Modifier.padding(horizontal = 6.dp), color = BROWN, fontSize = 11.sp)
                        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.fillMaxWidth().height(22.dp).background(chosenColors[i], RoundedCornerShape(6.dp)))
                            Text("Your pick", color = BROWN, fontSize = 9.sp)
                        }
                        Text("$score%", Modifier.width(44.dp), color = BROWN, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text("Average: ${if (scores.isEmpty()) 0 else scores.average().roundToInt()}% · You need 75% to win", color = BROWN, fontSize = 11.sp)
            }
            comparing -> {
                Text("Round ${round + 1} comparison", color = BROWN, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(10.dp)).background(targets[round]))
                        Text("Target color", color = BROWN, fontSize = 11.sp)
                    }
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.fillMaxWidth().height(100.dp).clip(RoundedCornerShape(10.dp)).background(chosenColors.last()))
                        Text("Your color", color = BROWN, fontSize = 11.sp)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text("Round score: ${scores.last()}%", color = BROWN, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
                Text("${scores.last()} / 100 points", color = BROWN, fontSize = 12.sp)
                Spacer(Modifier.weight(1f))
                DarkButton(if (round == 5) "Finish game" else "Next round") { continueAfterComparison() }
            }
            viewing -> {
                Text("Memorise fast · ${left}s", fontWeight = FontWeight.Bold, color = BROWN)
                Spacer(Modifier.height(8.dp))
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(targets[round])
                        .border(1.5.dp, BROWN.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                )
            }
            else -> {
                Text("Dial in the target color with the picker", color = BROWN, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Spacer(Modifier.height(8.dp))

                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(picked)
                        .border(1.5.dp, BROWN, RoundedCornerShape(14.dp))
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    "Hue: ${hue.roundToInt()}°",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BROWN,
                    modifier = Modifier.align(Alignment.Start)
                )
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(
                                    Color.Red,
                                    Color.Yellow,
                                    Color.Green,
                                    Color.Cyan,
                                    Color.Blue,
                                    Color.Magenta,
                                    Color.Red
                                )
                            )
                        )
                        .border(1.dp, BROWN.copy(alpha = 0.4f), RoundedCornerShape(999.dp))
                )
                Slider(
                    value = hue,
                    onValueChange = { hue = it },
                    valueRange = 0f..360f,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    "Saturation: ${(saturation * 100).roundToInt()}%",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BROWN,
                    modifier = Modifier.align(Alignment.Start)
                )
                Slider(
                    value = saturation,
                    onValueChange = { saturation = it },
                    valueRange = 0f..1f,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    "Brightness: ${(value * 100).roundToInt()}%",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BROWN,
                    modifier = Modifier.align(Alignment.Start)
                )
                Slider(
                    value = value,
                    onValueChange = { value = it },
                    valueRange = 0.15f..1f,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.weight(1f))
                DarkButton("Compare this round") { submit() }
            }
        }
    }
}

// =====================================================================
// Shared game HUD pieces
// =====================================================================

@Composable
private fun HeartsPill(lives: Int, max: Int, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = GAME_CARD_BG,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BROWN.copy(alpha = 0.2f))
    ) {
        Row(
            Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(max) { i ->
                Text("♥", fontSize = 15.sp, color = if (i < lives) ACCENT_RED else BROWN.copy(alpha = 0.2f))
            }
        }
    }
}

@Composable
private fun ScorePill(text: String, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = GAME_CARD_BG,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, BROWN.copy(alpha = 0.2f))
    ) {
        Text(
            text,
            Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.ExtraBold,
            color = BROWN
        )
    }
}

// =====================================================================
// 4. PONG (the ball is the pet)
// =====================================================================

private class Ball {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
    var spin = 0f
    var flash = 0f
    val trail = ArrayDeque<Offset>()
}

@Composable
fun PongGame(timeUp: Boolean, onFinish: (Boolean) -> Unit) {
    val finish by rememberUpdatedState(onFinish)
    var size by remember { mutableStateOf(IntSize(1, 1)) }
    val ball = remember { Ball() }
    var paddleX by remember { mutableStateOf(-1f) }
    var tick by remember { mutableStateOf(0) }
    var lives by remember { mutableStateOf(3) }
    var score by remember { mutableStateOf(0) }
    var over by remember { mutableStateOf(false) }

    if (tick < 0) return

    LaunchedEffect(timeUp) {
        if (timeUp && !over) {
            over = true
            finish(true)
        }
    }

    fun reset(w: Float, h: Float) {
        ball.x = w / 2
        ball.y = h * 0.25f
        ball.vx = (if (Random.nextBoolean()) 1 else -1) * w * 0.25f
        ball.vy = h * 0.5f
        ball.trail.clear()
    }

    LaunchedEffect(Unit) {
        var last = 0L
        var init = false
        while (!over) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = now
            val w = size.width.toFloat()
            val h = size.height.toFloat()
            if (w <= 1f) continue
            if (!init) {
                reset(w, h)
                paddleX = w / 2
                init = true
            }

            val r = w * 0.055f
            val pw = w * 0.26f
            val py = h - 36f
            ball.x += ball.vx * dt
            ball.y += ball.vy * dt
            ball.spin += (ball.vx / w) * 540f * dt
            ball.flash = (ball.flash - dt * 4f).coerceAtLeast(0f)
            ball.trail.addFirst(Offset(ball.x, ball.y))
            while (ball.trail.size > 9) ball.trail.removeLast()

            if (ball.x < r) {
                ball.x = r
                ball.vx = abs(ball.vx)
            }
            if (ball.x > w - r) {
                ball.x = w - r
                ball.vx = -abs(ball.vx)
            }
            if (ball.y < r) {
                ball.y = r
                ball.vy = abs(ball.vy)
            }

            if (ball.vy > 0 && ball.y + r >= py && ball.y + r <= py + 24f && abs(ball.x - paddleX) <= pw / 2 + r * 0.5f) {
                ball.vy = -abs(ball.vy) * 1.04f
                ball.vx = (ball.vx + (ball.x - paddleX) / (pw / 2) * w * 0.35f).coerceIn(-w * 0.9f, w * 0.9f)
                ball.flash = 1f
                score++
            } else if (ball.y - r > h) {
                lives--
                if (lives <= 0) {
                    over = true
                    finish(false)
                } else reset(w, h)
            }
            tick++
        }
    }

    Box(Modifier.fillMaxSize()) {
        Canvas(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color(0xFFFFF6D6), Color(0xFFF3DFAF))))
                .onSizeChanged { size = it }
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val e = awaitPointerEvent()
                            paddleX = e.changes.first().position.x.coerceIn(0f, size.width.toFloat())
                        }
                    }
                }
        ) {
            if (tick < 0) return@Canvas
            val cw = this.size.width
            val ch = this.size.height

            // court markings
            drawLine(
                BROWN.copy(alpha = 0.10f), Offset(cw / 2, 0f), Offset(cw / 2, ch), strokeWidth = 3f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(14f, 14f))
            )
            drawCircle(BROWN.copy(alpha = 0.07f), radius = cw * 0.2f, center = Offset(cw / 2, ch * 0.45f), style = Stroke(3f))
            drawRect(ACCENT_RED.copy(alpha = 0.07f), Offset(0f, ch - 12f), Size(cw, 12f))

            // trail
            val br = cw * 0.055f
            ball.trail.forEachIndexed { i, p ->
                val f = 1f - i / 9f
                drawCircle(ROSE.copy(alpha = 0.35f * f), radius = br * (0.35f + 0.65f * f), center = p)
            }

            // paddle
            val pw = cw * 0.26f
            val px = paddleX - pw / 2
            val py = ch - 36f
            drawRoundRect(BROWN.copy(alpha = 0.18f), Offset(px + 2f, py + 7f), Size(pw, 14f), CornerRadius(10f, 10f))
            if (ball.flash > 0f) {
                drawRoundRect(
                    ROSE.copy(alpha = 0.55f * ball.flash), Offset(px - 5f, py - 5f),
                    Size(pw + 10f, 24f), CornerRadius(13f, 13f)
                )
            }
            drawRoundRect(
                Brush.horizontalGradient(listOf(BROWN, Color(0xFF6B4A3A), BROWN), startX = px, endX = px + pw),
                Offset(px, py), Size(pw, 14f), CornerRadius(10f, 10f)
            )
            drawRoundRect(
                Color.White.copy(alpha = 0.25f + 0.45f * ball.flash), Offset(px + 8f, py + 2.5f),
                Size((pw - 16f).coerceAtLeast(1f), 3f), CornerRadius(3f, 3f)
            )
        }

        val density = LocalDensity.current
        val ballSize = size.width * 0.11f
        if (size.width > 1) {
            Box(
                Modifier
                    .offset(
                        x = with(density) { (ball.x - ballSize / 2f).toDp() },
                        y = with(density) { (ball.y - ballSize / 2f).toDp() }
                    )
                    .size(with(density) { ballSize.toDp() })
                    .graphicsLayer { rotationZ = ball.spin }
                    .shadow(4.dp, CircleShape)
                    .clip(CircleShape)
                    .background(CREAM)
                    .border(2.dp, BROWN, CircleShape)
            ) {
                CatFace(Modifier.fillMaxSize())
            }
        }
        Text(
            "$score",
            Modifier.align(Alignment.TopCenter).padding(8.dp),
            fontSize = 44.sp,
            color = BROWN.copy(alpha = 0.28f),
            fontWeight = FontWeight.ExtraBold
        )
        HeartsPill(maxOf(lives, 0), 3, Modifier.align(Alignment.TopStart).padding(10.dp))
        Text(
            "Move mouse or drag to move paddle",
            Modifier.align(Alignment.BottomCenter).padding(bottom = 16.dp),
            fontSize = 10.sp,
            color = BROWN.copy(alpha = 0.5f)
        )
    }
}

// =====================================================================
// 5. CAT DASH (scrolling desert scene + themed cacti)
// =====================================================================

private enum class CactusTheme {
    SAGUARO,
    PRICKLY_PEAR,
    DESERT_BLOOM
}

private data class CactusObstacle(
    var x: Float,
    val theme: CactusTheme
)

private class DinoWorld {
    var y = 0f
    var vy = 0f
    var speed = 0f
    var spawn = 1.25f
    var inv = 0f
    var score = 0f
    var dist = 0f
    val obs = mutableListOf<CactusObstacle>()

    fun step(w: Float, h: Float, dt: Float, onHit: () -> Unit) {
        if (w <= 1f || h <= 1f) return
        if (speed == 0f) speed = w * 0.46f
        speed = (speed + w * 0.01f * dt).coerceAtMost(w * 0.95f)
        dist += speed * dt

        val gravity = h * 5.6f
        vy -= gravity * dt
        y += vy * dt
        if (y <= 0f) {
            y = 0f
            vy = 0f
        }

        spawn -= dt
        if (spawn <= 0f) {
            val theme = CactusTheme.entries[Random.nextInt(CactusTheme.entries.size)]
            obs.add(CactusObstacle(w + 24f, theme))
            spawn = 1.25f + Random.nextFloat() * 1.0f
        }
        for (item in obs) item.x -= speed * dt
        obs.removeAll { it.x < -80f }

        inv = (inv - dt).coerceAtLeast(0f)
        val catSize = (h * 0.22f).coerceAtMost(w * 0.24f)
        val catLeft = w * 0.16f - catSize * 0.28f
        val catRight = w * 0.16f + catSize * 0.28f
        val cw = (h * 0.075f).coerceAtLeast(18f)
        val ch = (h * 0.17f).coerceAtLeast(36f)

        if (inv <= 0f && y < ch * 0.72f) {
            val hit = obs.firstOrNull { item ->
                val obsRight = item.x + cw * 0.9f
                obsRight >= catLeft && (item.x + cw * 0.1f) <= catRight
            }
            if (hit != null) {
                obs.remove(hit)
                inv = 1.0f
                onHit()
            }
        }
        score += dt * 10f
    }
}

private val CACTUS_DARK = Color(0xFF2F6B3B)
private val CACTUS_MID = Color(0xFF3F7A36)
private val CACTUS_LIGHT = Color(0xFF6FA85A)
private val SPINE = Color(0xFFF1F4D2)

private fun DrawScope.drawHills(w: Float, groundY: Float, baseY: Float, amp: Float, wave: Float, offset: Float, color: Color) {
    val path = Path()
    path.moveTo(0f, groundY)
    var x = 0f
    while (x <= w + 10f) {
        val y = baseY - amp * (0.5f + 0.5f * sin(((x + offset) / wave) * 2f * PI.toFloat()))
        path.lineTo(x, y)
        x += 10f
    }
    path.lineTo(w, groundY)
    path.close()
    drawPath(path, color)
}

private fun DrawScope.drawCloud(cx: Float, cy: Float, s: Float) {
    val c = Color.White.copy(alpha = 0.85f)
    drawRoundRect(c, Offset(cx - s, cy - s * 0.22f), Size(s * 2f, s * 0.5f), CornerRadius(s * 0.25f, s * 0.25f))
    drawCircle(c, s * 0.42f, Offset(cx - s * 0.35f, cy - s * 0.25f))
    drawCircle(c, s * 0.55f, Offset(cx + s * 0.15f, cy - s * 0.35f))
}

private fun DrawScope.drawDesertScene(w: Float, h: Float, groundY: Float, dist: Float) {
    // sky
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFFFCDDB8), Color(0xFFFFF4DC)), startY = 0f, endY = groundY),
        Offset.Zero, Size(w, groundY)
    )
    // sun with soft glow
    val sunC = Offset(w * 0.8f, h * 0.18f)
    drawCircle(Color(0xFFFFC857).copy(alpha = 0.18f), h * 0.13f, sunC)
    drawCircle(Color(0xFFFFC857).copy(alpha = 0.30f), h * 0.095f, sunC)
    drawCircle(Color(0xFFFFC857), h * 0.065f, sunC)

    // clouds drift slowly
    val span = w + 240f
    fun cloudX(base: Float, factor: Float) = (((base - dist * factor) % span) + span) % span - 120f
    drawCloud(cloudX(w * 0.25f, 0.04f), h * 0.16f, h * 0.07f)
    drawCloud(cloudX(w * 0.65f, 0.06f), h * 0.30f, h * 0.05f)
    drawCloud(cloudX(w * 0.95f, 0.03f), h * 0.10f, h * 0.045f)

    // parallax dunes
    drawHills(w, groundY, groundY - h * 0.10f, h * 0.07f, w * 0.9f, dist * 0.10f, Color(0xFFEBCFA4))
    drawHills(w, groundY, groundY - h * 0.02f, h * 0.06f, w * 0.6f, dist * 0.22f, Color(0xFFDDB985))

    // ground
    drawRect(
        Brush.verticalGradient(listOf(Color(0xFFD2A972), Color(0xFFB98A55)), startY = groundY, endY = h),
        Offset(0f, groundY), Size(w, h - groundY)
    )
    drawLine(BROWN.copy(alpha = 0.55f), Offset(0f, groundY), Offset(w, groundY), 3f)

    // pebbles (index by world position so they don't jump while scrolling)
    val spacing = 56f
    val first = floor(dist / spacing).toInt()
    for (i in 0..(w / spacing).toInt() + 1) {
        val k = first + i
        val x = k * spacing - dist
        val v = ((k * 37) % 5 + 5) % 5
        drawOval(
            BROWN.copy(alpha = 0.20f),
            Offset(x, groundY + 12f + v * 7f),
            Size(8f + v * 3f, 3f + v)
        )
    }
    // grass tufts
    val sp2 = 130f
    val first2 = floor(dist / sp2).toInt()
    for (i in 0..(w / sp2).toInt() + 1) {
        val k = first2 + i
        val x = k * sp2 - dist + ((k * 53) % 40 + 40) % 40
        val g = Color(0xFF7C9A4A)
        drawLine(g, Offset(x, groundY), Offset(x - 5f, groundY - 10f), 3f, StrokeCap.Round)
        drawLine(g, Offset(x + 3f, groundY), Offset(x + 3f, groundY - 13f), 3f, StrokeCap.Round)
        drawLine(g, Offset(x + 6f, groundY), Offset(x + 11f, groundY - 9f), 3f, StrokeCap.Round)
    }
}

private fun DrawScope.drawThemedCactus(item: CactusObstacle, groundY: Float, cw: Float, ch: Float) {
    // soft ground shadow
    drawOval(BROWN.copy(alpha = 0.18f), Offset(item.x - cw * 0.35f, groundY - 4f), Size(cw * 1.7f, 10f))

    when (item.theme) {
        CactusTheme.SAGUARO -> {
            val arm = cw * 0.42f
            // left arm: elbow + upright
            drawRoundRect(CACTUS_MID, Offset(item.x - cw * 0.55f, groundY - ch * 0.48f), Size(cw * 0.7f, arm), CornerRadius(arm / 2, arm / 2))
            drawRoundRect(CACTUS_MID, Offset(item.x - cw * 0.55f, groundY - ch * 0.72f), Size(arm, ch * 0.30f), CornerRadius(arm / 2, arm / 2))
            // right arm (higher)
            drawRoundRect(CACTUS_MID, Offset(item.x + cw * 0.85f, groundY - ch * 0.62f), Size(cw * 0.7f, arm), CornerRadius(arm / 2, arm / 2))
            drawRoundRect(CACTUS_MID, Offset(item.x + cw * 1.13f, groundY - ch * 0.88f), Size(arm, ch * 0.34f), CornerRadius(arm / 2, arm / 2))
            // trunk
            drawRoundRect(CACTUS_MID, Offset(item.x, groundY - ch), Size(cw, ch), CornerRadius(cw / 2, cw / 2))
            // shading + ribs
            drawRoundRect(CACTUS_LIGHT.copy(alpha = 0.75f), Offset(item.x + cw * 0.14f, groundY - ch * 0.94f), Size(cw * 0.18f, ch * 0.86f), CornerRadius(cw * 0.09f, cw * 0.09f))
            drawLine(CACTUS_DARK.copy(alpha = 0.6f), Offset(item.x + cw * 0.5f, groundY - ch * 0.92f), Offset(item.x + cw * 0.5f, groundY - 2f), 2f)
            drawLine(CACTUS_DARK.copy(alpha = 0.6f), Offset(item.x + cw * 0.78f, groundY - ch * 0.88f), Offset(item.x + cw * 0.78f, groundY - 2f), 2f)
            for (j in 1..4) {
                val sy = groundY - ch * (0.2f * j)
                drawLine(SPINE, Offset(item.x + cw * 0.3f, sy), Offset(item.x + cw * 0.3f - 3f, sy - 3f), 1.6f, StrokeCap.Round)
                drawLine(SPINE, Offset(item.x + cw * 0.68f, sy - 6f), Offset(item.x + cw * 0.68f + 3f, sy - 9f), 1.6f, StrokeCap.Round)
            }
        }
        CactusTheme.PRICKLY_PEAR -> {
            val padH = ch * 0.48f
            fun pad(x: Float, y: Float, w: Float, h: Float) {
                drawOval(CACTUS_MID, Offset(x, y), Size(w, h))
                drawOval(CACTUS_DARK, Offset(x, y), Size(w, h), style = Stroke(2.5f))
                drawOval(CACTUS_LIGHT.copy(alpha = 0.55f), Offset(x + w * 0.18f, y + h * 0.15f), Size(w * 0.28f, h * 0.35f))
                for (d in 0 until 5) {
                    drawCircle(SPINE, 1.6f, Offset(x + w * (0.25f + 0.13f * d), y + h * (0.35f + 0.1f * (d % 3))))
                }
            }
            pad(item.x - cw * 0.05f, groundY - padH, cw * 1.25f, padH)
            pad(item.x - cw * 0.3f, groundY - ch * 0.9f, cw * 0.95f, padH * 0.85f)
            pad(item.x + cw * 0.45f, groundY - ch * 0.84f, cw * 0.9f, padH * 0.82f)
            val fruit = Color(0xFFD9487A)
            drawCircle(fruit, cw * 0.11f, Offset(item.x - cw * 0.12f, groundY - ch * 0.88f))
            drawCircle(fruit, cw * 0.11f, Offset(item.x + cw * 1.1f, groundY - ch * 0.82f))
            drawCircle(fruit, cw * 0.1f, Offset(item.x + cw * 0.55f, groundY - ch * 0.5f))
        }
        CactusTheme.DESERT_BLOOM -> {
            val arm = cw * 0.4f
            drawRoundRect(CACTUS_DARK, Offset(item.x - cw * 0.5f, groundY - ch * 0.52f), Size(cw * 0.65f, arm), CornerRadius(arm / 2, arm / 2))
            drawRoundRect(CACTUS_DARK, Offset(item.x - cw * 0.5f, groundY - ch * 0.72f), Size(arm, ch * 0.28f), CornerRadius(arm / 2, arm / 2))
            drawRoundRect(CACTUS_DARK, Offset(item.x + cw * 0.85f, groundY - ch * 0.62f), Size(cw * 0.65f, arm), CornerRadius(arm / 2, arm / 2))
            drawRoundRect(CACTUS_DARK, Offset(item.x + cw * 1.1f, groundY - ch * 0.84f), Size(arm, ch * 0.3f), CornerRadius(arm / 2, arm / 2))
            drawRoundRect(CACTUS_DARK, Offset(item.x, groundY - ch * 0.9f), Size(cw, ch * 0.9f), CornerRadius(cw / 2, cw / 2))
            drawRoundRect(CACTUS_LIGHT.copy(alpha = 0.6f), Offset(item.x + cw * 0.14f, groundY - ch * 0.84f), Size(cw * 0.18f, ch * 0.74f), CornerRadius(cw * 0.09f, cw * 0.09f))
            // flower
            val fc = Offset(item.x + cw * 0.5f, groundY - ch * 0.98f)
            val petal = Color(0xFFE5536B)
            for (n in 0 until 6) {
                val a = (n * 60f) * (PI.toFloat() / 180f)
                drawCircle(petal, cw * 0.2f, Offset(fc.x + cos(a) * cw * 0.27f, fc.y + sin(a) * cw * 0.27f))
            }
            drawCircle(Color(0xFFFFD166), cw * 0.17f, fc)
            drawCircle(Color(0xFFE5A23B), cw * 0.07f, fc)
        }
    }
}

@Composable
fun DinoGame(timeUp: Boolean, onFinish: (Boolean) -> Unit) {
    val finish by rememberUpdatedState(onFinish)
    val focus = remember { FocusRequester() }
    var boxSize by remember { mutableStateOf(IntSize(1, 1)) }
    val world = remember { DinoWorld() }
    var tick by remember { mutableStateOf(0) }
    var lives by remember { mutableStateOf(3) }
    var over by remember { mutableStateOf(false) }

    LaunchedEffect(timeUp) {
        if (timeUp && !over) {
            over = true
            finish(true)
        }
    }

    fun jump() {
        val h = boxSize.height.toFloat()
        if (!over && h > 1f && world.y <= 1.5f) {
            world.vy = h * 2.65f
        }
    }

    LaunchedEffect(Unit) {
        delay(50)
        runCatching { focus.requestFocus() }
        var last = 0L
        while (!over) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 0f else ((now - last) / 1_000_000_000f).coerceAtMost(0.05f)
            last = now
            val w = boxSize.width.toFloat()
            val h = boxSize.height.toFloat()
            if (w > 1f && h > 1f) {
                world.step(w, h, dt) {
                    lives--
                    if (lives <= 0) {
                        over = true
                        finish(false)
                    }
                }
                tick++
            }
        }
    }

    val currentFrame = tick
    val w = boxSize.width.toFloat()
    val h = boxSize.height.toFloat()
    val groundY = h * 0.8f
    val catSizePx = if (h > 1f && w > 1f) (h * 0.22f).coerceAtMost(w * 0.24f) else 64f
    val catCenterX = w * 0.16f
    val catLeftPx = catCenterX - catSizePx / 2f
    val running = world.y <= 1.5f
    val bob = if (running && h > 1f) abs(sin(world.dist * 0.03f)) * h * 0.012f else 0f
    val catTopPx = groundY - world.y - catSizePx - bob
    val tilt = if (h > 1f) (-world.vy / (h * 2.65f) * 14f).coerceIn(-14f, 14f) else 0f

    Box(
        Modifier
            .fillMaxSize()
            .focusRequester(focus)
            .focusable()
            .onPreviewKeyEvent { event ->
                val isJumpKey = event.key == Key.Spacebar || event.key == Key.DirectionUp
                if (event.type == KeyEventType.KeyDown && isJumpKey) {
                    jump()
                    true
                } else {
                    false
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onPress = {
                    runCatching { focus.requestFocus() }
                    jump()
                })
            }
    ) {
        Canvas(
            Modifier
                .fillMaxSize()
                .onSizeChanged { boxSize = it }
        ) {
            if (currentFrame < 0 || this.size.width <= 1f || this.size.height <= 1f) return@Canvas
            val cw0 = this.size.width
            val ch0 = this.size.height
            val gY = ch0 * 0.8f
            drawDesertScene(cw0, ch0, gY, world.dist)

            // cat shadow shrinks as the cat leaves the ground
            val cX = cw0 * 0.16f
            val shadowScale = (1f - (world.y / (ch0 * 0.35f))).coerceIn(0.35f, 1f)
            drawOval(
                color = BROWN.copy(alpha = 0.22f * shadowScale),
                topLeft = Offset(cX - ch0 * 0.09f * shadowScale, gY + 2f),
                size = Size(ch0 * 0.18f * shadowScale, 10f)
            )

            val cw = (ch0 * 0.075f).coerceAtLeast(18f)
            val ch = (ch0 * 0.17f).coerceAtLeast(36f)
            for (item in world.obs) {
                drawThemedCactus(item, gY, cw, ch)
            }

            // brief red wash when the cat is hit
            if (world.inv > 0.65f) {
                drawRect(ACCENT_RED.copy(alpha = 0.16f * ((world.inv - 0.65f) / 0.35f)))
            }
        }

        val density = LocalDensity.current
        val blink = world.inv > 0f && (world.inv * 10).toInt() % 2 == 0
        if (!blink && w > 1f && h > 1f) {
            AssetImage(
                "cat.png",
                Modifier
                    .offset(
                        x = with(density) { catLeftPx.toDp() },
                        y = with(density) { catTopPx.toDp() }
                    )
                    .size(with(density) { catSizePx.toDp() })
                    .graphicsLayer { rotationZ = tilt },
                "Cat Dash cat",
                contentScale = ContentScale.Fit
            )
        }

        HeartsPill(maxOf(lives, 0), 3, Modifier.align(Alignment.TopStart).padding(10.dp))
        ScorePill("${world.score.roundToInt()} meters", Modifier.align(Alignment.TopEnd).padding(10.dp))
        Text(
            "Tap or press Space / Up to jump",
            Modifier.align(Alignment.BottomCenter).padding(bottom = 6.dp),
            fontSize = 10.sp,
            color = Color.White.copy(alpha = 0.85f),
            fontWeight = FontWeight.SemiBold
        )
    }
}