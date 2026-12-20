package com.tomclaw.appsend.screen.forge.di

import com.tomclaw.appsend.screen.forge.ForgeFragment
import com.tomclaw.appsend.util.PerFragment
import dagger.Subcomponent

@PerFragment
@Subcomponent(modules = [ForgeModule::class])
interface ForgeComponent {

    fun inject(fragment: ForgeFragment)

}
