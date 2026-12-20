package com.tomclaw.appsend.screen.details.adapter.developer_reply

import android.view.View
import android.widget.TextView
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.ItemView

interface DeveloperReplyItemView : ItemView {

    fun setText(text: String)

}

class DeveloperReplyItemViewHolder(view: View) : BaseItemViewHolder(view), DeveloperReplyItemView {

    private val replyText: TextView = view.findViewById(R.id.developer_reply_text)

    override fun setText(text: String) {
        replyText.text = text
    }

}
