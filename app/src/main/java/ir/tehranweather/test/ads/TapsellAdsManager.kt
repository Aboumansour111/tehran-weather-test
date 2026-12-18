package ir.tehranweather.test.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.ViewGroup
import ir.tapsell.plus.AdRequestCallback
import ir.tapsell.plus.AdShowListener
import ir.tapsell.plus.TapsellPlus
import ir.tapsell.plus.TapsellPlusBannerType
import ir.tapsell.plus.TapsellPlusInitListener
import ir.tapsell.plus.model.AdNetworkError
import ir.tapsell.plus.model.AdNetworks
import ir.tapsell.plus.model.TapsellPlusAdModel
import ir.tapsell.plus.model.TapsellPlusErrorModel
import java.lang.ref.WeakReference

/**
 * Tapsell Plus, standard 320x50 banner only (no interstitials, no rewarded). Every SDK call is guarded:
 * any failure, no-fill or crash inside the SDK reports false so the slot stays collapsed. Nothing here blocks the UI.
 */
internal enum class Init { NONE, STARTED, READY, FAILED }

/** 0.14.0: init rules (unit-tested in AdsInitPolicyTest). */
internal object TapsellInitPolicy {
    const val RETRY_AFTER_MS = 60_000L

    /** Either callback lets banner requests go ahead: a failure is per mediated network, not the whole SDK. */
    fun afterCallback(success: Boolean): Init = Init.READY

    /** An init that threw is tried again with the next banner, at most once a minute. */
    fun mayRetry(failedAtMillis: Long, nowMillis: Long): Boolean = nowMillis - failedAtMillis >= RETRY_AFTER_MS
}

class TapsellAdsManager(private val appKey: String, private val bannerZone: String) : AdsManager {

    private val main = Handler(Looper.getMainLooper())
    private var init = Init.NONE
    private val pending = mutableListOf<() -> Unit>()
    private val shown = HashMap<AdPlacement, Shown>()

    private class Shown(val activity: WeakReference<Activity>, val container: WeakReference<ViewGroup>, var responseId: String? = null)

    private var failedAt = 0L

    override fun initialize(activity: Activity) {
        if (init == Init.STARTED || init == Init.READY) return
        // 0.14.0: an init that threw (e.g. no network at start) is tried again, at most once a minute.
        if (init == Init.FAILED && !TapsellInitPolicy.mayRetry(failedAt, System.currentTimeMillis())) return
        init = Init.STARTED
        AdsDiag.log("init start")
        val app = activity.applicationContext
        // Posted so the SDK starts after the first frame instead of inside onCreate.
        main.post {
            guard("init") {
                TapsellPlus.initialize(app, appKey, object : TapsellPlusInitListener {
                    override fun onInitializeSuccess(adNetworks: AdNetworks) = onMain {
                        // as in Tapsell's own sample: consent is given right after a successful init
                        AdsDiag.log("init ok: ${adNetworks.name}")
                        guard("consent") { TapsellPlus.setGDPRConsent(app, true) }
                        init = TapsellInitPolicy.afterCallback(success = true); drain()
                    }
                    // 0.14.0: this is reported per mediated ad network (Tapsell's sample only logs it). It used to mark
                    // the whole SDK failed, so one unreachable network (or a failure after the success) stopped every banner.
                    override fun onInitializeFailed(adNetworks: AdNetworks, error: AdNetworkError) = onMain {
                        Log.w(TAG, "init failed for ${adNetworks.name}: ${error.errorMessage}")
                        AdsDiag.log("init failed: ${adNetworks.name}: ${error.errorMessage}")
                        init = TapsellInitPolicy.afterCallback(success = false); drain()
                    }
                })
            } ?: run { AdsDiag.log("init threw"); init = Init.FAILED; failedAt = System.currentTimeMillis(); drain() }
        }
    }

    override fun showBanner(placement: AdPlacement, container: ViewGroup, onResult: (Boolean) -> Unit) {
        val activity = container.context.findActivity()
        if (activity == null) { AdsDiag.log("no activity for ${placement.name}"); onResult(false); return }
        shown[placement]?.container?.get()?.let { destroyBanner(placement, it) }
        val entry = Shown(WeakReference(activity), WeakReference(container))
        shown[placement] = entry
        if (init == Init.NONE || init == Init.FAILED) initialize(activity)
        val request = { request(placement, entry, onResult) }
        if (init == Init.READY || init == Init.FAILED) request() else pending += request
    }

