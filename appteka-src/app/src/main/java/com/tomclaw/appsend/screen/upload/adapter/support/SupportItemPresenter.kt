package com.tomclaw.appsend.screen.upload.adapter.support

import com.tomclaw.appsend.screen.upload.adapter.ItemListener
import com.tomclaw.appsend.util.adapter.ItemPresenter

class SupportItemPresenter(
    private val listener: ItemListener,
) : ItemPresenter<SupportItemView, SupportItem> {

    override fun bindView(view: SupportItemView, item: SupportItem, position: Int) {
        with(view) {
            setEmail(item.email)
            setWhatsapp(item.whatsapp)
            setSite(item.site)
            showEmailError(item.errorEmail)
            showWhatsappError(item.errorWhatsapp)
            showSiteError(item.errorSite)
            setOnSupportChangedListener { email, whatsapp, site ->
                listener.onSupportChanged(email, whatsapp, site)
            }
        }
    }

}
