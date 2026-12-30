package com.heimdall.nfcc.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun MarkdownMathText(
    markdown: String,
    textColor: Color,
    accentColor: Color,
    codeBgColor: Color,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val blocks = remember(markdown) { parseMarkdownBlocks(markdown) }
    val bodyStyle = MaterialTheme.typography.bodyMedium.copy(
        color = textColor,
        lineHeight = 22.sp
    )

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        blocks.forEach { block ->
            when (block) {
                is MdBlock.Heading -> {
                    val style = when (block.level) {
                        1 -> MaterialTheme.typography.titleLarge.copy(
                            color = textColor,
                            fontWeight = FontWeight.Bold
                        )
                        2 -> MaterialTheme.typography.titleMedium.copy(
                            color = textColor,
                            fontWeight = FontWeight.SemiBold
                        )
                        else -> MaterialTheme.typography.titleSmall.copy(
                            color = textColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    InlineMarkdownText(
                        text = block.text,
                        style = style,
                        textColor = textColor,
                        accentColor = accentColor,
                        codeBgColor = codeBgColor,
                        onLinkClick = onLinkClick,
                        modifier = Modifier.padding(top = if (block.level == 1) 4.dp else 2.dp)
                    )
                }

                is MdBlock.BulletItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "•",
                            style = bodyStyle.copy(color = accentColor, fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(start = 4.dp)
                        )
                        InlineMarkdownText(
                            text = block.text,
                            style = bodyStyle,
                            textColor = textColor,
                            accentColor = accentColor,
                            codeBgColor = codeBgColor,
                            onLinkClick = onLinkClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.NumberedItem -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "${block.number}.",
                            style = bodyStyle.copy(color = accentColor, fontWeight = FontWeight.SemiBold),
                            modifier = Modifier.padding(start = 2.dp)
                        )
                        InlineMarkdownText(
                            text = block.text,
                            style = bodyStyle,
                            textColor = textColor,
                            accentColor = accentColor,
                            codeBgColor = codeBgColor,
                            onLinkClick = onLinkClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.Blockquote -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Min)
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight()
                                .background(
                                    color = accentColor.copy(alpha = 0.7f),
                                    shape = RoundedCornerShape(2.dp)
                                )
                        )
                        InlineMarkdownText(
                            text = block.text,
                            style = bodyStyle.copy(
                                color = textColor.copy(alpha = 0.85f),
                                fontStyle = FontStyle.Italic
                            ),
                            textColor = textColor.copy(alpha = 0.85f),
                            accentColor = accentColor,
                            codeBgColor = codeBgColor,
                            onLinkClick = onLinkClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                is MdBlock.CodeBlock -> {
                    CodeBlockCard(
                        language = block.language,
                        code = block.code,
                        textColor = textColor,
                        accentColor = accentColor,
                        codeBgColor = codeBgColor
                    )
                }

                is MdBlock.DisplayMath -> {
                    val rendered = remember(block.latex) { latexToUnicode(block.latex) }
                    Surface(
                        color = codeBgColor,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = rendered,
                                color = lerp(textColor, accentColor, 0.25f),
                                fontFamily = FontFamily.Serif,
                                fontStyle = FontStyle.Italic,
                                fontSize = 16.sp,
                                lineHeight = 24.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }

                is MdBlock.Paragraph -> {
                    InlineMarkdownText(
                        text = block.text,
                        style = bodyStyle,
                        textColor = textColor,
                        accentColor = accentColor,
                        codeBgColor = codeBgColor,
                        onLinkClick = onLinkClick
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeBlockCard(
    language: String,
    code: String,
    textColor: Color,
    accentColor: Color,
    codeBgColor: Color
) {
    val context = LocalContext.current
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }

    Surface(
        color = codeBgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = language.ifBlank { "code" },
                    style = MaterialTheme.typography.labelSmall.copy(
                        color = textColor.copy(alpha = 0.6f),
                        fontFamily = FontFamily.Monospace
                    )
                )
                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("code", code))
                        copied = true
                    },
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = if (copied) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                        contentDescription = if (copied) "Copied" else "Copy code",
                        tint = if (copied) accentColor else textColor.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
            Text(
                text = code,
                color = textColor,
                fontFamily = FontFamily.Monospace,
                fontSize = 13.sp,
                lineHeight = 19.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
            )
        }
    }
}

@Composable
private fun InlineMarkdownText(
    text: String,
    style: TextStyle,
    textColor: Color,
    accentColor: Color,
    codeBgColor: Color,
    onLinkClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currentOnLinkClick by rememberUpdatedState(onLinkClick)
    val annotated = remember(text, textColor, accentColor, codeBgColor) {
        buildInlineAnnotatedString(text, textColor, accentColor, codeBgColor) { url ->
            currentOnLinkClick(url)
        }
    }
    Text(
        text = annotated,
        style = style,
        modifier = modifier
    )
}

private sealed interface MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock
    data class BulletItem(val text: String) : MdBlock
    data class NumberedItem(val number: String, val text: String) : MdBlock
    data class Blockquote(val text: String) : MdBlock
    data class CodeBlock(val language: String, val code: String) : MdBlock
    data class DisplayMath(val latex: String) : MdBlock
    data class Paragraph(val text: String) : MdBlock
}

private val HEADING_REGEX = Regex("^(#{1,6})\\s+(.*)$")
private val BULLET_REGEX = Regex("^[-*]\\s+(.*)$")
private val NUMBERED_REGEX = Regex("^(\\d+)\\.\\s+(.*)$")

private fun parseMarkdownBlocks(markdown: String): List<MdBlock> {
    val lines = markdown.replace("\r\n", "\n").split('\n')
    val blocks = mutableListOf<MdBlock>()
    val paragraphBuf = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraphBuf.isNotEmpty()) {
            blocks.add(MdBlock.Paragraph(paragraphBuf.joinToString("\n")))
            paragraphBuf.clear()
        }
    }

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmed = line.trim()

        // Fenced code block
        if (trimmed.startsWith("```")) {
            flushParagraph()
            val lang = trimmed.removePrefix("```").trim()
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trim().startsWith("```")) {
                codeLines.add(lines[i])
                i++
            }
            blocks.add(MdBlock.CodeBlock(lang, codeLines.joinToString("\n")))
            i++
            continue
        }

        // Display math block: $$...$$
        if (trimmed.startsWith("$$")) {
            flushParagraph()
            val afterOpen = trimmed.removePrefix("$$")
            val closeIdx = afterOpen.indexOf("$$")
            if (closeIdx >= 0) {
                val expr = afterOpen.substring(0, closeIdx).trim()
                if (expr.isNotEmpty()) blocks.add(MdBlock.DisplayMath(expr))
                val tail = afterOpen.substring(closeIdx + 2).trim()
                if (tail.isNotEmpty()) paragraphBuf.add(tail)
                i++
                continue
            } else {
                val mathLines = mutableListOf<String>()
                if (afterOpen.isNotBlank()) mathLines.add(afterOpen)
                i++
                while (i < lines.size) {
                    val cur = lines[i]
                    val endIdx = cur.indexOf("$$")
                    if (endIdx >= 0) {
                        val before = cur.substring(0, endIdx)
                        if (before.isNotBlank()) mathLines.add(before)
                        val tail = cur.substring(endIdx + 2).trim()
                        if (tail.isNotEmpty()) paragraphBuf.add(tail)
                        break
                    }
                    mathLines.add(cur)
                    i++
                }
                blocks.add(MdBlock.DisplayMath(mathLines.joinToString("\n").trim()))
                i++
                continue
            }
        }

        // Display math block: \[...\]
        if (trimmed.startsWith("\\[")) {
            flushParagraph()
            val afterOpen = trimmed.removePrefix("\\[")
            val closeIdx = afterOpen.indexOf("\\]")
            if (closeIdx >= 0) {
                val expr = afterOpen.substring(0, closeIdx).trim()
                if (expr.isNotEmpty()) blocks.add(MdBlock.DisplayMath(expr))
                val tail = afterOpen.substring(closeIdx + 2).trim()
                if (tail.isNotEmpty()) paragraphBuf.add(tail)
                i++
                continue
            } else {
                val mathLines = mutableListOf<String>()
                if (afterOpen.isNotBlank()) mathLines.add(afterOpen)
                i++
                while (i < lines.size) {
                    val cur = lines[i]
                    val endIdx = cur.indexOf("\\]")
                    if (endIdx >= 0) {
                        val before = cur.substring(0, endIdx)
                        if (before.isNotBlank()) mathLines.add(before)
                        val tail = cur.substring(endIdx + 2).trim()
                        if (tail.isNotEmpty()) paragraphBuf.add(tail)
                        break
                    }
                    mathLines.add(cur)
                    i++
                }
                blocks.add(MdBlock.DisplayMath(mathLines.joinToString("\n").trim()))
                i++
                continue
            }
        }

        // Blank line
        if (trimmed.isEmpty()) {
            flushParagraph()
            i++
            continue
        }

        // Heading
        HEADING_REGEX.matchEntire(trimmed)?.let { match ->
            flushParagraph()
            val level = match.groupValues[1].length.coerceAtMost(3)
            blocks.add(MdBlock.Heading(level, match.groupValues[2].trim()))
            i++
            continue
        }

        // Blockquote
        if (trimmed.startsWith(">")) {
            flushParagraph()
            val quoteLines = mutableListOf<String>()
            while (i < lines.size && lines[i].trim().startsWith(">")) {
                quoteLines.add(lines[i].trim().removePrefix(">").trimStart())
                i++
            }
            blocks.add(MdBlock.Blockquote(quoteLines.joinToString("\n")))
            continue
        }

        // Bullet list item
        BULLET_REGEX.matchEntire(trimmed)?.let { match ->
            flushParagraph()
            blocks.add(MdBlock.BulletItem(match.groupValues[1]))
            i++
            continue
        }

        // Numbered list item
        NUMBERED_REGEX.matchEntire(trimmed)?.let { match ->
            flushParagraph()
            blocks.add(MdBlock.NumberedItem(match.groupValues[1], match.groupValues[2]))
            i++
            continue
        }

        paragraphBuf.add(line)
        i++
    }

    flushParagraph()
    return blocks
}

