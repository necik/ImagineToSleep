package cz.jirnec.imaginetosleep.data

import android.util.AtomicFile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.util.Locale

/** A word set made by the user. It is the same for all languages. */
data class WordSet(val id: String, val name: String, val words: List<String>)

data class AddResult(val added: Int, val skipped: Int)

/** The user's word sets, stored as JSON in the app's files. */
class WordSets(file: File) {
    private val file = AtomicFile(file)
    private val _sets = MutableStateFlow(load())
    val sets: StateFlow<List<WordSet>> = _sets

    operator fun get(id: String?) = id?.let { i -> _sets.value.firstOrNull { it.id == i } }

    private fun load(): List<WordSet> = runCatching {
        val json = JSONArray(String(file.readFully(), Charsets.UTF_8))
        List(json.length()) { i ->
            val o = json.getJSONObject(i)
            val words = o.getJSONArray("words")
            WordSet(o.getString("id"), o.getString("name"), List(words.length()) { words.getString(it) })
        }
    }.getOrDefault(emptyList())

    private fun save(sets: List<WordSet>) {
        _sets.value = sets
        val json = JSONArray(sets.map { s ->
            JSONObject().put("id", s.id).put("name", s.name).put("words", JSONArray(s.words))
        })
        val out = file.startWrite()
        try {
            out.write(json.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(out)
        } catch (e: Exception) {
            file.failWrite(out)
        }
    }

    private fun change(id: String, block: (WordSet) -> WordSet) =
        save(_sets.value.map { if (it.id == id) block(it) else it })

    fun create(name: String, words: List<String> = emptyList()): WordSet {
        val id = generateSequence(System.currentTimeMillis()) { it + 1 }
            .map { it.toString(36) }.first { get(it) == null }
        val set = WordSet(id, name.trim(), merge(emptyList(), words).first)
        save(_sets.value + set)
        return set
    }

    fun rename(id: String, name: String) = change(id) { it.copy(name = name.trim()) }

    fun delete(id: String) = save(_sets.value.filter { it.id != id })

    fun add(id: String, words: List<String>): AddResult {
        val set = get(id) ?: return AddResult(0, words.size)
        val (merged, result) = merge(set.words, words)
        change(id) { it.copy(words = merged) }
        return result
    }

    fun remove(id: String, word: String) = change(id) { s -> s.copy(words = s.words - word) }

    companion object {
        /** The longest accepted expression; longer ones are most likely not words (e.g. a wrong file). */
        const val MAX_LENGTH = 60

        /** Adds new words to a list; duplicates (ignoring case) and invalid items are skipped. */
        fun merge(old: List<String>, new: List<String>): Pair<List<String>, AddResult> {
            val seen = old.mapTo(HashSet()) { it.lowercase(Locale.ROOT) }
            val result = old.toMutableList()
            var skipped = 0
            new.forEach { raw ->
                val word = clean(raw)
                if (word.isEmpty() || word.length > MAX_LENGTH || !seen.add(word.lowercase(Locale.ROOT))) skipped++
                else result += word
            }
            return result to AddResult(result.size - old.size, skipped)
        }

        fun clean(word: String) = word.trim().trim('"').trim().replace(Regex("\\s+"), " ")

        /** Expressions of a text file: separated by commas, semicolons or new lines, never by spaces. */
        fun parse(bytes: ByteArray): List<String> =
            decode(bytes).split(',', ';', '\n', '\r').map(::clean).filter { it.isNotEmpty() }

        /** UTF-8 (with or without BOM), UTF-16 with BOM, or Windows-1250 from older editors. */
        fun decode(bytes: ByteArray): String {
            fun has(vararg bom: Int) = bytes.size >= bom.size && bom.indices.all { bytes[it] == bom[it].toByte() }
            return when {
                has(0xEF, 0xBB, 0xBF) -> String(bytes, 3, bytes.size - 3, Charsets.UTF_8)
                has(0xFF, 0xFE) || has(0xFE, 0xFF) -> String(bytes, Charsets.UTF_16)
                else -> try {
                    Charsets.UTF_8.newDecoder()
                        .onMalformedInput(CodingErrorAction.REPORT)
                        .onUnmappableCharacter(CodingErrorAction.REPORT)
                        .decode(ByteBuffer.wrap(bytes)).toString()
                } catch (e: CharacterCodingException) {
                    String(bytes, Charset.forName("windows-1250"))
                }
            }
        }

        fun export(set: WordSet): ByteArray = set.words.joinToString("\n", postfix = "\n").toByteArray(Charsets.UTF_8)
    }
}
