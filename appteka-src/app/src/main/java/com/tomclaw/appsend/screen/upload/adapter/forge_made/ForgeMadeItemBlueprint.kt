package com.tomclaw.appsend.screen.upload.adapter.forge_made

import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.Item
import com.tomclaw.appsend.util.adapter.ItemBlueprint
import com.tomclaw.appsend.util.adapter.ItemPresenter
import com.tomclaw.appsend.util.adapter.ViewHolderBuilder

class ForgeMadeItemBlueprint(
    override val presenter: ItemPresenter<ForgeMadeItemView, ForgeMadeItem>
) : ItemBlueprint<ForgeMadeItemView, ForgeMadeItem> {

    override val viewHolderProvider = ViewHolderBuilder.ViewHolderProvider(
        layoutId = R.layout.upload_block_forge_made,
        creator = { _, view -> ForgeMadeItemViewHolder(view) }
    )

    override fun isRelevantItem(item: Item) = item is ForgeMadeItem

}
