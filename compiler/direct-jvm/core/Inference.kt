package org.jetbrains.kotlin.direct

class InferVar(val param: TypeParam) {
    val lowers = ArrayList<Type>(2)
    val uppers = ArrayList<Type>(2)
    val equals = ArrayList<Type>(1)
    var fixed: Type? = null

    /** How many of the [uppers] are the bounds of the type parameter. They come first. */
    var bounds = 0
    val type = VarType(this, false)
    override fun toString() = "_${param.name}"
}

/**
 * Subtyping with inference variables. A question about a variable adds a
 * constraint and answers whether the constraints still agree. The trail
 * undoes the constraints of a candidate that turns out not to apply.
 */
class Infer {
    private val undo = ArrayList<ArrayList<Type>>()
    private val fixes = ArrayList<InferVar>()
    private var depth = 0

    class Mark(val constraints: Int, val fixes: Int)

    fun mark() = Mark(undo.size, fixes.size)
    fun rollback(to: Mark) {
        while (undo.size > to.constraints) undo.removeLast().removeLast()
        while (fixes.size > to.fixes) fixes.removeLast().fixed = null
    }

    private fun push(list: ArrayList<Type>, t: Type) {
        list.add(t)
        undo.add(list)
    }

    /** Replaces the variables that are already fixed. */
    fun zonk(t: Type): Type = when (t) {
        is VarType -> t.v.fixed?.let { f ->
            val z = zonk(f)
            if (t.nullable) z.with(true) else if (t.definite) definite(z) else z
        } ?: t
        is ClassType -> if (t.args.isEmpty()) t else {
            var changed: ArrayList<Arg>? = null
            for (i in t.args.indices) {
                val a = t.args[i]
                if (a.variance == Variance.STAR) continue
                val z = zonk(a.type)
                if (z !== a.type) (changed ?: ArrayList(t.args).also { changed = it })[i] = Arg(a.variance, z, a.name)
            }
            changed?.let { t.with(it, ::zonk) } ?: t
        }
        is FlexType -> {
            val lower = zonk(t.lower)
            val upper = zonk(t.upper)
            if (lower === t.lower && upper === t.upper) t
            else flexible(if (lower is FlexType) lower.lower else lower, if (upper is FlexType) upper.upper else upper)
        }
        is InterType -> InterType(t.parts.map { zonk(it) })
        is CapturedType -> if (t.arg.variance != Variance.STAR && t.arg.type.mentionsVar()) CapturedType(Arg(t.arg.variance, zonk(t.arg.type)), zonk(t.upper), t.nullable) else t
        is ParamType, is LitType -> t
    }

    private fun lower(v: InferVar, t: Type): Boolean {
        if (t is VarType && t.v === v) return true
        if (t in v.lowers) return true
        push(v.lowers, t)
        return v.uppers.indices.all { sub(t, v.uppers[it]) } && v.equals.indices.all { sub(t, v.equals[it]) }
    }

    private fun upper(v: InferVar, t: Type): Boolean {
        if (t is VarType && t.v === v) return true
        if (t in v.uppers) return true
        push(v.uppers, t)
        return v.lowers.indices.all { sub(v.lowers[it], t) } && v.equals.indices.all { sub(v.equals[it], t) }
    }

    private fun exact(v: InferVar, t: Type): Boolean {
        if (t is VarType && t.v === v) return true
        if (t in v.equals) return true
        push(v.equals, t)
        if (t is VarType && v.type !in t.v.equals) push(t.v.equals, v.type)
        return v.lowers.indices.all { sub(v.lowers[it], t) } && v.uppers.indices.all { sub(t, v.uppers[it]) } &&
            v.equals.indices.all { v.equals[it] === t || equal(v.equals[it], t) }
    }

