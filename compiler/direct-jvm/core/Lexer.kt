package org.jetbrains.kotlin.direct

// Tokens that leave no node in the tree. The others have the constants of Kinds.kt.
internal const val END = 0
internal const val LPAR = 214
internal const val RPAR = 215
internal const val COMMA = 216
internal const val LBRACE = 217
internal const val RBRACE = 218
internal const val SEMICOLON = 219
internal const val DOT = 220
internal const val SAFE_ACCESS = 221
internal const val LBRACKET = 222
internal const val RBRACKET = 223
internal const val INTEGER_LITERAL = 224
internal const val CHARACTER_LITERAL = 225
internal const val STRING_PART = 226
internal const val STRING_ESCAPE = 227
internal const val OPEN_QUOTE = 228
internal const val CLOSING_QUOTE = 229
internal const val SHORT_TEMPLATE = 230
internal const val LONG_TEMPLATE = 231
internal const val LONG_TEMPLATE_END = 232
internal const val AND = 233
internal const val KW_NULL = 234
internal const val KW_TRUE = 235
internal const val KW_FALSE = 236
internal const val KW_WHEN = 237
internal const val KW_FOR = 238
internal const val KW_WHILE = 239
internal const val KW_DO = 240
internal const val KW_TRY = 241
internal const val KW_RETURN = 242
internal const val KW_THROW = 243
internal const val KW_BREAK = 244
internal const val KW_CONTINUE = 245
internal const val KW_CATCH = 246
internal const val KW_FINALLY = 247

// Words that the compiler does not support where they are more than a name.
internal const val KW_DYNAMIC = 248
internal const val KW_CONTRACT = 249
internal const val KW_ERROR = 250

/**
 * The tokens of a file, without whitespace and comments. What is rare or wrong
 * ends the work, and the parser of K2 reads the file.
 */
internal open class Lexer {
    /**
     * For each token its kind, the kind of the sign that it starts together
     * with the next one, as in `?.`, and what comes before it.
     */
    @JvmField protected var tokens = IntArray(4096)
    @JvmField protected var from = IntArray(4096)
    @JvmField protected var to = IntArray(4096)

    /** For a parenthesis or bracket that opens, the token that closes it. */
    @JvmField protected var pair = IntArray(4096)
    @JvmField protected var count = 0
    @JvmField protected var text = CharArray(1 shl 16)
    @JvmField protected var length = 0

    /** What comes before the next token. */
    private var before = 0

    /** Open parentheses, brackets, braces and templates, as tokens. */
    private var opens = IntArray(64)
    private var depth = 0

    /** Whether the string around each open template is a raw one. */
    private var raw = BooleanArray(64)

