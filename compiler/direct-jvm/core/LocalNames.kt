package org.jetbrains.kotlin.direct

/**
 * The binary names of what a file declares inside bodies. A name lists the
 * declarations around the place, and a number stands for each one without a
 * name. Other tools show these names, so they are the ones of K2.
 */
internal class LocalNames(private val file: SourceFile) {
    private val ast = file.ast
    private val names = HashMap<Int, String>()
    private val counts = HashMap<String, Int>()
    private val taken = HashSet<String>()

    /** The first node from each one on that can have a name or change the names in it. */
    private val named = IntArray(ast.size + 1)

    init {
        named[ast.size] = ast.size
        for (n in ast.size - 1 downTo 0) named[n] = if (ast.kind(n) in NAMED) n else named[n + 1]
        ast.each(0) { n -> if (ast.kind(n) == CLASS || ast.kind(n) == OBJECT_DECLARATION) type(n, prefix() + ast.name(n)) else declaration(n, file.facade) }
    }

    /** The name of a class, lambda or callable reference at a node. */
    fun of(n: Int): String = names[n] ?: decline("local class without a name")

    /** Whether the number in the name stands for something in the source. */
    fun isTaken(name: String): Boolean = name in taken

    private fun prefix() = if (file.pack.isEmpty()) "" else file.pack + "/"
    private fun number(around: String): String = (around + "$" + counts.merge(around.uppercase(), 1, Int::plus)).also { taken.add(it) }
    private fun children(n: Int, around: String) = ast.each(n) { walk(it, around) }

    private fun type(n: Int, own: String) {
        ast.each(ast.child(ast.child(n, PRIMARY_CONSTRUCTOR), VALUE_PARAMETER_LIST)) { children(it, own) }
        ast.each(ast.child(n, SUPER_TYPE_LIST)) { children(it, own) }
        ast.each(ast.child(n, CLASS_BODY)) { member(it, own) }
    }

    private fun member(n: Int, own: String) {
        when (ast.kind(n)) {
            CLASS -> type(n, own + "$" + ast.name(n))
            OBJECT_DECLARATION -> type(n, own + "$" + ast.name(n).ifEmpty { "Companion" })
            ENUM_ENTRY -> if (ast.has(n, CLASS_BODY)) { val entry = own + "$" + ast.name(n); children(ast.child(n, INITIALIZER_LIST), entry); type(n, entry) } else children(n, own)
            FUNCTION, PROPERTY -> declaration(n, own)
            else -> children(n, own)
        }
    }

    private fun declaration(n: Int, around: String) {
        when (ast.kind(n)) {
            FUNCTION -> {
                val own = ast.name(n).let { if (it.isEmpty()) number(around).also { own -> names[n] = own } else around + "$" + Parentheses.hide(it) }
                // The class that keeps the state of a suspend function.
                if (ast.modifier(n, KW_SUSPEND)) number(own)
                children(n, own)
            }
            PROPERTY -> {
                val own = around + "$" + Parentheses.hide(ast.name(n))
                // A delegated property can need a class of its own.
                if (ast.has(n, PROPERTY_DELEGATE)) number(own)
                children(n, own)
            }
            else -> children(n, around)
        }
    }

    private fun walk(n: Int, around: String) {
        if (named[n] >= ast.next(n)) return
        when (ast.kind(n)) {
            FUNCTION, PROPERTY -> declaration(n, around)
            CLASS -> { val own = around + "$" + Parentheses.hide(ast.name(n)); names[n] = own; type(n, own) }
            OBJECT_LITERAL -> {
                val body = ast.child(n, OBJECT_DECLARATION)
                val own = number(around)
                names[body] = own
                // The constructor arguments of an anonymous class belong to the code around it.
                ast.each(ast.child(body, SUPER_TYPE_LIST)) { children(it, if (ast.kind(it) == SUPER_TYPE_CALL_ENTRY) around else own) }
                ast.each(ast.child(body, CLASS_BODY)) { member(it, own) }
            }
            LAMBDA_EXPRESSION -> { val own = number(around); names[n] = own; children(ast.child(n, FUNCTION_LITERAL), own) }
            CALLABLE_REFERENCE_EXPRESSION -> { val own = number(around); names[n] = own; children(n, own) }
            // The lambda of a contract is no code.
            BLOCK -> { val contract = contractCall(ast, n); ast.each(n) { if (it != contract) walk(it, around) } }
            MODIFIER_LIST, TYPE_REFERENCE, TYPE_ARGUMENT_LIST -> Unit
            else -> children(n, around)
        }
    }
}

private val NAMED = KindSet(FUNCTION, PROPERTY, CLASS, OBJECT_LITERAL, OBJECT_DECLARATION, ENUM_ENTRY, LAMBDA_EXPRESSION, CALLABLE_REFERENCE_EXPRESSION)
