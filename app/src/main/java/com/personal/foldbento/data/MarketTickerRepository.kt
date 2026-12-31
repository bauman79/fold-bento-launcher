package com.personal.foldbento.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class MarketQuote(
    val symbol: String,
    val labelKr: String,
    val formattedPrice: String,
    val unit: String
)

data class MarketTickerSnapshot(
    val quotes: Map<String, MarketQuote> = emptyMap(),
    val updatedAtLabel: String = "",
    val isLoading: Boolean = false,
    val errorText: String = ""
)

/**
 * Zero-API-key live FX & BTC spot fetcher for the Bauman Matrix Market Ticker widget.
 * Uses free public endpoints: open.er-api.com (FX) and api.coinbase.com (BTC-USD).
 */
class MarketTickerRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    companion object {
        val ALL_SUPPORTED_SYMBOLS = listOf("USD/KRW", "JPY100/KRW", "EUR/KRW", "BTC/USD")

        internal fun parseErApiRates(rawJson: String): Map<String, MarketQuote> {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyMap()
            val rates = root.optJSONObject("rates") ?: return emptyMap()
            val krwPerUsd = rates.optDouble("KRW", Double.NaN)
            if (krwPerUsd.isNaN() || krwPerUsd <= 0.0) return emptyMap()

            val out = LinkedHashMap<String, MarketQuote>()
            out["USD/KRW"] = MarketQuote(
                symbol = "USD/KRW",
                labelKr = "미국 달러",
                formattedPrice = String.format(Locale.US, "%,.1f", krwPerUsd),
                unit = "원"
            )
            val jpyPerUsd = rates.optDouble("JPY", Double.NaN)
            if (!jpyPerUsd.isNaN() && jpyPerUsd > 0.0) {
                val krwPer100Jpy = (krwPerUsd / jpyPerUsd) * 100.0
                out["JPY100/KRW"] = MarketQuote(
                    symbol = "JPY100/KRW",
                    labelKr = "일본 100엔",
                    formattedPrice = String.format(Locale.US, "%,.1f", krwPer100Jpy),
                    unit = "원"
                )
            }
            val eurPerUsd = rates.optDouble("EUR", Double.NaN)
            if (!eurPerUsd.isNaN() && eurPerUsd > 0.0) {
                val krwPerEur = krwPerUsd / eurPerUsd
                out["EUR/KRW"] = MarketQuote(
                    symbol = "EUR/KRW",
                    labelKr = "유로",
                    formattedPrice = String.format(Locale.US, "%,.1f", krwPerEur),
                    unit = "원"
                )
            }
            return out
        }

        internal fun parseCoinbaseBtcUsd(rawJson: String): MarketQuote? {
            val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
            val amount = root.optJSONObject("data")?.optString("amount", "")?.toDoubleOrNull() ?: return null
            if (amount <= 0.0) return null
            return MarketQuote(
                symbol = "BTC/USD",
                labelKr = "비트코인",
                formattedPrice = String.format(Locale.US, "%,.0f", amount),
                unit = "$"
            )
        }
    }

    suspend fun fetchLatest(): MarketTickerSnapshot = withContext(Dispatchers.IO) {
        val quotes = LinkedHashMap<String, MarketQuote>()
        runCatching {
            val req = Request.Builder()
                .url("https://open.er-api.com/v6/latest/USD")
                .header("User-Agent", "FoldBentoLauncher/4.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    quotes.putAll(parseErApiRates(resp.body?.string().orEmpty()))
                }
            }
        }
        runCatching {
            val req = Request.Builder()
                .url("https://api.coinbase.com/v2/prices/BTC-USD/spot")
                .header("User-Agent", "FoldBentoLauncher/4.0")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    parseCoinbaseBtcUsd(resp.body?.string().orEmpty())?.let { quotes[it.symbol] = it }
                }
            }
        }
        val ts = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.of("Asia/Seoul")).format(Instant.now())
        if (quotes.isEmpty()) {
            MarketTickerSnapshot(errorText = "시세 연결 대기 중 · 탭해 새로고침")
        } else {
            MarketTickerSnapshot(quotes = quotes, updatedAtLabel = "$ts 기준")
        }
    }
}
