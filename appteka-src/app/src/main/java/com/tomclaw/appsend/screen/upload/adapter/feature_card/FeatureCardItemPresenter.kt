package com.tomclaw.appsend.screen.upload.adapter.feature_card

import com.tomclaw.appsend.screen.upload.adapter.ItemListener
import com.tomclaw.appsend.util.adapter.ItemPresenter

class FeatureCardItemPresenter(
    private val listener: ItemListener,
) : ItemPresenter<FeatureCardItemView, FeatureCardItem> {
    override fun bindView(view: FeatureCardItemView, item: FeatureCardItem, position: Int) {
        view.setImage(item.image)
        view.setOnSelectClickListener { listener.onFeatureCardClick() }
        view.setOnRemoveClickListener { listener.onFeatureCardDelete() }
    }
}