    /** Whether the file has only what is common. */
    protected fun scan(source: String): Boolean {
        length = source.length
        if (text.size < length + SPARE) text = CharArray(length + length / 4 + SPARE)
        source.toCharArray(text, 0, 0, length)
        text.fill('\u0000', length, length + SPARE)
        count = 0
        before = 0
        depth = 0
        val text = text
        var i = 0
        while (true) {
            val c = text[i].code
            if (c >= 128) return false
            when (CLASSES[c].toInt()) {
                SPACE -> i++
                LINE_BREAK -> { before = before or LINE; i++ }
                LETTER -> i = word(i)
                DIGIT_CLASS -> i = number(i)
                else -> i = when (c.toChar()) {
                    '(' -> open(LPAR, i)
                    '[' -> open(LBRACKET, i)
                    '{' -> open(LBRACE, i)
                    ')' -> close(RPAR, LPAR, i)
                    ']' -> close(RBRACKET, LBRACKET, i)
                    '}' -> if (depth > 0 && kind(opens[depth - 1]) == LONG_TEMPLATE) {
                        depth--
                        put(LONG_TEMPLATE_END, i, i + 1)
                        string(i + 1, raw[depth])
                    } else close(RBRACE, LBRACE, i)
                    '.' -> when {
                        text[i + 1] == '.' -> if (text[i + 2] == '<') put(RANGE_UNTIL, i, i + 3) else if (text[i + 2] == '.') STOP else put(RANGE, i, i + 2)
                        text[i + 1] in '0'..'9' -> number(i)
                        else -> {
                            if (count > 0 && kind(count - 1) == QUEST && to[count - 1] == i) join(SAFE_ACCESS)
                            put(DOT, i, i + 1)
                        }
                    }
                    ',' -> put(COMMA, i, i + 1)
                    ';' -> if (text[i + 1] == ';') STOP else put(SEMICOLON, i, i + 1)
                    ':' -> if (text[i + 1] == ':') put(COLONCOLON, i, i + 2) else {
                        if (count > 0 && kind(count - 1) == QUEST && to[count - 1] == i) join(ELVIS)
                        put(COLON, i, i + 1)
                    }
                    '=' -> when {
                        text[i + 1] == '>' -> STOP
                        text[i + 1] != '=' -> put(EQ, i, i + 1)
                        text[i + 2] == '=' -> put(EQEQEQ, i, i + 3)
                        else -> put(EQEQ, i, i + 2)
                    }
                    '!' -> exclamation(i)
                    '<' -> if (text[i + 1] == '=') put(LTEQ, i, i + 2) else put(LT, i, i + 1)
                    '>' -> if (text[i + 1] == '=') put(GTEQ, i, i + 2) else put(GT, i, i + 1)
                    '+' -> if (text[i + 1] == '+') put(PLUSPLUS, i, i + 2) else if (text[i + 1] == '=') put(PLUSEQ, i, i + 2) else put(PLUS, i, i + 1)
                    '-' -> when (text[i + 1]) {
                        '>' -> put(ARROW, i, i + 2)
                        '-' -> put(MINUSMINUS, i, i + 2)
                        '=' -> put(MINUSEQ, i, i + 2)
                        else -> put(MINUS, i, i + 1)
                    }
                    '*' -> if (text[i + 1] == '=') put(MULTEQ, i, i + 2) else put(MUL, i, i + 1)
                    '/' -> when (text[i + 1]) {
                        '/', '*' -> { before = before or COMMENT; commentEnd(i) }
                        '=' -> put(DIVEQ, i, i + 2)
                        else -> put(DIV, i, i + 1)
                    }
                    '%' -> if (text[i + 1] == '=') put(PERCEQ, i, i + 2) else put(PERC, i, i + 1)
                    '&' -> if (text[i + 1] == '&') put(ANDAND, i, i + 2) else put(AND, i, i + 1)
                    '|' -> if (text[i + 1] == '|') put(OROR, i, i + 2) else STOP
                    '?' -> put(QUEST, i, i + 1)
                    '@' -> put(AT, i, i + 1)
                    '"' -> if (text[i + 1] == '"' && text[i + 2] == '"') { put(OPEN_QUOTE, i, i + 3); string(i + 3, true) } else { put(OPEN_QUOTE, i, i + 1); string(i + 1, false) }
                    '\'' -> character(i)
                    '`' -> quoted(i)
                    '\u0000' -> if (i == length) END_OF_FILE else STOP
                    else -> STOP
                }
            }
            if (i < 0) break
        }
        if (i == STOP || depth > 0) return false
        reserve()
        tokens[count] = before or LINE
        from[count] = length
        to[count] = length
        // What looks further ahead finds the end too.
        tokens[count + 1] = LINE
        tokens[count + 2] = LINE
        from[count + 1] = length
        return true
    }

    /** The kind of a token, without the next one. */
    protected fun kind(i: Int): Int = tokens[i] and KIND

    private fun reserve() {
        if (count + SPARE <= tokens.size) return
        val size = tokens.size * 2
        tokens = tokens.copyOf(size)
        from = from.copyOf(size)
        to = to.copyOf(size)
        pair = pair.copyOf(size)
    }

