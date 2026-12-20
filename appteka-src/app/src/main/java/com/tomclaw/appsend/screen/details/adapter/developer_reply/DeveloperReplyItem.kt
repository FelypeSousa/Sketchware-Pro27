package com.tomclaw.appsend.screen.details.adapter.developer_reply

import android.os.Parcelable
import com.tomclaw.appsend.util.adapter.Item
import kotlinx.parcelize.Parcelize

@Parcelize
data class DeveloperReplyItem(
    override val id: Long,
    val text: String,
) : Item, Parcelable