private fun buildInlineAnnotatedString(
    text: String,
    textColor: Color,
    accentColor: Color,
    codeBgColor: Color,
    onLinkClick: (String) -> Unit
): AnnotatedString = buildAnnotatedString {
    val mathColor = lerp(textColor, accentColor, 0.35f)
    val linkStyles = TextLinkStyles(
        style = SpanStyle(
            color = accentColor,
            textDecoration = TextDecoration.Underline
        )
    )
    val codeStyle = SpanStyle(
        fontFamily = FontFamily.Monospace,
        background = codeBgColor,
        color = lerp(textColor, accentColor, 0.15f)
    )
    val mathStyle = SpanStyle(
        fontFamily = FontFamily.Serif,
        fontStyle = FontStyle.Italic,
        color = mathColor
    )

    var i = 0
    val len = text.length
    while (i < len) {
        // Inline code: `...`
        if (text[i] == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                pushStyle(codeStyle)
                append(text.substring(i + 1, end))
                pop()
                i = end + 1
                continue
            }
        }

        // Inline LaTeX: \(...\)
        if (i + 1 < len && text[i] == '\\' && text[i + 1] == '(') {
            val end = text.indexOf("\\)", i + 2)
            if (end > i + 2) {
                pushStyle(mathStyle)
                append(latexToUnicode(text.substring(i + 2, end)))
                pop()
                i = end + 2
                continue
            }
        }

        // Inline LaTeX: $...$
        if (text[i] == '$' && (i + 1 >= len || text[i + 1] != '$')) {
            val end = text.indexOf('$', i + 1)
            if (end > i + 1 && !text.substring(i + 1, end).contains('\n')) {
                pushStyle(mathStyle)
                append(latexToUnicode(text.substring(i + 1, end)))
                pop()
                i = end + 1
                continue
            }
        }

        // Bold: **...**
        if (i + 1 < len && text[i] == '*' && text[i + 1] == '*') {
            val end = text.indexOf("**", i + 2)
            if (end > i + 2) {
                pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                append(
                    buildInlineAnnotatedString(
                        text.substring(i + 2, end),
                        textColor,
                        accentColor,
                        codeBgColor,
                        onLinkClick
                    )
                )
                pop()
                i = end + 2
                continue
            }
        }

        // Italic: *...*
        if (text[i] == '*' && i + 1 < len && !text[i + 1].isWhitespace()) {
            val end = text.indexOf('*', i + 1)
            if (end > i + 1 && !text[end - 1].isWhitespace()) {
                pushStyle(SpanStyle(fontStyle = FontStyle.Italic))
                append(
                    buildInlineAnnotatedString(
                        text.substring(i + 1, end),
                        textColor,
                        accentColor,
                        codeBgColor,
                        onLinkClick
                    )
                )
                pop()
                i = end + 1
                continue
            }
        }

        // Markdown link: [label](https://...)
        if (text[i] == '[') {
            val closeBracket = text.indexOf(']', i + 1)
            if (closeBracket > i + 1 && closeBracket + 1 < len && text[closeBracket + 1] == '(') {
                val closeParen = text.indexOf(')', closeBracket + 2)
                if (closeParen > closeBracket + 2) {
                    val label = text.substring(i + 1, closeBracket)
                    val url = text.substring(closeBracket + 2, closeParen).trim()
                    if (url.startsWith("https://") || url.startsWith("http://")) {
                        pushLink(
                            LinkAnnotation.Clickable(
                                tag = url,
                                styles = linkStyles,
                                linkInteractionListener = { onLinkClick(url) }
                            )
                        )
                        append(label)
                        pop()
                        i = closeParen + 1
                        continue
                    }
                }
            }
        }

        // Bare https:// link
        if (text.startsWith("https://", i)) {
            var end = i + 8
            while (end < len && !text[end].isWhitespace()) {
                end++
            }
            while (end > i + 8 && text[end - 1] in ".,;:!?)]}\"'") {
                end--
            }
            val url = text.substring(i, end)
            pushLink(
                LinkAnnotation.Clickable(
                    tag = url,
                    styles = linkStyles,
                    linkInteractionListener = { onLinkClick(url) }
                )
            )
            append(url)
            pop()
            i = end
            continue
        }

        append(text[i])
        i++
    }
}

