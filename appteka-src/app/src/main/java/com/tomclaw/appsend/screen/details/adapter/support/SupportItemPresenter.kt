package com.tomclaw.appsend.screen.details.adapter.support

import com.tomclaw.appsend.screen.details.adapter.ItemListener
import com.tomclaw.appsend.util.adapter.ItemPresenter

class SupportItemPresenter(
    private val listener: ItemListener,
) : ItemPresenter<SupportItemView, SupportItem> {

    override fun bindView(view: SupportItemView, item: SupportItem, position: Int) {
        with(view) {
            setEmail(item.email)
            setWhatsapp(item.whatsapp)
            setSite(item.site)
            setOnEmailClickListener { listener.onSupportEmailClick(item.email) }
            setOnWhatsappClickListener { listener.onSupportWhatsappClick(item.whatsapp) }
            setOnSiteClickListener { listener.onSupportSiteClick(item.site) }
        }
    }

}
