package io.github.feimao999.jotlite.ui.editor

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight

/**
 * Lightweight zero-dependency code block syntax highlighter matching JotLite Desktop's `syntax.rs`.
 */
object CodeSyntaxHighlighter {

    private val cLikeKeywords = setOf(
        "fn", "let", "mut", "pub", "struct", "enum", "impl", "trait", "use", "mod", "match", "if",
        "else", "for", "while", "loop", "return", "break", "continue", "async", "await", "move",
        "const", "static", "type", "where", "Self", "self", "super", "crate", "true", "false",
        "class", "interface", "object", "fun", "val", "var", "when", "is", "in", "null", "void",
        "int", "long", "float", "double", "boolean", "char", "string", "String", "auto", "final",
        "private", "protected", "public", "override", "import", "package", "new", "try", "catch",
        "throw", "throws", "switch", "case", "default", "function", "export", "from", "typeof",
        "func", "defer", "go", "chan", "select", "map",
    )

    private val pythonKeywords = setOf(
        "def", "class", "if", "elif", "else", "for", "while", "return", "import", "from", "as",
        "with", "try", "except", "finally", "raise", "pass", "break", "continue", "lambda",
        "yield", "async", "await", "True", "False", "None", "and", "or", "not", "in", "is", "self",
    )

    private val sqlKeywords = setOf(
        "select", "from", "where", "insert", "into", "values", "update", "set", "delete", "create",
        "table", "index", "drop", "alter", "join", "left", "right", "inner", "outer", "on", "group",
        "by", "order", "asc", "desc", "limit", "offset", "having", "as", "and", "or", "not", "null",
        "primary", "key", "foreign", "references", "distinct", "count", "sum", "avg", "min", "max",
    )

    private val shellKeywords = setOf(
        "if", "then", "else", "elif", "fi", "for", "in", "do", "done", "case", "esac", "while",
        "function", "export", "local", "return", "exit", "echo", "true", "false",
    )

    fun highlight(code: String, language: String, isDark: Boolean): AnnotatedString {
        if (code.isEmpty()) return AnnotatedString("")
        val lang = language.trim().lowercase()
        val kwColor = if (isDark) Color(0xFFC792EA) else Color(0xFF7C3AED)
        val strColor = if (isDark) Color(0xFFC3E88D) else Color(0xFF15803D)
        val numColor = if (isDark) Color(0xFFF78C6C) else Color(0xFFC2410C)
        val commentColor = if (isDark) Color(0xFF697098) else Color(0xFF6B7280)
        val typeColor = if (isDark) Color(0xFF82AAFF) else Color(0xFF1D4ED8)

        val hashComments = lang in setOf("py", "python", "sh", "bash", "zsh", "shell", "yaml", "yml", "toml", "rb", "ruby", "r", "dockerfile", "conf", "ini")
        val dashComments = lang in setOf("sql", "sqlite", "lua", "haskell", "hs")
        val slashComments = !hashComments && !dashComments

        val keywords = when {
            lang in setOf("py", "python") -> pythonKeywords
            lang in setOf("sql", "sqlite") -> sqlKeywords
            lang in setOf("sh", "bash", "zsh", "shell") -> shellKeywords
            else -> cLikeKeywords
        }
        val sqlIgnoreCase = lang in setOf("sql", "sqlite")

        val builder = AnnotatedString.Builder(code)
        var i = 0
        val len = code.length

        while (i < len) {
            val ch = code[i]

            // 1. Line comments
            if ((slashComments && ch == '/' && i + 1 < len && code[i + 1] == '/') ||
                (hashComments && ch == '#') ||
                (dashComments && ch == '-' && i + 1 < len && code[i + 1] == '-')
            ) {
                val nl = code.indexOf('\n', i)
                val end = if (nl == -1) len else nl
                builder.addStyle(SpanStyle(color = commentColor, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }

            // 2. Block comments /* ... */
            if (slashComments && ch == '/' && i + 1 < len && code[i + 1] == '*') {
                val close = code.indexOf("*/", i + 2)
                val end = if (close == -1) len else close + 2
                builder.addStyle(SpanStyle(color = commentColor, fontStyle = FontStyle.Italic), i, end)
                i = end
                continue
            }

            // 3. String literals ("..." or '...')
            if (ch == '"' || ch == '\'') {
                val quote = ch
                var j = i + 1
                while (j < len) {
                    if (code[j] == '\\') {
                        j += 2
                        continue
                    }
                    if (code[j] == quote || code[j] == '\n') {
                        if (code[j] == quote) j++
                        break
                    }
                    j++
                }
                builder.addStyle(SpanStyle(color = strColor), i, j.coerceAtMost(len))
                i = j
                continue
            }

            // 4. Numbers
            if (ch.isDigit() && (i == 0 || !code[i - 1].isLetterOrDigit() && code[i - 1] != '_')) {
                var j = i + 1
                while (j < len && (code[j].isLetterOrDigit() || code[j] == '.' || code[j] == '_')) {
                    j++
                }
                builder.addStyle(SpanStyle(color = numColor), i, j)
                i = j
                continue
            }

            // 5. Identifiers & Keywords
            if (ch.isLetter() || ch == '_') {
                var j = i + 1
                while (j < len && (code[j].isLetterOrDigit() || code[j] == '_')) {
                    j++
                }
                val word = code.substring(i, j)
                val isKw = if (sqlIgnoreCase) keywords.contains(word.lowercase()) else keywords.contains(word)
                if (isKw) {
                    builder.addStyle(SpanStyle(color = kwColor, fontWeight = FontWeight.SemiBold), i, j)
                } else if (word.first().isUpperCase() && word.length > 1) {
                    builder.addStyle(SpanStyle(color = typeColor), i, j)
                }
                i = j
                continue
            }

            i++
        }

        return builder.toAnnotatedString()
    }
}
