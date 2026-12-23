package com.campsite1191.cove.misc

import android.util.Log
import com.campsite1191.cove.util.helpers.Helpers
import java.io.IOException
import java.net.Authenticator
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.util.concurrent.CountDownLatch
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import org.junit.Assert.fail
import org.junit.Ignore
import org.junit.Test

class OkHttpManagerTest {
    @Ignore("Wrong credentials")
    @Test
    fun testSocks5Proxy() {
        val testUrls = arrayOf("https://www.youtube.com", "https://www.google.com")
        val builder = OkHttpClient.Builder()
        setupProxy(builder, "85.195.81.170", "10542", "VAQW8t", "0qj2sz", Proxy.Type.SOCKS)
        val client = builder.build()

        val waitForRegister = CountDownLatch(2)

        for (url in testUrls) {
            val request = Request.Builder().url(url).build()
            val call = client.newCall(request)
            call.enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {
                    fail("Proxy not working...")
                }

                override fun onResponse(call: Call, response: Response) {
                    val status = response.message
                    Log.d(TAG, status)
                    waitForRegister.countDown()
                }
            })
        }

        waitForRegister.await()
    }

    // https://stackoverflow.com/questions/35554380/okhttpclient-proxy-authentication-how-to
    private fun setupProxy(builder: OkHttpClient.Builder, host: String?, port: String?, username: String?, password: String?, proxyType: Proxy.Type) {
        if (host == null || port == null) {
            return
        }

        if (username != null && password != null) {
            val user = username
            val pass = password
            Authenticator.setDefault(object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication {
                    return PasswordAuthentication(user, pass.toCharArray())
                }
            })
        }

        builder.proxy(Proxy(proxyType, InetSocketAddress(host, Helpers.parseInt(port))))
        // builder.proxyAuthenticator(proxyAuthenticator);
    }

    private companion object {
        private val TAG = OkHttpManagerTest::class.java.simpleName
    }
}
