package com.tomclaw.appsend.screen.details.adapter.devices

import android.os.Parcelable
import com.tomclaw.appsend.util.adapter.Item
import kotlinx.parcelize.Parcelize

@Parcelize
data class DevicesItem(
    override val id: Long,
) : Item, Parcelable
