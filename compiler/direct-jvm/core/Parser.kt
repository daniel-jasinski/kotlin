package org.jetbrains.kotlin.direct

/**
 * Writes the tree of a file in one pass over its tokens. It follows the rules
 * of K2's parser, and the ranges of the nodes are the same. A file with an
 * error, or with something rare, is left to that parser.
 *
 * Nodes are written after their children. So the left side of an operator needs
 * no place kept for the node around it, and to try something costs little.
 */
internal class Parser : Lexer() {
    /** For each node its kind, its start, its end and the number of nodes in it with itself. */
    private var nodes = IntArray(4 * 4096)
    private var used = 0
    private var free = IntArray(4096)

    private var pos = 0

    /** The kind of the token at [pos]. */
    private var cur = END

    /** Where a token has its kind: [JOINED] when signs such as `?.` count as one, or 0. */
    private var view = JOINED

    /** Whether a new line can end an expression, and [BARE]. */
    private var mode = NEW_LINES

    /** The file is not for this parser. From then on all tokens are the end. */
    private var broken = false

    /** How many attempts to read type arguments are open. */
    private var attempts = 0
    private var missed = false

    /** Whether [tree] has the nodes of the file now. */
    fun parse(source: String, tree: Ast): Boolean {
        if (!scan(source)) return false
        used = 0
        view = JOINED
        mode = NEW_LINES
        broken = false
        attempts = 0
        missed = false
        go(0)
        file()
        if (broken || cur != END) return false
        add(END, 0, length, 0)
        if (free.size < used) free = IntArray(nodes.size / 4)
        return tree.fill(nodes, used, free)
    }

    // Tokens

    private fun go(to: Int) {
        pos = to
        cur = tokens[to] ushr view and KIND
    }

    private fun look(at: Int) {
        view = at
        cur = tokens[pos] ushr at and KIND
    }

    private fun step() = go(if (cur == kind(pos)) pos + 1 else pos + 2)

    /** The kind of the next token. */
    private fun next(): Int = tokens[if (cur == kind(pos)) pos + 1 else pos + 2] ushr view and KIND

    /** Whether the next token is [kind] and nothing is between the two. */
    private fun touches(kind: Int) = kind(pos + 1) == kind && from[pos + 1] == to[pos]

    private fun newline() = mode and NEW_LINES != 0 && tokens[pos] and LINE != 0
    private fun ended() = cur == SEMICOLON || cur == END || newline()

    private fun fail() {
        broken = true
        go(count)
    }

    /** No type is here. In an attempt that means an expression, unless K2 could still find a `>` after the error. */
    private fun miss() {
        if (attempts == 0) return fail()
        var i = pos
        while (true) {
            when (kind(i++)) {
                GT -> return fail()
                LBRACE, RBRACE, END -> break
            }
        }
        missed = true
        go(count)
    }

    /** Back to an earlier token, without the nodes since then. */
    private fun back(token: Int, node: Int) {
        if (broken || missed) return
        used = node
        go(token)
    }

    /** Takes the token. A word is a name here, if it can be one. */
    private fun advance() {
        val kind = if (cur.has(NAME)) IDENTIFIER else cur
        if (kind < LPAR) take(kind) else step()
        if (kind == END) fail()
    }

    /** Takes a word that has a meaning here. */
    private fun word() {
        if (cur < LPAR || cur >= KW_DYNAMIC) take(cur) else step()
    }

    private fun take(kind: Int) {
        val i = pos
        step()
        add(kind, from[i], to[pos - 1], used)
    }

    private fun expect(kind: Int) = if (cur == kind) advance() else fail()

    private fun skip(kind: Int): Boolean {
        if (cur != kind) return false
        advance()
        return true
    }

    private fun name() = if (cur.has(NAME)) take(IDENTIFIER) else fail()

    // Nodes

    private fun add(kind: Int, start: Int, end: Int, first: Int) {
        val at = used * 4
        if (at == nodes.size) nodes = nodes.copyOf(at * 2)
        val nodes = nodes
        nodes[at] = kind
        nodes[at + 1] = start
        nodes[at + 2] = end
        nodes[at + 3] = ++used - first
    }

    /** A node from [token] to here, around the nodes from [first] on. */
    private fun node(kind: Int, token: Int, first: Int) = add(kind, from[token], if (pos == token) from[token] else to[pos - 1], first)

    /** A node with nothing in it that is the end of what comes before. */
    private fun nothing(kind: Int) {
        val at = if (pos == 0) 0 else to[pos - 1]
        add(kind, at, at, used)
    }

    /** A declaration also has the comments that belong to it. */
    private fun declaration(kind: Int, token: Int, first: Int, plainComments: Boolean) {
        if (broken) return
        val start = if (tokens[token] and COMMENT == 0) from[token] else commentsBefore(token, plainComments)
        add(kind, start, commentsAfter(), first)
    }

    // The comments and the whitespace before one token, as starts and as their kinds.
    private var pieces = IntArray(16)
    private var pieceKinds = IntArray(16)

    private fun pieces(token: Int): Int {
        var i = if (token == 0) 0 else to[token - 1]
        val end = from[token]
        var n = 0
        while (i < end) {
            if (n + 1 >= pieces.size) {
                pieces = pieces.copyOf(n * 2)
                pieceKinds = pieceKinds.copyOf(n * 2)
            }
            pieces[n] = i
            if (text[i] != '/') {
                pieceKinds[n] = BLANK
                while (i < end && text[i] != '/') i++
            } else {
                pieceKinds[n] = if (text[i + 1] == '*' && text[i + 2] == '*' && text[i + 3] != '/') DOCUMENTATION else REMARK
                i = commentEnd(i)
            }
            n++
        }
        pieces[n] = end
        return n
    }

    private fun lines(piece: Int): Int {
        var result = 0
        for (i in pieces[piece] until pieces[piece + 1]) if (text[i] == '\n') result++
        return result
    }

