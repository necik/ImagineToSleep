package cz.jirnec.imaginetosleep.sleep

private const val FADE_MS = 5 * 60_000L
private const val SPEECH_FLOOR = 0.3f

/** 1 → 0 v závěru běhu: posledních 5 minut, u kratších běhů poslední čtvrtina. */
fun fadeProgress(remainingMs: Long, totalMs: Long): Float {
    val window = minOf(FADE_MS, totalMs / 4)
    return if (window <= 0) 1f else (remainingMs.toFloat() / window).coerceIn(0f, 1f)
}

/** Slova slábnou jen na 30 %, aby zůstala srozumitelná. */
fun speechFade(remainingMs: Long, totalMs: Long) =
    SPEECH_FLOOR + (1 - SPEECH_FLOOR) * fadeProgress(remainingMs, totalMs)
