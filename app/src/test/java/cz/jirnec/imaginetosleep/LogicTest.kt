package cz.jirnec.imaginetosleep

import cz.jirnec.imaginetosleep.data.LANGUAGES
import cz.jirnec.imaginetosleep.data.WordDeck
import cz.jirnec.imaginetosleep.data.WordSets
import java.nio.charset.Charset
import cz.jirnec.imaginetosleep.sleep.NOISE_RATE
import cz.jirnec.imaginetosleep.sleep.fadeProgress
import cz.jirnec.imaginetosleep.sleep.generateNoise
import cz.jirnec.imaginetosleep.sleep.loopable
import cz.jirnec.imaginetosleep.sleep.loudness
import cz.jirnec.imaginetosleep.sleep.speechFade
import cz.jirnec.imaginetosleep.ui.formatClock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class LogicTest {
    private val words = (1..2000).map { "w$it" }.toSet()

    @Test fun deckRepeatsNothingUntilExhaustedAndThenReorders() {
        val deck = WordDeck(emptyList(), Random(1))
        val first = List(2000) { deck.draw(words)!! }
        assertEquals(2000, first.toSet().size)
        val second = List(1700) { deck.draw(words)!! }
        assertNotEquals(first.take(1700), second)
        assertEquals(1700, second.toSet().size)
        assertTrue("nedávná slova se nevrátí hned", second.take(1000).none { it in first.takeLast(300) })
    }

    @Test fun deckSurvivesRestartAndChangesOfTheList() {
        val deck = WordDeck(emptyList(), Random(1))
        val before = List(100) { deck.draw(words)!! }
        val restarted = WordDeck(deck.used, Random(2))
        val small = (before + "nové").toSet()
        assertEquals("nové", restarted.draw(small))
        assertEquals("a", WordDeck(listOf("a")).draw(setOf("a")))
        assertNull(WordDeck(emptyList()).draw(emptySet()))
    }

    @Test fun fade() {
        val min = 60_000L
        assertEquals(1f, fadeProgress(5 * min, 20 * min), 0f)
        assertEquals(0.5f, fadeProgress(150_000, 60 * min), 0.001f)
        assertEquals(1f, fadeProgress(1 * min, 4 * min), 0f)
        assertEquals(0.3f, speechFade(0, 20 * min), 0.001f)
    }

    @Test fun noiseIsEquallyLoudAndHasNoClickAtTheSeam() {
        val white = generateNoise(brown = false, seconds = 3, random = Random(3))
        val brown = generateNoise(brown = true, seconds = 3, random = Random(3))
        listOf(white, brown).forEach {
            assertEquals(3 * NOISE_RATE, it.samples.size)
            val rms = sqrt(it.samples.sumOf { v -> v.toDouble() * v } / it.samples.size) / Short.MAX_VALUE
            assertEquals(0.12, rms, 0.005)
        }
        val n = brown.samples
        val biggestStep = (1 until n.size).maxOf { abs(n[it] - n[it - 1]) }
        assertTrue(abs(n.first() - n.last()) <= biggestStep * 2)
    }

    @Test fun loopOfStereoRecordingKeepsChannelsApart() {
        val rate = 1000
        val raw = FloatArray(5 * rate * 2) { if (it % 2 == 0) 0.2f else -0.1f }
        val loop = loopable(raw, 2, rate)
        assertEquals(4 * rate * 2, loop.samples.size)
        assertTrue(loop.samples.filterIndexed { i, v -> (i % 2 == 0) != (v > 0) }.isEmpty())
    }

    @Test fun loudnessScaleIsGentle() {
        assertEquals(0f, loudness(0f), 0f)
        assertEquals(1f, loudness(1f), 0f)
        assertTrue(loudness(0.5f) < 0.2f)
    }

    @Test fun wordLists() {
        LANGUAGES.forEach { lang ->
            val list = File("src/main/assets/words_$lang.txt").readLines().filter { it.isNotBlank() }
            assertTrue(lang, list.size > 2000)
            assertEquals(lang, list.size, list.toSet().size)
            // German nouns start with a capital letter, the other languages use lowercase only.
            // A hyphen is allowed inside a word (U-Bahn, arc-en-ciel), in Ukrainian also an apostrophe (м'ясо).
            val (first, inner) = if (lang == "de") "\\p{Lu}" to "\\p{L}" else "\\p{Ll}" to "\\p{Ll}"
            val extra = if (lang == "uk") "'" else ""
            val word = Regex("$first([$inner$extra-]*\\p{Ll})?")
            list.filterNot { it.matches(word) }.let { assertTrue("$lang: $it", it.isEmpty()) }
        }
    }

    @Test fun importSeparatesByCommaSemicolonAndLineButKeepsPhrases() {
        val text = "kočka, chalupa u lesa;\r\n\r\n  modré   moře ,\n\"Rex\";;\npes"
        assertEquals(listOf("kočka", "chalupa u lesa", "modré moře", "Rex", "pes"), WordSets.parse(text.toByteArray()))
    }

    @Test fun importReadsCommonEncodings() {
        val text = "žluťoučký kůň, příšerně"
        val expected = listOf("žluťoučký kůň", "příšerně")
        assertEquals(expected, WordSets.parse(text.toByteArray(Charsets.UTF_8)))
        assertEquals(expected, WordSets.parse(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + text.toByteArray()))
        assertEquals(expected, WordSets.parse(text.toByteArray(Charset.forName("windows-1250"))))
        assertEquals(expected, WordSets.parse(byteArrayOf(0xFF.toByte(), 0xFE.toByte()) + text.toByteArray(Charsets.UTF_16LE)))
        assertEquals(listOf("кіт", "м’яч"), WordSets.parse("кіт\nм’яч".toByteArray()))
    }

    @Test fun mergeSkipsDuplicatesAndInvalidItems() {
        val (words, result) = WordSets.merge(listOf("Kočka"), listOf("kočka", "pes", "Pes", " ", "x".repeat(61), "les"))
        assertEquals(listOf("Kočka", "pes", "les"), words)
        assertEquals(2, result.added)
        assertEquals(4, result.skipped)
    }

    @Test fun clock() {
        assertEquals("20:00", formatClock(1_200_000))
        assertEquals("1:05:09", formatClock(3_909_000))
        assertEquals("0:01", formatClock(1))
    }
}