    private fun commentsBefore(token: Int, plain: Boolean): Int {
        val n = pieces(token)
        for (i in n - 1 downTo 0) if (pieceKinds[i] == DOCUMENTATION) return pieces[i]
        var result = n
        if (plain) for (i in n - 1 downTo 0) {
            if (pieceKinds[i] == BLANK) { if (lines(i) > 1) break }
            else if (i == 0 || pieceKinds[i - 1] == BLANK && lines(i - 1) > 0) result = i
        }
        return pieces[result]
    }

    /** The end of the last token, or of the comments on its line. */
    private fun commentsAfter(): Int {
        if (tokens[pos] and COMMENT == 0) return to[pos - 1]
        val n = pieces(pos)
        var result = 0
        for (i in 0 until n) when (pieceKinds[i]) {
            BLANK -> if (lines(i) > 0) break
            REMARK -> result = i + 1
            else -> break
        }
        return pieces[result]
    }

    /** The statements of a lambda, with all comments around them. */
    private fun lambdaBody() {
        val token = pos
        val first = used
        statements()
        if (broken) return
        var start = from[token]
        if (tokens[token] and COMMENT != 0) {
            pieces(token)
            start = if (pieceKinds[0] == BLANK) pieces[1] else pieces[0]
        }
        var end = if (pos == token) start else to[pos - 1]
        if (tokens[pos] and COMMENT != 0) {
            val n = pieces(pos)
            end = maxOf(start, if (pieceKinds[n - 1] == BLANK) pieces[n - 1] else pieces[n])
        }
        add(BLOCK, start, end, first)
    }

    // Files

    private fun file() {
        val first = used
        while (cur == AT && kind(pos + 1) == KW_FILE && kind(pos + 2) == COLON) annotation(ANYWHERE)
        if (used > first) node(FILE_ANNOTATION_LIST, 0, first)
        if (cur == KW_PACKAGE) packageDirective() else nothing(PACKAGE_DIRECTIVE)
        if (cur == KW_IMPORT) {
            val token = pos
            val list = used
            while (cur == KW_IMPORT) import()
            node(IMPORT_LIST, token, list)
        } else nothing(IMPORT_LIST)
        while (cur != END) if (!skip(SEMICOLON)) {
            val token = pos
            val node = used
            val kind = common(modifiers(0, MODIFIER, ANYWHERE), NAMED, true)
            if (kind == 0) fail() else declaration(kind, token, node, true)
        }
    }

    private fun packageDirective() {
        val token = pos
        val first = used
        word()
        val name = pos
        val start = used
        while (true) {
            if (newline()) return fail()
            reference()
            if (used > start + 2) node(DOT_QUALIFIED_EXPRESSION, name, start)
            if (!skip(DOT)) break
        }
        skip(SEMICOLON)
        node(PACKAGE_DIRECTIVE, token, first)
    }

    private fun import() {
        val token = pos
        val first = used
        word()
        if (newline()) return fail()
        val name = pos
        val start = used
        reference()
        while (cur == DOT && next() != MUL) {
            advance()
            if (newline()) return fail()
            reference()
            node(DOT_QUALIFIED_EXPRESSION, name, start)
        }
        if (skip(DOT)) {
            advance()
            if (cur == KW_AS) return fail()
        }
        if (cur == KW_AS) {
            val alias = pos
            val node = used
            word()
            if (newline()) return fail()
            name()
            node(IMPORT_ALIAS, alias, node)
        }
        skip(SEMICOLON)
        if (!broken) add(IMPORT_DIRECTIVE, from[token], commentsAfter(), first)
    }

    private fun reference() {
        val token = pos
        name()
        node(REFERENCE_EXPRESSION, token, used - 1)
    }

    // Modifiers and annotations

    /** The result tells whether there are any, and [ENUM] and [COMPANION]. A word before a token that [ends] is a name. */
    private fun modifiers(ends: Int, words: Int, annotations: Int): Int {
        val token = pos
        val first = used
        var place = annotations
        var found = 0
        while (true) {
            if (cur == AT && place != NOWHERE) {
                val start = pos
                val node = used
                if (!annotation(place) && place == IN_TYPE) {
                    // What looked like its arguments are the parameters of a function type.
                    back(start, node)
                    place = IN_TYPE_SPACED
                }
                found = found or ANY
            } else if (cur.has(words)) {
                val next = next()
                if (cur == KW_FUN && next != KW_INTERFACE || next == END || next.has(ends)) break
                if (cur == KW_ENUM) found = found or ENUM
                if (cur == KW_COMPANION) found = found or COMPANION
                found = found or ANY
                word()
            } else if (cur == KW_CONTEXT && place != NOWHERE && next() == LPAR) {
                if (place < IN_TYPE && kind(pos + 2).has(NAME) && kind(pos + 3) == COLON) contextParameters()
                else if (place == LOCAL) break
                else fail()
                found = found or ANY
            } else break
        }
        if (found != 0) node(MODIFIER_LIST, token, first)
        return found
    }

    private fun contextParameters() {
        val token = pos
        val first = used
        word()
        parameters(true)
        node(CONTEXT_PARAMETER_LIST, token, first)
    }

    private fun annotations() {
        while (cur == AT) annotation(ANYWHERE)
    }

    private fun annotation(place: Int): Boolean {
        val token = pos
        val first = used
        if (from[pos + 1] != to[pos]) { fail(); return true }
        advance()
        if (cur.has(TARGET)) {
            if (next() != COLON) { fail(); return true }
            val target = pos
            word()
            node(ANNOTATION_TARGET, target, used - 1)
            advance()
        }
        if (cur != LBRACKET) return entry(token, first, place)
        advance()
        do entry(pos, used, ANYWHERE) while (cur.has(NAME))
        expect(RBRACKET)
        node(ANNOTATION, token, first)
        return true
    }

    /** Reads an annotation from its class on. */
    private fun entry(token: Int, first: Int, place: Int): Boolean {
        val type = pos
        val start = used
        userType()
        node(TYPE_REFERENCE, type, start)
        node(CONSTRUCTOR_CALLEE, type, start)
        typeArguments()
        var complete = true
        if (cur == LPAR && !broken) {
            val next = next()
            if (next != KW_VAL && next != KW_VAR && !(place == IN_TYPE_SPACED && from[pos] != to[pos - 1])) {
                valueArguments()
                complete = place < IN_TYPE || !broken && cur != ARROW
            }
        }
        node(ANNOTATION_ENTRY, token, first)
        return complete
    }