    private fun put(kind: Int, start: Int, end: Int): Int {
        val i = count++
        if (i + SPARE > tokens.size) reserve()
        tokens[i] = kind or (kind shl JOINED) or before
        from[i] = start
        to[i] = end
        before = 0
        return end
    }

    /** The last token and the next one are a sign together. */
    private fun join(kind: Int) {
        tokens[count - 1] = tokens[count - 1] and (KIND shl JOINED).inv() or (kind shl JOINED)
    }

    private fun open(kind: Int, i: Int): Int {
        push(count, false)
        return put(kind, i, i + 1)
    }

    private fun push(token: Int, isRaw: Boolean) {
        if (depth == opens.size) {
            opens = opens.copyOf(depth * 2)
            raw = raw.copyOf(depth * 2)
        }
        raw[depth] = isRaw
        opens[depth++] = token
    }

    private fun close(kind: Int, opening: Int, i: Int): Int {
        if (depth == 0) return STOP
        val at = opens[--depth]
        if (kind(at) != opening) return STOP
        pair[at] = count
        return put(kind, i, i + 1)
    }

    private fun word(start: Int): Int {
        val text = text
        var i = start
        var hash = 0
        while (true) {
            val c = text[i].code
            if (c >= 128) return STOP
            if (CLASSES[c] < LETTER) break
            hash = hash * 31 + c
            i++
        }
        val kind = Words.kind(text, start, i - start, hash)
        return if (kind == KW_AS && text[i] == '?') put(AS_SAFE, start, i + 1) else if (kind == STOP) STOP else put(kind, start, i)
    }

    /** A name in backticks. */
    private fun quoted(start: Int): Int {
        var i = start + 1
        while (text[i] != '`') if (text[i] == '\n' || i == length) return STOP else i++
        return if (i == start + 1) STOP else put(IDENTIFIER, start, i + 1)
    }

    private fun exclamation(i: Int): Int {
        val next = text[i + 1]
        if (next == '=') return if (text[i + 2] == '=') put(EXCLEQEQEQ, i, i + 3) else put(EXCLEQ, i, i + 2)
        if (next == 'i' && (text[i + 2] == 'n' || text[i + 2] == 's')) {
            val after = text[i + 3].code
            if (after >= 128) return STOP
            if (CLASSES[after] < LETTER) return put(if (text[i + 2] == 'n') NOT_IN else NOT_IS, i, i + 3)
        }
        if (count > 0 && kind(count - 1) == EXCL && to[count - 1] == i) join(EXCLEXCL)
        return put(EXCL, i, i + 1)
    }

    private fun digits(start: Int): Int {
        var i = start
        while (text[i] in '0'..'9' || text[i] == '_') i++
        return i
    }

    private fun number(start: Int): Int {
        var i = start
        val second = text[i + 1].lowercaseChar()
        if (text[i] == '0' && (second == 'x' || second == 'b')) {
            i += 2
            if (second == 'b') i = digits(i) else while (text[i] in '0'..'9' || text[i] in 'a'..'f' || text[i] in 'A'..'F' || text[i] == '_') i++
            return put(INTEGER_LITERAL, start, suffix(i))
        }
        i = digits(i)
        var fraction = false
        if (text[i] == '.' && text[i + 1] in '0'..'9') {
            fraction = true
            i = digits(i + 1)
        }
        if (text[i] == 'e' || text[i] == 'E') {
            fraction = true
            i++
            if (text[i] == '+' || text[i] == '-') i++
            i = digits(i)
        }
        if (text[i] == 'f' || text[i] == 'F') {
            fraction = true
            i++
        }
        return if (fraction) put(FLOAT_CONSTANT, start, i) else put(INTEGER_LITERAL, start, suffix(i))
    }

    private fun suffix(start: Int): Int {
        var i = start
        if (text[i] == 'u' || text[i] == 'U') i++
        if (text[i] == 'l' || text[i] == 'L') i++
        return i
    }

