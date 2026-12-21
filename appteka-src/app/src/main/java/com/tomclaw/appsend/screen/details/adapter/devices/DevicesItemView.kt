package com.tomclaw.appsend.screen.details.adapter.devices

import android.view.View
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.ItemView

interface DevicesItemView : ItemView {

    fun setOnDevicesClickListener(listener: (() -> Unit)?)

}

class DevicesItemViewHolder(view: View) : BaseItemViewHolder(view), DevicesItemView {

    private var clickListener: (() -> Unit)? = null

    init {
        view.setOnClickListener { clickListener?.invoke() }
    }

    override fun setOnDevicesClickListener(listener: (() -> Unit)?) {
        clickListener = listener
    }

    override fun onUnbind() {
        clickListener = null
    }

}