    // Declarations

    /** Reads a declaration after its modifiers. The result is its kind, or 0 if there is none. */
    private fun common(modifiers: Int, naming: Int, member: Boolean): Int {
        when (cur) {
            KW_CLASS, KW_INTERFACE -> {
                classLike(NAMED, false, modifiers and ENUM != 0)
                return CLASS
            }
            KW_OBJECT -> {
                classLike(naming, false, false)
                return OBJECT_DECLARATION
            }
            KW_FUN -> {
                function(false)
                return FUNCTION
            }
            KW_VAL, KW_VAR -> return property(member)
            KW_TYPEALIAS -> {
                typeAlias()
                return TYPEALIAS
            }
            LPAR, LBRACKET -> {
                val next = next()
                if (next == KW_VAL || next == KW_VAR) fail()
            }
            else -> if (member && modifiers and ENUM != 0) fail()
        }
        return 0
    }

    private fun classLike(naming: Int, needsBody: Boolean, isEnum: Boolean) {
        val isObject = cur == KW_OBJECT
        word()
        if (naming == NAMED || cur.has(NAME)) if (naming == NAMELESS) fail() else name()
        val typed = typeParameters()
        val token = pos
        val first = used
        val modifiers = modifiers(0, MODIFIER, ANYWHERE)
        if (modifiers != 0 && cur != LPAR && cur != LBRACE && cur != COLON && cur != KW_CONSTRUCTOR) {
            // They belong to the next declaration.
            back(token, first)
            return
        }
        val constructor = cur == KW_CONSTRUCTOR
        if (constructor) word()
        if (cur == LPAR) {
            valueParameters(true)
            node(PRIMARY_CONSTRUCTOR, token, first)
        } else if (constructor || modifiers != 0) return fail()
        if (skip(COLON)) superTypes()
        if (isObject && cur == KW_WHERE) return fail()
        typeConstraints(typed)
        if (cur == LBRACE) classBody(isEnum) else if (needsBody) fail()
    }

    private fun superTypes() {
        val token = pos
        val first = used
        do {
            val entry = pos
            val start = used
            type(false)
            if (cur == KW_BY) {
                word()
                val outer = mode
                // The brace after the expression is the body of the class.
                mode = mode and NEW_LINES or BARE
                expression()
                mode = outer
                node(DELEGATED_SUPER_TYPE_ENTRY, entry, start)
            } else if (cur == LPAR) {
                node(CONSTRUCTOR_CALLEE, entry, start)
                valueArguments()
                node(SUPER_TYPE_CALL_ENTRY, entry, start)
            } else node(SUPER_TYPE_ENTRY, entry, start)
        } while (skip(COMMA))
        node(SUPER_TYPE_LIST, token, first)
    }

    private fun classBody(isEnum: Boolean) {
        val token = pos
        val first = used
        val outer = mode
        mode = NEW_LINES
        advance()
        if (isEnum && !enumEntries() && cur != RBRACE) return fail()
        while (cur != RBRACE && cur != END) if (!skip(SEMICOLON)) member()
        expect(RBRACE)
        mode = outer
        node(CLASS_BODY, token, first)
    }

    /** Whether a semicolon ends them. */
    private fun enumEntries(): Boolean {
        while (cur != RBRACE) {
            val token = pos
            val first = used
            modifiers(ENDS_ENTRY, MODIFIER, ANYWHERE)
            if (!cur.has(NAME) || cur == KW_CONSTRUCTOR || cur == KW_INIT) {
                back(token, first)
                return skip(SEMICOLON)
            }
            name()
            if (cur == LPAR) {
                val call = pos
                val start = used
                node(USER_TYPE, call, start)
                node(TYPE_REFERENCE, call, start)
                node(CONSTRUCTOR_CALLEE, call, start)
                valueArguments()
                node(SUPER_TYPE_CALL_ENTRY, call, start)
                node(INITIALIZER_LIST, call, start)
            }
            if (cur == LBRACE) classBody(false)
            val comma = skip(COMMA)
            val last = skip(SEMICOLON)
            declaration(ENUM_ENTRY, token, first, true)
            if (last) return true
            if (!comma) return false
        }
        return false
    }

    private fun member() {
        val token = pos
        val first = used
        val modifiers = modifiers(0, MODIFIER, ANYWHERE)
        var kind = common(modifiers, if (modifiers and COMPANION != 0) NAME_ALLOWED else NAMED, true)
        if (kind == 0) when (cur) {
            KW_INIT -> {
                word()
                block()
                kind = CLASS_INITIALIZER
            }
            KW_CONSTRUCTOR -> {
                secondaryConstructor()
                kind = SECONDARY_CONSTRUCTOR
            }
            else -> return fail()
        }
        declaration(kind, token, first, true)
    }

    private fun secondaryConstructor() {
        word()
        if (cur != LPAR) return fail()
        valueParameters(true)
        val calls = skip(COLON)
        val token = pos
        val first = used
        if (calls) {
            if (cur != KW_THIS && cur != KW_SUPER) return fail()
            word()
        }
        node(CONSTRUCTOR_DELEGATION_REFERENCE, token, first)
        if (calls) valueArguments()
        node(CONSTRUCTOR_DELEGATION_CALL, token, first)
        if (cur == LBRACE) block()
    }

    private fun typeAlias() {
        word()
        name()
        typeParameters()
        expect(EQ)
        type(false)
        skip(SEMICOLON)
    }

    private fun property(member: Boolean): Int {
        word()
        val typed = typeParameters()
        look(0)
        val received = receiver()
        val several = cur == LPAR || cur == LBRACKET
        val low = newline() || cur == END
        if (!several) name() else if (received || member) fail() else entries()
        look(JOINED)
        val declared = skip(COLON)
        if (declared) if (several) fail() else type(false)
        typeConstraints(typed)
        if (cur == KW_BY) {
            val token = pos
            val first = used
            word()
            expression()
            node(PROPERTY_DELEGATE, token, first)
        } else if (skip(EQ)) expression()
        else if (low && !declared && !received) fail()
        if (member) accessors()
        return if (several) DESTRUCTURING_DECLARATION else PROPERTY
    }

