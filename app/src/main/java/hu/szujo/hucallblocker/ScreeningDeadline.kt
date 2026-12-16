package hu.szujo.hucallblocker

/** A főszálon pontosan egyszer engedélyezi a válasz elküldését. */
internal class ScreeningDeadline(private val startedAt: Long) {
    companion object { const val BUDGET_MS = 3500L }
    private var answered = false

    fun finish(now: Long, decision: CallRules.Decision): CallRules.Decision? {
        if (answered) return null
        answered = true
        return if (now - startedAt >= BUDGET_MS) CallRules.Decision(false) else decision
    }
}
