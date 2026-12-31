package org.jetbrains.kotlin.direct

/** Rules on the form of a file, which hold without knowing what any name means. */
internal class Shape(private val ast: Ast) {
    fun check() {
        for (n in 0 until ast.size) node(n)
    }

    private fun node(n: Int) {
        when (ast.kind(n)) {
            IDENTIFIER -> identifier(n)
            PACKAGE_DIRECTIVE -> if (ast.has(n, MODIFIER_LIST)) decline("package modifier")
            FUNCTION_TYPE -> functionType(n)
            MODIFIER_LIST -> repeated(n)
            FILE_ANNOTATION_LIST -> fileAnnotations(ast).let { all -> if (all.mapTo(HashSet()) { annotationName(ast, it) }.size != all.size) decline("repeated annotation") }
            CATCH -> ast.each(ast.child(n, VALUE_PARAMETER_LIST)) { if (declares(it) || ast.has(it, EQ)) decline("catch parameter") }
            SECONDARY_CONSTRUCTOR -> {
                modifiers(n, visibleOrActual)
                ast.each(ast.child(n, VALUE_PARAMETER_LIST)) {
                    if (declares(it)) decline("val on a constructor parameter")
                    modifiers(it, vararg)
                }
            }
            PRIMARY_CONSTRUCTOR -> {
                modifiers(n, visibleOrActual)
                if (ast.has(n, MODIFIER_LIST) && !ast.has(n, KW_CONSTRUCTOR)) decline("constructor keyword expected")
            }
            LABELED_EXPRESSION -> if (ast.kind(ast.last(n)) == LABELED_EXPRESSION) decline("several labels")
            FUNCTION -> function(n)
            TYPE_PROJECTION -> if (ast.has(n, MUL) && ast.has(n, MODIFIER_LIST)) decline("projected star")
            TYPEALIAS -> {
                modifiers(n, if (ast.parent(n) == 0) visibleOrActual else visibilities)
                ast.each(ast.child(n, TYPE_PARAMETER_LIST)) { if (ast.has(it, TYPE_REFERENCE) || ast.has(it, MODIFIER_LIST)) decline("alias parameter") }
            }
            ENUM_ENTRY -> modifiers(n, none)
            WHEN -> {
                val variable = ast.child(n, PROPERTY)
                if (variable >= 0 && (ast.has(variable, KW_VAR) || !ast.has(variable, EQ))) decline("variable of a when")
                withoutSubject(n)
            }
            PROPERTY_ACCESSOR -> accessor(n)
            CLASS_LITERAL_EXPRESSION -> if (ast.raw(ast.first(n)).substringAfterLast('.').trim() in setOf("OptIn", "RequiresOptIn")) decline("opt-in marker as a type")
            INTEGER_CONSTANT, FLOAT_CONSTANT, CHARACTER_CONSTANT -> touching(n)
            STRING_TEMPLATE -> { touching(n); if (ast.start(n).let { it > 0 && Character.isJavaIdentifierPart(ast.text[it - 1]) }) decline("literal next to a word") }
        }
    }

    private val visibilities = KindSet(KW_PRIVATE, KW_PROTECTED, KW_INTERNAL, KW_PUBLIC)
    private val visibleOrActual = visibilities + KW_ACTUAL
    private val visibleOrInline = visibilities + KW_INLINE
    private val inline = KindSet(KW_INLINE)
    private val vararg = KindSet(KW_VARARG)
    private val none = KindSet()

    private fun modifiers(n: Int, allowed: KindSet) = ast.each(ast.child(n, MODIFIER_LIST)) {
        if (ast.kind(it) != ANNOTATION_ENTRY && ast.kind(it) !in allowed) decline("modifier")
    }

    /** Whether a subclass can inherit the declaration [n]. An anonymous object is no exception to K2. */
    private fun inherited(n: Int): Boolean {
        val around = ast.parent(n)
        if (around == 0) return false
        val owner = if (ast.kind(around) == CLASS_BODY) ast.parent(around) else return true
        return ast.kind(owner) != ENUM_ENTRY && (ast.kind(owner) != OBJECT_DECLARATION || ast.kind(ast.parent(owner)) == OBJECT_LITERAL || ast.has(ast.child(owner, MODIFIER_LIST), KW_COMPANION))
    }