    private fun accessors() {
        val outer = mode
        mode = NEW_LINES
        val over = skip(SEMICOLON) && newline()
        mode = outer
        if (over) return
        var seen = 0
        while (true) {
            val kind = accessor(seen)
            if (kind == 0) break
            seen = seen or kind
        }
        if (cur == RBRACE || ended()) skip(SEMICOLON) else if (kind(pos - 1) != SEMICOLON) fail()
    }

    private fun accessor(seen: Int): Int {
        if (!cur.has(ACCESSOR) && cur != KW_CONTEXT) return 0
        val token = pos
        val first = used
        modifiers(0, MODIFIER, ANYWHERE)
        val which = when (cur) { KW_GET -> 1; KW_SET -> 2; KW_FIELD -> 4; else -> 0 }
        if (which == 0 || seen and which != 0) {
            back(token, first)
            return 0
        }
        word()
        val kind = if (which == 4) BACKING_FIELD else PROPERTY_ACCESSOR
        if (cur != LPAR && which != 4) {
            if (!cur.has(ACCESSOR) && cur != RBRACE && !ended()) fail()
            declaration(kind, token, first, true)
            return which
        }
        if (which != 4) {
            val list = pos
            val start = used
            val outer = mode
            mode = 0
            advance()
            if (which == 2) {
                val parameter = pos
                val node = used
                modifiers(ENDS_SETTER, MODIFIER, ANYWHERE)
                name()
                if (skip(COLON)) type(false)
                node(VALUE_PARAMETER, parameter, node)
                skip(COMMA)
            }
            expect(RPAR)
            mode = outer
            node(VALUE_PARAMETER_LIST, list, start)
        }
        if (skip(COLON)) type(false)
        if (which != 4) functionBody() else if (skip(EQ)) {
            expression()
            skip(SEMICOLON)
        }
        declaration(kind, token, first, true)
        return which
    }

    private fun functionBody() {
        if (cur == LBRACE) return block()
        expect(EQ)
        expression()
        skip(SEMICOLON)
    }

    /** Whether there is one. A [nameless] one in an expression ends at the name of another. */
    private fun function(nameless: Boolean): Boolean {
        word()
        if (cur == RBRACE) fail()
        var typed = typeParameters()
        look(0)
        receiver()
        if (cur.has(NAME)) {
            if (nameless) {
                look(JOINED)
                return false
            }
            name()
        }
        look(JOINED)
        if (cur == LT) {
            if (typed) fail()
            typed = typeParameters()
        }
        if (cur != LPAR) { fail(); return true }
        valueParameters(false)
        if (skip(COLON)) type(false)
        if (cur == KW_CONTRACT) fail()
        typeConstraints(typed)
        if (cur == KW_CONTRACT) fail()
        if (!skip(SEMICOLON) && (cur == EQ || cur == LBRACE)) functionBody()
        return true
    }

    /** Reads the type before the last dot in front of a name. */
    private fun receiver(): Boolean {
        if (cur == AT) { fail(); return false }
        val dot = if (cur == LPAR) dotAfterParenthesis() else lastDot()
        if (dot < 0) return false
        val kept = tokens[dot]
        tokens[dot] = kept and (KIND or (KIND shl JOINED)).inv()
        type(true)
        tokens[dot] = kept
        if (broken) return true
        if (pos != dot) fail() else {
            go(pos)
            advance()
        }
        return true
    }

    private fun lastDot(): Int {
        var result = -1
        var open = 0
        var i = pos
        while (true) {
            val kind = kind(i)
            if (kind == END) return result
            if (open == 0) {
                if (kind == DOT) result = i
                if (kind.has(AFTER_RECEIVER) || kind == LPAR) return result
                if (kind.has(NAME)) when (kind(i + 1)) { LT, DOT, QUEST -> {}; else -> return result }
            }
            open += nesting(kind)
            i++
        }
    }

    private fun dotAfterParenthesis(): Int {
        var open = 0
        var i = pos
        while (true) {
            val kind = kind(i)
            if (kind == END) return -1
            if (open == 0) {
                if (kind == DOT) return i
                if (kind != QUEST && kind != LPAR && kind != RPAR) return -1
            }
            open += nesting(kind)
            i++
        }
    }

    private fun nesting(kind: Int) = when (kind) {
        LPAR, LT, LBRACE, LBRACKET -> 1
        RPAR, GT, RBRACE, RBRACKET -> -1
        else -> 0
    }

    private fun typeParameters(): Boolean {
        if (cur != LT) return false
        val token = pos
        val first = used
        val outer = mode
        mode = 0
        advance()
        do {
            if (cur == GT && kind(pos - 1) == COMMA) break
            val parameter = pos
            val start = used
            modifiers(ENDS_TYPE, MODIFIER, ANYWHERE)
            if (cur == KW_WHERE) return true.also { fail() }
            name()
            if (skip(COLON)) type(false)
            node(TYPE_PARAMETER, parameter, start)
        } while (skip(COMMA))
        expect(GT)
        mode = outer
        node(TYPE_PARAMETER_LIST, token, first)
        return true
    }

    private fun typeConstraints(typed: Boolean) {
        if (cur != KW_WHERE) return
        if (!typed) return fail()
        word()
        val token = pos
        val first = used
        do {
            val constraint = pos
            val start = used
            annotations()
            reference()
            expect(COLON)
            type(false)
            node(TYPE_CONSTRAINT, constraint, start)
        } while (skip(COMMA))
        node(TYPE_CONSTRAINT_LIST, token, first)
    }

    private fun valueParameters(needType: Boolean) {
        val token = pos
        val first = used
        parameters(needType)
        node(VALUE_PARAMETER_LIST, token, first)
    }

    private fun parameters(needType: Boolean) {
        val outer = mode
        mode = 0
        advance()
        while (cur != RPAR && cur != END) {
            valueParameter(needType)
            if (!skip(COMMA)) break
        }
        expect(RPAR)
        mode = outer
    }