private val LATEX_SYMBOLS = mapOf(
    // Lowercase Greek
    "alpha" to "α", "beta" to "β", "gamma" to "γ", "delta" to "δ",
    "epsilon" to "ε", "varepsilon" to "ε", "zeta" to "ζ", "eta" to "η",
    "theta" to "θ", "vartheta" to "ϑ", "iota" to "ι", "kappa" to "κ",
    "lambda" to "λ", "mu" to "μ", "nu" to "ν", "xi" to "ξ",
    "omicron" to "ο", "pi" to "π", "varpi" to "ϖ", "rho" to "ρ",
    "sigma" to "σ", "varsigma" to "ς", "tau" to "τ", "upsilon" to "υ",
    "phi" to "φ", "varphi" to "ϕ", "chi" to "χ", "psi" to "ψ", "omega" to "ω",
    // Uppercase Greek
    "Alpha" to "Α", "Beta" to "Β", "Gamma" to "Γ", "Delta" to "Δ",
    "Epsilon" to "Ε", "Zeta" to "Ζ", "Eta" to "Η", "Theta" to "Θ",
    "Iota" to "Ι", "Kappa" to "Κ", "Lambda" to "Λ", "Mu" to "Μ",
    "Nu" to "Ν", "Xi" to "Ξ", "Omicron" to "Ο", "Pi" to "Π",
    "Rho" to "Ρ", "Sigma" to "Σ", "Tau" to "Τ", "Upsilon" to "Υ",
    "Phi" to "Φ", "Chi" to "Χ", "Psi" to "Ψ", "Omega" to "Ω",
    // Operators & symbols
    "sum" to "∑", "prod" to "∏", "int" to "∫", "infty" to "∞",
    "pm" to "±", "mp" to "∓", "times" to "×", "cdot" to "·", "div" to "÷",
    "leq" to "≤", "le" to "≤", "geq" to "≥", "ge" to "≥",
    "neq" to "≠", "ne" to "≠", "approx" to "≈", "equiv" to "≡",
    "to" to "→", "rightarrow" to "→", "leftarrow" to "←",
    "Rightarrow" to "⇒", "Leftarrow" to "⇐", "Leftrightarrow" to "⇔",
    "leftrightarrow" to "↔",
    "in" to "∈", "notin" to "∉", "subset" to "⊂", "subseteq" to "⊆",
    "supset" to "⊃", "supseteq" to "⊇", "cup" to "∪", "cap" to "∩",
    "forall" to "∀", "exists" to "∃", "partial" to "∂", "nabla" to "∇",
    "degree" to "°", "circ" to "°", "propto" to "∝", "sim" to "∼",
    "perp" to "⊥", "parallel" to "∥", "angle" to "∠",
    "therefore" to "∴", "because" to "∵",
    "ldots" to "…", "cdots" to "…", "dots" to "…",
    "langle" to "⟨", "rangle" to "⟩"
)

