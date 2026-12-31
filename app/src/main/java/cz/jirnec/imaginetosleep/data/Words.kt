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

class WordRepository(private val context: Context, private val prefs: Prefs, private val sets: WordSets) {
    private val cache = HashMap<String, List<String>>()

    private fun builtIn(lang: String) = cache.getOrPut(lang) {
        context.assets.open("words_$lang.txt").bufferedReader().useLines { lines ->
            lines.map { it.trim() }.filter { it.isNotEmpty() }.toList()
        }
    }

    /** The default set: words shipped with the app for the language, without the removed ones. */
    fun defaultWords(lang: String): Set<String> = builtIn(lang).toSet() - prefs.current.excluded[lang].orEmpty()

    /** The active user set, or null when the default words are used (also when the set no longer exists). */
    fun activeSet(): WordSet? = sets[prefs.current.wordSet]

    fun active(lang: String): Set<String> = activeSet()?.words?.toSet() ?: defaultWords(lang)

    fun next(lang: String): String? {
        val key = activeSet()?.let { deckKey(it.id) } ?: lang
        val deck = WordDeck(prefs.loadUsed(key))
        return deck.draw(active(lang))?.also { prefs.saveUsed(key, deck.used) }
    }

    companion object {
        fun deckKey(setId: String) = "set_$setId"
    }
}