    private fun valueParameter(needType: Boolean) {
        val token = pos
        val first = used
        modifiers(ENDS_PARAMETER, MODIFIER, ANYWHERE)
        if (cur == KW_VAL || cur == KW_VAR) word()
        name()
        if (skip(COLON)) type(false) else if (needType) fail()
        if (skip(EQ)) expression()
        declaration(VALUE_PARAMETER, token, first, false)
    }

    /** The names in the parentheses or brackets that take a value apart. */
    private fun entries() {
        val closing = if (cur == LPAR) RPAR else RBRACKET
        val next = next()
        if (next == KW_VAL || next == KW_VAR) return fail()
        val outer = mode
        mode = 0
        advance()
        // K2 takes it for the one of a loop.
        if (cur == KW_IN) return fail()
        do {
            if (cur == closing && kind(pos - 1) == COMMA) break
            val token = pos
            val first = used
            modifiers(ENDS_COMPONENT, MODIFIER, ANYWHERE)
            name()
            if (skip(COLON)) type(false)
            if (cur == EQ) return fail()
            node(DESTRUCTURING_DECLARATION_ENTRY, token, first)
        } while (skip(COMMA))
        expect(closing)
        mode = outer
    }

    private fun destructuring() {
        val token = pos
        val first = used
        entries()
        node(DESTRUCTURING_DECLARATION, token, first)
    }

    // Types

    /** A [plain] one is no intersection. */
    private fun type(plain: Boolean) {
        val token = pos
        val first = used
        typeContent(plain)
        node(TYPE_REFERENCE, token, first)
    }

    private fun typeContent(plain: Boolean) {
        if (cur == AT || cur == KW_SUSPEND) modifiers(0, TYPE_WORD, IN_TYPE)
        val token = pos
        val first = used
        var ready = false
        if (cur.has(NAME)) {
            if (cur == KW_DYNAMIC || cur == KW_CONTEXT && next() == LPAR) return fail()
            userType()
        } else if (cur == LPAR) {
            val closing = pair[pos]
            if (kind(closing + 1) == ARROW) {
                functionType(token, first)
                ready = true
            } else {
                if (closing == pos + 2 && kind(closing + 1).has(NAME) && isPlatformWord(pos + 1)) return fail()
                advance()
                typeContent(false)
                if (cur == RPAR) advance() else miss()
            }
        } else return miss()
        if (kind(pos) == QUEST) {
            val outer = view
            look(0)
            while (cur == QUEST && !touches(COLON)) {
                advance()
                node(NULLABLE_TYPE, token, first)
            }
            look(outer)
        }
        if (cur == AND && !plain) {
            node(TYPE_REFERENCE, token, first)
            advance()
            type(false)
            node(INTERSECTION_TYPE, token, first)
        } else if (cur == DOT && !ready) {
            node(TYPE_REFERENCE, token, first)
            node(FUNCTION_TYPE_RECEIVER, token, first)
            advance()
            if (cur == LPAR) functionType(token, first) else miss()
        }
    }

    /** K2 reads `(Mutable)List` as an error in the notation for types of Java. */
    private fun isPlatformWord(i: Int) = String(text, from[i], to[i] - from[i]).let { it == "Mutable" || it == "out" }

    private fun functionType(token: Int, first: Int) {
        val list = pos
        val start = used
        val outer = mode
        mode = 0
        advance()
        while (cur != RPAR && cur != END) {
            functionTypeParameter()
            if (cur == COMMA) advance() else break
        }
        if (cur == RPAR) advance() else miss()
        mode = outer
        node(VALUE_PARAMETER_LIST, list, start)
        if (cur == ARROW) advance() else miss()
        type(false)
        node(FUNCTION_TYPE, token, first)
    }

    private fun functionTypeParameter() {
        val token = pos
        val first = used
        modifiers(ENDS_PARAMETER, MODIFIER, ANYWHERE)
        if (cur == KW_VAL || cur == KW_VAR) return miss()
        if (cur.has(NAME) && next() == COLON) {
            name()
            advance()
            type(false)
            if (skip(EQ)) expression()
        } else {
            back(token, first)
            modifiers(ENDS_PARAMETER, PARAMETER_WORD, NOWHERE)
            type(false)
        }
        if (!missed) declaration(VALUE_PARAMETER, token, first, false)
    }

    private fun userType() {
        val token = pos
        val first = used
        while (true) {
            if (!cur.has(NAME)) return miss()
            reference()
            typeArguments()
            if (cur == EXCL) return fail()
            if (cur != DOT || next() == LPAR) break
            node(USER_TYPE, token, first)
            advance()
        }
        node(USER_TYPE, token, first)
    }

    private fun typeArguments() {
        if (cur != LT) return
        val token = pos
        val first = used
        if (!typeProjections()) return miss()
        node(TYPE_ARGUMENT_LIST, token, first)
    }

    /** Whether they end with `>`. */
    private fun typeProjections(): Boolean {
        val outer = mode
        mode = 0
        advance()
        while (true) {
            val token = pos
            val first = used
            if (cur == KW_IN || cur == KW_OUT) modifiers(ENDS_TYPE, VARIANCE_WORD, NOWHERE)
            if (cur == MUL) advance() else type(false)
            node(TYPE_PROJECTION, token, first)
            if (cur != COMMA) break
            advance()
            if (cur == GT) break
        }
        val complete = cur == GT
        if (complete) advance()
        mode = outer
        return complete
    }

    /** What follows `<` in an expression are type arguments only if they are complete. */
    private fun callTypeArguments(): Boolean {
        if (next().has(NO_TYPE)) return false
        val token = pos
        val first = used
        val outer = mode
        attempts++
        val complete = typeProjections()
        attempts--
        if (missed) {
            missed = false
            mode = outer
            back(token, first)
            return false
        }
        if (complete) node(TYPE_ARGUMENT_LIST, token, first) else back(token, first)
        return complete
    }

    // Statements

    private fun block() {
        val token = pos
        val first = used
        val outer = mode
        mode = NEW_LINES
        expect(LBRACE)
        statements()
        expect(RBRACE)
        mode = outer
        node(BLOCK, token, first)
    }

