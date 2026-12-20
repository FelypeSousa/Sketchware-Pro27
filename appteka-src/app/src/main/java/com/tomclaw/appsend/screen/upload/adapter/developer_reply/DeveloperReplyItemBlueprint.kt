package com.tomclaw.appsend.screen.upload.adapter.developer_reply

import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.Item
import com.tomclaw.appsend.util.adapter.ItemBlueprint
import com.tomclaw.appsend.util.adapter.ItemPresenter
import com.tomclaw.appsend.util.adapter.ViewHolderBuilder

class DeveloperReplyItemBlueprint(
    override val presenter: ItemPresenter<DeveloperReplyItemView, DeveloperReplyItem>
) : ItemBlueprint<DeveloperReplyItemView, DeveloperReplyItem> {

    override val viewHolderProvider = ViewHolderBuilder.ViewHolderProvider(
        layoutId = R.layout.upload_block_developer_reply,
        creator = { _, view -> DeveloperReplyItemViewHolder(view) }
    )

    override fun isRelevantItem(item: Item) = item is DeveloperReplyItem

}