    private fun repeated(list: Int) {
        var visible = false
        ast.each(list) { m ->
            val kind = ast.kind(m)
            if (kind == ANNOTATION_ENTRY || kind == CONTEXT_PARAMETER_LIST) return@each
            if (kind == KW_PROTECTED && !inherited(ast.parent(list))) decline("protected where nothing inherits")
            if (kind in visibilities) { if (visible) decline("incompatible modifiers"); visible = true }
            for (other in m + 1 until ast.next(list)) if (ast.kind(other) == kind && ast.parent(other) == list) decline("repeated modifier")
        }
    }

    private fun declares(n: Int) = ast.has(n, KW_VAL) || ast.has(n, KW_VAR)

    private fun identifier(n: Int) {
        val start = ast.start(n)
        val end = ast.end(n)
        if (start == end) return
        if (ast.kind(ast.parent(n)) == OPERATION_REFERENCE && ast.name(n) == "suspend") decline("suspend")
        if (ast.text[start] == '`') {
            if (end - start <= 2 || (start + 1 until end - 1).any { ast.text[it] in ".;[]/<>:\\" }) decline("illegal name")
            return
        }
        if ((start until end).any { ast.text[it] != '_' }) return
        val holder = ast.parent(n)
        val unused = end - start == 1 && when (ast.kind(holder)) {
            REFERENCE_EXPRESSION -> inferred(holder)
            DESTRUCTURING_DECLARATION_ENTRY -> true
            PROPERTY -> ast.kind(ast.parent(holder)).let { it == BLOCK || it == WHEN } && ast.has(holder, KW_VAL) && ast.has(holder, EQ) && !ast.has(holder, PROPERTY_DELEGATE)
            VALUE_PARAMETER -> ast.kind(ast.parent(holder)).let { it == CONTEXT_PARAMETER_LIST || it == FOR } || ast.kind(ast.parent(ast.parent(holder))).let { it == FUNCTION_LITERAL || it == CATCH || it == PROPERTY_ACCESSOR || it == FUNCTION && !ast.has(ast.parent(ast.parent(holder)), IDENTIFIER) }
            else -> false
        }
        if (!unused) decline("reserved name")
    }

    /** Whether the name at [n] is a whole type argument of a call. */
    private fun inferred(n: Int): Boolean {
        val type = ast.parent(ast.parent(n))
        val p = ast.parent(type)
        return ast.kind(ast.parent(n)) == USER_TYPE && ast.kind(type) == TYPE_REFERENCE && ast.raw(type) == "_" && ast.kind(p) == TYPE_PROJECTION && !ast.has(p, MODIFIER_LIST) &&
            ast.kind(ast.parent(ast.parent(p))) == CALL_EXPRESSION
    }

    private fun functionType(n: Int) {
        val supertype = ast.kind(ast.parent(ast.parent(n))) == SUPER_TYPE_ENTRY
        ast.each(ast.child(n, VALUE_PARAMETER_LIST)) {
            if (ast.has(it, MODIFIER_LIST) || ast.has(it, EQ) || supertype && ast.has(it, IDENTIFIER)) decline("function type parameter")
        }
    }

    private fun function(n: Int) {
        val name = ast.child(n, IDENTIFIER)
        val params = ast.child(n, TYPE_PARAMETER_LIST)
        if (name in 0 until params) decline("type parameters after the name")
        val place = ast.kind(ast.parent(n))
        if (name < 0 && (ast.parent(n) == 0 || place == CLASS_BODY)) decline("function without a name")
        if (name >= 0 && ast.parent(n) != 0 && place != CLASS_BODY && place != BLOCK && place != ANNOTATED_EXPRESSION) decline("named function as an expression")
    }

    private fun withoutSubject(n: Int) {
        val first = ast.first(n)
        if (first < 0 || ast.kind(first) != WHEN_ENTRY) return
        for (entry in ast.children(n, WHEN_ENTRY)) if (ast.children(entry, WHEN_CONDITION_WITH_EXPRESSION).size > 1) decline("comma in a when without a subject")
    }

    private fun accessor(n: Int) {
        val getter = ast.has(n, KW_GET)
        modifiers(n, if (getter) inline else visibleOrInline)
        val result = ast.child(n, TYPE_REFERENCE)
        if (!getter && result >= 0 && ast.raw(result) != "Unit") decline("setter result type")
        ast.each(ast.child(n, VALUE_PARAMETER_LIST)) { if (declares(it)) decline("val on a setter parameter") }
    }

    /** A literal needs a space before a word that follows it. */
    private fun touching(n: Int) {
        val end = ast.end(n)
        if (end < ast.text.length && Character.isJavaIdentifierStart(ast.text[end])) decline("literal next to a word")
    }
}
