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
class TapsellAdsManager(private val appKey: String, private val bannerZone: String) : AdsManager {
    private enum class Init { NONE, STARTED, READY, FAILED }

    private val main = Handler(Looper.getMainLooper())
    private var init = Init.NONE
    private val pending = mutableListOf<() -> Unit>()
    private val shown = HashMap<AdPlacement, Shown>()

    private class Shown(val activity: WeakReference<Activity>, val container: WeakReference<ViewGroup>, var responseId: String? = null)

    override fun initialize(activity: Activity) {
        if (init != Init.NONE) return
        init = Init.STARTED
        val app = activity.applicationContext
        // Posted so the SDK starts after the first frame instead of inside onCreate.
        main.post {
            guard("init") {
                TapsellPlus.initialize(app, appKey, object : TapsellPlusInitListener {
                    override fun onInitializeSuccess(adNetworks: AdNetworks) = onMain { init = Init.READY; drain() }
                    override fun onInitializeFailed(adNetworks: AdNetworks, error: AdNetworkError) = onMain {
                        Log.w(TAG, "init failed: ${error.errorMessage}")
                        init = Init.FAILED; drain()
                    }
                })
            } ?: run { init = Init.FAILED; drain() }
        }
    }

    override fun showBanner(placement: AdPlacement, container: ViewGroup, onResult: (Boolean) -> Unit) {
        val activity = container.context.findActivity()
        if (activity == null) { onResult(false); return }
        shown[placement]?.container?.get()?.let { destroyBanner(placement, it) }
        val entry = Shown(WeakReference(activity), WeakReference(container))
        shown[placement] = entry
        if (init == Init.NONE) initialize(activity)
        val request = { request(placement, entry, onResult) }
        if (init == Init.READY || init == Init.FAILED) request() else pending += request
    }

    private fun request(placement: AdPlacement, entry: Shown, onResult: (Boolean) -> Unit) {
        val activity = entry.activity.get()
        if (init != Init.READY || activity == null || activity.isFinishing || activity.isDestroyed || shown[placement] !== entry) {
            onResult(false); return
        }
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
                    guard("show") {
                        TapsellPlus.showStandardBannerAd(a, id, c, object : AdShowListener() {
                            override fun onError(error: TapsellPlusErrorModel) = onMain {
                                Log.i(TAG, "banner show error: ${error.errorMessage}"); onResult(false)
                            }
                        })
                        onResult(true)
                    } ?: onResult(false)
                }

                override fun error(message: String) = onMain { Log.i(TAG, "no banner: $message"); onResult(false) }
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
        Log.w(TAG, "tapsell $what failed", e); null
    } catch (e: LinkageError) {
        Log.w(TAG, "tapsell $what failed", e); null
    }

    private companion object { const val TAG = "OrsiAds" }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
