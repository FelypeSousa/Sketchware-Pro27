package com.tomclaw.appsend.screen.details.adapter.feature_card

import com.tomclaw.appsend.util.adapter.ItemPresenter

class FeatureCardItemPresenter : ItemPresenter<FeatureCardItemView, FeatureCardItem> {
    override fun bindView(view: FeatureCardItemView, item: FeatureCardItem, position: Int) {
        view.setImage(item.preview)
        view.setOnClickListener(null)
    }
}
