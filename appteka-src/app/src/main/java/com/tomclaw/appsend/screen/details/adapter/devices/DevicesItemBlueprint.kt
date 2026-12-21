package com.tomclaw.appsend.screen.details.adapter.devices

import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.Item
import com.tomclaw.appsend.util.adapter.ItemBlueprint
import com.tomclaw.appsend.util.adapter.ItemPresenter
import com.tomclaw.appsend.util.adapter.ViewHolderBuilder

class DevicesItemBlueprint(
    override val presenter: ItemPresenter<DevicesItemView, DevicesItem>
) : ItemBlueprint<DevicesItemView, DevicesItem> {

    override val viewHolderProvider = ViewHolderBuilder.ViewHolderProvider(
        layoutId = R.layout.details_block_devices,
        creator = { _, view -> DevicesItemViewHolder(view) }
    )

    override fun isRelevantItem(item: Item) = item is DevicesItem

}
