package io.nexus.android

import android.app.Application
import io.nexus.core.client.AndroidKeystoreSecretStore
import io.nexus.core.client.CoreHost
import io.nexus.core.client.JniNativeBridge
import io.nexus.core.client.NativeConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Process-scoped owner of the native core.
 *
 * The core survives activity recreation because the identity vault and the
 * Android Keystore key are process resources. Networking is on: the core owns
 * the listeners, discovery, and peer state, and the UI reports what it finds.
 */
class EmberApplication : Application() {
    private val coreScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var coreHost: CoreHost
        private set

    override fun onCreate() {
        super.onCreate()
        coreHost =
            CoreHost(
                bridgeFactory = ::JniNativeBridge,
                config =
                    NativeConfig(
                        dataRoot = filesDir.absolutePath,
                        appVersion = BuildConfig.VERSION_NAME,
                        networkEnabled = true,
                    ),
                secretStore = AndroidKeystoreSecretStore(this),
                scope = coreScope,
            )
        coreScope.launch { coreHost.start() }
    }

    override fun onTerminate() {
        coreHost.close()
        coreScope.cancel()
        super.onTerminate()
    }
}