    fun equal(x: Type, y: Type): Boolean {
        val a = zonk(x)
        val b = zonk(y)
        if (a == b) return true
        if (a is VarType && !a.definite && (a.nullable == b.nullable || !a.nullable)) return if (a.nullable) exact(a.v, b.with(false)) else exact(a.v, b)
        if (b is VarType && !b.definite && (a.nullable == b.nullable || !b.nullable)) return if (b.nullable) exact(b.v, a.with(false)) else exact(b.v, a)
        // `T & Any` is X when T is X or X?.
        if (a is VarType && a.definite && !admitsNull(b)) return lower(a.v, b) && upper(a.v, b.with(true))
        if (b is VarType && b.definite && !admitsNull(a)) return lower(b.v, a) && upper(b.v, a.with(true))
        if (a is ClassType && b is ClassType) {
            if (a.symbol !== b.symbol || a.nullable != b.nullable || a.args.size != b.args.size) return false
            return a.args.indices.all { i ->
                val p = a.args[i]
                val q = b.args[i]
                p.variance == q.variance && (p.variance == Variance.STAR || equal(p.type, q.type))
            }
        }
        if (a is FlexType || b is FlexType) return sub(a, b) && sub(b, a)
        if (a is LitType || b is LitType) return fits(a, b)
        return false
    }

    private fun fits(a: Type, b: Type): Boolean {
        val lit = a as? LitType ?: b as LitType
        val other = if (a === lit) b else a
        return other is ClassType && !other.nullable && lit.fits(other)
    }

    fun sub(x: Type, y: Type): Boolean {
        if (x === y) return true
        if (++depth > 200) decline("type nesting")
        try {
            return subtype(zonk(x), zonk(y))
        } finally {
            depth--
        }
    }

    private fun subtype(a: Type, b: Type): Boolean {
        if (a == b) return true
        if (b is FlexType && b.lower is VarType && a !is FlexType && (a.nullable || a is VarType && !a.definite)) return lower(b.lower.v, a)
        if (b is FlexType) return if (a is FlexType) sub(a.lower, b.upper) else sub(a, b.upper)
        if (a is FlexType) return if (b is VarType && !b.nullable && !b.definite) lower(b.v, a) else sub(a.lower, b)
        if (b is VarType) {
            if (a is VarType && a.v === b.v) return !a.nullable || b.nullable
            // Null can be a value of the variable itself, which says nothing about [b].
            if (a is VarType && b.nullable) return lower(b.v, definite(a)) && (a.nullable || a.definite || upper(a.v, b))
            if (b.nullable) return lower(b.v, notNullPart(a))
            if (b.definite) return !(a.nullable || a is ParamType && admitsNull(a)) && lower(b.v, a)
            val both = lower(b.v, a)
            return both && (a !is VarType || a.nullable || a.definite || upper(a.v, b))
        }
        if (a is VarType) {
            if (a.nullable) return takesNull(b) && upper(a.v, b)
            if (a.definite) return upper(a.v, b.with(true))
            return upper(a.v, b)
        }
        if (b is InterType) return b.parts.all { sub(a, it) }
        if (a is InterType) return a.parts.any { part -> mark().let { m -> sub(part, b) || run { rollback(m); false } } }
        if (a is ClassType && a.symbol === Builtins.nothing.symbol) return !a.nullable || takesNull(b)
        if (a is LitType) return !(a.nullable && !b.nullable) && b is ClassType && if (b.mentionsVar()) sub(a.default(), b) else a.fits(b)
        if (a is CapturedType) {
            if (b is CapturedType && b.arg === a.arg) return !a.nullable || b.nullable
            if (b is CapturedType && b.lower != null) return sub(a, b.lower!!)
            return (!a.nullable || takesNull(b)) && sub(a.upper, b)
        }
        if (b is CapturedType) return b.lower?.let { sub(a, if (b.nullable) it.with(true) else it) } ?: false
        if (a is ParamType) {
            if (b is ParamType && b.param === a.param) return when {
                b.nullable -> true
                a.nullable -> false
                b.definite -> a.definite || !admitsNull(a)
                else -> true
            }
            if (a.nullable && !takesNull(b)) return false
            return a.param.bounds.any { bound ->
                val view = if (a.nullable) bound.with(true) else if (a.definite) definite(bound) else bound
                mark().let { m -> sub(view, b) || run { rollback(m); false } }
            }
        }
        if (b !is ClassType || a !is ClassType) return false
        if (a.nullable && !b.nullable) return false
        if (b.symbol === Builtins.any.symbol) return true
        val view = view(a, b.symbol) ?: return false
        return b.args.indices.all { i ->
            val p = view.args[i]
            val q = b.args[i]
            val declared = b.symbol.params[i].variance
            when {
                q.variance == Variance.STAR -> true
                p.variance == Variance.STAR -> when {
                    q.variance == Variance.OUT || q.variance == Variance.INV && declared == Variance.OUT -> sub(b.symbol.params[i].bounds.firstOrNull() ?: Builtins.anyOrNull, q.type)
                    else -> false
                }
                q.variance == Variance.OUT || q.variance == Variance.INV && declared == Variance.OUT -> p.variance != Variance.IN && sub(p.type, q.type)
                q.variance == Variance.IN || q.variance == Variance.INV && declared == Variance.IN -> p.variance != Variance.OUT && sub(q.type, p.type)
                else -> p.variance == Variance.INV && equal(p.type, q.type)
            }
        }
    }

