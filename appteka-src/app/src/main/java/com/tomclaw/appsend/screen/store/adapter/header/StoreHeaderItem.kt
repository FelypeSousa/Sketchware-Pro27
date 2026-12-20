package com.tomclaw.appsend.screen.store.adapter.header

import com.tomclaw.appsend.screen.store.adapter.app.AppItem
import com.tomclaw.appsend.util.adapter.Item

/**
 * Store home header: best recent apps carousel, "Made with Sketchware
 * Forge" carousel below it, then the trending title. [forgeLoaded]
 * distinguishes "still loading" (section hidden) from a real empty
 * result (honest empty state shown).
 */
class StoreHeaderItem(
    val bestApps: List<AppItem> = emptyList(),
    val forgeApps: List<AppItem> = emptyList(),
    val forgeLoaded: Boolean = false,
) : Item {
    override val id: Long = HEADER_ID
}

const val HEADER_ID = -1001L

interface StoreHeaderListener {
    fun onBestAppClick(appId: String, title: String)
    fun onForgeAppClick(appId: String, title: String)
    fun onSeeAllClick()
}
