package com.lifevault.app

import com.facebook.react.ReactPackage
import com.facebook.react.bridge.NativeModule
import com.facebook.react.bridge.ReactApplicationContext
import com.facebook.react.uimanager.ViewManager

class LifeVaultCryptoPackage : ReactPackage {
    @Deprecated("Deprecated in ReactPackage")
    override fun createNativeModules(reactContext: ReactApplicationContext): List<NativeModule> {
        return listOf(LifeVaultCryptoModule(reactContext))
    }

    override fun createViewManagers(reactContext: ReactApplicationContext): List<ViewManager<*, *>> {
        return emptyList()
    }
}
