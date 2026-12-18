package cz.jirnec.imaginetosleep.sleep

private const val FADE_MS = 5 * 60_000L
private const val SPEECH_FLOOR = 0.3f

/** 1 → 0 at the end of a session: the last 5 minutes, or the last quarter of shorter sessions. */
fun fadeProgress(remainingMs: Long, totalMs: Long): Float {
    val window = minOf(FADE_MS, totalMs / 4)
    return if (window <= 0) 1f else (remainingMs.toFloat() / window).coerceIn(0f, 1f)
}

/** Words fade only to 30 % so they stay intelligible. */
fun speechFade(remainingMs: Long, totalMs: Long) =
    SPEECH_FLOOR + (1 - SPEECH_FLOOR) * fadeProgress(remainingMs, totalMs)
