package com.tomclaw.appsend.screen.store

import com.tomclaw.appsend.core.StoreApi
import com.tomclaw.appsend.dto.AppEntity
import com.tomclaw.appsend.dto.AppsPage
import com.tomclaw.appsend.util.SchedulersFactory
import io.reactivex.rxjava3.core.Observable
import java.util.Locale

interface StoreInteractor {

    fun listApps(
        offsetAppId: String? = null,
        categoryId: Int? = null,
        openSource: Boolean = false,
        exclusive: Boolean = false
    ): Observable<AppsPage>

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
