package com.agon.app.api

import android.content.SharedPreferences
import com.agon.app.ui.CurrencyManager
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

object ExchangeRateClient {
    @Serializable private data class RateTable(val result: String, val rates: Map<String, Double>)
    private val json = Json { ignoreUnknownKeys = true }
    private var prefs: SharedPreferences? = null

    fun load(cache: SharedPreferences) {
        prefs = cache
        cache.getString("usd_rates", null)?.let { runCatching { apply(it) } }
    }
    private fun apply(raw: String) {
        val data = json.decodeFromString<RateTable>(raw)
        check(data.result == "success" && data.rates["USD"] == 1.0)
        CurrencyManager.updateRates(data.rates)
    }
    suspend fun fetchExchangeRates() = withContext(Dispatchers.IO) {
        val connection = URL("https://open.er-api.com/v6/latest/USD").openConnection() as HttpsURLConnection
        try {
            connection.connectTimeout = 6000
            connection.readTimeout = 9000
            check(connection.responseCode == 200)
            val raw = connection.inputStream.bufferedReader().use { it.readText() }
            apply(raw)
            prefs?.edit()?.putString("usd_rates", raw)?.putLong("rates_time", System.currentTimeMillis())?.apply()
        } finally { connection.disconnect() }
    }
}
