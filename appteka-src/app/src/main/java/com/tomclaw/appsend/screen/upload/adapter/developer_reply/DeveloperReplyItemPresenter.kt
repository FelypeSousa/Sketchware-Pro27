package com.tomclaw.appsend.screen.upload.adapter.developer_reply

import com.tomclaw.appsend.screen.upload.adapter.ItemListener
import com.tomclaw.appsend.util.adapter.ItemPresenter

class DeveloperReplyItemPresenter(
    private val listener: ItemListener,
) : ItemPresenter<DeveloperReplyItemView, DeveloperReplyItem> {

    override fun bindView(view: DeveloperReplyItemView, item: DeveloperReplyItem, position: Int) {
        with(view) {
            setText(item.text)
            setOnTextChangedListener { listener.onDeveloperReplyChanged(it) }
        }
    }

}