    /** Whether null is a value of the type whatever its parameters stand for. */
    private fun takesNull(t: Type): Boolean = when (t) {
        is ParamType -> t.nullable
        is CapturedType -> t.nullable || t.lower?.let { takesNull(it) } == true
        is InterType -> t.parts.all { takesNull(it) }
        is FlexType -> takesNull(t.upper)
        else -> admitsNull(t)
    }

    /** The type without its null, keeping a type parameter that has none written. */
    private fun notNullPart(t: Type): Type = if (t is ParamType && !t.nullable) t else t.with(false)

    /** [t] seen as an instance of its supertype [target]. */
    fun view(t: ClassType, target: ClassSymbol): ClassType? {
        if (t.symbol === target) return t
        val up = t.symbol.ancestry[target] ?: return null
        if (t.args.isEmpty()) return up
        return simpleSubst(t)(up) as ClassType
    }

    /** A value of a projected type has one definite argument, whichever it is. */
    fun captured(t: Type): Type = when (val z = zonk(t)) {
        is ClassType -> if (z.args.all { it.variance == Variance.INV }) z else substOf(z).let { s -> ClassType(z.symbol, z.symbol.params.map { Arg(Variance.INV, s(it.type)) }, z.nullable, z.ext, contexts = z.contexts) }
        is FlexType -> captured(z.lower)
        else -> z
    }

    /** Whether an argument of type [t] fits a parameter. */
    fun takes(wanted: Type, t: Type): Boolean {
        val m = mark()
        if (sub(t, wanted)) return true
        rollback(m)
        val c = captured(t)
        return c != t && !(zonk(t).nullable && !zonk(wanted).nullable) && sub(c, wanted)
    }

    /** Keeps projections of plain arguments instead of capturing them. */
    private fun simpleSubst(t: ClassType): Subst = if (t.args.all { it.variance == Variance.INV }) Subst(t.symbol.params, t.args.map { it.type }) else substOf(t)

    /** Chooses a type for the variable from its constraints. Null when nothing determines it. */
    fun solve(v: InferVar): Type? {
        v.equals.map { zonk(it) }.firstOrNull { !it.mentionsVar() }?.let { return it }
        val lowers = v.lowers.map { zonk(it) }.filter { !it.mentionsVar() }
        val uppers = v.uppers.map { zonk(it) }.filter { !it.mentionsVar() }
        if (lowers.isNotEmpty()) {
            val joined = join(lowers)
            if (joined is LitType) {
                uppers.firstOrNull { it is ClassType && (it.symbol.id in primitives || it.symbol.id in unsignedIntegers) && joined.fits(it) }?.let { return it.with(joined.nullable) }
                return joined.default()
            }
            // Null alone does not say what the variable is, if a use of the result does.
            if (joined == Builtins.nothingOrNull) v.uppers.drop(v.bounds).map { zonk(it) }.filter { !it.mentionsVar() && it != Builtins.anyOrNull }.let { asked ->
                asked.firstOrNull { u -> asked.all { it === u || check { sub(u, it) } } }?.let { return it }
            }
            return approximate(joined, true)
        }
        // The declared bound of a parameter says what it can be, not what it is.
        if (v.uppers.drop(v.bounds).none { u -> zonk(u).let { !it.mentionsVar() } }) return null
        val some = v.uppers.any { u -> zonk(u).let { it is ClassType && !it.nullable } }
        val real = uppers.filter { it != Builtins.anyOrNull }.map { if (some && it is ClassType) it.with(false) else it }
        if (real.isEmpty()) return Builtins.anyOrNull
        if (real.any { it is CapturedType }) decline("nothing but a captured type to infer from")
        return real.firstOrNull { u -> real.all { it === u || check { sub(u, it) } } } ?: if (real.count { it is ClassType && !it.symbol.isInterface } > 1) null else InterType(real)
    }

