package org.jetbrains.kotlin.direct

class InferVar(val param: TypeParam, private val callee: CallableSymbol? = null) {
    val lowers = ArrayList<Type>(2)
    val uppers = ArrayList<Type>(2)
    val equals = ArrayList<Type>(1)
    var fixed: Type? = null

    /** Values that Java takes for the variable or for null. They leave null out if something else says what the variable is. */
    val loose = ArrayList<Type>(0)

    /**
     * Type parameters whose values are passed for the variable or for null. The
     * variable is then the parameter itself rather than its part without null,
     * if that agrees with everything else.
     */
    val preferred = ArrayList<Type>(0)

    /** Whether the result of the call says more than "something like this" of the variable, so that its exact type matters. */
    val exact: Boolean get() = callee != null && callee.fixes(param)

    /** How many of the [uppers] are the bounds of the type parameter. They come first. */
    var bounds = 0

    /** Those of the [uppers] that follow from bounds of other variables that every type is within, and those of them that a use asks for too. */
    val implied = ArrayList<Type>(0)
    val used = ArrayList<Type>(0)

    /** Those of the [uppers] that follow from the bound of any other variable, and those of them that a use asks for too. */
    val derived = ArrayList<Type>(0)
    val direct = ArrayList<Type>(0)

    /** Types above the variable that a use asks for and no bound. */
    val wanted: List<Type> get() = uppers.drop(bounds).let { all -> if (derived.isEmpty()) all else all.filter { it !in derived || it in direct } }

    /** Types above the variable that say something about it. */
    val asked: List<Type> get() = uppers.drop(bounds).let { all -> if (implied.isEmpty()) all else all.filter { it !in implied || it in used } }

    /** The types of the values themselves among the [lowers], once for each value. */
    val values = ArrayList<Type>(0)

    /** Projected types of the result of a call, each followed by what it is as the argument of another call. */
    val arguments = ArrayList<Type>(0)
    val type = VarType(this, false)
    override fun toString() = "_${param.name}"
}

/** Whether the type parameter is, in what a call gives, an argument that has to be met exactly. */
private fun CallableSymbol.fixes(p: TypeParam): Boolean {
    if (this is FunctionSymbol && isConstructor) return p.variance != Variance.OUT
    val result = if (this is FunctionSymbol) result else (this as PropertySymbol).type
    if (result.meets(p) || p.bounds.any { it is ParamType && result.meets(it.param) }) return true
    val dependent = LinkedHashMap<TypeParam, Type?>()
    fun collect(q: TypeParam) {
        for (r in typeParams) if (r !== p && r !in dependent) {
            val bound = r.bounds.firstOrNull { b -> mentionsParam(b) { it === q } } ?: continue
            dependent[r] = bound.takeIf { it !is ParamType }
            collect(r)
        }
    }
    collect(p)
    if (dependent.keys.any { result.meets(it) }) return true
    var last = p
    return dependent.any { (q, bound) -> (bound == null || bound.meets(last)).also { last = q } } && dependent.keys.any { q -> result.holds(q) }
}

private fun Type.meets(p: TypeParam, out: Boolean = true): Boolean = this is ClassType && args.indices.any { i ->
    val a = args[i]
    if (a.variance == Variance.STAR || a.type.nullable) return@any false
    val covariant = out && (symbol.params[i].variance == Variance.OUT || a.variance == Variance.OUT)
    a.type.let { it is ParamType && it.param === p } && !covariant || a.type.meets(p, covariant)
}

private fun Type.holds(p: TypeParam): Boolean = this is ParamType && param === p && !nullable || this is ClassType && args.any { it.variance != Variance.STAR && it.type.holds(p) }

/**
 * Subtyping with inference variables. A question about a variable adds a
 * constraint and answers whether the constraints still agree. The trail
 * undoes the constraints of a candidate that turns out not to apply.
 */
class Infer {
    private val undo = ArrayList<ArrayList<Type>>()
    private val fixes = ArrayList<InferVar>()
    private var depth = 0

    /** Variables that the body of a lambda still has to determine. */
    val builders = HashSet<InferVar>()

    /** How many constraints there are, in the upper half, and how many variables with a type. */
    fun mark(): Long = undo.size.toLong() shl 32 or fixes.size.toLong()
    fun rollback(to: Long) {
        while (undo.size > (to ushr 32).toInt()) undo.removeLast().removeLast()
        while (fixes.size > to.toInt()) fixes.removeLast().fixed = null
    }

    private fun push(list: ArrayList<Type>, t: Type) {
        list.add(t)
        undo.add(list)
    }

    /** Replaces the variables that are already fixed. */
    fun zonk(t: Type): Type = if (t.holds and (VARIABLES or CAPTURED) == 0) t else replaced(t)

