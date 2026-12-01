package ch.rolfwalker.arbeitsplan

import android.app.Application
import android.content.Context
import ch.rolfwalker.arbeitsplan.core.Api
import ch.rolfwalker.arbeitsplan.core.AppState
import ch.rolfwalker.arbeitsplan.core.Art
import ch.rolfwalker.arbeitsplan.core.DiskCache
import ch.rolfwalker.arbeitsplan.core.Prefs
import ch.rolfwalker.arbeitsplan.notify.Reminders
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory

class ArbeitsplanApp : Application(), SingletonImageLoader.Factory {
    override fun onCreate() {
        super.onCreate()
        ensureInit(this)
        Reminders.createChannels(this)
        Reminders.schedulePeriodicSync(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { Api.client })) }
            .build()

    companion object {
        @Volatile private var initialised = false

        /** Idempotent - widgets and receivers may run before any activity. */
        fun ensureInit(context: Context) {
            if (initialised) return
            synchronized(this) {
                if (initialised) return
                Prefs.init(context)
                DiskCache.init(context)
                Art.init(context)
                AppState.init(context)
                initialised = true
            }
        }
    }
}
