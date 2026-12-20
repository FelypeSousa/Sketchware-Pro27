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
    private val schedulers: SchedulersFactory,
    state: Bundle?
) : ForgePresenter {

    private var view: ForgeView? = null
    private var router: ForgePresenter.ForgeRouter? = null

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
            router?.openDownload(SKETCHWARE_FORGE_APK_URL)
        }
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
                    // Honest empty state rather than a broken section.
                    forgeApps = emptyList()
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

/**
 * Direct APK of the official Sketchware Forge release on GitHub.
 * This tab is Forge's own page for the IDE, not a store listing,
 * so the download goes straight to the release asset.
 */
const val SKETCHWARE_FORGE_APK_URL =
    "https://github.com/FelypeSousa/Sketchware-Pro27/releases/download/" +
        "sketchware-infinyte-latest/Sketchware-Infinyte.apk"
