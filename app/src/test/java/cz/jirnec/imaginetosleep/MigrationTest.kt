package cz.jirnec.imaginetosleep

import android.content.Context
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    /** Own words of version 1.3 (mixed into each language) become one word set per language. */
    @Test fun ownWordsOfOldVersionBecomeWordSets() {
        val app = RuntimeEnvironment.getApplication() as App
        val sp = app.getSharedPreferences("settings", Context.MODE_PRIVATE)
        sp.edit().putStringSet("custom_cs", setOf("pes", "chalupa u lesa")).putStringSet("custom_de", setOf("Hund"))
            .putStringSet("custom_en", emptySet()).commit()

        val sets = app.wordSets.sets.value.sortedBy { it.name }
        assertEquals(listOf("Eigene Wörter", "Vlastní slova"), sets.map { it.name })
        assertEquals(listOf("chalupa u lesa", "pes"), sets[1].words)
        assertNull(sp.getStringSet("custom_cs", null))
        // The default words stay active, as they were.
        assertNull(app.prefs.current.wordSet)
    }
}