    private fun statements() {
        while (skip(SEMICOLON)) {}
        while (cur != RBRACE && cur != END) {
            if (!cur.has(STATEMENT)) return fail()
            if (!localDeclaration(false)) blockExpression()
            if (cur == SEMICOLON) while (skip(SEMICOLON)) {}
            else if (cur != RBRACE && cur != END && !newline()) return fail()
        }
    }

    /** Whether there is one. After a new line it can only be a function without a name. */
    private fun localDeclaration(namelessOnly: Boolean): Boolean {
        if (!cur.has(DECLARES)) return false
        val token = pos
        val first = used
        val modifiers = modifiers(0, MODIFIER, LOCAL)
        val kind = if (namelessOnly) { if (cur == KW_FUN && function(true)) FUNCTION else 0 }
        else if (cur == KW_OBJECT && next().let { it == COLON || it == LBRACE }) 0
        else common(modifiers, NAMED, false)
        if (kind == 0) {
            back(token, first)
            return false
        }
        declaration(kind, token, first, kind != PROPERTY && kind != DESTRUCTURING_DECLARATION)
        return true
    }

    private fun blockExpression() {
        if (cur != AT) return expression()
        val token = pos
        val first = used
        annotations()
        if (!newline()) {
            back(token, first)
            return expression()
        }
        blockExpression()
        node(ANNOTATED_EXPRESSION, token, first)
    }

    /** What an `if` or a loop runs: braces are a block here. */
    private fun body() {
        if (!lambda(true)) blockExpression()
    }

    // Expressions

    private fun expression() {
        if (cur.has(EXPRESSION)) binary(ASSIGNMENT) else fail()
    }

    /** Reads operators that bind at least as strongly as [weakest]. The result is how strongly the last one binds. */
    private fun binary(weakest: Int): Int {
        val token = pos
        val first = used
        prefix()
        var strongest = 0
        while (cur.has(CONTINUES) || !newline()) {
            val binding = BINDINGS[cur].toInt()
            if (binding > weakest || binding < strongest) break
            val operator = cur
            operator()
            when (operator) {
                KW_AS, AS_SAFE -> {
                    type(true)
                    strongest = CAST
                    node(BINARY_WITH_TYPE, token, first)
                }
                KW_IS, NOT_IS -> {
                    type(true)
                    strongest = binding
                    node(IS_EXPRESSION, token, first)
                }
                else -> {
                    strongest = binary(binding - 1)
                    node(BINARY_EXPRESSION, token, first)
                }
            }
        }
        return strongest
    }

    private fun operator() {
        val token = pos
        val first = used
        advance()
        node(OPERATION_REFERENCE, token, first)
    }

    private fun atLabel() = cur.has(NAME) && touches(AT)

    private fun prefix() {
        if (cur == AT) {
            if (localDeclaration(false)) return
            val token = pos
            val first = used
            annotations()
            prefix()
            return node(ANNOTATED_EXPRESSION, token, first)
        }
        if (atLabel()) {
            val token = pos
            val first = used
            label()
            prefix()
            return node(LABELED_EXPRESSION, token, first)
        }
        when (kind(pos)) {
            MINUS, PLUS, MINUSMINUS, PLUSPLUS, EXCL -> {
                val token = pos
                val first = used
                val outer = view
                look(0)
                operator()
                look(outer)
                prefix()
                node(PREFIX_EXPRESSION, token, first)
            }
            else -> postfix()
        }
    }

    /** A name and `@`, or the other way round. */
    private fun label() {
        val token = pos
        val first = used
        advance()
        advance()
        node(LABEL, token, first)
        node(LABEL_QUALIFIER, token, first)
    }

    private fun labelReference() {
        if (cur != AT || newline()) return
        if (from[pos] != to[pos - 1] || from[pos + 1] != to[pos] || !kind(pos + 1).has(NAME)) return fail()
        label()
    }

    private fun postfix() {
        val token = pos
        val first = used
        if (cur != COLONCOLON) atom() else {
            doubleColon(token, first)
        }
        while (cur.has(CONTINUES) || !newline()) {
            when (cur) {
                LBRACKET -> {
                    if (next() == RBRACKET) return fail()
                    elements(INDICES)
                    node(ARRAY_ACCESS_EXPRESSION, token, first)
                }
                DOT, SAFE_ACCESS -> {
                    val kind = if (cur == DOT) DOT_QUALIFIED_EXPRESSION else SAFE_ACCESS_EXPRESSION
                    step()
                    val selector = pos
                    val start = used
                    atom()
                    if (!newline() && callSuffix()) node(CALL_EXPRESSION, selector, start)
                    node(kind, token, first)
                }
                PLUSPLUS, MINUSMINUS, EXCLEXCL -> {
                    operator()
                    node(POSTFIX_EXPRESSION, token, first)
                }
                else -> if (callSuffix()) node(CALL_EXPRESSION, token, first) else {
                    if (cur == QUEST) {
                        var i = pos
                        while (tokens[i] ushr view and KIND == QUEST) i++
                        if (tokens[i] ushr view and KIND != COLONCOLON) return
                        while (cur == QUEST) advance()
                    }
                    if (cur != COLONCOLON) return
                    doubleColon(token, first)
                }
            }
        }
    }

    private fun doubleColon(token: Int, first: Int) {
        advance()
        if (cur == KW_CLASS) {
            word()
            return node(CLASS_LITERAL_EXPRESSION, token, first)
        }
        reference()
        if (cur == LT || cur == LPAR && !newline()) return fail()
        node(CALLABLE_REFERENCE_EXPRESSION, token, first)
    }

    private fun callSuffix(): Boolean {
        if (lambdaArguments()) return true
        if (cur == LPAR) valueArguments()
        else if (cur == LT) {
            if (!callTypeArguments()) return false
            if (cur == LPAR && !newline()) valueArguments()
        } else return false
        lambdaArguments()
        return true
    }

    private fun lambdaArguments(): Boolean {
        if (mode and BARE != 0) return false
        var found = false
        while (true) {
            val token = pos
            val first = used
            if (!lambda(false)) return found
            node(LAMBDA_ARGUMENT, token, first)
            found = true
        }
    }

