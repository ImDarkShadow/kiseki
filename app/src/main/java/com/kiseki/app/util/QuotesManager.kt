package com.kiseki.app.util

import android.content.Context
import com.kiseki.app.domain.model.Quote
import org.json.JSONArray

object QuotesManager {
    @Volatile
    private var cachedQuotes: List<Quote>? = null

    fun getDailyQuote(context: Context, todayDate: String): Quote {
        val quotes = loadQuotes(context)
        if (quotes.isEmpty()) {
            return Quote("Seneca", "Every new beginning comes from some other beginning's end.")
        }

        val index = computeStableIndex(todayDate, quotes.size)
        return quotes[index]
    }

    internal fun computeStableIndex(seed: String, size: Int): Int {
        if (size <= 0) return 0
        var hash = 0
        for (i in seed.indices) {
            hash = seed[i].code + ((hash shl 5) - hash)
        }
        return (hash and 0x7FFFFFFF) % size
    }

    private fun loadQuotes(context: Context): List<Quote> {
        cachedQuotes?.let { return it }

        synchronized(this) {
            cachedQuotes?.let { return it }
            val loaded = try {
                val jsonString = context.assets.open("quotes.json").bufferedReader().use { it.readText() }
                val jsonArray = JSONArray(jsonString)
                val list = ArrayList<Quote>(jsonArray.length())
                for (i in 0 until jsonArray.length()) {
                    val obj = jsonArray.getJSONObject(i)
                    list.add(
                        Quote(
                            author = obj.optString("author", "Unknown"),
                            text = obj.optString("text", "")
                        )
                    )
                }
                list
            } catch (_: Exception) {
                listOf(
                    Quote("Abraham Lincoln", "The best thing about the future is that it only comes one day at a time."),
                    Quote("Marcus Aurelius", "Very little is needed to make a happy life; it is all within yourself.")
                )
            }
            cachedQuotes = loaded
            return loaded
        }
    }
}
