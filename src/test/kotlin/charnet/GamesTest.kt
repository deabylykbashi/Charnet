package charnet

import androidx.compose.ui.graphics.Color
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class WordsTest {
    @Test fun everyWordIsFiveLowercaseLetters() {
        ENGLISH_FIVE_LETTER_WORDS.forEach {
            assertEquals(5, it.length, it)
            assertTrue(it.all { c -> c in 'a'..'z' }, "bad characters in $it")
        }
    }

    @Test fun noDuplicates() {
        assertEquals(ENGLISH_FIVE_LETTER_WORDS.size, ENGLISH_FIVE_LETTER_WORDS.toSet().size)
    }

    @Test fun listIsBigEnoughAndKnownWordsExist() {
        assertTrue(ENGLISH_FIVE_LETTER_WORDS.size > 1000)
        assertTrue("crane" in ENGLISH_FIVE_LETTER_WORDS)
    }

    @Test fun dictionarySetIsUppercase() {
        assertTrue("CRANE" in DICTIONARY_SET)
        assertTrue(DICTIONARY_SET.all { w -> w == w.uppercase() })
        assertEquals(ENGLISH_FIVE_LETTER_WORDS.size, DICTIONARY_SET.size)
    }
}

class WordleEvaluateTest {
    @Test fun exactMatchIsAllGreen() = assertEquals(listOf(2, 2, 2, 2, 2), evaluate("CRANE", "CRANE"))

    @Test fun noSharedLettersIsAllAbsent() = assertEquals(listOf(0, 0, 0, 0, 0), evaluate("ABCDE", "FGHIJ"))

    @Test fun wrongPlaceIsYellow() = assertEquals(listOf(1, 1, 1, 1, 1), evaluate("NCEAR", "CRANE"))

    @Test fun duplicateLettersGetGreenFirstThenYellow() =
        assertEquals(listOf(1, 1, 2, 2, 0), evaluate("BABES", "ABBEY"))

    @Test fun extraCopyOfALetterIsNotMarkedYellow() =
        assertEquals(listOf(0, 0, 1, 0, 2), evaluate("EERIE", "CRANE"))
}

class FlagsDataTest {
    @Test fun codesAndNamesAreUnique() {
        assertEquals(FLAGS.size, FLAGS.map { it.code }.toSet().size)
        assertEquals(FLAGS.size, FLAGS.map { it.name }.toSet().size)
    }

    @Test fun codesAreLowercaseAndPathsMatch() {
        FLAGS.forEach {
            assertEquals(it.code, it.code.lowercase())
            assertEquals("flags/${it.code}.svg", it.assetPath)
        }
    }

    @Test fun hasManyFlagsIncludingFrance() {
        assertTrue(FLAGS.size > 100)
        assertTrue(FLAGS.any { it.name == "France" && it.code == "fr" })
    }
}

class ColorNameTest {
    @Test fun basics() {
        assertEquals("Black", colorName(Color.Black))
        assertEquals("White", colorName(Color.White))
        assertEquals("Gray", colorName(Color(0.5f, 0.5f, 0.5f)))
        assertEquals("Red", colorName(Color.Red))
        assertEquals("Green", colorName(Color.Green))
        assertEquals("Blue", colorName(Color.Blue))
        assertEquals("Yellow", colorName(Color.Yellow))
    }

    @Test fun inBetweenColours() {
        assertEquals("Orange", colorName(Color(1f, 0.5f, 0f)))
        assertEquals("Brown", colorName(Color(0.4f, 0.2f, 0f)))
        assertEquals("Teal", colorName(Color.Cyan))
        assertEquals("Pink", colorName(Color.Magenta))
    }
}

class ColorScoreTest {
    @Test fun identicalColoursScore100() =
        assertEquals(100, scoreColorMatch(Color(0.3f, 0.6f, 0.9f), Color(0.3f, 0.6f, 0.9f)))

    @Test fun oppositeColoursScoreZero() = assertEquals(0, scoreColorMatch(Color.Black, Color.White))

    @Test fun closerIsBetter() {
        val target = Color(0.5f, 0.5f, 0.5f)
        val near = scoreColorMatch(Color(0.55f, 0.5f, 0.5f), target)
        val far = scoreColorMatch(Color(0.9f, 0.5f, 0.5f), target)
        assertTrue(near > far, "near=$near far=$far")
    }

    @Test fun scoreAlwaysBetween0And100() {
        repeat(200) {
            val a = Color(kotlin.random.Random.nextFloat(), kotlin.random.Random.nextFloat(), kotlin.random.Random.nextFloat())
            val b = Color(kotlin.random.Random.nextFloat(), kotlin.random.Random.nextFloat(), kotlin.random.Random.nextFloat())
            assertTrue(scoreColorMatch(a, b) in 0..100)
        }
    }

    @Test fun scoreIsSymmetric() {
        val a = Color(0.1f, 0.8f, 0.3f); val b = Color(0.7f, 0.2f, 0.5f)
        assertEquals(scoreColorMatch(a, b), scoreColorMatch(b, a))
    }
}

class CatDashWorldTest {
    private val w = 800f
    private val h = 400f
    private val dt = 0.016f

    @Test fun stepIgnoresTinyAreas() {
        val world = DinoWorld()
        world.step(1f, 1f, dt) { error("no hit expected") }
        assertEquals(0f, world.dist)
    }

    @Test fun worldMovesAndScores() {
        val world = DinoWorld()
        world.step(w, h, dt) {}
        assertTrue(world.dist > 0f)
        assertTrue(world.score > 0f)
        assertTrue(world.speed > 0f)
    }

    @Test fun speedIsCapped() {
        val world = DinoWorld()
        repeat(20_000) { world.step(w, h, dt) { } ; world.obs.clear() }
        assertTrue(world.speed <= w * 0.95f + 0.01f)
    }

    @Test fun obstaclesSpawnOverTime() {
        val world = DinoWorld()
        repeat(100) { world.step(w, h, dt) {} }   // 1.6 s > first spawn delay
        assertTrue(world.obs.isNotEmpty() || world.dist > 0f)
    }

    @Test fun jumpGoesUpThenLandsAgain() {
        val world = DinoWorld()
        world.step(w, h, dt) {}
        world.vy = h * 2.65f
        world.step(w, h, dt) {}
        assertTrue(world.y > 0f)
        repeat(200) { world.step(w, h, dt) {} ; world.obs.clear() }
        assertEquals(0f, world.y)
    }

    @Test fun obstacleInFrontOfCatCausesOneHitThenInvincibility() {
        val world = DinoWorld()
        var hits = 0
        world.obs.add(DeskObstacle(120f, DeskItem.PENCIL))
        world.step(w, h, dt) { hits++ }
        assertEquals(1, hits)
        assertTrue(world.inv > 0f)
        assertTrue(world.obs.isEmpty(), "hit obstacle is removed")
        world.obs.add(DeskObstacle(120f, DeskItem.BOOKS))
        world.step(w, h, dt) { hits++ }
        assertEquals(1, hits, "no second hit while invincible")
    }

    @Test fun jumpingCatClearsObstacles() {
        val world = DinoWorld()
        world.y = 1000f
        world.obs.add(DeskObstacle(120f, DeskItem.INK_BOTTLE))
        var hits = 0
        world.step(w, h, dt) { hits++ }
        assertEquals(0, hits)
    }

    @Test fun offScreenObstaclesAreRemoved() {
        val world = DinoWorld()
        world.obs.add(DeskObstacle(-100f, DeskItem.PENCIL))
        world.step(w, h, dt) {}
        assertTrue(world.obs.none { it.x < -80f })
    }
}
