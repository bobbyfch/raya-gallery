package com.limaraya.raya.feature.settings

/** Small, dependency-free model for our bundled release notes and attribution
 *  documents. It understands the specific headings/lists/tables we author;
 *  it is not a web renderer and never fetches markup or images. */
internal data class AboutSourceLink(val label: String, val url: String)
internal data class AboutInline(val text: String, val links: List<AboutSourceLink> = emptyList())

internal sealed interface AboutBlock {
    data class Heading(val title: String) : AboutBlock
    data class Paragraph(val inline: AboutInline, val bullet: Boolean = false) : AboutBlock
    data class TableEntry(val cells: List<AboutInline>) : AboutBlock
}

/** Decode Markdown links with balanced URL parentheses; some Wikimedia source
 *  names contain literal parentheses. Relative repo-doc links remain labels,
 *  while absolute HTTPS attribution links become optional native source actions. */
internal fun aboutInline(input: String): AboutInline {
    val text = StringBuilder()
    val links = mutableListOf<AboutSourceLink>()
    var i = 0
    while (i < input.length) {
        if (input[i] == '[') {
            val labelEnd = input.indexOf(']', i + 1)
            if (labelEnd > i && input.getOrNull(labelEnd + 1) == '(') {
                val start = labelEnd + 2
                var end = start
                var depth = 1
                while (end < input.length && depth > 0) {
                    when (input[end]) {
                        '(' -> depth++
                        ')' -> depth--
                    }
                    if (depth > 0) end++
                }
                if (depth == 0) {
                    val label = input.substring(i + 1, labelEnd)
                        .replace("**", "").replace("`", "")
                    val url = input.substring(start, end)
                    text.append(label)
                    if (url.startsWith("https://")) links += AboutSourceLink(label, url)
                    i = end + 1
                    continue
                }
            }
        }
        // Authored documents use bold emphasis and inline code; retain their
        // actual words and checksum values, but not markup syntax.
        if (input.startsWith("**", i)) {
            i += 2
        } else if (input[i] == '`') {
            i++
        } else {
            text.append(input[i++])
        }
    }
    return AboutInline(text.toString(), links.distinct())
}

internal fun parseAboutDocument(source: String): List<AboutBlock> {
    val result = mutableListOf<AboutBlock>()
    val pending = StringBuilder()
    var pendingBullet = false
    fun flush() {
        if (pending.isNotEmpty()) {
            result += AboutBlock.Paragraph(aboutInline(pending.toString()), pendingBullet)
            pending.clear()
        }
        pendingBullet = false
    }

    // Markdown uses indented line wrapping for long bullet text and a small
    // pipe-delimited lookup table in the Film Lab notice.
    source.lineSequence().forEach { raw ->
        val line = raw.trim()
        when {
            line.isEmpty() -> flush()
            line.startsWith("# ") || line.startsWith("## ") || line.startsWith("### ") -> {
                flush()
                result += AboutBlock.Heading(line.trimStart('#').trim())
            }
            line.startsWith("- ") || line.startsWith("* ") -> {
                flush()
                pendingBullet = true
                pending.append(line.substring(2))
            }
            line.startsWith("|") && line.endsWith("|") -> {
                flush()
                val cells = line.removePrefix("|").removeSuffix("|").split('|').map(String::trim)
                val separator = cells.all { cell -> cell.all { it == '-' || it == ':' } }
                // The header remains explicit in the native table/card
                // semantics instead of being rendered as a fake data row.
                if (!separator && cells.firstOrNull() != "Code") {
                    result += AboutBlock.TableEntry(cells.map(::aboutInline))
                }
            }
            else -> {
                if (pending.isNotEmpty()) pending.append(' ')
                pending.append(line)
            }
        }
    }
    flush()
    return result
}

/** Full legal text is not Markdown; preserve its punctuation and line breaks. */
internal fun parseAboutLegalText(source: String): List<AboutBlock> =
    source.replace("\r\n", "\n").split(Regex("\n[ \t]*\n+"))
        .filter { it.isNotBlank() }
        .map { AboutBlock.Paragraph(AboutInline(it.trim())) }

/** Keep Markdown source citations visible and copyable, but never send a user
 * from About to a raw or GitHub-hosted Markdown document. */
internal fun mayOpenAboutSource(url: String): Boolean {
    val path = url.substringBefore('#').substringBefore('?').lowercase()
    return !path.endsWith(".md") && !path.endsWith(".markdown") && !path.startsWith("https://raw.githubusercontent.com/")
}

internal fun matchesAboutSearch(block: AboutBlock, query: String): Boolean {
    val tokens = query.trim().split(Regex("\\s+")).filter(String::isNotBlank)
    if (tokens.isEmpty()) return true
    fun AboutInline.haystack(): String = text + " " + links.joinToString(" ") { it.label + " " + it.url }
    val text = when (block) {
        is AboutBlock.Heading -> block.title
        is AboutBlock.Paragraph -> block.inline.haystack()
        is AboutBlock.TableEntry -> block.cells.joinToString(" ") { it.haystack() }
    }
    return tokens.all { text.contains(it, ignoreCase = true) }
}