    fun fix(v: InferVar, t: Type): Boolean {
        v.fixed = t
        fixes.add(v)
        return v.lowers.indices.all { sub(v.lowers[it], t) } && v.uppers.indices.all { sub(t, v.uppers[it]) } && v.equals.indices.all { equal(v.equals[it], t) }
    }

    /** Asks without leaving constraints behind. */
    inline fun check(test: () -> Boolean): Boolean {
        val m = mark()
        return test().also { rollback(m) }
    }

    /** The least common supertype. */
    fun join(types: List<Type>): Type {
        val distinct = types.distinct()
        if (distinct.size == 1) return distinct[0]
        val flexible = distinct.any { it is FlexType }
        val nullable = distinct.any { it.nullable }
        val nothing = Builtins.nothing.symbol
        val rest = distinct.filter { it.symbol !== nothing }
        if (rest.isEmpty()) return if (nullable) Builtins.nothingOrNull else Builtins.nothing
        if (rest.size == 1) return if (nullable) rest[0].with(true) else rest[0]
        val lits = rest.filterIsInstance<LitType>()
        if (lits.size == rest.size) {
            if (lits.all { it.unsigned }) return LitType(lits.maxOf { it.value.toULong() }.toLong(), nullable, false, true)
            if (lits.none { it.unsigned }) return LitType(lits.maxByOrNull { kotlin.math.abs(it.value.toDouble()) }!!.value, nullable, lits.any { it.computed })
        }
        var plain = rest.filter { it !is LitType }.map { it.with(false) }.distinct()
        if (lits.isNotEmpty()) {
            val number = plain.filterIsInstance<ClassType>().singleOrNull { it.symbol.id in integers || it.symbol.id in unsignedIntegers }
            if (number == null || lits.any { !it.fits(number) }) plain = (plain + lits.map { it.default().with(false) }).distinct()
        }
        val best = plain.firstOrNull { u -> plain.all { it === u || check { sub(it, u) } } }
        val result = best ?: joinClasses(plain.map { if (it is FlexType) it.lower else it })
        val full = if (nullable) result.with(true) else result
        return if (flexible && full !is FlexType && !nullable) FlexType(full, full.with(true)) else full
    }

    private fun joinClasses(types: List<Type>): Type {
        // Erase each operand to classes. A type parameter contributes its bounds.
        val classes = types.map { t -> classesOf(t).also { if (it.isEmpty()) return Builtins.any } }
        val orNull = types.any { admitsNull(it) }
        fun has(all: List<ClassType>, s: ClassSymbol) = all.any { it.symbol.ancestry.containsKey(s) }
        var common = classes[0].flatMap { it.symbol.ancestry.keys }.distinct().filter { s -> classes.all { has(it, s) } }
        common = common.filter { s -> common.none { it !== s && it.ancestry.containsKey(s) } }
        if (common.size > 1) common = common.filter { it !== Builtins.any.symbol }
        val parts = common.map { s -> joinArgs(s, classes.map { all -> all.firstNotNullOf { view(it, s) } }) }
        val result = if (parts.isEmpty()) Builtins.any else parts.singleOrNull() ?: InterType(parts)
        return if (orNull) result.with(true) else result
    }

    private fun classesOf(t: Type): List<ClassType> = when (t) {
        is ClassType -> listOf(t)
        is ParamType -> t.param.bounds.flatMap { classesOf(it) }
        is FlexType -> classesOf(t.lower)
        is CapturedType -> classesOf(t.upper)
        is InterType -> t.parts.flatMap { classesOf(it) }
        is LitType -> listOf(t.default() as ClassType)
        is VarType -> emptyList()
    }

    /** What a value is that one of several type checks let pass. Unlike a value of one of two expressions it keeps `*`. */
    fun joinChecked(types: List<Type>): Type { checked = true; return join(types).also { checked = false } }
    private var checked = false

    /** What the parts of an intersection have in common. */
    fun common(t: InterType): Type = join(t.parts).let { if (it is InterType) common(it) else it }

