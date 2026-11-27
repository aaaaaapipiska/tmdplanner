package com.example.roadmap

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class CurrencyRates(
    val usdToRub: Double = 98.5,
    val eurToRub: Double = 104.5,
    val updatedAt: Long = 0L,
    val source: String = "Базовый"
)

object CurrencyFetcher {

    suspend fun fetchLiveRates(): CurrencyRates? = withContext(Dispatchers.IO) {
        fetchFromOpenErApi() ?: fetchFromCbr()
    }

    private fun fetchFromOpenErApi(): CurrencyRates? {
        return try {
            val body = httpGet("https://open.er-api.com/v6/latest/USD") ?: return null
            val root = JSONObject(body)
            if (root.optString("result") != "success") return null
            val rates = root.getJSONObject("rates")
            val usdRub = rates.getDouble("RUB")
            val usdEur = rates.getDouble("EUR")
            if (usdRub <= 0.0 || usdEur <= 0.0) return null
            CurrencyRates(
                usdToRub = usdRub,
                eurToRub = usdRub / usdEur,
                updatedAt = System.currentTimeMillis(),
                source = "Market Live"
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun fetchFromCbr(): CurrencyRates? {
        return try {
            val body = httpGet("https://www.cbr-xml-daily.ru/daily_json.js") ?: return null
            val root = JSONObject(body)
            val valute = root.getJSONObject("Valute")
            val usdObj = valute.getJSONObject("USD")
            val eurObj = valute.getJSONObject("EUR")
            val usdRub = usdObj.getDouble("Value") / usdObj.optDouble("Nominal", 1.0).coerceAtLeast(1.0)
            val eurRub = eurObj.getDouble("Value") / eurObj.optDouble("Nominal", 1.0).coerceAtLeast(1.0)
            if (usdRub <= 0.0 || eurRub <= 0.0) return null
            CurrencyRates(
                usdToRub = usdRub,
                eurToRub = eurRub,
                updatedAt = System.currentTimeMillis(),
                source = "ЦБ РФ Live"
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun httpGet(urlStr: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 4500
                readTimeout = 4500
                setRequestProperty("User-Agent", "PlannerApp/2.0")
            }
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}

@Composable
fun CurrencyMiniWidget(
    rates: CurrencyRates,
    isRefreshing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalAppPalette.current
    val rateLabel = if (isRefreshing) "..." else "${rates.usdToRub.roundToInt()}₽"

    Box(
        modifier = modifier
            .size(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceElevated)
            .border(1.5.dp, colors.accent.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Default.CurrencyExchange,
                contentDescription = "Конвертер валют",
                tint = colors.accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = rateLabel,
                color = colors.textPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                maxLines = 1
            )
        }
    }
}

private enum class ActiveCurrency { USD, EUR, RUB }

@Composable
fun CurrencyConverterDialog(
    rates: CurrencyRates,
    isRefreshing: Boolean,
    onRefresh: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = LocalAppPalette.current
    var activeCurrency by remember { mutableStateOf(ActiveCurrency.USD) }
    var usdText by remember { mutableStateOf("100") }
    var eurText by remember { mutableStateOf("") }
    var rubText by remember { mutableStateOf("") }

    fun formatMoney(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return ""
        val formatted = String.format(Locale.US, "%.2f", value)
        return if (formatted.endsWith(".00")) formatted.dropLast(3) else formatted
    }

    fun sanitizeInput(raw: String): String {
        val replaced = raw.replace(',', '.')
        var dotSeen = false
        val sb = StringBuilder()
        for (ch in replaced) {
            if (ch.isDigit()) {
                sb.append(ch)
            } else if (ch == '.' && !dotSeen) {
                dotSeen = true
                sb.append(ch)
            }
        }
        return sb.toString().take(12)
    }

    fun recalcFromUsd(input: String) {
        val clean = sanitizeInput(input)
        activeCurrency = ActiveCurrency.USD
        usdText = clean
        val value = clean.toDoubleOrNull()
        if (value == null) {
            eurText = ""
            rubText = ""
        } else {
            val rub = value * rates.usdToRub
            val eur = if (rates.eurToRub > 0) rub / rates.eurToRub else 0.0
            rubText = formatMoney(rub)
            eurText = formatMoney(eur)
        }
    }

    fun recalcFromEur(input: String) {
        val clean = sanitizeInput(input)
        activeCurrency = ActiveCurrency.EUR
        eurText = clean
        val value = clean.toDoubleOrNull()
        if (value == null) {
            usdText = ""
            rubText = ""
        } else {
            val rub = value * rates.eurToRub
            val usd = if (rates.usdToRub > 0) rub / rates.usdToRub else 0.0
            rubText = formatMoney(rub)
            usdText = formatMoney(usd)
        }
    }

    fun recalcFromRub(input: String) {
        val clean = sanitizeInput(input)
        activeCurrency = ActiveCurrency.RUB
        rubText = clean
        val value = clean.toDoubleOrNull()
        if (value == null) {
            usdText = ""
            eurText = ""
        } else {
            val usd = if (rates.usdToRub > 0) value / rates.usdToRub else 0.0
            val eur = if (rates.eurToRub > 0) value / rates.eurToRub else 0.0
            usdText = formatMoney(usd)
            eurText = formatMoney(eur)
        }
    }

    LaunchedEffect(rates) {
        when (activeCurrency) {
            ActiveCurrency.USD -> recalcFromUsd(usdText)
            ActiveCurrency.EUR -> recalcFromEur(eurText)
            ActiveCurrency.RUB -> recalcFromRub(rubText)
        }
    }

    val updatedLabel = remember(rates.updatedAt, rates.source) {
        if (rates.updatedAt == 0L) {
            "Офлайн • базовый курс"
        } else {
            val timeStr = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(rates.updatedAt))
            "${rates.source} • $timeStr"
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.cardDark,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Конвертер валют",
                        color = colors.textPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = updatedLabel,
                        color = if (rates.updatedAt > 0L) colors.success else colors.textMuted,
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderDefault, RoundedCornerShape(10.dp))
                        .clickable(enabled = !isRefreshing) { onRefresh() },
                    contentAlignment = Alignment.Center
                ) {
                    if (isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Обновить курс",
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.surfaceElevated)
                        .border(1.dp, colors.borderDefault, RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "$ 1 = ${String.format(Locale.US, "%.2f", rates.usdToRub)} ₽",
                        color = colors.accent,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        text = "€ 1 = ${String.format(Locale.US, "%.2f", rates.eurToRub)} ₽",
                        color = colors.textPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }

                OutlinedTextField(
                    value = usdText,
                    onValueChange = { recalcFromUsd(it) },
                    label = { Text("USD ($) — Доллар США") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = eurText,
                    onValueChange = { recalcFromEur(it) },
                    label = { Text("EUR (€) — Евро") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rubText,
                    onValueChange = { recalcFromRub(it) },
                    label = { Text("RUB (₽) — Российский рубль") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    colors = traderTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "10$" to { recalcFromUsd("10") },
                        "100$" to { recalcFromUsd("100") },
                        "500$" to { recalcFromUsd("500") },
                        "5000₽" to { recalcFromRub("5000") }
                    ).forEach { (label, action) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(colors.surfaceElevated)
                                .border(1.dp, colors.borderDefault, RoundedCornerShape(8.dp))
                                .clickable(onClick = action)
                                .padding(vertical = 6.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                color = colors.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Закрыть", color = colors.accent, fontWeight = FontWeight.Bold)
            }
        }
    )
}