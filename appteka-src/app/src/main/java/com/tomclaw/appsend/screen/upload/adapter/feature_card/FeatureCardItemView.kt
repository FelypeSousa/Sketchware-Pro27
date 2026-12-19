package com.tomclaw.appsend.screen.upload.adapter.feature_card

import android.net.Uri
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.ItemView
import com.tomclaw.imageloader.util.fetch

interface FeatureCardItemView : ItemView {
    fun setImage(image: Uri?)
    fun setOnSelectClickListener(listener: (() -> Unit)?)
    fun setOnRemoveClickListener(listener: (() -> Unit)?)
}

class FeatureCardItemViewHolder(view: View) : BaseItemViewHolder(view), FeatureCardItemView {

    private val preview: ImageView = view.findViewById(R.id.feature_card_preview)
    private val placeholder: View = view.findViewById(R.id.feature_card_placeholder)
    private val selectButton: TextView = view.findViewById(R.id.feature_card_select)
    private val removeButton: View = view.findViewById(R.id.feature_card_remove)
    private var selectListener: (() -> Unit)? = null
    private var removeListener: (() -> Unit)? = null

    init {
        view.findViewById<View>(R.id.feature_card_frame)
            .setOnClickListener { selectListener?.invoke() }
        removeButton.setOnClickListener { removeListener?.invoke() }
    }

    override fun setImage(image: Uri?) {
        val has = image != null
        preview.isVisible = has
        placeholder.isVisible = !has
        removeButton.isVisible = has
        selectButton.setText(
            if (has) R.string.feature_card_change else R.string.feature_card_select
        )
        if (has) {
            preview.fetch(image.toString()) {
                centerCrop()
                placeholder(R.drawable.app_placeholder)
            }
        }
    }

    override fun setOnSelectClickListener(listener: (() -> Unit)?) { selectListener = listener }
    override fun setOnRemoveClickListener(listener: (() -> Unit)?) { removeListener = listener }
    override fun onUnbind() { selectListener = null; removeListener = null }
}
