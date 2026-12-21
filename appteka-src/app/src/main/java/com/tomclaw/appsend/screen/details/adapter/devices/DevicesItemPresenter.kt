package com.tomclaw.appsend.screen.details.adapter.devices

import com.tomclaw.appsend.screen.details.adapter.ItemListener
import com.tomclaw.appsend.util.adapter.ItemPresenter

class DevicesItemPresenter(
    private val listener: ItemListener,
) : ItemPresenter<DevicesItemView, DevicesItem> {

    override fun bindView(view: DevicesItemView, item: DevicesItem, position: Int) {
        view.setOnDevicesClickListener { listener.onDevicesClick() }
    }

}
