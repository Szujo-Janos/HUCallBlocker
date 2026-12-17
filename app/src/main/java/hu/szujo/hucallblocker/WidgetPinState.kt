package hu.szujo.hucallblocker

internal enum class PinState {
    UNSUPPORTED, REJECTED, NOT_FOREGROUND, ERROR, SENT, CONFIRMED, REGISTERED, NO_REPLY, NOT_FOUND
}

/** Two samples must contain the same new id. A transient launcher preview isn't a placement. */
internal fun stableNewBinding(before: IntArray?, first: IntArray?, second: IntArray?): Boolean =
    before != null && first != null && second != null &&
        first.any { it > 0 && it !in before && it in second }

internal fun pinState(callback: Boolean, stable: Boolean, elapsedMs: Long): PinState = when {
    callback && stable -> PinState.CONFIRMED
    elapsedMs < 8_000L -> PinState.SENT
    stable -> PinState.REGISTERED
    callback -> PinState.NOT_FOUND
    else -> PinState.NO_REPLY
}

internal fun preferSimpleWidgets(api: Int, manufacturer: String): Boolean =
    api <= 30 || manufacturer.equals("HUAWEI", ignoreCase = true)
