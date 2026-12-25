package com.campsite1191.cove.util.cronet

import android.app.Application
import okhttp3.Call
import okhttp3.Request
import org.junit.After
import org.junit.Assert.assertSame
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class)
class CronetCoilFactoryTest {
    @After
    fun tearDown() {
        resetCoilCallFactoryForTesting()
    }

    @Test
    fun fallsBackToProvidedFactoryWhenCronetEngineUnavailable() {
        val context = RuntimeEnvironment.getApplication()
        val fallback = Call.Factory { _: Request -> throw UnsupportedOperationException("test") }

        val resolved = coilCallFactory(
            context = context,
            engineProvider = { null },
            fallbackFactory = { fallback },
            isProxyUsable = { false }
        )

        assertSame(fallback, resolved)
    }

    @Test
    fun fallsBackToProvidedFactoryWhenInAppProxyIsUsable() {
        val context = RuntimeEnvironment.getApplication()
        val fallback = Call.Factory { _: Request -> throw UnsupportedOperationException("test") }

        val resolved = coilCallFactory(
            context = context,
            engineProvider = { error("Cronet engine should not be queried when proxy is usable") },
            fallbackFactory = { fallback },
            isProxyUsable = { true }
        )

        assertSame(fallback, resolved)
    }
}
