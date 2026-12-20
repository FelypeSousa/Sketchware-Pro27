package com.tomclaw.appsend.screen.upload.adapter.developer_reply

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.ItemView

interface DeveloperReplyItemView : ItemView {

    fun setText(text: String)

    fun setOnTextChangedListener(listener: ((String) -> Unit)?)

}

class DeveloperReplyItemViewHolder(view: View) : BaseItemViewHolder(view), DeveloperReplyItemView {

    private val replyEdit: EditText = view.findViewById(R.id.developer_reply)

    private var textChangedListener: ((String) -> Unit)? = null

    init {
        replyEdit.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                textChangedListener?.invoke(s.toString())
            }
        })
    }

    override fun setText(text: String) {
        if (replyEdit.text.toString() != text) {
            val selection = replyEdit.selectionStart
            replyEdit.setText(text)
            replyEdit.setSelection(selection.coerceIn(0, text.length))
        }
    }

    override fun setOnTextChangedListener(listener: ((String) -> Unit)?) {
        this.textChangedListener = listener
    }

    override fun onUnbind() {
        this.textChangedListener = null
    }

}
