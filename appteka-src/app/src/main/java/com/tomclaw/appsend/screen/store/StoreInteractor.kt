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

    /**
     * Search results for the featured banner's package. The caller
     * picks the entry whose package matches exactly; an empty result
     * means the featured app is not in the catalog yet.
     */
    fun searchFeatured(packageName: String): Observable<List<AppEntity>>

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

    override fun searchFeatured(packageName: String): Observable<List<AppEntity>> {
        return api.searchApps(
            query = packageName,
            tags = null,
            offset = 0,
            locale = locale.language
        )
            .map { it.result.files }
            .toObservable()
            .subscribeOn(schedulers.io())
    }

}
