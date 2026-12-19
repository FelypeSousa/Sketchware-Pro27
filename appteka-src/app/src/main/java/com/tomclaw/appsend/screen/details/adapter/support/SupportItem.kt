package com.tomclaw.appsend.screen.details.adapter.support

import android.os.Parcelable
import com.tomclaw.appsend.util.adapter.Item
import kotlinx.parcelize.Parcelize

@Parcelize
data class SupportItem(
    override val id: Long,
    val email: String,
    val whatsapp: String,
    val site: String,
) : Item, Parcelable