    private fun character(start: Int): Int {
        var i = start + 1
        while (text[i] != '\'') {
            if (text[i] == '\\') i++
            if (text[i] == '\n' || text[i].isSurrogate() || i >= length) return STOP
            i++
        }
        return put(CHARACTER_LITERAL, start, i + 1)
    }

    /** Where a comment ends. */
    protected fun commentEnd(start: Int): Int {
        val text = text
        var i = start + 2
        if (text[start + 1] == '/') {
            while (text[i] != '\n' && i < length) i++
            return i
        }
        var depth = 1
        while (i < length) {
            val c = text[i++]
            if (c == '*' && text[i] == '/') {
                i++
                if (--depth == 0) return i
            } else if (c == '/' && text[i] == '*') {
                i++
                depth++
            }
        }
        return STOP
    }

    /** The tokens of a string from [start] to its end or to an expression in it. */
    private fun string(start: Int, isRaw: Boolean): Int {
        val text = text
        var i = start
        while (true) {
            when (text[i]) {
                '"' -> {
                    if (!isRaw) return put(CLOSING_QUOTE, i, i + 1)
                    var end = i
                    while (text[end] == '"') end++
                    if (end - i < 3) i = put(STRING_PART, i, i + 1)
                    else {
                        if (end - i > 3) put(STRING_PART, i, end - 3)
                        return put(CLOSING_QUOTE, end - 3, end)
                    }
                }
                '\n' -> if (isRaw) i = put(STRING_PART, i, i + 1) else return STOP
                '\\' -> i = if (isRaw) put(STRING_PART, i, i + 1) else {
                    val next = text[i + 1]
                    if (next == '\n' || next.isSurrogate() || i + 1 >= length) return STOP
                    put(STRING_ESCAPE, i, if (next == 'u' && (2..5).all { text[i + it].isHex() }) i + 6 else i + 2)
                }
                '$' -> {
                    var end = i
                    while (text[end] == '$') end++
                    val next = text[end]
                    if (next.code >= 128) return STOP
                    val expression = next == '{' || next == '`' || CLASSES[next.code].toInt() == LETTER
                    if (!expression) i = put(STRING_PART, i, end)
                    else {
                        if (end - i > 1) put(STRING_PART, i, end - 1)
                        i = end - 1
                        if (next == '{') {
                            push(count, isRaw)
                            return put(LONG_TEMPLATE, i, i + 2)
                        }
                        put(SHORT_TEMPLATE, i, i + 1)
                        i = if (next == '`') quoted(end) else word(end)
                        if (i < 0) return STOP
                        // Only `this` is an expression there, and the other words of the language are errors.
                        val kind = kind(count - 1)
                        if (kind == AS_SAFE || kind != KW_THIS && !kind.has(NAME)) return STOP
                    }
                }
                else -> {
                    var end = i
                    while (true) {
                        val c = text[end]
                        if (c == '"' || c == '\\' || c == '$' || c == '\n' || c == '\u0000') break
                        end++
                    }
                    if (end == i) return STOP
                    i = put(STRING_PART, i, end)
                }
            }
        }
    }

    private fun Char.isHex() = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

    protected companion object {
        const val KIND = 255
        const val JOINED = 8

        /** The token is not on the line of the one before it. */
        const val LINE = 1 shl 16
        const val COMMENT = 1 shl 17
        private const val SPARE = 8
        internal const val STOP = -1
        private const val END_OF_FILE = -2

        private const val SPACE = 1
        private const val LINE_BREAK = 2
        private const val SIGN = 0

        // The last two are what a name consists of.
        private const val LETTER = 3
        private const val DIGIT_CLASS = 4
        private val CLASSES = ByteArray(128) {
            when (it.toChar()) {
                ' ', '\t', '\u000C' -> SPACE
                '\n' -> LINE_BREAK
                in 'a'..'z', in 'A'..'Z', '_' -> LETTER
                in '0'..'9' -> DIGIT_CLASS
                else -> SIGN
            }.toByte()
        }
    }
}

