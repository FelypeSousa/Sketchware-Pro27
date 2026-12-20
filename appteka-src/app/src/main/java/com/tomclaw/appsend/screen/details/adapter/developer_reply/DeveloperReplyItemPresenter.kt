package com.tomclaw.appsend.screen.details.adapter.developer_reply

import com.tomclaw.appsend.util.adapter.ItemPresenter

class DeveloperReplyItemPresenter : ItemPresenter<DeveloperReplyItemView, DeveloperReplyItem> {

    override fun bindView(view: DeveloperReplyItemView, item: DeveloperReplyItem, position: Int) {
        view.setText(item.text)
    }

}