    private fun replaced(t: Type): Type = when (t) {
        is VarType -> t.v.fixed?.let { f ->
            val z = zonk(f)
            if (t.nullable) z.with(true) else if (t.definite) { if (z is InterType && z.parts.any { it is ParamType }) decline("intersection type that cannot be null"); definite(z) } else z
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
        is FlexType -> t.map { zonk(it) }
        is InterType -> InterType(t.parts.map { zonk(it) })
        is CapturedType -> if (t.arg.variance != Variance.STAR && t.arg.type.mentionsVar()) CapturedType(Arg(t.arg.variance, zonk(t.arg.type)), zonk(t.upper), t.nullable, real = t.real) else t
        is ParamType, is LitType -> t
    }

    /** What the last value has put below the variable for it. */
    private var lowest: Type? = null

    private fun lower(v: InferVar, t: Type): Boolean {
        if (t is VarType && t.v === v) return true
        if (lowest == null) lowest = t
        if (t in v.lowers) return true
        push(v.lowers, t)
        return v.uppers.indices.all { i -> below(t, v, i) } && v.equals.indices.all { sub(t, v.equals[it]) }
    }

    /** Whether the constraints that are added follow from a bound such as `Object` in Java, which K2 leaves out. */
    private var bounding = false

    /** The same for every bound. */
    private var bound = false

    /** Whether [t] is below what is at [i] above the variable. */
    private fun below(t: Type, v: InferVar, i: Int): Boolean {
        val before = bounding
        bounding = before || v.uppers[i].let { it == Builtins.anyOrNull && (i < v.bounds || it in v.implied && it !in v.used) }
        val outer = bound
        bound = outer || i < v.bounds || v.uppers[i].let { it in v.derived && it !in v.direct }
        return sub(t, v.uppers[i]).also { bounding = before; bound = outer }
    }

    private fun upper(v: InferVar, t: Type): Boolean {
        if (t is VarType && t.v === v) return true
        // What a use asks for counts, also when it is no more than the declared bound.
        val at = v.uppers.lastIndexOf(t)
        if (at >= 0 && at >= v.bounds) {
            if (!bounding && t in v.implied && t !in v.used) push(v.used, t)
            if (!bound && t in v.derived && t !in v.direct) push(v.direct, t)
            return true
        }
        if (bounding && t !in v.implied) push(v.implied, t)
        if (bound && t !in v.derived) push(v.derived, t)
        push(v.uppers, t)
        if (at >= 0) return true
        // The result of a call is a value like any other when it is the argument itself.
        val argument = depth == 1 && t is ClassType && t.mentionsVar()
        fun given(low: Type): Type {
            if (!argument || low !is ClassType || low.args.all { it.variance == Variance.INV }) return low
            return captured(low.with(low.args.map { Arg(it.variance, it.type, it.name) }) { it }).also { push(v.arguments, low); push(v.arguments, it) }
        }
        return v.lowers.indices.all { sub(given(v.lowers[it]), t) } && v.equals.indices.all { sub(given(v.equals[it]), t) }
    }

    private fun exact(v: InferVar, t: Type): Boolean {
        if (t is VarType && t.v === v) return true
        if (t in v.equals) return true
        push(v.equals, t)
        if (t is VarType && !t.nullable && !t.definite && v.type !in t.v.equals) push(t.v.equals, v.type)
        return v.lowers.indices.all { sub(v.lowers[it], t) } && v.uppers.indices.all { below(t, v, it) } &&
            v.equals.indices.all { v.equals[it] === t || equal(v.equals[it], t) }
    }

    private fun mayBeNull(t: Type) = admitsNull(t) && !(t is CapturedType && t.real && !t.nullable)

    fun equal(x: Type, y: Type): Boolean {
        val a = zonk(x)
        val b = zonk(y)
        if (a == b) return true
        if (a is VarType && !a.definite && (a.nullable == b.nullable || !a.nullable)) return if (a.nullable) exact(a.v, b.with(false)) else exact(a.v, b)
        if (b is VarType && !b.definite && (a.nullable == b.nullable || !b.nullable)) return if (b.nullable) exact(b.v, a.with(false)) else exact(b.v, a)
        // `T & Any` is X when T is X or X?.
        if (a is VarType && a.definite && !mayBeNull(b)) return lower(a.v, b) && upper(a.v, b.with(true))
        if (b is VarType && b.definite && !mayBeNull(a)) return lower(b.v, a) && upper(b.v, a.with(true))
        if (a is ClassType && b is ClassType) {
            if (a.symbol !== b.symbol || a.nullable != b.nullable || a.args.size != b.args.size) return false
            return a.args.indices.all { i ->
                val p = a.args[i]
                val q = b.args[i]
                p.variance == q.variance && (p.variance == Variance.STAR || equal(p.type, q.type))
            }
        }
        if (a is FlexType || b is FlexType) {
            // A variable of Java that has to be a type is that type.
            val v = ((a as? FlexType)?.lower as? VarType ?: (b as? FlexType)?.lower as? VarType)
            val t = if (a is FlexType) b else a
            if (v != null && t !is FlexType && !admitsNull(t)) mark().let { m -> if (exact(v.v, t)) return true; rollback(m) }
            return sub(a, b) && sub(b, a)
        }
        if (a is LitType || b is LitType) return fits(a, b)
        // What `in Any` stands for is `Any` if the parameter takes nothing above it.
        if (a is CapturedType && a.lower != null && b is ClassType || b is CapturedType && b.lower != null && a is ClassType) return sub(a, b) && sub(b, a)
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
        if (b is FlexType && (b.upper as? VarType)?.definite == true && a is ClassType && a.nullable) return false
        if (b is FlexType && b.lower is VarType && a !is FlexType && a !is InterType) return if (a is VarType && a.definite) sub(a, b.upper)
            else if (a is LitType || a is CapturedType || a.mentionsVar()) lower(b.lower.v, a)
            else { if (a.nullable) push(b.lower.v.loose, a); lower(b.lower.v, flexible(if (a.nullable) definite(a) else a, a.with(true))) }
        if (b is FlexType) return if (a is FlexType) sub(a.lower, b.upper) else sub(a, b.upper)
        // A variable of Java is below what is asked for, and can be null as in Java.
        if (a is FlexType && a.lower is VarType && a.upper.nullable && !a.lower.definite && (b is ClassType || b is ParamType) && !b.nullable && !b.mentionsVar()) {
            val asked = flexible(b, b.with(true))
            // Unlike a value from Java, one that Kotlin passed in is known to be null at times. What a lambda gives comes later and does not count.
            if (depth == 1 && asked !in a.lower.v.uppers && !admitsNull(b) && takesNull(a.lower.v, HashSet())) decline("null that Java gives back")
            return upper(a.lower.v, asked)
        }
        if (a is FlexType) return if (b is VarType && !b.nullable && !b.definite) lower(b.v, a) else sub(a.lower, b)
        if (b is VarType) {
            if (a is VarType && a.v === b.v) return !a.nullable || b.nullable
            // Null can be a value of the variable itself, which says nothing about [b].
            if (a is VarType && b.nullable) return lower(b.v, definite(a)) && (a.nullable || a.definite || upper(a.v, b))
            if (b.nullable) {
                if ((a is ParamType && !a.definite || a is CapturedType) && admitsNull(a) && b.v.exact) push(b.v.preferred, a.with(false))
                return lower(b.v, definite(a))
            }
            if (b.definite) return !(a.nullable || a is ParamType && admitsNull(a)) && lower(b.v, a) && (a !is VarType || a.definite || upper(a.v, b))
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
        if (a is LitType && b is CapturedType && b.lower != null) return sub(a, b.lower!!)
        if (a is LitType) return !(a.nullable && !b.nullable) && b is ClassType && if (b.mentionsVar()) sub(a.default(), b) else a.fits(b)
        if (a is CapturedType) {
            if (b is CapturedType && b.arg === a.arg) return !a.nullable || b.nullable
            if (b is CapturedType && b.lower != null) return sub(a, b.lower!!)
            if (a.nullable && !takesNull(b)) return false
            val m = mark()
            if (sub(a.upper, b)) return true
            rollback(m)
            return a.exact?.let { sub(it, b) } == true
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
            // Only Java can say `List<? super String>`.
            if (q.variance == Variance.IN && declared == Variance.OUT || q.variance == Variance.OUT && declared == Variance.IN) decline("conflicting projection")
            when {
                q.variance == Variance.STAR -> true
                p.variance == Variance.STAR -> when {
                    q.variance == Variance.OUT || q.variance == Variance.INV && declared == Variance.OUT -> sub(b.symbol.params[i].bounds.firstOrNull() ?: Builtins.anyOrNull, q.type)
                    // Nothing is below whatever the star stands for.
                    q.variance == Variance.IN || declared == Variance.IN -> q.type.isClass("kotlin/Nothing") && !q.type.nullable
                    else -> false
                }
                q.variance == Variance.OUT && p.variance == Variance.IN -> sub(b.symbol.params[i].bounds.firstOrNull() ?: Builtins.anyOrNull, q.type)
                q.variance == Variance.OUT || q.variance == Variance.INV && declared == Variance.OUT -> p.variance != Variance.IN && sub(p.type, q.type)
                q.variance == Variance.IN || q.variance == Variance.INV && declared == Variance.IN -> p.variance != Variance.OUT && sub(q.type, p.type)
                else -> p.variance == Variance.INV && equal(p.type, q.type)
            }
        }
    }

    /** Whether Kotlin has passed something that can be null for the variable, or for one that goes into it. */
    private fun takesNull(v: InferVar, seen: HashSet<InferVar>): Boolean = seen.add(v) && (v.loose.isNotEmpty() || v.lowers.any { t ->
        val low = zonk(t).let { if (it is FlexType) it.lower else it }
        if (low is VarType) takesNull(low.v, seen) else low is ParamType && admitsNull(low)
    })

    /** Whether null is a value of the type whatever its parameters stand for. */
    private fun takesNull(t: Type): Boolean = when (t) {
        is ParamType -> t.nullable
        is CapturedType -> t.nullable || t.lower?.let { takesNull(it) } == true
        is InterType -> t.parts.all { takesNull(it) }
        is FlexType -> takesNull(t.upper)
        else -> admitsNull(t)
    }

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
        lowest = null
        if (sub(t, wanted)) {
            val open = zonk(wanted).let { if (it is FlexType) it.lower else it } as? VarType
            if (open != null) lowest?.let { push(open.v.values, it) }
            return true
        }
        rollback(m)
        val c = zonk(t).let { if (it is ParamType) bound(it, zonk(wanted)) ?: it else captured(it) }
        return c != t && !(zonk(t).nullable && !zonk(wanted).nullable) && sub(c, wanted)
    }

    /** The one bound of [t] that has the class of [wanted] as a supertype, with its projections captured. */
    private fun bound(t: ParamType, wanted: Type): Type? {
        val c = wanted.classType?.symbol ?: return null
        val seen = HashSet<TypeParam>()
        val classes = ArrayList<ClassType>()
        fun add(p: TypeParam, nullable: Boolean) {
            if (seen.add(p)) for (b in p.bounds) if (b is ParamType) add(b.param, nullable || b.nullable) else if (b is ClassType) classes.add(if (nullable) b.with(true) as ClassType else b)
        }
        add(t.param, false)
        return classes.singleOrNull { c in it.symbol.ancestry }?.let { captured(it) }
    }

    /** Keeps projections of plain arguments instead of capturing them. */
    private fun simpleSubst(t: ClassType): Subst = if (t.args.all { it.variance == Variance.INV }) Subst(t.symbol.params, t.args.map { it.type }) else substOf(t)

    /** Chooses a type for the variable from its constraints. Null when nothing determines it. */
    fun solve(v: InferVar): Type? {
        v.equals.map { zonk(it) }.firstOrNull { !it.mentionsVar() }?.let {
            // What Java leaves open about null is lost on the way to another variable.
            if (v.loose.isNotEmpty() && !admitsNull(it) && v.equals.any { e -> e is VarType }) decline("null of Java for the type of another call")
            return ofNull(it)
        }
        // Nothing is no type argument of a reified parameter.
        val lowers = v.lowers.map { zonk(it) }.filter { !it.mentionsVar() }.let { all -> if (v.param.reified && all.all { it.isClass("kotlin/Nothing") }) emptyList() else all }
        val uppers = v.uppers.map { zonk(it) }.filter { !it.mentionsVar() }
        if (lowers.isNotEmpty()) {
            val preferred = v.preferred + v.equals.flatMap { e -> (zonk(e) as? VarType)?.takeIf { !it.nullable && !it.definite }?.v?.preferred.orEmpty() }
            if (preferred.isNotEmpty()) approximate(join(preferred + lowers), true).let { if (check { agrees(v, it) }) return it }
            // `x ?: emptySet()` is a Set of what x has, whatever the call could have returned.
            val open = v.lowers.map { zonk(it) }.filter { t -> (t is ClassType || t is FlexType) && t.mentionsVar() && undetermined(t, v) }
            // What a generic function reference is cannot follow from values beside it that take other inputs.
            if (open.any { t -> (t.classType?.symbol as? FunctionClass)?.reflective == true && lowers.none { it.classType?.symbol is FunctionClass && it.classType!!.args.size == t.classType!!.args.size } }) decline("not enough information to infer a type")
            val joined = (if (open.isEmpty()) joinValues(lowers, valuesOf(v, lowers)) else join(lowers + open).also { if (it.mentionsVar()) return null }).let { if (v.loose.isEmpty() && v.lowers.none { t -> zonk(t).let { it is VarType && it.nullable } }) it else it.with(true) }
            if (joined is LitType) {
                uppers.firstOrNull { it is ClassType && (it.symbol.id in primitives || it.symbol.id in unsignedIntegers) && joined.fits(it) }?.let { return it.with(joined.nullable) }
                return joined.default()
            }
            if (ofNull(joined) !== joined) return ofNull(joined)
            // Null alone does not say what the variable is, if a use of the result does.
            if (joined == Builtins.nothingOrNull && v.loose.isEmpty()) v.asked.map { zonk(it) }.filter { !it.mentionsVar() && it != Builtins.anyOrNull }.let { asked ->
                asked.firstOrNull { u -> asked.all { it === u || check { sub(u, it) } } }?.let { return it }
            }
            // Other variables can depend on what the captured type stands for.
            return approximate(joined, true).let { t -> if (t === joined || check { agrees(v, t) }) t else joined }
        }
        // The declared bound of a parameter says what it can be, not what it is.
        if (v.asked.none { u -> zonk(u).let { !it.mentionsVar() } }) return null
        val some = v.uppers.any { u -> zonk(u).let { it is ClassType && !it.nullable } }
        val real = uppers.filter { it != Builtins.anyOrNull }.map { if (some && it is ClassType) it.with(false) else if (some && it is ParamType) definite(it) else it }
        if (real.isEmpty()) return Builtins.anyOrNull
        val captured = real.filterIsInstance<CapturedType>()
        if (captured.isNotEmpty()) {
            // K2 takes the largest type that is certain to be below them.
            // What the declaration asks for decides nothing alone, and another variable above can know more than this one.
            val declared = v.uppers.take(v.bounds).map { zonk(it) }
            if (v.param.reified || captured.any { c -> c.nullable || c in declared } || v.uppers.any { u -> zonk(u).let { it.mentionsVar() && !(it is VarType && it.v.below(captured)) } }) decline("nothing but a captured type to infer from")
            if (captured.any { it.lower == null }) return Builtins.nothing
            return captured[0].lower.takeIf { l -> captured.size == real.size && captured.all { it.lower == l } } ?: decline("nothing but a captured type to infer from")
        }
        return real.firstOrNull { u -> real.all { it === u || check { sub(u, it) } } } ?: if (real.count { it is ClassType && !it.symbol.isInterface } > 1) null else InterType(real)
    }

    /** The types of the values for [v]. Those that come by way of another variable are only among the [lowers]. */
    private fun valuesOf(v: InferVar, lowers: List<Type>): List<Type> {
        val all = v.values.map { zonk(it) }
        if (all.none { it.mentionsVar() }) return all
        return all.filter { !it.mentionsVar() }.let { known -> known + lowers.filter { it !in known } }
    }

    /** Whether all that is known of the variable is that it is below one of the [captured] types. */
    private fun InferVar.below(captured: List<CapturedType>): Boolean = equals.isEmpty() && lowers.all { zonk(it) is VarType } && uppers.any { zonk(it) in captured }

    /** Nothing but null went into a flexible type. K2 keeps it as it is. */
    private fun ofNull(t: Type): Type = if (t is FlexType && t.lower.isClass("kotlin/Nothing")) Builtins.nothingOrNull else t

    /** Whether nothing says anything about any of the variables in the type but the choice for [asking]. */
    private fun undetermined(t: Type, asking: InferVar): Boolean = when (t) {
        is VarType -> t.v !== asking && t.v !in builders && t.v.equals.isEmpty() && t.v.lowers.isEmpty() && t.v.uppers.size <= t.v.bounds
        is ClassType -> t.args.all { undetermined(it.type, asking) }
        is FlexType -> undetermined(t.lower, asking) && undetermined(t.upper, asking)
        else -> true
    }

    /**
     * The one of [among] to settle before [v]. K2 settles a variable that only
     * literals say something about after one above it that more is known of,
     * because the literal can still become a number of another type then.
     */
    fun beforeLiterals(v: InferVar, among: List<InferVar>): InferVar? {
        // A type that has to be known at run time comes first.
        if (v.param.reified || v.lowers.isEmpty() || speaks(v) || !onlyLiterals(told(v))) return null
        val asked = v.wanted.map { zonk(it) }.filter { !it.mentionsVar() && it != Builtins.anyOrNull }
        // This is what the variable is then, whatever comes first.
        if (asked.any { (it is ClassType || it is FlexType) && (it.classType?.symbol?.id in integers || it.classType?.symbol?.id in unsignedIntegers) }) return null
        fun asked(o: InferVar) = o.wanted.any { u -> zonk(u).let { !it.mentionsVar() && it != Builtins.anyOrNull } }
        val above = linkedSetOf(v)
        val todo = arrayListOf(v)
        while (todo.isNotEmpty()) {
            val at = todo.removeLast()
            val direct = (at.uppers + at.equals).mapNotNull { (zonk(it) as? VarType)?.v }
            // A variable that is above only with null does not stand among the types above.
            for (o in direct + among.filter { o -> o !in above && o.lowers.any { t -> zonk(t).let { it is VarType && it.v === at } } }) if (above.add(o)) todo.add(o)
        }
        above.remove(v)
        for (o in above) told(o).filterIsInstance<LitType>().let { all -> if (all.any { it.unsigned } && all.any { !it.unsigned }) decline("literals of different kinds") }
        if (above.any { it.param.reified && onlyLiterals(told(it)) }) return null
        val first = above.firstOrNull { it in among && (asked(it) || !onlyLiterals(told(it))) } ?: return null
        val all = told(first)
        if (onlyLiterals(all)) return null
        // Beside anything else the literal is what it always is.
        val other = all.any { t -> t is LitType && !onlyLiterals(listOf(t)) || (if (t is FlexType) t.lower else t).classType?.symbol.let { it !== Builtins.int.symbol && (it?.id in integers || it?.id in unsignedIntegers) } }
        // Which of the two K2 settles first depends on where a type from outside comes from.
        if (other && (asked(v) || asked(first))) decline("literal beside other numbers where a type is asked for")
        for (t in all) if (first.lowers.none { zonk(it) == t } && first.equals.none { zonk(it) == t }) push(first.lowers, t)
        return first
    }

    /** Collects the types below [o], also those by way of other variables. */
    private fun told(o: InferVar, into: LinkedHashSet<Type>, seen: HashSet<InferVar>, nullable: Boolean) {
        if (seen.add(o)) for (t in o.lowers + o.equals) zonk(t).let { z -> if (z is VarType) told(z.v, into, seen, nullable || z.nullable) else if (!z.mentionsVar()) into.add(if (nullable) z.with(true) else z) }
    }

    private fun told(o: InferVar): List<Type> = if (o.lowers.isEmpty() && o.equals.isEmpty()) emptyList() else LinkedHashSet<Type>().also { told(o, it, HashSet(), false) }.toList()

    /** Whether a value or another use tells the variable, and not only what it must be within. */
    fun valued(v: InferVar): Boolean = (v.lowers + v.equals).any { !zonk(it).mentionsVar() }

    /** Whether nothing tells the variable but the bound of a type parameter that it has to be within. */
    fun bounded(v: InferVar): Boolean = v.derived.isNotEmpty() && !valued(v) && v.wanted.none { !zonk(it).mentionsVar() }

    /** Whether a type right below the variable is no literal, which is the case for most and quick to see. */
    private fun speaks(v: InferVar): Boolean {
        for (i in v.lowers.indices) v.lowers[i].let { if (it !is LitType && it !is VarType && (it.nullable || it.classType?.symbol !== Builtins.nothing.symbol) && !it.mentionsVar()) return true }
        return false
    }

    /** Whether only literals say something about the variable. */
    fun fromLiterals(v: InferVar): Boolean = !v.param.reified && v.equals.isEmpty() && v.lowers.isNotEmpty() && !speaks(v) && v.lowers.none { zonk(it).let { t -> t !is VarType && t.mentionsVar() } } && onlyLiterals(told(v))

    /** Whether all of [types] but Nothing are numbers that can still get another type. A literal that only a Long can hold is one. */
    fun onlyLiterals(types: List<Type>): Boolean {
        val rest = types.filter { it.nullable || !it.isClass("kotlin/Nothing") }
        return rest.isNotEmpty() && rest.all { it is LitType && (it.unsigned || it.value.toInt().toLong() == it.value) }
    }

    /** How many variables only literals decided. */
    var literally = 0

    fun fix(v: InferVar, t: Type): Boolean {
        if (fromLiterals(v)) literally++
        v.fixed = t
        fixes.add(v)
        return agrees(v, t)
    }

    private fun asArgument(v: InferVar, t: Type): Type {
        for (i in v.arguments.indices step 2) if (v.arguments[i] == t) return v.arguments[i + 1]
        return t
    }

    private fun agrees(v: InferVar, t: Type): Boolean {
        return v.lowers.indices.all { sub(v.lowers[it], t) } && v.uppers.indices.all { sub(asArgument(v, t), v.uppers[it]) } && v.equals.indices.all { equal(v.equals[it], t) }
    }

    /** Asks without leaving constraints behind. */
    inline fun check(test: () -> Boolean): Boolean {
        val m = mark()
        return test().also { rollback(m) }
    }

    /** The least common supertype of [types], where those of [values] have one definite argument for each projection. */
    fun joinValues(types: List<Type>, values: List<Type> = types): Type {
        if (values.isEmpty() || types.size == 1 && values.size == 1) return join(types)
        fun fresh(t: Type): Type = when (t) {
            is ClassType -> if (t.args.all { it.variance == Variance.INV }) t else captured(ClassType(t.symbol, t.args.map { Arg(it.variance, it.type) }, t.nullable, t.ext, t.written, t.contexts)).let { c ->
                // The bound of a Java class leaves open whether null is a value of what `*` stands for. K2 takes the bound without null here.
                (c as ClassType).args.map { a -> (a.type as? CapturedType)?.takeIf { it.arg.variance == Variance.STAR && it.upper is FlexType && it.exact == null }?.let { Arg(a.variance, CapturedType(it.arg, (it.upper as FlexType).lower, it.nullable, real = it.real)) } ?: a }
                    .let { args -> if (args.indices.all { args[it] === c.args[it] }) c else ClassType(c.symbol, args, c.nullable, c.ext, contexts = c.contexts) }
            }
            is FlexType -> if (isRaw(t)) t else t.map { fresh(it) }
            else -> t
        }
        return join(types.filter { it !in values } + values.map(::fresh))
    }

    /** The least common supertype. */
    fun join(types: List<Type>): Type {
        val distinct = types.distinct()
        if (distinct.size == 1) return distinct[0]
        types.firstOrNull { it is ClassType && it.guess }?.let { guess -> distinct.any { t -> (if (t is FlexType) t.lower else t).classType?.symbol.let { it !== guess.symbol && (it?.id in integers || it?.id in unsignedIntegers) } } }?.let { if (it) decline("literal beside other numbers") }
        // Beside another argument, what a projection from Java stands for is not null.
        if (distinct.any { it is CapturedType && it.upper is FlexType }) return join(distinct.map { if (it is CapturedType && it.upper is FlexType) it.upper.lower.with(it.nullable) else it })
        val flexible = distinct.any { it is FlexType && admitsNull(it.upper) }
        val promised = distinct.all { it is FlexType && !admitsNull(it.upper) }
        val nullable = distinct.any { it.nullable }
        val nothing = Builtins.nothing.symbol
        val rest = distinct.filter { it.symbol !== nothing }
        if (rest.isEmpty()) return if (nullable) Builtins.nothingOrNull else Builtins.nothing
        if (rest.size == 1) return if (nullable) rest[0].with(true) else rest[0]
        val lits = rest.filterIsInstance<LitType>()
        if (lits.size == rest.size) {
            if (lits.all { it.unsigned }) return LitType(lits.maxOf { it.value.toULong() }.toLong(), nullable, false, true)
            if (lits.any { it.unsigned } && lits.any { !it.unsigned }) decline("literals of different kinds")
            if (lits.none { it.unsigned }) return LitType(lits.maxByOrNull { kotlin.math.abs(it.value.toDouble()) }!!.value, nullable, lits.any { it.computed })
        }
        var plain = rest.filter { it !is LitType }.map { it.with(false) }.distinct()
        if (lits.isNotEmpty()) {
            val number = plain.filterIsInstance<ClassType>().singleOrNull { it.symbol.id in integers || it.symbol.id in unsignedIntegers }
            if (number == null || lits.any { it.unsigned != (number.symbol.id in unsignedIntegers) || !it.fits(number) }) plain = (plain + lits.map { it.default().with(false) }).distinct()
        }
        val best = plain.firstOrNull { u -> !u.mentionsVar() && plain.all { it === u || check { sub(it, u) } } }
        // The bounds of collections from Java can have different supertypes in common.
        val split = best is FlexType && best.lower.symbol !== best.upper.symbol && plain.any { !check { sub(if (it is FlexType) it.lower else it, best.lower) } }
        val result = if (split) flexible(join(plain.map { if (it is FlexType) it.lower else it }), join(plain.map { if (it is FlexType) it.upper else it })) else best ?: joinClasses(plain.map { if (it is FlexType) it.lower else it })
        val full = if (nullable) result.with(true) else result
        return if (flexible && !nullable) (if (full is FlexType) flexible(full.lower, full.upper.with(true)) else FlexType(full, full.with(true))) else if (promised) promised(full) else if (full is FlexType && !flexible) flexible(definite(full), full.upper) else full
    }

    private fun joinClasses(types: List<Type>): Type {
        // Erase each operand to classes. A type parameter contributes its bounds.
        val classes = types.map { t -> classesOf(t).also { if (it.isEmpty()) return Builtins.any } }
        val orNull = types.any { admitsNull(it) }
        fun has(all: List<ClassType>, s: ClassSymbol) = all.any { it.symbol.ancestry.containsKey(s) }
        var common = classes[0].flatMap { it.symbol.ancestry.keys }.distinct().filter { s -> classes.all { has(it, s) } }
        common = common.filter { s -> common.none { it !== s && it.ancestry.containsKey(s) } }
        if (common.size > 1) common = common.filter { it !== Builtins.any.symbol }
        // A type parameter that all of them are below says more than its bounds.
        val params = types.map(::paramsOf).reduce { a, b -> a intersect b }.let { all -> all.filter { p -> all.none { it !== p && p in paramsOf(it.type) } } }
        if (params.isNotEmpty()) {
            common = common.filter { s -> params.none { has(classesOf(it.type), s) } }
            if (common.isNotEmpty()) decline("type parameter and class in common")
            return (if (params.size == 1) params[0].type else InterType(params.map { it.type })).let { if (types.any(::marked)) it.with(true) else it }
        }
        if (joining == 0) limit = types.maxOf(::depth)
        val parts = common.map { s -> joinArgs(s, classes.map { all -> all.firstNotNullOf { view(it, s) } }, types) }
        val result = if (parts.isEmpty()) Builtins.any else parts.singleOrNull() ?: InterType(parts)
        return if (orNull) result.with(true) else result
    }

    private fun paramsOf(t: Type): Set<TypeParam> = when (t) {
        is ParamType -> t.param.bounds.flatMapTo(linkedSetOf(t.param)) { paramsOf(it) }
        is FlexType -> paramsOf(t.lower)
        is CapturedType -> paramsOf(t.upper)
        is InterType -> t.parts.flatMapTo(LinkedHashSet()) { paramsOf(it) }
        else -> emptySet()
    }

    /** Whether the type says itself that null is a value of it, which a type parameter leaves to its argument. */
    private fun marked(t: Type): Boolean = t.nullable || t is CapturedType && marked(t.upper)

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
    private var limit = 0

    private fun depth(t: Type): Int = when (t) {
        is ClassType -> 1 + (t.args.maxOfOrNull { if (it.variance == Variance.STAR) 1 else depth(it.type) } ?: 0)
        is FlexType -> depth(t.lower)
        is InterType -> t.parts.maxOf(::depth)
        else -> 1
    }

    /** Whether the arguments are the very [types] whose supertype they belong to, as for `Comparable<Int>` of `Int`. There is no end to that. */
    private fun returns(types: List<Type>, args: List<Type>): Boolean {
        val from = types.toSet()
        val all = args.mapTo(HashSet()) { if (it is FlexType) it.lower else it }
        if (all.size != from.size) return false
        val symbols by lazy(LazyThreadSafetyMode.NONE) { types.mapNotNullTo(HashSet()) { t -> (if (t is CapturedType && t.arg.variance == Variance.STAR) t.upper else t).classType?.symbol } }
        return all.all { t -> t in from || t is CapturedType && t.arg.variance == Variance.STAR && classesOf(t.upper).let { above -> above.isNotEmpty() && above.all { it.symbol in symbols } } }
    }

    private fun joinArgs(symbol: ClassSymbol, views: List<ClassType>, types: List<Type>): ClassType {
        if (symbol.params.isEmpty()) return symbol.plain(false)
        val args = symbol.params.indices.map { i ->
            // What is not known yet can be anything, so it does not take part.
            val column = views.map { it.args[i] }.let { all -> all.filter { it.type !is VarType }.ifEmpty { all } }
            if (column.all { it == column[0] }) return@map column[0]
            if (checked && column.all { a -> a.type.let { it is CapturedType && it.arg.variance == Variance.STAR } }) return@map Arg(Variance.STAR, Builtins.anyOrNull)
            if (joining > limit) return@map Arg(Variance.STAR, Builtins.anyOrNull)
            if (symbol.params[i].variance != Variance.IN && column.none { it.variance == Variance.STAR } && returns(types, column.map { it.type })) return@map Arg(Variance.STAR, Builtins.anyOrNull)
            joining++
            try {
                when {
                    column.any { it.variance == Variance.STAR } || column.any { it.variance == Variance.IN } && column.any { it.variance == Variance.OUT } -> Arg(Variance.STAR, Builtins.anyOrNull)
                    symbol.params[i].variance == Variance.IN -> Arg(Variance.INV, meet(column.map { it.type }))
                    column.any { it.variance == Variance.IN } -> Arg(Variance.IN, meet(column.map { it.type }))
                    symbol.params[i].variance == Variance.OUT -> Arg(Variance.INV, join(column.map { it.type }))
                    // `Inv<Inv<*>>` and the like are no more than `Inv<*>`.
                    else -> join(column.map { it.type }).let { t -> if (t is ClassType && t.symbol === symbol && t.args[i].variance == Variance.STAR) Arg(Variance.STAR, Builtins.anyOrNull) else Arg(Variance.OUT, t) }
                }
            } finally {
                joining--
            }
        }
        return ClassType(symbol, args, false)
    }

    /** The type of the values that all of [types] have. */
    private fun meet(types: List<Type>): Type {
        val parts = types.flatMap { if (it is InterType) it.parts else listOf(it) }
        if (parts.any { it is FlexType }) {
            val low = meet(parts.map { if (it is FlexType) it.lower else it })
            val high = meet(parts.map { if (it is FlexType) it.upper else it })
            return if (low.isClass("kotlin/Nothing") && !low.nullable) high else flexible(low, high)
        }
        val firm = parts.any { !admitsNull(it) }
        val distinct = parts.map { if (firm) definite(it) else it }.distinct()
        if (distinct.any { it.mentionsVar() }) decline("open type in a contravariant position")
        val rest = distinct.filter { t -> distinct.none { o -> o !== t && check { sub(o, t) } && !check { sub(t, o) } } }
        return rest.fold(emptyList<Type>()) { all, t -> if (all.any { o -> check { sub(o, t) } && check { sub(t, o) } }) all else all + t }.let { it.singleOrNull() ?: InterType(it) }
    }

    private fun starSays(p: TypeParam, upper: Type): Boolean =
        if (upper is InterType) false else if (upper == Builtins.anyOrNull) p.bounds.all { it == upper } else p.bounds.any { it == upper || mentionsParam(it) { true } }

    /** Replaces captured types by the nearest type that can be written, and what takes no value that can exist by `*`. */
    fun approximate(t: Type, up: Boolean): Type {
        if (!t.mentionsCaptured() && !t.takesImpossible()) return t
        return when (t) {
            is CapturedType -> {
                val bound = if (up) approximate(t.upper, true) else t.lower ?: Builtins.nothing
                if (t.nullable) bound.with(true) else bound
            }
            is ClassType -> ClassType(t.symbol, t.args.mapIndexed { i, a ->
                if (a.variance == Variance.STAR) return@mapIndexed a
                val inner = a.type
                val declared = t.symbol.params[i].variance
                if (inner is InterType && inner.isImpossible && (declared == Variance.IN || a.variance == Variance.IN)) return@mapIndexed Arg(Variance.STAR, Builtins.anyOrNull)
                if (!inner.mentionsCaptured() && !inner.takesImpossible()) return@mapIndexed a
                when {
                    // A star says no more than the bound of the parameter, which can differ from that of the captured one.
                    inner is CapturedType && a.variance == Variance.INV && declared == Variance.INV && !inner.nullable ->
                        if (inner.arg.variance == Variance.STAR && !starSays(t.symbol.params[i], inner.upper)) Arg(Variance.OUT, approximate(inner.upper, true)) else inner.arg
                    declared == Variance.OUT || a.variance == Variance.OUT -> Arg(a.variance, approximate(inner, up))
                    declared == Variance.IN || a.variance == Variance.IN -> approximate(inner, !up).let { if (inner !is InterType && it == Builtins.nothing || it is FlexType && it.lower == Builtins.nothing) Arg(Variance.STAR, Builtins.anyOrNull) else Arg(a.variance, it) }
                    else -> Arg(Variance.OUT, approximate(inner, true))
                }
            }, t.nullable, t.ext, contexts = t.contexts)
            is FlexType -> t.map { approximate(it, up) }
            is InterType -> t.parts.map { approximate(it, up) }.let { if (up) InterType(it) else meet(it) }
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
    "kotlin/Comparable" -> comparesTo(t.args[0])
    else -> false
} else when (t.symbol.id) {
    "kotlin/Int" -> value in Int.MIN_VALUE..Int.MAX_VALUE
    "kotlin/Long" -> true
    "kotlin/Short" -> !computed && value in Short.MIN_VALUE..Short.MAX_VALUE
    "kotlin/Byte" -> !computed && value in Byte.MIN_VALUE..Byte.MAX_VALUE
    "kotlin/Any", "kotlin/Number", "java/io/Serializable" -> true
    "kotlin/Comparable" -> comparesTo(t.args[0])
    else -> false
}

/** Whether a literal can be compared to every value of [to], as it can to one that is of its own type and another. */
private fun LitType.comparesTo(to: Arg): Boolean {
    val own = default().with(false)
    return to.variance == Variance.STAR || to.type == own || (to.type as? InterType)?.parts?.contains(own) == true
}

internal fun LitType.default(): Type = (if (unsigned) (if (value.toULong() <= UInt.MAX_VALUE) Builtins.uint else Builtins.ulong) else if (value in Int.MIN_VALUE..Int.MAX_VALUE) Builtins.int else Builtins.long).with(nullable)
