package com.tomclaw.appsend.screen.details.adapter.feature_card

import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.Item
import com.tomclaw.appsend.util.adapter.ItemBlueprint
import com.tomclaw.appsend.util.adapter.ItemPresenter
import com.tomclaw.appsend.util.adapter.ViewHolderBuilder

class FeatureCardItemBlueprint(
    override val presenter: ItemPresenter<FeatureCardItemView, FeatureCardItem>
) : ItemBlueprint<FeatureCardItemView, FeatureCardItem> {
    override val viewHolderProvider = ViewHolderBuilder.ViewHolderProvider(
        layoutId = R.layout.details_block_feature_card,
        creator = { _, view -> FeatureCardItemViewHolder(view) }
    )
    override fun isRelevantItem(item: Item) = item is FeatureCardItem
}
