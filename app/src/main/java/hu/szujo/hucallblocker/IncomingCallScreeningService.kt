package hu.szujo.hucallblocker

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.telecom.Call
import android.telecom.CallScreeningService
import android.util.Log
import java.util.concurrent.RejectedExecutionException
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

class IncomingCallScreeningService : CallScreeningService() {
    private val main = Handler(Looper.getMainLooper())

    companion object {
        // Nincs várakozó hívásokból álló sor; túlterheléskor biztonságosan átengedünk.
        private val workers = ThreadPoolExecutor(0, 2, 30L, TimeUnit.SECONDS,
            SynchronousQueue<Runnable>())
    }

    override fun onScreenCall(callDetails: Call.Details) {
        if (callDetails.callDirection != Call.Details.DIRECTION_INCOMING) return
        val number = callDetails.handle?.takeIf { it.scheme == "tel" }?.schemeSpecificPart
        val deadline = ScreeningDeadline(SystemClock.elapsedRealtime())
        val allowed = ScreeningEvaluator.Result(CallRules.Decision(false), null)

        fun finish(result: ScreeningEvaluator.Result) {
            val decision = deadline.finish(SystemClock.elapsedRealtime(), result.decision) ?: return
            val responded = runCatching {
                respondToCall(callDetails, CallResponse.Builder()
                    .setDisallowCall(decision.block)
                    .setRejectCall(decision.block)
                    .setSkipCallLog(false)
                    .setSkipNotification(decision.block)
                    .build())
            }.onFailure { Log.w("HUCallScreening", "A rendszerhívás válasza sikertelen.") }.isSuccess
            if (responded && decision.block) {
                runCatching {
                    BlockedCallStore.add(this, number ?: "ismeretlen", result.region,
                        decision.reason?.label ?: "Külföldi szám")
                }.onFailure { Log.w("HUCallScreening", "A tiltási napló mentése sikertelen.") }
            }
            if (responded && !decision.block) {
                runCatching { BlockedCallStore.recordAllowed(this) }
                    .onFailure { Log.w("HUCallScreening", "A hívásszámláló mentése sikertelen.") }
            }
            runCatching { ProtectionNotification.sync(this) }
        }

        val timeout = Runnable { finish(allowed) }
        main.postDelayed(timeout, ScreeningDeadline.BUDGET_MS)
        try {
            workers.execute {
                val result = runCatching { ScreeningEvaluator.evaluate(applicationContext, number) }
                    .getOrElse {
                        Log.w("HUCallScreening", "A szűrés sikertelen; a hívás átengedve.")
                        allowed
                    }
                main.post {
                    main.removeCallbacks(timeout)
                    finish(result)
                }
            }
        } catch (_: RejectedExecutionException) {
            main.removeCallbacks(timeout)
            finish(allowed)
        }
    }
}
