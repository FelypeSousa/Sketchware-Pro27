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
        val byTag = api.searchApps(
            query = null,
            tags = ForgeMadeCodec.TAG,
            offset = 0,
            locale = locale.language
        )
            .map { it.result.files }
            .onErrorReturnItem(emptyList())
        val byName = api.searchApps(
            query = "Sketchware Forge",
            tags = null,
            offset = 0,
            locale = locale.language
        )
            .map { it.result.files }
            .onErrorReturnItem(emptyList())
        // The marker itself, for servers whose text search matches it
        // as a substring instead of tokenizing the hyphen.
        val byMarker = api.searchApps(
            query = ForgeMadeCodec.TAG,
            tags = null,
            offset = 0,
            locale = locale.language
        )
            .map { it.result.files }
            .onErrorReturnItem(emptyList())
        return Single.zip(byTag, byName, byMarker) { tagged, named, marked ->
            (tagged + named + marked).distinctBy { it.appId }
        }
            .toObservable()
            .subscribeOn(schedulers.io())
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
