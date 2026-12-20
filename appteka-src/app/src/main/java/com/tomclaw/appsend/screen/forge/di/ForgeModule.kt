package com.tomclaw.appsend.screen.forge.di

import android.content.Context
import android.os.Bundle
import com.tomclaw.appsend.categories.CategoryConverter
import com.tomclaw.appsend.categories.CategoryConverterImpl
import com.tomclaw.appsend.core.StoreApi
import com.tomclaw.appsend.screen.details.adapter.abi.AbiResourceProvider
import com.tomclaw.appsend.screen.details.adapter.abi.AbiResourceProviderImpl
import com.tomclaw.appsend.screen.forge.ForgePresenter
import com.tomclaw.appsend.screen.forge.ForgePresenterImpl
import com.tomclaw.appsend.screen.forge.ForgeReleaseProvider
import com.tomclaw.appsend.screen.store.AppConverter
import com.tomclaw.appsend.screen.store.AppConverterImpl
import com.tomclaw.appsend.screen.store.AppsResourceProvider
import com.tomclaw.appsend.screen.store.AppsResourceProviderImpl
import com.tomclaw.appsend.screen.store.StoreInteractor
import com.tomclaw.appsend.screen.store.StoreInteractorImpl
import com.tomclaw.appsend.util.PackageObserver
import com.tomclaw.appsend.util.PerFragment
import com.tomclaw.appsend.util.SchedulersFactory
import dagger.Module
import dagger.Provides
import java.util.Locale

@Module
class ForgeModule(
    private val context: Context,
    private val state: Bundle?
) {

    @Provides
    @PerFragment
    internal fun providePresenter(
        storeInteractor: StoreInteractor,
        appConverter: AppConverter,
        schedulers: SchedulersFactory
    ): ForgePresenter = ForgePresenterImpl(
        storeInteractor,
        appConverter,
        ForgeReleaseProvider(context),
        schedulers,
        state
    )

    // Same interactor/converter as the store home, so the
    // "Made with Sketchware Forge" section behaves identically.
    @Provides
    @PerFragment
    internal fun provideInteractor(
        api: StoreApi,
        locale: Locale,
        schedulers: SchedulersFactory
    ): StoreInteractor = StoreInteractorImpl(api, locale, schedulers)

    @Provides
    @PerFragment
    internal fun provideAppsConverter(
        resourceProvider: AppsResourceProvider,
        categoryConverter: CategoryConverter,
        packageObserver: PackageObserver,
        abiResourceProvider: AbiResourceProvider,
    ): AppConverter {
        return AppConverterImpl(resourceProvider, categoryConverter, packageObserver, abiResourceProvider)
    }

    @Provides
    @PerFragment
    internal fun provideResourceProvider(): AppsResourceProvider {
        return AppsResourceProviderImpl(context.resources)
    }

    @Provides
    @PerFragment
    internal fun provideAbiResourceProvider(): AbiResourceProvider {
        return AbiResourceProviderImpl(context.resources)
    }

    @Provides
    @PerFragment
    internal fun provideCategoryConverter(locale: Locale): CategoryConverter =
        CategoryConverterImpl(locale)

}
