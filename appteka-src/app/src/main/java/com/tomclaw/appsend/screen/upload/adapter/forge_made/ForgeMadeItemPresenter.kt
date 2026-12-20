package com.tomclaw.appsend.screen.upload.adapter.forge_made

import com.tomclaw.appsend.screen.upload.adapter.ItemListener
import com.tomclaw.appsend.util.adapter.ItemPresenter

class ForgeMadeItemPresenter(
    private val listener: ItemListener,
) : ItemPresenter<ForgeMadeItemView, ForgeMadeItem> {

    override fun bindView(view: ForgeMadeItemView, item: ForgeMadeItem, position: Int) {
        with(view) {
            setMadeWithForge(item.value)
            setOnMadeWithForgeChangedListener { listener.onForgeMadeChanged(it) }
        }
    }

}