    private fun request(placement: AdPlacement, entry: Shown, onResult: (Boolean) -> Unit) {
        val activity = entry.activity.get()
        if (init != Init.READY || activity == null || activity.isFinishing || activity.isDestroyed || shown[placement] !== entry) {
            AdsDiag.log("skip ${placement.name}: init=$init"); onResult(false); return
        }
        AdsDiag.log("request ${placement.name}")
        guard("request") {
            TapsellPlus.requestStandardBannerAd(activity, bannerZone, TapsellPlusBannerType.BANNER_320x50, object : AdRequestCallback() {
                override fun response(model: TapsellPlusAdModel) = onMain {
                    val id = model.responseId
                    val a = entry.activity.get()
                    val c = entry.container.get()
                    if (id == null || a == null || c == null || a.isFinishing || a.isDestroyed || shown[placement] !== entry) {
                        onResult(false); return@onMain
                    }
                    entry.responseId = id
                    AdsDiag.log("filled ${placement.name}")
                    // 0.14.0: open the slot first (it is 0 dp tall while empty) and show once the container has its
                    // 50 dp height, so the banner is never laid out into a zero-height view.
                    onResult(true)
                    whenSized(c) {
                        val a2 = entry.activity.get()
                        if (a2 == null || a2.isFinishing || a2.isDestroyed || shown[placement] !== entry) return@whenSized
                        guard("show") {
                            TapsellPlus.showStandardBannerAd(a2, id, c, object : AdShowListener() {
                                override fun onError(error: TapsellPlusErrorModel) = onMain {
                                    Log.i(TAG, "banner show error: ${error.errorMessage}"); AdsDiag.log("show error: ${error.errorMessage}"); onResult(false)
                                }
                            })
                        } ?: onResult(false)
                    }
                }

                override fun error(message: String) = onMain { Log.i(TAG, "no banner: $message"); AdsDiag.log("no banner ${placement.name}: $message"); onResult(false) }
            })
        } ?: onResult(false)
    }

    override fun destroyBanner(placement: AdPlacement, container: ViewGroup) {
        val entry = shown[placement] ?: return
        if (entry.container.get() !== container) return
        shown.remove(placement)
        val id = entry.responseId ?: return
        val a = entry.activity.get() ?: return
        val c = entry.container.get() ?: return
        guard("destroy") { TapsellPlus.destroyStandardBanner(a, id, c) }
    }

    /** Runs [block] once [v] has a height (or after [SIZE_WAIT_MS] at the latest). */
    private fun whenSized(v: ViewGroup, block: () -> Unit) {
        if (v.height > 0) { block(); return }
        var done = false
        val fire = { if (!done) { done = true; block() } }
        val listener = object : android.view.View.OnLayoutChangeListener {
            override fun onLayoutChange(view: android.view.View, left: Int, top: Int, right: Int, bottom: Int, oldLeft: Int, oldTop: Int, oldRight: Int, oldBottom: Int) {
                if (bottom - top > 0) { view.removeOnLayoutChangeListener(this); fire() }
            }
        }
        v.addOnLayoutChangeListener(listener)
        main.postDelayed({ v.removeOnLayoutChangeListener(listener); fire() }, SIZE_WAIT_MS)
    }

    private fun drain() {
        val list = pending.toList(); pending.clear()
        list.forEach { it() }
    }

    private fun onMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) block() else main.post(block)
    }

    private inline fun guard(what: String, block: () -> Unit): Unit? = try {
        block()
    } catch (e: Exception) {
        Log.w(TAG, "tapsell $what failed", e); AdsDiag.log("$what threw: ${e.javaClass.simpleName} ${e.message}"); null
    } catch (e: LinkageError) {
        Log.w(TAG, "tapsell $what failed", e); null
    }

    private companion object { const val TAG = "OrsiAds"; const val SIZE_WAIT_MS = 1_000L }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
