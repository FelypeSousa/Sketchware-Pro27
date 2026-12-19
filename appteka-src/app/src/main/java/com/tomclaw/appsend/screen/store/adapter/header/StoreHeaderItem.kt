package com.tomclaw.appsend.screen.store.adapter.header

import com.tomclaw.appsend.util.adapter.Item

/**
 * The store home header: featured banner + trending section title.
 * It rides at the top of the catalog list so it scrolls away with the
 * apps, exactly like the approved mockup. The fixed chrome above it
 * (logo, publish button, search bar, filter chips) lives in the app
 * bar — see store_header.xml.
 */
class StoreHeaderItem : Item {
    override val id: Long = HEADER_ID
}

const val HEADER_ID = -1001L

interface StoreHeaderListener {

    fun onFeaturedClick()

    fun onSeeAllClick()

}