/** The words of the language. */
private object Words {
    private const val SIZE = 1024
    private val texts = arrayOfNulls<String>(SIZE)
    private val hashes = IntArray(SIZE)
    private val kinds = IntArray(SIZE)

    init {
        for (kind in KW_VAL..KW_DELEGATE) add(kindNames[kind], kind)
        add("null", KW_NULL); add("true", KW_TRUE); add("false", KW_FALSE); add("when", KW_WHEN); add("for", KW_FOR); add("while", KW_WHILE)
        add("do", KW_DO); add("try", KW_TRY); add("return", KW_RETURN); add("throw", KW_THROW); add("break", KW_BREAK); add("continue", KW_CONTINUE)
        add("catch", KW_CATCH); add("finally", KW_FINALLY); add("dynamic", KW_DYNAMIC); add("contract", KW_CONTRACT); add("error", KW_ERROR)
        add("typeof", -1)
    }

    private fun place(hash: Int) = hash xor (hash ushr 10) and SIZE - 1

    private fun add(text: String, kind: Int) {
        var at = place(text.hashCode())
        while (texts[at] != null) at = at + 1 and SIZE - 1
        texts[at] = text
        hashes[at] = text.hashCode()
        kinds[at] = kind
    }

    fun kind(text: CharArray, start: Int, length: Int, hash: Int): Int {
        var at = place(hash)
        while (true) {
            val word = texts[at] ?: return IDENTIFIER
            if (hashes[at] == hash && word.length == length && word.indices.all { word[it] == text[start + it] }) return kinds[at]
            at = at + 1 and SIZE - 1
        }
    }
}

// What a token can be or do in the grammar.
internal const val NAME = 1
internal const val EXPRESSION = 1 shl 1
internal const val STATEMENT = 1 shl 2
internal const val MODIFIER = 1 shl 3
/** Continues an expression on the next line. */
internal const val CONTINUES = 1 shl 4
internal const val TARGET = 1 shl 5
/** Cannot be in the type of a receiver. */
internal const val AFTER_RECEIVER = 1 shl 6
/** After `<` it says that no type arguments follow. */
internal const val NO_TYPE = 1 shl 7
internal const val VARIANCE_WORD = 1 shl 8
internal const val PARAMETER_WORD = 1 shl 9
internal const val TYPE_WORD = 1 shl 10
internal const val DECLARES = 1 shl 11
internal const val ACCESSOR = 1 shl 12

// A word before one of these is no modifier, but the name.
internal const val ENDS_TYPE = 1 shl 13
internal const val ENDS_ENTRY = 1 shl 14
internal const val ENDS_PARAMETER = 1 shl 15
internal const val ENDS_COMPONENT = 1 shl 16
internal const val ENDS_VARIABLE = 1 shl 17
internal const val ENDS_SETTER = 1 shl 18

