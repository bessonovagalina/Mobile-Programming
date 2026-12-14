package com.example.astralite.domain.model

import org.json.JSONObject
import java.text.BreakIterator
import java.util.Locale

/** Select a real interpretation from the provider, without inventing predictions. */
object ForecastHighlight {
    fun from(data: JSONObject): String {
        val content = data.optJSONObject("content")
        val personal = data.optJSONObject("personal")
        val transits = personal?.optJSONArray("transits_top")
        val factors = data.optJSONArray("score_factors")
        val candidates = mutableListOf<String>()
        content?.optString("text", "")?.let { candidates.add(it) }
        if (transits != null) for (i in 0 until transits.length()) {
            val explanation = transits.optJSONObject(i)?.optJSONObject("explanation") ?: continue
            val supporting = explanation.optJSONArray("supporting")
            if (supporting != null) for (j in 0 until supporting.length()) {
                candidates.add(supporting.optString(j, ""))
            }
            candidates.add(explanation.optString("main", ""))
        }
        if (factors != null) for (i in 0 until factors.length()) {
            val factor = factors.optJSONObject(i) ?: continue
            if (factor.optString("dimension") != "overall")
                candidates.add(factor.optJSONObject("reason")?.optString("main", "").orEmpty())
        }
        val text = candidates.firstOrNull { it.isNotBlank() && it != "null" }
        if (text != null) {
            val clean = text.trim().replace(Regex("\\s+"), " ")
            val iterator = BreakIterator.getSentenceInstance(Locale.ENGLISH)
            iterator.setText(clean)
            val end = iterator.next()
            val sentence = if (end != BreakIterator.DONE) clean.substring(0, end).trim() else clean
            return if (sentence.length <= 240) sentence else sentence.take(237).substringBeforeLast(' ', sentence.take(237)) + "…"
        }
        val theme = content?.optString("theme", "").orEmpty()
        return if (theme.isNotBlank() && theme != "null") "Your forecast theme: $theme. Explore your personal transits in AstraLite." else "Your personal forecast is ready. Open AstraLite to explore it."
    }
}
