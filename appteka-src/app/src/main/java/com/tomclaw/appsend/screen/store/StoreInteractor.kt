package com.tomclaw.appsend.screen.store

import com.tomclaw.appsend.core.StoreApi
import com.tomclaw.appsend.dto.AppEntity
import com.tomclaw.appsend.dto.AppsPage
import com.tomclaw.appsend.util.ForgeMadeCodec
import com.tomclaw.appsend.util.SchedulersFactory
import io.reactivex.rxjava3.core.Observable
import io.reactivex.rxjava3.core.Single
import java.util.Locale

interface StoreInteractor {

    fun listApps(
        offsetAppId: String? = null,
        categoryId: Int? = null,
        openSource: Boolean = false,
        exclusive: Boolean = false
    ): Observable<AppsPage>

    /**
     * Apps marked as made with Sketchware Forge. The API has no
     * tag-write field, so publishers carry the marker in the listing
     * description (see ForgeMadeCodec); discovery therefore combines
     * the tag filter (for listings the server tagged) with a text
     * search that finds the marker. Either source failing still
     * yields the other; an empty result is a real empty section,
     * never filled with invented apps.
     */
    fun loadForgeApps(): Observable<List<AppEntity>>

    /** Feature-card image (first wide screenshot) for a catalog app. */
    fun loadCardImage(appId: String): Observable<String>

}

class StoreInteractorImpl(
    private val api: StoreApi,
    private val locale: Locale,
    private val schedulers: SchedulersFactory
) : StoreInteractor {

    override fun listApps(
        offsetAppId: String?,
        categoryId: Int?,
        openSource: Boolean,
        exclusive: Boolean
    ): Observable<AppsPage> {
        return api.getTopList(
            appId = offsetAppId,
            locale = locale.language,
            categoryId = categoryId,
            openSource = true.takeIf { openSource },
            exclusive = true.takeIf { exclusive }
        )
            .map { list ->
                AppsPage(
                    entries = list.result.files,
                    contentFilter = list.result.contentFilter.orEmpty(),
                )
            }
            .toObservable()
            .subscribeOn(schedulers.io())
    }

    override fun loadForgeApps(): Observable<List<AppEntity>> {
        // The server search does NOT index the description marker and
        // the "sketchware-forge" tag does not exist server-side
        // (verified 20/12/2026: tag/name/marker searches return 0
        // while marked apps exist). Discovery therefore searches
        // broad terms that surface the marked listings, then verifies
        // the [forge] marker in each candidate's real description.
        fun search(query: String?, tags: String?) = api.searchApps(
            query = query, tags = tags, offset = 0, locale = locale.language
        ).map { it.result.files }
        return Single.zip(
            search(null, ForgeMadeCodec.TAG).map { it to true }
                .onErrorReturnItem(emptyList<AppEntity>() to false),
            search("Forge", null).map { it to true }
                .onErrorReturnItem(emptyList<AppEntity>() to false),
            search("Sketchware", null).map { it to true }
                .onErrorReturnItem(emptyList<AppEntity>() to false)
        ) { a, b, c ->
            val pairs = listOf(a, b, c)
            if (pairs.none { it.second }) {
                throw IllegalStateException("forge search failed")
            }
            pairs.flatMap { it.first }.distinctBy { it.appId }
        }.flatMap { candidates ->
            val likely = candidates.filter { app ->
                val hay = (app.title + " " + app.packageName).lowercase()
                "forge" in hay || "sketchware" in hay
            }.take(40)
            Observable.fromIterable(likely)
                .flatMapSingle { app ->
                    api.getInfo(appId = app.appId, packageName = null, locale = locale.language)
                        .map { resp ->
                            if (ForgeMadeCodec.parse(resp.result.meta?.description)) {
                                listOf(app)
                            } else {
                                emptyList()
                            }
                        }
                        .onErrorReturnItem(emptyList())
                }
                .toList()
                .map { lists -> lists.flatten() }
        }.toObservable().subscribeOn(schedulers.io())
    }

    override fun loadCardImage(appId: String): Observable<String> {
        return api.getInfo(appId = appId, packageName = null, locale = locale.language)
            .map { response ->
                val shots = response.result.meta?.screenshots.orEmpty()
                val card = shots.firstOrNull { it.height > 0 && it.width > it.height * 7 / 5 }
                    ?: shots.firstOrNull()
                card?.preview.orEmpty()
            }
            .toObservable()
            .subscribeOn(schedulers.io())
    }

}
