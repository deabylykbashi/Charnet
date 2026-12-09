package charnet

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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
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
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.random.Random

/** A mini-game: content(timeUp, onFinish(won)). */
class MiniGame(val name: String, val content: @Composable (Boolean, (Boolean) -> Unit) -> Unit)

val GAMES = listOf(
    MiniGame("Wordle") { t, f -> WordleGame(t, f) },
    MiniGame("Flag Guesser") { t, f -> FlagGame(t, f) },
    MiniGame("Color Matcher") { t, f -> ColorGame(t, f) },
    MiniGame("Pong") { t, f -> PongGame(t, f) },
    MiniGame("Dino") { t, f -> DinoGame(t, f) },
)

private val GAME_CARD_BG = Color(0xFFF6ECDA)
private val GAME_CARD_ALT = Color(0xFFECE0C8)
private val ACCENT_RED = Color(0xFFB5362F)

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

    LaunchedEffect(Unit) {
        delay(50)
        runCatching { focus.requestFocus() }
    }

    LaunchedEffect(timeUp) {
        if (timeUp && !over) {
            over = true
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
                    Box(
                        Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(stateColor(ev?.get(col)))
                            .border(1.dp, BROWN.copy(alpha = 0.25f), RoundedCornerShape(6.dp)),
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

@Composable
fun FlagGame(timeUp: Boolean, onFinish: (Boolean) -> Unit) {
    val finish by rememberUpdatedState(onFinish)
    val flag = remember(FLAGS) { FLAGS.random() }
    val wrong = remember { mutableStateListOf<String>() }
    var input by remember { mutableStateOf("") }
    var over by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }

    LaunchedEffect(timeUp) {
        if (timeUp && !over) {
            over = true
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
                finish(false)
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            "Attempt ${minOf(wrong.size + 1, 8)} / 8",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = BROWN
        )
        Spacer(Modifier.height(8.dp))

        if (wrong.size >= 1 || over) {
            val radius = if (over) 0 else listOf(28, 22, 16, 11, 7, 4, 2)[(wrong.size - 1).coerceIn(0, 6)]
            Box(
                Modifier
                    .size(240.dp, 152.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .border(1.5.dp, BROWN.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
            ) {
                FlagAssetImage(
                    flag = flag,
                    modifier = Modifier.fillMaxSize().blur(radius.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = GAME_CARD_BG,
                border = BorderStroke(1.dp, BROWN.copy(alpha = 0.2f))
            ) {
                Text(
                    "Make a guess to reveal the flag asset",
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    fontSize = 12.sp,
                    color = BROWN.copy(alpha = 0.75f)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        wrong.forEach { Text("✗ $it", color = ACCENT_RED, fontSize = 12.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.weight(1f))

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
                Text("Average: ${scores.average().roundToInt()}% · You need 75% to win", color = BROWN, fontSize = 11.sp)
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
// 4. PONG (the ball is the pet)
// =====================================================================

private class Ball {
    var x = 0f
    var y = 0f
    var vx = 0f
    var vy = 0f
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
                .background(Color(0xFFF9F1C8))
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
            val pw = size.width * 0.26f
            drawRect(BROWN, Offset(paddleX - pw / 2, size.height - 36f), Size(pw, 14f))
        }
        val density = LocalDensity.current
        val ballSize = size.width * 0.11f
        if (size.width > 1) {
            AssetImage(
                "cat.png",
                Modifier
                    .offset(
                        x = with(density) { (ball.x - ballSize / 2f).toDp() },
                        y = with(density) { (ball.y - ballSize / 2f).toDp() }
                    )
                    .size(with(density) { ballSize.toDp() })
                    .clip(CircleShape),
                "Pong cat",
                contentScale = ContentScale.Fit
            )
        }
        Text(
            "$score",
            Modifier.align(Alignment.TopCenter).padding(8.dp),
            fontSize = 40.sp,
            color = BROWN.copy(alpha = 0.35f),
            fontWeight = FontWeight.Bold
        )
        Surface(
            Modifier.align(Alignment.TopStart).padding(10.dp),
            shape = RoundedCornerShape(999.dp),
            color = GAME_CARD_BG
        ) {
            Text(
                "♥ ${maxOf(lives, 0)}",
                Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = ACCENT_RED
            )
        }
        Text(
            "Move mouse or drag to move paddle",
            Modifier.align(Alignment.BottomCenter).padding(4.dp),
            fontSize = 10.sp,
            color = BROWN.copy(alpha = 0.55f)
        )
    }
}

// =====================================================================
// 5. DINO (Themed Cacti + Fixed Loop)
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
    val obs = mutableListOf<CactusObstacle>()

    fun step(w: Float, h: Float, dt: Float, onHit: () -> Unit) {
        if (w <= 1f || h <= 1f) return
        if (speed == 0f) speed = w * 0.46f
        speed = (speed + w * 0.01f * dt).coerceAtMost(w * 0.95f)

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

private fun DrawScope.drawThemedCactus(item: CactusObstacle, groundY: Float, cw: Float, ch: Float) {
    when (item.theme) {
        CactusTheme.SAGUARO -> {
            val bodyColor = Color(0xFF3F7A36)
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(item.x, groundY - ch),
                size = Size(cw, ch),
                cornerRadius = CornerRadius(6f, 6f)
            )
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(item.x - cw * 0.45f, groundY - ch * 0.68f),
                size = Size(cw * 0.45f, cw * 0.42f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = bodyColor,
                topLeft = Offset(item.x + cw, groundY - ch * 0.52f),
                size = Size(cw * 0.45f, cw * 0.42f),
                cornerRadius = CornerRadius(4f, 4f)
            )
        }
        CactusTheme.PRICKLY_PEAR -> {
            val padColor = Color(0xFF568B3C)
            val padH = ch * 0.48f
            drawOval(
                color = padColor,
                topLeft = Offset(item.x, groundY - padH),
                size = Size(cw * 1.15f, padH)
            )
            drawOval(
                color = padColor,
                topLeft = Offset(item.x - cw * 0.25f, groundY - ch * 0.88f),
                size = Size(cw * 0.9f, padH * 0.85f)
            )
            drawOval(
                color = padColor,
                topLeft = Offset(item.x + cw * 0.45f, groundY - ch * 0.82f),
                size = Size(cw * 0.85f, padH * 0.8f)
            )
        }
        CactusTheme.DESERT_BLOOM -> {
            val stemColor = Color(0xFF2F6B3B)
            drawRoundRect(
                color = stemColor,
                topLeft = Offset(item.x, groundY - ch * 0.9f),
                size = Size(cw, ch * 0.9f),
                cornerRadius = CornerRadius(7f, 7f)
            )
            drawRoundRect(
                color = stemColor,
                topLeft = Offset(item.x - cw * 0.42f, groundY - ch * 0.58f),
                size = Size(cw * 0.42f, cw * 0.38f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = stemColor,
                topLeft = Offset(item.x + cw, groundY - ch * 0.64f),
                size = Size(cw * 0.42f, cw * 0.38f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawCircle(
                color = Color(0xFFE5536B),
                radius = cw * 0.34f,
                center = Offset(item.x + cw * 0.5f, groundY - ch * 0.96f)
            )
            drawCircle(
                color = Color(0xFFFFD166),
                radius = cw * 0.14f,
                center = Offset(item.x + cw * 0.5f, groundY - ch * 0.96f)
            )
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
    val catTopPx = groundY - world.y - catSizePx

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
                .background(Brush.verticalGradient(listOf(Color(0xFFFAF5EA), GAME_CARD_ALT)))
                .onSizeChanged { boxSize = it }
        ) {
            if (currentFrame < 0 || this.size.width <= 1f || this.size.height <= 1f) return@Canvas
            val gY = this.size.height * 0.8f
            val cX = this.size.width * 0.16f
            val shadowScale = (1f - (world.y / (this.size.height * 0.35f))).coerceIn(0.35f, 1f)
            drawOval(
                color = BROWN.copy(alpha = 0.16f * shadowScale),
                topLeft = Offset(cX - this.size.height * 0.08f * shadowScale, gY + 4f),
                size = Size(this.size.height * 0.16f * shadowScale, 8f)
            )
            drawLine(BROWN.copy(alpha = 0.55f), Offset(0f, gY), Offset(this.size.width, gY), 2.5f)

            val cw = (this.size.height * 0.075f).coerceAtLeast(18f)
            val ch = (this.size.height * 0.17f).coerceAtLeast(36f)
            for (item in world.obs) {
                drawThemedCactus(item, gY, cw, ch)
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
                    .size(with(density) { catSizePx.toDp() }),
                "Dino cat",
                contentScale = ContentScale.Fit
            )
        }

        Surface(
            Modifier.align(Alignment.TopStart).padding(10.dp),
            shape = RoundedCornerShape(999.dp),
            color = GAME_CARD_BG
        ) {
            Text(
                "♥ ${maxOf(lives, 0)}",
                Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = ACCENT_RED
            )
        }
        Surface(
            Modifier.align(Alignment.TopEnd).padding(10.dp),
            shape = RoundedCornerShape(999.dp),
            color = GAME_CARD_BG
        ) {
            Text(
                "${world.score.roundToInt()} pts",
                Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = BROWN
            )
        }
        Text(
            "Tap or press Space / Up to jump",
            Modifier.align(Alignment.BottomCenter).padding(4.dp),
            fontSize = 10.sp,
            color = BROWN.copy(alpha = 0.6f)
        )
    }
}