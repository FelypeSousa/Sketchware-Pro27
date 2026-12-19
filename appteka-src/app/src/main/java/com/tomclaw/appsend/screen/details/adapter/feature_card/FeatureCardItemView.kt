package com.tomclaw.appsend.screen.details.adapter.feature_card

import android.net.Uri
import android.view.View
import android.widget.ImageView
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.ItemView
import com.tomclaw.imageloader.util.fetch

interface FeatureCardItemView : ItemView {
    fun setImage(preview: Uri)
    fun setOnClickListener(listener: (() -> Unit)?)
}

class FeatureCardItemViewHolder(view: View) : BaseItemViewHolder(view), FeatureCardItemView {
    private val image: ImageView = view.findViewById(R.id.feature_card_image)
    private var clickListener: (() -> Unit)? = null
    init { view.setOnClickListener { clickListener?.invoke() } }
    override fun setImage(preview: Uri) {
        image.fetch(preview.toString()) {
            centerCrop()
            placeholder(R.drawable.app_placeholder)
        }
    }
    override fun setOnClickListener(listener: (() -> Unit)?) { clickListener = listener }
    override fun onUnbind() { clickListener = null }
}