private val TRAITS = IntArray(256).also { traits ->
    fun set(trait: Int, vararg kinds: Int) = kinds.forEach { traits[it] = traits[it] or trait }
    set(NAME, IDENTIFIER, KW_CONSTRUCTOR, KW_INIT, KW_BY, KW_GET, KW_SET, KW_WHERE, KW_OUT, KW_FIELD, KW_FILE, KW_IMPORT, KW_CATCH, KW_FINALLY, KW_DYNAMIC, KW_CONTRACT, KW_ERROR)
    set(NAME, *(KW_COMPANION..KW_DELEGATE).toList().toIntArray())
    set(MODIFIER, *(KW_COMPANION..KW_ACTUAL).toList().toIntArray(), KW_ERROR, KW_FUN, KW_IN, KW_OUT)
    set(EXPRESSION, MINUS, PLUS, MINUSMINUS, PLUSPLUS, EXCL, EXCLEXCL, COLONCOLON, LPAR, KW_TRUE, KW_FALSE, OPEN_QUOTE, INTEGER_LITERAL, CHARACTER_LITERAL,
        FLOAT_CONSTANT, KW_NULL, LBRACE, KW_FUN, KW_THIS, KW_SUPER, KW_IF, KW_WHEN, KW_TRY, KW_OBJECT, KW_THROW, KW_RETURN, KW_CONTINUE, KW_BREAK, KW_FOR,
        KW_WHILE, KW_DO, AT, LBRACKET)
    for (kind in traits.indices) if (traits[kind] and NAME != 0) set(EXPRESSION, kind)
    for (kind in traits.indices) if (traits[kind] and (EXPRESSION or MODIFIER) != 0) set(STATEMENT, kind)
    set(STATEMENT, KW_VAL, KW_VAR, KW_INTERFACE, KW_CLASS, KW_TYPEALIAS)
    set(CONTINUES, DOT, SAFE_ACCESS, COLON, KW_AS, AS_SAFE, ELVIS, ANDAND, OROR)
    set(TARGET, KW_ALL, KW_FILE, KW_FIELD, KW_GET, KW_SET, KW_PROPERTY, KW_RECEIVER, KW_PARAM, KW_SETPARAM, KW_DELEGATE)
    set(AFTER_RECEIVER, EQ, COLON, LBRACE, RBRACE, KW_BY, KW_TYPEALIAS, KW_INTERFACE, KW_CLASS, KW_OBJECT, KW_FUN, KW_VAL, KW_VAR, KW_PACKAGE)
    set(NO_TYPE, INTEGER_LITERAL, FLOAT_CONSTANT, CHARACTER_LITERAL, OPEN_QUOTE, KW_PACKAGE, KW_AS, KW_TYPEALIAS, KW_INTERFACE, KW_CLASS, KW_THIS, KW_VAL, KW_VAR,
        KW_FUN, KW_FOR, KW_NULL, KW_TRUE, KW_FALSE, KW_IS, KW_THROW, KW_RETURN, KW_BREAK, KW_CONTINUE, KW_OBJECT, KW_IF, KW_TRY, KW_ELSE, KW_WHILE, KW_DO,
        KW_WHEN, RBRACKET, LBRACE, RBRACE, RPAR, PLUSPLUS, MINUSMINUS, EXCLEXCL, PLUS, MINUS, EXCL, DIV, PERC, LTEQ, EQEQEQ, EXCLEQEQEQ, EQEQ, EXCLEQ, ANDAND,
        OROR, SAFE_ACCESS, ELVIS, SEMICOLON, RANGE, RANGE_UNTIL, EQ, MULTEQ, DIVEQ, PERCEQ, PLUSEQ, MINUSEQ, NOT_IN, NOT_IS, COLONCOLON, COLON)
    set(VARIANCE_WORD, KW_IN, KW_OUT)
    set(PARAMETER_WORD, KW_OUT, KW_VARARG)
    set(TYPE_WORD, KW_SUSPEND)
    for (kind in traits.indices) if (traits[kind] and MODIFIER != 0) set(DECLARES or ACCESSOR, kind)
    set(DECLARES, AT, KW_CONTEXT, KW_CLASS, KW_INTERFACE, KW_VAL, KW_VAR, KW_TYPEALIAS, KW_OBJECT, LPAR, LBRACKET)
    set(ACCESSOR, AT, KW_GET, KW_SET, KW_FIELD)
    set(ENDS_TYPE, COMMA, COLON, GT)
    set(ENDS_ENTRY, COMMA, SEMICOLON, RBRACE, LPAR, LBRACE)
    set(ENDS_PARAMETER, COMMA, COLON, EQ, RPAR)
    set(ENDS_COMPONENT, COMMA, RPAR, RBRACKET, COLON, EQ)
    set(ENDS_VARIABLE, KW_IN, RPAR, COLON)
    set(ENDS_SETTER, COMMA, COLON, RPAR)
}

internal fun Int.has(trait: Int): Boolean = TRAITS[this] and trait != 0