    private var joining = 0
    private fun joinArgs(symbol: ClassSymbol, views: List<ClassType>): ClassType {
        if (symbol.params.isEmpty()) return symbol.plain(false)
        val args = symbol.params.indices.map { i ->
            val column = views.map { it.args[i] }
            if (column.all { it == column[0] }) return@map column[0]
            if (checked && column.all { a -> a.type.let { it is CapturedType && it.arg.variance == Variance.STAR } }) return@map Arg(Variance.STAR, Builtins.anyOrNull)
            if (joining > 3) return@map Arg(Variance.STAR, Builtins.anyOrNull)
            joining++
            try {
                when {
                    symbol.params[i].variance == Variance.IN || column.any { it.variance == Variance.IN || it.variance == Variance.STAR } -> Arg(Variance.STAR, Builtins.anyOrNull)
                    symbol.params[i].variance == Variance.OUT -> Arg(Variance.INV, join(column.map { it.type }))
                    else -> Arg(Variance.OUT, join(column.map { it.type }))
                }
            } finally {
                joining--
            }
        }
        return ClassType(symbol, args, false)
    }

    /** Replaces captured types by the nearest type that can be written. */
    fun approximate(t: Type, up: Boolean): Type {
        if (!t.mentionsCaptured()) return t
        return when (t) {
            is CapturedType -> {
                val bound = if (up) approximate(t.upper, true) else t.lower ?: Builtins.nothing
                if (t.nullable) bound.with(true) else bound
            }
            is ClassType -> ClassType(t.symbol, t.args.mapIndexed { i, a ->
                if (a.variance == Variance.STAR || !a.type.mentionsCaptured()) return@mapIndexed a
                val inner = a.type
                val declared = t.symbol.params[i].variance
                when {
                    // A star says no more than the bound of the parameter, which can be narrower than that of the captured one.
                    inner is CapturedType && a.variance == Variance.INV && declared == Variance.INV && !inner.nullable ->
                        if (inner.arg.variance == Variance.STAR && inner.upper == Builtins.anyOrNull && t.symbol.params[i].bounds.any { it != Builtins.anyOrNull }) Arg(Variance.OUT, inner.upper) else inner.arg
                    declared == Variance.OUT || a.variance == Variance.OUT -> Arg(a.variance, approximate(inner, up))
                    declared == Variance.IN || a.variance == Variance.IN -> Arg(a.variance, approximate(inner, !up))
                    else -> Arg(Variance.OUT, approximate(inner, true))
                }
            }, t.nullable, t.ext, contexts = t.contexts)
            is FlexType -> flexible(approximate(t.lower, up), approximate(t.upper, up))
            is InterType -> InterType(t.parts.map { approximate(it, up) })
            else -> t
        }
    }
}

internal val integers = setOf("kotlin/Int", "kotlin/Long", "kotlin/Short", "kotlin/Byte")
internal val unsignedIntegers = setOf("kotlin/UInt", "kotlin/ULong", "kotlin/UShort", "kotlin/UByte")

internal fun LitType.fits(t: ClassType): Boolean = if (unsigned) when (t.symbol.id) {
    "kotlin/UInt" -> value.toULong() <= UInt.MAX_VALUE
    "kotlin/ULong", "kotlin/Any" -> true
    "kotlin/UShort" -> value.toULong() <= UShort.MAX_VALUE
    "kotlin/UByte" -> value.toULong() <= UByte.MAX_VALUE
    "kotlin/Comparable" -> t.args[0].let { it.variance == Variance.STAR || it.type == default().with(false) }
    else -> false
} else when (t.symbol.id) {
    "kotlin/Int" -> value in Int.MIN_VALUE..Int.MAX_VALUE
    "kotlin/Long" -> true
    "kotlin/Short" -> !computed && value in Short.MIN_VALUE..Short.MAX_VALUE
    "kotlin/Byte" -> !computed && value in Byte.MIN_VALUE..Byte.MAX_VALUE
    "kotlin/Any", "kotlin/Number", "java/io/Serializable" -> true
    "kotlin/Comparable" -> t.args[0].let { it.variance == Variance.STAR || it.type.let { a -> a == default().with(false) } }
    else -> false
}

internal fun LitType.default(): Type = (if (unsigned) (if (value.toULong() <= UInt.MAX_VALUE) Builtins.uint else Builtins.ulong) else if (value in Int.MIN_VALUE..Int.MAX_VALUE) Builtins.int else Builtins.long).with(nullable)
