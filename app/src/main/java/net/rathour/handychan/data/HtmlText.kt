package net.rathour.handychan.data

/** Small helpers for the HTML 4chan sends in subjects and comments. */
object HtmlText {

    fun decodeEntities(s: String): String {
        if (s.indexOf('&') < 0) return s
        val sb = StringBuilder(s.length)
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '&') {
                val semi = s.indexOf(';', i + 1)
                if (semi > i + 1 && semi - i <= 10) {
                    val ent = s.substring(i + 1, semi)
                    val rep: String? = when {
                        ent == "amp" -> "&"
                        ent == "lt" -> "<"
                        ent == "gt" -> ">"
                        ent == "quot" -> "\""
                        ent == "apos" -> "'"
                        ent == "nbsp" -> " "
                        ent.startsWith("#x") || ent.startsWith("#X") -> codePoint(ent.substring(2).toIntOrNull(16))
                        ent.startsWith("#") -> codePoint(ent.substring(1).toIntOrNull())
                        else -> null
                    }
                    if (rep != null) {
                        sb.append(rep)
                        i = semi + 1
                        continue
                    }
                }
            }
            sb.append(c)
            i++
        }
        return sb.toString()
    }

    private fun codePoint(cp: Int?): String? {
        if (cp == null || cp < 1 || cp > 0x10FFFF) return null
        return String(Character.toChars(cp))
    }

    private val tagRegex = Regex("<[^>]*>")
    private val brRegex = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)

    /** Plain one-line text for previews. */
    fun plain(html: String): String {
        if (html.isEmpty()) return ""
        val withBreaks = brRegex.replace(html, " ")
        val noTags = tagRegex.replace(withBreaks, "")
        return decodeEntities(noTags).replace(Regex("\\s+"), " ").trim()
    }
}
