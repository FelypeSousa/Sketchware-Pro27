package com.tomclaw.appsend.screen.upload.adapter.forge_made

import android.view.View
import com.google.android.material.materialswitch.MaterialSwitch
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.ItemView

interface ForgeMadeItemView : ItemView {

    fun setMadeWithForge(value: Boolean)

    fun setOnMadeWithForgeChangedListener(listener: ((Boolean) -> Unit)?)

}

class ForgeMadeItemViewHolder(view: View) : BaseItemViewHolder(view), ForgeMadeItemView {

    private val forgeSwitch: MaterialSwitch = view.findViewById(R.id.forge_made)

    private var changedListener: ((Boolean) -> Unit)? = null

    init {
        forgeSwitch.setOnCheckedChangeListener { _, isChecked ->
            changedListener?.invoke(isChecked)
        }
    }

    override fun setMadeWithForge(value: Boolean) {
        forgeSwitch.isChecked = value
    }

    override fun setOnMadeWithForgeChangedListener(listener: ((Boolean) -> Unit)?) {
        this.changedListener = listener
    }

    override fun onUnbind() {
        this.changedListener = null
    }

}