private val SUPERSCRIPTS = mapOf(
    '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³', '4' to '⁴',
    '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹',
    'n' to 'ⁿ', 'i' to 'ⁱ', '+' to '⁺', '-' to '⁻', '=' to '⁼',
    '(' to '⁽', ')' to '⁾'
)

private val SUBSCRIPTS = mapOf(
    '0' to '₀', '1' to '₁', '2' to '₂', '3' to '₃', '4' to '₄',
    '5' to '₅', '6' to '₆', '7' to '₇', '8' to '₈', '9' to '₉',
    'i' to 'ᵢ', 'n' to 'ₙ', 'm' to 'ₘ', 'j' to 'ⱼ', 'k' to 'ₖ',
    'a' to 'ₐ', 'e' to 'ₑ', 'o' to 'ₒ', 'x' to 'ₓ',
    '+' to '₊', '-' to '₋', '=' to '₌', '(' to '₍', ')' to '₎'
)

private fun readBraceGroup(s: String, start: Int): Pair<String, Int>? {
    if (start >= s.length || s[start] != '{') return null
    var depth = 0
    var i = start
    while (i < s.length) {
        when (s[i]) {
            '{' -> depth++
            '}' -> {
                depth--
                if (depth == 0) {
                    return s.substring(start + 1, i) to (i + 1)
                }
            }
        }
        i++
    }
    return null
}

