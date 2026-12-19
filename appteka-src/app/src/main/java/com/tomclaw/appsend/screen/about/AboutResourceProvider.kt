package com.tomclaw.appsend.screen.about

import android.content.res.Resources
import com.tomclaw.appsend.R
import com.tomclaw.appsend.core.AppInfoProvider

data class Contributor(
    val name: String,
    val url: String
)

interface AboutResourceProvider {

    fun getAppVersion(): String

    fun getContributors(): List<Contributor>

}

class AboutResourceProviderImpl(
    private val infoProvider: AppInfoProvider,
    private val resources: Resources,
) : AboutResourceProvider {

    override fun getAppVersion(): String {
        return resources.getString(
            R.string.app_version,
            infoProvider.getVersionName(),
            infoProvider.getVersionCode()
        )
    }

    override fun getContributors(): List<Contributor> {
        // Appteka Forge team: Felipe, the developer. Upstream Appteka
        // (GPL v3, TomClaw Software) credit stays in About/legal.
        return listOf(
            Contributor(
                name = resources.getString(R.string.forge_contributor_felipe),
                url = ""
            )
        )
    }

}
