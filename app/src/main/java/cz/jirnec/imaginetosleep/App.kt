package cz.jirnec.imaginetosleep

import android.app.Application
import android.content.Context
import android.content.res.Configuration
import cz.jirnec.imaginetosleep.data.Prefs
import cz.jirnec.imaginetosleep.data.StatsDb
import cz.jirnec.imaginetosleep.data.WordRepository
import java.util.Locale

class App : Application() {
    val prefs by lazy { Prefs(this) }
    val words by lazy { WordRepository(this, prefs) }
    val stats by lazy { StatsDb.create(this).dao() }
}

val Context.app: App get() = applicationContext as App

/** A context whose texts are in the language chosen in the app, not the phone language. */
fun Context.localized(lang: String): Context {
    val config = Configuration(resources.configuration)
    config.setLocale(Locale.forLanguageTag(lang))
    return createConfigurationContext(config)
}
