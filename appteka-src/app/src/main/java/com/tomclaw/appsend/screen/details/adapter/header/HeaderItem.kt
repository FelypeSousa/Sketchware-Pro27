package com.tomclaw.appsend.screen.details.adapter.header

import android.os.Parcelable
import com.tomclaw.appsend.util.adapter.Item
import com.tomclaw.appsend.dto.UserMark
import kotlinx.parcelize.Parcelize

@Parcelize
data class HeaderItem(
    override val id: Long,
    val icon: String?,
    val packageName: String,
    val label: String,
    val author: UserMark?,
    val downloadState: Int,
    // Selo Forge next to the developer name (our seal).
    val forgeVerified: Boolean = false,
) : Item, Parcelable
