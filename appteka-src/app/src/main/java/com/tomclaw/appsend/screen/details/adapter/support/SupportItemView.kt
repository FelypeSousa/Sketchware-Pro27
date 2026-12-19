package com.tomclaw.appsend.screen.details.adapter.support

import android.view.View
import android.widget.TextView
import androidx.core.view.isVisible
import com.tomclaw.appsend.R
import com.tomclaw.appsend.util.adapter.BaseItemViewHolder
import com.tomclaw.appsend.util.adapter.ItemView

interface SupportItemView : ItemView {

    fun setEmail(value: String)

    fun setWhatsapp(value: String)

    fun setSite(value: String)

    fun setOnEmailClickListener(listener: (() -> Unit)?)

    fun setOnWhatsappClickListener(listener: (() -> Unit)?)

    fun setOnSiteClickListener(listener: (() -> Unit)?)

}

class SupportItemViewHolder(view: View) : BaseItemViewHolder(view), SupportItemView {

    private val emailRow: View = view.findViewById(R.id.support_email_row)
    private val emailValue: TextView = view.findViewById(R.id.support_email_value)
    private val whatsappRow: View = view.findViewById(R.id.support_whatsapp_row)
    private val whatsappValue: TextView = view.findViewById(R.id.support_whatsapp_value)
    private val siteRow: View = view.findViewById(R.id.support_site_row)
    private val siteValue: TextView = view.findViewById(R.id.support_site_value)

    private var emailClickListener: (() -> Unit)? = null
    private var whatsappClickListener: (() -> Unit)? = null
    private var siteClickListener: (() -> Unit)? = null

    init {
        emailRow.setOnClickListener { emailClickListener?.invoke() }
        whatsappRow.setOnClickListener { whatsappClickListener?.invoke() }
        siteRow.setOnClickListener { siteClickListener?.invoke() }
    }

    override fun setEmail(value: String) {
        emailRow.isVisible = value.isNotBlank()
        emailValue.text = value
    }

    override fun setWhatsapp(value: String) {
        whatsappRow.isVisible = value.isNotBlank()
        whatsappValue.text = value
    }

    override fun setSite(value: String) {
        siteRow.isVisible = value.isNotBlank()
        siteValue.text = value
    }

    override fun setOnEmailClickListener(listener: (() -> Unit)?) {
        emailClickListener = listener
    }

    override fun setOnWhatsappClickListener(listener: (() -> Unit)?) {
        whatsappClickListener = listener
    }

    override fun setOnSiteClickListener(listener: (() -> Unit)?) {
        siteClickListener = listener
    }

    override fun onUnbind() {
        emailClickListener = null
        whatsappClickListener = null
        siteClickListener = null
    }

}
