package com.tomclaw.appsend.screen.store.adapter.header

import com.tomclaw.appsend.screen.store.adapter.app.AppItem
import com.tomclaw.appsend.util.adapter.Item

/** Store home header: best recent apps carousel + trending title. */
class StoreHeaderItem(val bestApps: List<AppItem> = emptyList()) : Item {
    override val id: Long = HEADER_ID
}

const val HEADER_ID = -1001L

interface StoreHeaderListener {
    fun onBestAppClick(appId: String, title: String)
    fun onSeeAllClick()
}
