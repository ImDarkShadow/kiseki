package com.kiseki.app.util

import android.content.Context
import com.kiseki.app.domain.model.Quote
import org.json.JSONArray

object QuotesManager {
    private var cachedQuotes: List<Quote>? = null

    fun getDailyQuote(context: Context, todayDate: String): Quote {
        val quotes = loadQuotes(context)
        if (quotes.isEmpty()) {
            return Quote("Seneca", "Every new beginning comes from some other beginning's end.")
        }

        var hash = 0
        for (i in todayDate.indices) {
            hash = todayDate[i].code + ((hash shl 5) - hash)
        }
        val index = Math.abs(hash) % quotes.size
        return quotes[index]
    }

    private fun loadQuotes(context: Context): List<Quote> {
        cachedQuotes?.let { return it }

        return try {
            val jsonString = context.assets.open("quotes.json").bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(jsonString)
            val list = mutableListOf<Quote>()
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                list.add(
                    Quote(
                        author = obj.optString("author", "Unknown"),
                        text = obj.optString("text", "")
                    )
                )
            }
            cachedQuotes = list
            list
        } catch (_: Exception) {
            val fallback = listOf(
                Quote("Abraham Lincoln", "The best thing about the future is that it only comes one day at a time."),
                Quote("Marcus Aurelius", "Very little is needed to make a happy life; it is all within yourself.")
            )
            cachedQuotes = fallback
            fallback
        }
    }
}
