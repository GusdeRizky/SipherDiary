package com.example.sipherdiary.data.remote

import org.junit.Assert.assertEquals
import org.junit.Test

class BackendModeTest {

    @Test
    fun firebaseLoaded_usesFirebase() {
        assertEquals(BackendMode.FIREBASE, BackendMode.resolve(hasFirebaseConfig = true, firebaseReady = true, isDebugBuild = false))
        assertEquals(BackendMode.FIREBASE, BackendMode.resolve(hasFirebaseConfig = true, firebaseReady = true, isDebugBuild = true))
    }

    @Test
    fun debugBuildWithoutConfig_isDemo() {
        assertEquals(BackendMode.DEMO, BackendMode.resolve(hasFirebaseConfig = false, firebaseReady = false, isDebugBuild = true))
    }

    @Test
    fun releaseBuildWithoutConfig_isMisconfigured_notDemo() {
        // Inti RS4: rilis tanpa Firebase tidak boleh menerima OTP demo 123456
        assertEquals(BackendMode.MISCONFIGURED, BackendMode.resolve(hasFirebaseConfig = false, firebaseReady = false, isDebugBuild = false))
    }

    @Test
    fun configPresentButFirebaseFailed_isMisconfigured_evenInDebug() {
        // Konfigurasi ada tetapi gagal dimuat = kesalahan, bukan alasan untuk masuk mode demo
        assertEquals(BackendMode.MISCONFIGURED, BackendMode.resolve(hasFirebaseConfig = true, firebaseReady = false, isDebugBuild = true))
        assertEquals(BackendMode.MISCONFIGURED, BackendMode.resolve(hasFirebaseConfig = true, firebaseReady = false, isDebugBuild = false))
    }
}