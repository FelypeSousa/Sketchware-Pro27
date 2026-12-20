package com.tomclaw.appsend.screen.forge

import android.os.Bundle
import com.tomclaw.appsend.screen.store.AppConverter
import com.tomclaw.appsend.screen.store.StoreInteractor
import com.tomclaw.appsend.screen.store.adapter.app.AppItem
import com.tomclaw.appsend.util.SchedulersFactory
import com.tomclaw.appsend.util.getParcelableArrayListCompat
import io.reactivex.rxjava3.disposables.CompositeDisposable
import io.reactivex.rxjava3.kotlin.plusAssign

interface ForgePresenter {

    fun attachView(view: ForgeView)

    fun detachView()

    fun attachRouter(router: ForgeRouter)

    fun detachRouter()

    fun saveState(): Bundle

    fun invalidateApps()

    fun scrollToTop()

    interface ForgeRouter {

        fun openDownload(url: String)

        fun openAppScreen(appId: String, title: String)

    }

}

class ForgePresenterImpl(
    private val storeInteractor: StoreInteractor,
    private val appConverter: AppConverter,
    private val releaseProvider: ForgeReleaseProvider,
    private val schedulers: SchedulersFactory,
    state: Bundle?
) : ForgePresenter {

    private var view: ForgeView? = null
    private var router: ForgePresenter.ForgeRouter? = null

    // Real Sketchware Forge release data (GitHub API). Starts as the
    // cached release; null means the embedded fallback (v7.0.1
    // strings + SKETCHWARE_FORGE_APK_URL) until a fetch succeeds.
    private var releaseInfo: ForgeReleaseInfo? = releaseProvider.cached()
    private var releaseLoadStarted: Boolean = false
    private var lastReleaseAttemptAt: Long = 0L

    // "Made with Sketchware Forge" apps, same source as the store
    // home section. Null while loading; an empty list is the honest
    // empty state, never filled with invented apps.
    private var forgeApps: List<AppItem>? =
        state?.getParcelableArrayListCompat(KEY_FORGE_APPS, AppItem::class.java)
    private var forgeLoadStarted: Boolean = false

    private val subscriptions = CompositeDisposable()

    override fun attachView(view: ForgeView) {
        this.view = view
        subscriptions += view.downloadClicks().subscribe {
            router?.openDownload(releaseInfo?.downloadUrl ?: SKETCHWARE_FORGE_APK_URL)
        }
        view.showReleaseInfo(releaseInfo)
        loadRelease(force = false)
        bindForgeApps()
        loadForgeAppsOnce()
    }

    override fun detachView() {
        this.view = null
    }

    override fun attachRouter(router: ForgePresenter.ForgeRouter) {
        this.router = router
    }

    override fun detachRouter() {
        this.router = null
    }

    override fun saveState(): Bundle = Bundle().apply {
        putParcelableArrayList(KEY_FORGE_APPS, forgeApps?.let { ArrayList(it) })
    }

    override fun invalidateApps() {
        if (forgeApps == null) forgeLoadStarted = false
        loadForgeAppsOnce()
        // Reselecting the tab is the manual refresh for the release.
        loadRelease(force = true)
    }

    private fun loadRelease(force: Boolean) {
        if (releaseLoadStarted) return
        // Unauthenticated GitHub API allows 60 requests/hour per IP;
        // the cached release is fresh enough for half an hour.
        val now = System.currentTimeMillis()
        if (!force && releaseInfo != null &&
            now - releaseProvider.lastFetchAt() < RELEASE_FRESH_MS
        ) return
        // Even a forced refresh keeps a floor, so repeated tab
        // reselection cannot burn the GitHub rate limit.
        if (now - lastReleaseAttemptAt < RELEASE_RETRY_FLOOR_MS) return
        lastReleaseAttemptAt = now
        releaseLoadStarted = true
        subscriptions += releaseProvider.fetch()
            .subscribeOn(schedulers.io())
            .observeOn(schedulers.mainThread())
            .subscribe(
                { info ->
                    releaseLoadStarted = false
                    releaseInfo = info
                    view?.showReleaseInfo(releaseInfo)
                },
                {
                    // Offline or API failure: cached/embedded data
                    // stays on screen, nothing breaks. The provider
                    // already logged/recorded it as appropriate.
                    releaseLoadStarted = false
                }
            )
    }

    override fun scrollToTop() {
        view?.scrollToTop()
    }

    fun onForgeAppClick(appId: String, title: String) {
        router?.openAppScreen(appId, title)
    }

    private fun bindForgeApps() {
        view?.showForgeApps(forgeApps.orEmpty(), loaded = forgeApps != null) { app ->
            onForgeAppClick(app.appId, app.title)
        }
    }

    private fun loadForgeAppsOnce() {
        if (forgeApps != null || forgeLoadStarted) return
        forgeLoadStarted = true
        subscriptions += storeInteractor.loadForgeApps()
            .observeOn(schedulers.mainThread())
            .subscribe(
                { entities ->
                    forgeApps = entities.map { appConverter.convert(it) }.take(8)
                    ensureCardImages(forgeApps.orEmpty())
                    bindForgeApps()
                },
                {
                    // Network failure is NOT an empty section: stay
                    // unloaded so re-entering/refreshing retries.
                    forgeLoadStarted = false
                    forgeApps = null
                    bindForgeApps()
                }
            )
    }

    private fun ensureCardImages(apps: List<AppItem>) {
        apps.filter { it.cardImage == null }.forEach { app ->
            app.cardImage = "" // in-flight marker, avoids duplicate fetches
            subscriptions += storeInteractor.loadCardImage(app.appId)
                .observeOn(schedulers.mainThread())
                .subscribe({ url ->
                    if (url.isNotBlank() && app.cardImage != url) {
                        app.cardImage = url
                        bindForgeApps()
                    }
                }, { })
        }
    }

}

private const val KEY_FORGE_APPS = "forge_apps"
private const val RELEASE_FRESH_MS = 30L * 60 * 1000
private const val RELEASE_RETRY_FLOOR_MS = 5L * 60 * 1000

/**
 * Embedded fallback: direct APK of the official Sketchware Forge
 * release on GitHub, used until the release API (see
 * ForgeReleaseProvider) or its cache provides the current URL.
 * This tab is Forge's own page for the IDE, not a store listing,
 * so the download goes straight to the release asset.
 */
const val SKETCHWARE_FORGE_APK_URL =
    "https://github.com/FelypeSousa/Sketchware-Pro27/releases/download/" +
        "sketchware-infinyte-latest/Sketchware-Infinyte.apk"