private fun toScript(raw: String, map: Map<Char, Char>, fallbackPrefix: String): String {
    if (raw.isEmpty()) return ""
    val converted = StringBuilder()
    var allMapped = true
    for (c in raw) {
        val mapped = map[c]
        if (mapped != null) {
            converted.append(mapped)
        } else {
            allMapped = false
            break
        }
    }
    return if (allMapped) converted.toString() else "$fallbackPrefix($raw)"
}

private fun isSimpleToken(s: String): Boolean {
    val t = s.trim()
    return t.length <= 2 && t.none { it.isWhitespace() || it in "+-*/=" }
}

internal fun latexToUnicode(raw: String): String {
    val out = StringBuilder()
    val s = raw.trim()
    var i = 0
    val len = s.length

    while (i < len) {
        val c = s[i]
        when {
            c == '\\' -> {
                if (i + 1 >= len) {
                    i++
                    continue
                }
                val next = s[i + 1]
                when (next) {
                    '\\' -> {
                        out.append('\n')
                        i += 2
                    }
                    '{', '}', '%', '$', '_', '&', '#' -> {
                        out.append(next)
                        i += 2
                    }
                    ',', ';', ':', ' ' -> {
                        out.append(' ')
                        i += 2
                    }
                    '!' -> {
                        i += 2
                    }
                    else -> {
                        var end = i + 1
                        while (end < len && s[end].isLetter()) end++
                        val cmd = s.substring(i + 1, end)
                        i = end

                        when (cmd) {
                            "frac", "dfrac", "tfrac" -> {
                                while (i < len && s[i].isWhitespace()) i++
                                val num = readBraceGroup(s, i)
                                if (num != null) {
                                    i = num.second
                                    while (i < len && s[i].isWhitespace()) i++
                                    val den = readBraceGroup(s, i)
                                    if (den != null) {
                                        i = den.second
                                        val a = latexToUnicode(num.first)
                                        val b = latexToUnicode(den.first)
                                        if (isSimpleToken(a) && isSimpleToken(b)) {
                                            out.append("$a/$b")
                                        } else {
                                            out.append("($a)/($b)")
                                        }
                                    } else {
                                        out.append(latexToUnicode(num.first))
                                    }
                                }
                            }
                            "sqrt" -> {
                                while (i < len && s[i].isWhitespace()) i++
                                val arg = readBraceGroup(s, i)
                                if (arg != null) {
                                    i = arg.second
                                    out.append("√(${latexToUnicode(arg.first)})")
                                } else {
                                    out.append("√")
                                }
                            }
                            "text", "mathrm", "textbf", "mathit", "mathbf" -> {
                                while (i < len && s[i].isWhitespace()) i++
                                val arg = readBraceGroup(s, i)
                                if (arg != null) {
                                    i = arg.second
                                    out.append(arg.first)
                                }
                            }
                            "left", "right" -> {
                                // Drop sizing modifiers
                            }
                            "quad", "qquad" -> out.append("  ")
                            else -> {
                                val sym = LATEX_SYMBOLS[cmd]
                                if (sym != null) {
                                    out.append(sym)
                                } else {
                                    out.append(cmd)
                                }
                            }
                        }
                    }
                }
            }

            c == '^' -> {
                i++
                if (i < len && s[i] == '{') {
                    val grp = readBraceGroup(s, i)
                    if (grp != null) {
                        i = grp.second
                        val inner = grp.first.trim()
                        if (inner == "\\circ" || inner == "\\degree") {
                            out.append('°')
                        } else {
                            out.append(toScript(latexToUnicode(inner), SUPERSCRIPTS, "^"))
                        }
                        continue
                    }
                } else if (i < len) {
                    val ch = s[i++]
                    out.append(SUPERSCRIPTS[ch] ?: "^$ch")
                }
            }

            c == '_' -> {
                i++
                if (i < len && s[i] == '{') {
                    val grp = readBraceGroup(s, i)
                    if (grp != null) {
                        i = grp.second
                        out.append(toScript(latexToUnicode(grp.first), SUBSCRIPTS, "_"))
                        continue
                    }
                } else if (i < len) {
                    val ch = s[i++]
                    out.append(SUBSCRIPTS[ch] ?: "_$ch")
                }
            }

            c == '{' || c == '}' -> {
                // Skip bare grouping braces
                i++
            }

            else -> {
                out.append(c)
                i++
            }
        }
    }

    return out.toString()
        .replace(Regex(" {2,}"), " ")
        .trim()
}