    /** Reads a lambda with its annotations and its label, or a block where one [canBeBlock]. */
    private fun lambda(canBeBlock: Boolean): Boolean {
        if (cur != LBRACE && cur != AT && !atLabel()) return false
        val token = pos
        val first = used
        annotations()
        val annotated = pos > token
        val start = pos
        val node = used
        val labeled = atLabel()
        if (labeled) label()
        if (cur != LBRACE) {
            back(token, first)
            return false
        }
        braces(canBeBlock)
        if (labeled) node(LABELED_EXPRESSION, start, node)
        if (annotated) node(ANNOTATED_EXPRESSION, token, first)
        return true
    }

    private fun braces(canBeBlock: Boolean) {
        val token = pos
        val first = used
        val outer = mode
        mode = NEW_LINES
        advance()
        val next = if (cur == LPAR || cur == LBRACKET) kind(pair[pos] + 1) else if (cur.has(NAME)) next() else END
        val parameters = cur == ARROW || next == ARROW || next == COMMA || next == COLON
        if (parameters) {
            lambdaParameters()
            expect(ARROW)
        } else if (canBeBlock) {
            statements()
            expect(RBRACE)
            mode = outer
            return node(BLOCK, token, first)
        }
        lambdaBody()
        expect(RBRACE)
        mode = outer
        node(FUNCTION_LITERAL, token, first)
        node(LAMBDA_EXPRESSION, token, first)
    }

    private fun lambdaParameters() {
        val list = pos
        val first = used
        while (cur != ARROW && cur != END) {
            val token = pos
            val start = used
            if (cur == LPAR || cur == LBRACKET) destructuring() else name()
            if (skip(COLON)) type(false)
            node(VALUE_PARAMETER, token, start)
            if (!skip(COMMA)) break
        }
        node(VALUE_PARAMETER_LIST, list, first)
    }

    private fun valueArguments() {
        if (cur != LPAR) return fail()
        val token = pos
        val first = used
        val outer = mode
        mode = 0
        advance()
        while (cur != RPAR && cur != END) {
            val argument = pos
            val start = used
            if (cur.has(NAME) && next() == EQ) {
                reference()
                node(VALUE_ARGUMENT_NAME, argument, start)
                advance()
            }
            skip(MUL)
            expression()
            node(VALUE_ARGUMENT, argument, start)
            if (!skip(COMMA)) break
        }
        expect(RPAR)
        mode = outer
        node(VALUE_ARGUMENT_LIST, token, first)
    }

    private fun elements(kind: Int) {
        val token = pos
        val first = used
        val outer = mode
        mode = 0
        advance()
        while (cur != RBRACKET && cur != END) {
            expression()
            if (!skip(COMMA)) break
        }
        expect(RBRACKET)
        mode = outer
        node(kind, token, first)
    }

    private fun atom() {
        val token = pos
        val first = used
        when (cur) {
            OPEN_QUOTE -> return string()
            LBRACKET -> return elements(COLLECTION_LITERAL_EXPRESSION)
            LBRACE -> return braces(false)
            LPAR -> {
                val outer = mode
                mode = 0
                advance()
                expression()
                expect(RPAR)
                mode = outer
                node(PARENTHESIZED, token, first)
            }
            INTEGER_LITERAL -> { step(); node(INTEGER_CONSTANT, token, first) }
            FLOAT_CONSTANT -> { advance(); node(FLOAT_CONSTANT, token, first) }
            CHARACTER_LITERAL -> { step(); node(CHARACTER_CONSTANT, token, first) }
            KW_TRUE, KW_FALSE -> { step(); node(BOOLEAN_CONSTANT, token, first) }
            KW_NULL -> { step(); node(NULL, token, first) }
            KW_THIS -> {
                word()
                node(REFERENCE_EXPRESSION, token, first)
                labelReference()
                node(THIS_EXPRESSION, token, first)
            }
            KW_SUPER -> {
                word()
                node(REFERENCE_EXPRESSION, token, first)
                if (cur == LT) {
                    val outer = mode
                    mode = 0
                    advance()
                    type(false)
                    expect(GT)
                    mode = outer
                }
                labelReference()
                node(SUPER_EXPRESSION, token, first)
            }
            KW_OBJECT -> {
                classLike(NAMELESS, true, false)
                node(OBJECT_DECLARATION, token, first)
                node(OBJECT_LITERAL, token, first)
            }
            KW_THROW -> {
                step()
                expression()
                node(THROW, token, first)
            }
            KW_RETURN -> {
                step()
                labelReference()
                if (cur.has(EXPRESSION) && !newline()) expression()
                node(RETURN, token, first)
            }
            KW_BREAK, KW_CONTINUE -> {
                val kind = if (cur == KW_BREAK) BREAK else CONTINUE
                step()
                labelReference()
                node(kind, token, first)
            }
            KW_IF -> ifElse()
            KW_WHEN -> whenEntries()
            KW_TRY -> tryCatch()
            KW_FOR -> forLoop()
            KW_WHILE -> {
                step()
                condition()
                loopBody()
                node(WHILE, token, first)
            }
            KW_DO -> {
                step()
                if (cur != KW_WHILE) loopBody()
                if (cur != KW_WHILE) return fail()
                step()
                condition()
                node(DO_WHILE, token, first)
            }
            KW_CLASS, KW_INTERFACE, KW_FUN, KW_VAL, KW_VAR, KW_TYPEALIAS -> if (!localDeclaration(newline())) fail()
            else -> reference()
        }
    }

    private fun string() {
        val token = pos
        val first = used
        step()
        while (true) {
            val part = pos
            val start = used
            when (cur) {
                STRING_PART -> { step(); node(LITERAL_STRING_TEMPLATE_ENTRY, part, start) }
                STRING_ESCAPE -> { step(); node(ESCAPE_STRING_TEMPLATE_ENTRY, part, start) }
                SHORT_TEMPLATE -> {
                    step()
                    val name = pos
                    if (cur == KW_THIS) {
                        word()
                        node(REFERENCE_EXPRESSION, name, start)
                        node(THIS_EXPRESSION, name, start)
                    } else reference()
                    node(SHORT_STRING_TEMPLATE_ENTRY, part, start)
                }
                LONG_TEMPLATE -> {
                    step()
                    expression()
                    expect(LONG_TEMPLATE_END)
                    node(LONG_STRING_TEMPLATE_ENTRY, part, start)
                }
                else -> break
            }
        }
        expect(CLOSING_QUOTE)
        node(STRING_TEMPLATE, token, first)
    }

