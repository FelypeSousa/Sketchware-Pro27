package com.tomclaw.appsend.screen.details.adapter.support

import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.Item
import com.tomclaw.appsend.util.adapter.ItemBlueprint
import com.tomclaw.appsend.util.adapter.ItemPresenter
import com.tomclaw.appsend.util.adapter.ViewHolderBuilder

class SupportItemBlueprint(
    override val presenter: ItemPresenter<SupportItemView, SupportItem>
) : ItemBlueprint<SupportItemView, SupportItem> {

    override val viewHolderProvider = ViewHolderBuilder.ViewHolderProvider(
        layoutId = R.layout.details_block_support,
        creator = { _, view -> SupportItemViewHolder(view) }
    )

    override fun isRelevantItem(item: Item) = item is SupportItem

}
