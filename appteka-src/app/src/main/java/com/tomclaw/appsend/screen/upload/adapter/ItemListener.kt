package com.tomclaw.appsend.screen.upload.adapter

import com.tomclaw.appsend.screen.upload.adapter.other_versions.VersionItem
import com.tomclaw.appsend.screen.upload.adapter.screen_image.ScreenImageItem

interface ItemListener {

    fun onSelectAppClick()

    fun onDiscardClick()

    fun onNoticeClick()

    fun onCategoryClick()

    fun onWhatsNewChanged(text: String)

    fun onDescriptionChanged(text: String)

    fun onExclusiveChanged(value: Boolean)

    fun onOpenSourceChanged(value: Boolean, url: String)

    fun onSupportChanged(email: String, whatsapp: String, site: String)

    fun onForgeMadeChanged(value: Boolean)

    fun onDeveloperReplyChanged(text: String)

    fun onSubmitClick()

    fun onOtherVersionsClick(items: List<VersionItem>)

    fun onScreenAppendClick()

    fun onFeatureCardClick()

    fun onFeatureCardDelete()

    fun onScreenshotClick(item: ScreenImageItem)

    fun onScreenshotDelete(item: ScreenImageItem)

    fun onPrefillVersionSelected(version: VersionItem?)

}