    private fun condition() {
        val outer = mode
        mode = 0
        expect(LPAR)
        val token = pos
        val first = used
        expression()
        node(CONDITION, token, first)
        expect(RPAR)
        mode = outer
    }

    private fun loopBody() {
        val token = pos
        val first = used
        if (cur != SEMICOLON) body()
        node(BODY, token, first)
    }

    private fun ifElse() {
        val token = pos
        val first = used
        word()
        condition()
        val then = pos
        val start = used
        if (cur != KW_ELSE && cur != SEMICOLON) body()
        if (cur == SEMICOLON && next() == KW_ELSE) step()
        node(THEN, then, start)
        if (cur == KW_ELSE && next() != ARROW) {
            word()
            val other = pos
            val node = used
            if (cur != SEMICOLON) body()
            node(ELSE, other, node)
        }
        node(IF, token, first)
    }

    private fun whenEntries() {
        val token = pos
        val first = used
        val outer = mode
        step()
        if (cur == LPAR) {
            mode = 0
            step()
            if (cur == AT) return fail()
            if (cur == KW_VAL || cur == KW_VAR) {
                val subject = pos
                val start = used
                declaration(property(false), subject, start, false)
            } else expression()
            expect(RPAR)
        }
        mode = NEW_LINES
        expect(LBRACE)
        while (cur != RBRACE && cur != END) whenEntry()
        expect(RBRACE)
        mode = outer
        node(WHEN, token, first)
    }

    private fun whenEntry() {
        val token = pos
        val first = used
        if (cur == KW_ELSE) word() else do {
            if (cur == ARROW && pos > token) break
            whenCondition()
        } while (skip(COMMA))
        if (cur == KW_IF) {
            val guard = pos
            val start = used
            word()
            expression()
            node(WHEN_ENTRY_GUARD, guard, start)
        }
        expect(ARROW)
        body()
        node(WHEN_ENTRY, token, first)
        skip(SEMICOLON)
    }

    private fun whenCondition() {
        val token = pos
        val first = used
        val outer = mode
        mode = 0
        val kind = when (cur) {
            KW_IN, NOT_IN -> {
                operator()
                expression()
                WHEN_CONDITION_IN_RANGE
            }
            KW_IS, NOT_IS -> {
                word()
                type(false)
                WHEN_CONDITION_IS_PATTERN
            }
            else -> {
                expression()
                WHEN_CONDITION_WITH_EXPRESSION
            }
        }
        node(kind, token, first)
        mode = outer
    }

    private fun tryCatch() {
        val token = pos
        val first = used
        step()
        block()
        var handled = false
        while (cur == KW_CATCH) {
            handled = true
            val clause = pos
            val start = used
            step()
            val list = pos
            val node = used
            expect(LPAR)
            if (cur == KW_CATCH || cur == KW_FINALLY) return fail()
            valueParameter(true)
            skip(COMMA)
            expect(RPAR)
            node(VALUE_PARAMETER_LIST, list, node)
            block()
            node(CATCH, clause, start)
        }
        if (cur == KW_FINALLY) {
            handled = true
            val clause = pos
            val start = used
            step()
            block()
            node(FINALLY, clause, start)
        }
        if (!handled) return fail()
        node(TRY, token, first)
    }

    private fun forLoop() {
        val token = pos
        val first = used
        step()
        val outer = mode
        expect(LPAR)
        mode = 0
        val parameter = pos
        val start = used
        if (cur != KW_IN) modifiers(ENDS_VARIABLE, MODIFIER, ANYWHERE)
        if (cur == KW_VAL || cur == KW_VAR) word()
        if (cur == LPAR || cur == LBRACKET) destructuring() else {
            name()
            if (skip(COLON)) type(false)
        }
        node(VALUE_PARAMETER, parameter, start)
        if (cur != KW_IN) return fail()
        word()
        val range = pos
        val node = used
        expression()
        node(LOOP_RANGE, range, node)
        expect(RPAR)
        mode = outer
        loopBody()
        node(FOR, token, first)
    }

    private companion object {
        const val NEW_LINES = 1

        /** Braces after an expression do not belong to it. */
        const val BARE = 2

        // Where annotations can be, and how far their arguments go.
        const val LOCAL = 0
        const val ANYWHERE = 1
        const val IN_TYPE = 2
        const val IN_TYPE_SPACED = 3
        const val NOWHERE = 4

        const val ANY = 1
        const val ENUM = 2
        const val COMPANION = 4

        const val NAMED = 0
        const val NAME_ALLOWED = 1
        const val NAMELESS = 2

        const val BLANK = 0
        const val REMARK = 1
        const val DOCUMENTATION = 2

        const val CAST = 0
        const val ASSIGNMENT = 11

        /** How strongly operators bind, from the strongest on. */
        val BINDINGS = ByteArray(256) { 100 }.also { bindings ->
            for (kind in bindings.indices) if (kind.has(NAME)) bindings[kind] = 4
            listOf(
                listOf(KW_AS, AS_SAFE), listOf(MUL, DIV, PERC), listOf(PLUS, MINUS), listOf(RANGE, RANGE_UNTIL), listOf(), listOf(ELVIS),
                listOf(KW_IN, NOT_IN, KW_IS, NOT_IS), listOf(LT, GT, LTEQ, GTEQ), listOf(EQEQ, EXCLEQ, EQEQEQ, EXCLEQEQEQ), listOf(ANDAND), listOf(OROR),
                listOf(EQ, PLUSEQ, MINUSEQ, MULTEQ, DIVEQ, PERCEQ),
            ).forEachIndexed { i, kinds -> for (kind in kinds) bindings[kind] = i.toByte() }
        }
    }
}
