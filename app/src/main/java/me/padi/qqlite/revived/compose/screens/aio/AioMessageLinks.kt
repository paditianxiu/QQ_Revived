package me.padi.qqlite.revived.compose.screens.aio

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

internal class AioMessageLinks(val text: String) {
    private val links = webLinks.findAll(text).mapNotNull { match ->
        val label = match.value.trimLinkEnd()
        val url = if (label.startsWith("www.", ignoreCase = true)) "https://$label" else label
        val uri = Uri.parse(url).normalizeScheme()
        if (uri.host.isNullOrBlank()) null else Link(match.range.first, match.range.first + label.length, uri)
    }.toList()

    val urls: List<Uri> = links.map { it.uri }.distinct()
    var origin = Offset.Zero
    var layout: TextLayoutResult? = null

    fun uriAt(windowOffset: Offset): Uri? {
        val result = layout ?: return null
        val local = windowOffset - origin
        if (local.x < 0f || local.y < 0f || local.x >= result.size.width || local.y >= result.size.height) return null
        val offset = result.getOffsetForPosition(local)
        return links.firstOrNull { link ->
            (offset in link.start until link.end && result.getBoundingBox(offset).contains(local)) ||
                (offset - 1 in link.start until link.end && result.getBoundingBox(offset - 1).contains(local))
        }?.uri
    }

    fun annotated(color: Color) = buildAnnotatedString {
        var position = 0
        for (link in links) {
            append(text.substring(position, link.start))
            withStyle(SpanStyle(color = color, textDecoration = TextDecoration.Underline)) {
                append(text.substring(link.start, link.end))
            }
            position = link.end
        }
        append(text.substring(position))
    }

    private data class Link(val start: Int, val end: Int, val uri: Uri)
}

@Composable
internal fun AioLinkedText(
    links: AioMessageLinks,
    contentColor: Color,
    linkColor: Color,
    fontSize: TextUnit,
    modifier: Modifier = Modifier
) {
    val text = remember(links, linkColor) { links.annotated(linkColor) }
    Text(
        text = text,
        modifier = modifier.onGloballyPositioned { links.origin = it.positionInWindow() },
        onTextLayout = { links.layout = it },
        color = contentColor,
        style = MiuixTheme.textStyles.main,
        fontSize = fontSize
    )
}

internal fun Context.openAioWebLink(uri: Uri) {
    val intent = Intent(Intent.ACTION_VIEW, uri)
        .addCategory(Intent.CATEGORY_BROWSABLE)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        .apply { selector = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_BROWSER) }
    try {
        startActivity(intent)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(this, "未找到可打开链接的浏览器", Toast.LENGTH_SHORT).show()
    } catch (_: SecurityException) {
        Toast.makeText(this, "无法打开链接", Toast.LENGTH_SHORT).show()
    }
}

private val webLinks = Regex(
    """(?i)(?<![\p{L}\p{N}_./@])(?:https?://|www\.)[^\s<>"'，。！？；：、（）【】「」《》]+"""
)

private fun String.trimLinkEnd(): String {
    var value = trimEnd('.', ',', ';', ':', '!', '?')
    while (
        (value.endsWith(')') && value.count { it == ')' } > value.count { it == '(' }) ||
        (value.endsWith(']') && value.count { it == ']' } > value.count { it == '[' })
    ) {
        value = value.dropLast(1).trimEnd('.', ',', ';', ':', '!', '?')
    }
    return value
}
