package cz.jirnec.imaginetosleep.data

import android.content.Context
import kotlin.random.Random

/**
 * Random draw without repetition: a word comes back only after all the others have been read.
 * When the deck runs out it starts again in a new order, but the most recent words wait a little longer.
 */
class WordDeck(used: List<String>, private val random: Random = Random.Default) {
    private val _used = LinkedHashSet(used)
    val used: List<String> get() = _used.toList()

    fun draw(words: Set<String>): String? {
        if (words.isEmpty()) return null
        var free = words.filter { it !in _used }
        if (free.isEmpty()) {
            val recent = _used.filter { it in words }.takeLast(minOf(300, words.size / 4))
            _used.clear()
            _used.addAll(recent)
            free = words.filter { it !in _used }
        }
        return free.random(random).also { _used.add(it) }
    }
}

class WordRepository(private val context: Context, private val prefs: Prefs) {
    private val cache = HashMap<String, List<String>>()

    private fun builtIn(lang: String) = cache.getOrPut(lang) {
        context.assets.open("words_$lang.txt").bufferedReader().useLines { lines ->
            lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
        }
    }

    fun active(lang: String): Set<String> {
        val s = prefs.current
        return (builtIn(lang) + s.custom[lang].orEmpty()).toSet() - s.excluded[lang].orEmpty()
    }

    fun next(lang: String): String? {
        val deck = WordDeck(prefs.loadUsed(lang))
        return deck.draw(active(lang))?.also { prefs.saveUsed(lang, deck.used) }
    }
}
