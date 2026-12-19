package com.tomclaw.appsend.screen.details.adapter.feature_card

import android.net.Uri
import android.os.Parcelable
import com.tomclaw.appsend.util.adapter.Item
import kotlinx.parcelize.Parcelize

@Parcelize
data class FeatureCardItem(
    override val id: Long,
    val original: Uri,
    val preview: Uri,
) : Item, Parcelable
