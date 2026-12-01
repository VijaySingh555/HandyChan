package net.rathour.handychan.ui

import androidx.compose.foundation.text.ClickableText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.sp
import net.rathour.handychan.data.HtmlText
import net.rathour.handychan.data.Settings

private val tagRegex = Regex("<(/?)([a-zA-Z0-9]+)([^>]*)>")
private val hereRegex = Regex("^#p(\\d+)$")
private val otherRegex = Regex("^/(\\w+)/thread/(\\d+)(?:#p(\\d+))?")

private fun attr(attrs: String, name: String): String {
    val m = Regex(name + "\\s*=\\s*\"([^\"]*)\"").find(attrs) ?: return ""
    return m.groupValues[1]
}

/** Turns a quote link href into "this:123" (same thread) or "x:board:thread:post". */
private fun quoteTarget(href: String): String {
    val here = hereRegex.find(href)
    if (here != null) return "this:" + here.groupValues[1]
    val other = otherRegex.find(href)
    if (other != null) {
        val post = other.groupValues[3].ifEmpty { other.groupValues[2] }
        return "x:" + other.groupValues[1] + ":" + other.groupValues[2] + ":" + post
    }
    return "none"
}

private val trackedTags = setOf("a", "span", "s", "b", "strong", "i", "em", "u", "pre", "code")

fun buildComment(html: String, hc: HC, reveal: Boolean): AnnotatedString {
    return buildAnnotatedString {
        val stack = ArrayList<Pair<String, Int>>()
        var pos = 0
        for (m in tagRegex.findAll(html)) {
            if (m.range.first > pos) append(HtmlText.decodeEntities(html.substring(pos, m.range.first)))
            pos = m.range.last + 1
            val closing = m.groupValues[1] == "/"
            val tag = m.groupValues[2].lowercase()
            val attrs = m.groupValues[3]

            if (tag == "br") {
                append("\n")
                continue
            }
            if (tag == "wbr") continue
            if (tag !in trackedTags) continue

            if (closing) {
                if (stack.isNotEmpty() && stack[stack.lastIndex].first == tag) {
                    val levels = stack[stack.lastIndex].second
                    repeat(levels) { pop() }
                    stack.removeAt(stack.lastIndex)
                }
                continue
            }

            var levels = 0
            when (tag) {
                "a" -> {
                    val cls = attr(attrs, "class")
                    val href = attr(attrs, "href")
                    if (cls.contains("quotelink")) {
                        pushStringAnnotation("post", quoteTarget(href))
                        levels++
                    }
                    pushStyle(SpanStyle(color = hc.blue, textDecoration = TextDecoration.Underline))
                    levels++
                }
                "span" -> {
                    val cls = attr(attrs, "class")
                    if (cls.contains("deadlink")) {
                        pushStyle(SpanStyle(color = hc.text2, textDecoration = TextDecoration.LineThrough))
                        levels++
                    } else if (cls.contains("quote")) {
                        pushStyle(SpanStyle(color = hc.greentext))
                        levels++
                    }
                }
                "s" -> {
                    pushStringAnnotation("spoiler", "1")
                    levels++
                    if (reveal) {
                        pushStyle(SpanStyle(background = hc.surface3))
                    } else {
                        pushStyle(SpanStyle(color = hc.text, background = hc.text))
                    }
                    levels++
                }
                "b", "strong" -> {
                    pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                    levels++
                }
                "i", "em" -> {
                    pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                    levels++
                }
                "u" -> {
                    pushStyle(SpanStyle(textDecoration = TextDecoration.Underline))
                    levels++
                }
                "pre", "code" -> {
                    pushStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = hc.surface3))
                    levels++
                }
                else -> {}
            }
            stack.add(Pair(tag, levels))
        }
        if (pos < html.length) append(HtmlText.decodeEntities(html.substring(pos)))
        while (stack.isNotEmpty()) {
            repeat(stack[stack.lastIndex].second) { pop() }
            stack.removeAt(stack.lastIndex)
        }
    }
}

/** A post comment. Tapping a quote calls [onPost]; tapping a spoiler reveals it. */
@Composable
fun CommentText(html: String, onPost: (String) -> Unit, modifier: Modifier = Modifier) {
    val hc = LocalHC.current
    var reveal by remember(html) { mutableStateOf(false) }
    val annotated = remember(html, reveal, hc) { buildComment(html, hc, reveal) }
    val size = Settings.postTextSize
    ClickableText(
        text = annotated,
        style = TextStyle(color = hc.text, fontSize = size.sp, lineHeight = (size * 1.4f).sp),
        modifier = modifier,
        onClick = { offset ->
            val posts = annotated.getStringAnnotations("post", offset, offset)
            if (posts.isNotEmpty()) {
                onPost(posts[0].item)
            } else if (annotated.getStringAnnotations("spoiler", offset, offset).isNotEmpty()) {
                reveal = !reveal
            }
        }
    )
}
