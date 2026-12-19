package com.tomclaw.appsend.screen.upload.adapter.support

import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.EditText
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.ItemView

interface SupportItemView : ItemView {

    fun setEmail(text: String)

    fun setWhatsapp(text: String)

    fun setSite(text: String)

    fun showEmailError(show: Boolean)

    fun showWhatsappError(show: Boolean)

    fun showSiteError(show: Boolean)

    fun setOnSupportChangedListener(
        listener: ((email: String, whatsapp: String, site: String) -> Unit)?
    )

}

class SupportItemViewHolder(view: View) : BaseItemViewHolder(view), SupportItemView {

    private val resources = view.resources
    private val emailEdit: EditText = view.findViewById(R.id.support_email)
    private val whatsappEdit: EditText = view.findViewById(R.id.support_whatsapp)
    private val siteEdit: EditText = view.findViewById(R.id.support_site)

    private var changedListener: ((String, String, String) -> Unit)? = null

    private val watcher = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            changedListener?.invoke(
                emailEdit.text.toString(),
                whatsappEdit.text.toString(),
                siteEdit.text.toString()
            )
        }
    }

    init {
        emailEdit.addTextChangedListener(watcher)
        whatsappEdit.addTextChangedListener(watcher)
        siteEdit.addTextChangedListener(watcher)
    }

    override fun setEmail(text: String) = setTextIfChanged(emailEdit, text)

    override fun setWhatsapp(text: String) = setTextIfChanged(whatsappEdit, text)

    override fun setSite(text: String) = setTextIfChanged(siteEdit, text)

    override fun showEmailError(show: Boolean) {
        emailEdit.error = if (show) {
            resources.getString(R.string.support_email_invalid)
        } else {
            null
        }
    }

    override fun showWhatsappError(show: Boolean) {
        whatsappEdit.error = if (show) {
            resources.getString(R.string.support_whatsapp_invalid)
        } else {
            null
        }
    }

    override fun showSiteError(show: Boolean) {
        siteEdit.error = if (show) {
            resources.getString(R.string.support_site_invalid)
        } else {
            null
        }
    }

    override fun setOnSupportChangedListener(
        listener: ((email: String, whatsapp: String, site: String) -> Unit)?
    ) {
        this.changedListener = listener
    }

    override fun onUnbind() {
        this.changedListener = null
    }

    private fun setTextIfChanged(edit: EditText, text: String) {
        if (edit.text.toString() != text) {
            val selection = edit.selectionStart
            edit.setText(text)
            edit.setSelection(selection.coerceIn(0, text.length))
        }
    }

}
