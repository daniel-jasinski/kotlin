private val integerTargets = setOf("kotlin/Long", "kotlin/Short", "kotlin/Byte")
fun Ty.acceptsIntegerLiteral() = key in integerTargets
private val noSlots=IntArray(0)
data class Arg(val node:Int,val label:String,val literal:Long?,var ty:Ty,val lambda:Boolean=false,val trailing:Boolean=false)
class Solution(
    val choice: Candidate,
    val slots: IntArray,
    val members: Map<Ty, Ty>,
    var defaultsUsed: Int = 0,
    val explicit: Boolean = false,
) {
    private var inferred: MutableMap<Ty, Ty>? = null
    val vars: Map<Ty, Ty> get() = inferred ?: members

    fun bind(key: Ty, ty: Ty) {
        val map = inferred ?: HashMap<Ty, Ty>(4).also {
            if (members.isNotEmpty()) it.putAll(members)
            inferred = it
        }
        map[key] = ty
    }

    // A type argument in an invariant position fixes the variable. Lower bounds from
    // covariant positions may still widen until candidate selection.
    private var equalities: MutableSet<Ty>? = null
    fun fix(key: Ty) {
        (equalities ?: HashSet<Ty>().also { equalities = it }).add(key)
    }
    fun fixed(key: Ty) = explicit || equalities?.contains(key) == true

    // A consumer of Animal places an upper bound on T. A producer of Dog
    // can still fix T to Dog, regardless of the order of the two arguments.
    private var ceilings: MutableMap<Ty, Ty>? = null
    fun ceiling(key: Ty) = ceilings?.get(key)
    fun limit(key: Ty, ty: Ty) {
        (ceilings ?: HashMap<Ty, Ty>().also { ceilings = it })[key] = ty
    }

    val target get()=choice.d
    val result get()=target.type.sub(vars)
}
class Inference(private val index: Index, private val callerBounds: Map<Ty, Ty> = emptyMap()) {
    fun assign(source:Ty,want:Ty):Boolean {
        if (source.invalid || want.invalid) return false
        if (source==want) return true
        if (want.intersection) return want.args.all { assign(source,it) }
        if (source.intersection) return source.args.any { assign(it,want) }
        if (index.get(source.key)?.flavor == "ENUM_CLASS" &&
            want.key in listOf("java/lang/Enum","kotlin/Enum") && want.args.singleOrNull() == source.optional(false)) {
            return !source.nullable || want.nullable
        }
        if (source.nullable && !want.nullable && !want.platform) return false
        if (source.variable) {
            if (source.optional() == want) return true
            if (want.key == anyType.key && (want.nullable || want.platform || source.key.endsWith(" & Any"))) return true
            val bound = callerBounds[source.parameter()] ?: return false
            // A recursive bound like Comparable<T> is a concrete constraint,
            // not an invitation to replace every T recursively.
            if (bound.invalid || bound.variable) return false
            if (bound.key == want.key && bound.args == want.args) return !bound.nullable || want.nullable
            if (want.open && !bound.intersection) return false
            return assign(bound,want)
        }
        if (source.key==bottom.key || want.key==anyType.key) return true
        val projected=index.asParent(source,want.key) ?: return false
        return projected.args.size==want.args.size && projected.args.indices.all { i ->
            val input = projected.args[i]
            val output = want.args[i]
            input == output || output.key == "*" || when (direction(want, i)) {
                Variance.OUT -> assign(input,output)
                Variance.IN -> assign(output,input)
                Variance.INVARIANT -> false
            }
        }
    }
    private fun direction(formal: Ty, i: Int): Variance {
        if (formal.lambda) return if (i == formal.args.lastIndex) Variance.OUT else Variance.IN
        return index.get(formal.key)?.direction(i) ?: Variance.INVARIANT
    }

    internal fun join(a: Ty, b: Ty): Ty? {
        if (a.invalid || b.invalid) return null
        if (a == b) return a
        if (a.key == bottom.key) return b.optional(a.nullable || b.nullable)
        if (b.key == bottom.key) return a.optional(a.nullable || b.nullable)
        val left = a.optional(false)
        val right = b.optional(false)
        val type = when {
            assign(left, right) -> right
            assign(right, left) -> left
            left.open || right.open -> return null
            else -> index.commonParent(left, right)?.takeUnless { it == anyType } ?: return null
        }
        // Unrelated classes can also have an intersection of common interfaces.
        // Do not guess a top type when the hierarchy is incomplete.
        return type.optional(a.nullable || b.nullable)
    }

    fun constrain(formal:Ty,actual:Ty,sol:Solution, invariant:Boolean=false):Boolean {
        if (formal.invalid || actual.invalid || (actual.nullable && !formal.nullable && !formal.platform && !formal.variable)) return false
        if (formal.variable) {
            if (formal.key.endsWith(" & Any")) {
                if (actual.nullable || actual.open) return false
                return constrain(formal.parameter(),actual,sol)
            }
            val key = formal.parameter()
            val current = sol.vars[key]
            if (key !in sol.target.vars) {
                if (current == null) return actual.variable && actual.parameter() == key && (formal.nullable || !actual.nullable)
                val substituted = if (formal.nullable) current.optional() else current
                return if (invariant) actual == substituted else assign(actual, substituted)
            }
            if (invariant && formal.nullable && !actual.nullable) return false
            val bound = if (formal.nullable) actual.optional(false) else actual
            if (current != null && sol.fixed(key)) {
                val fixed = if (formal.nullable) current.optional() else current
                return if (invariant) actual == fixed else assign(actual, fixed)
            }
            val combined = when {
                current == null -> bound
                invariant -> bound.takeIf { assign(current, it) } ?: return false
                else -> join(current, bound) ?: return false
            }
            if (invariant) sol.fix(key)
            if (current != combined) sol.bind(key, combined)
            return true
        }
        if (actual.variable) return !invariant && assign(actual,formal)
        if (actual.key==bottom.key) return !invariant
        if (invariant && (actual.key != formal.key || actual.nullable != formal.nullable)) return false
        val projected=index.asParent(actual,formal.key) ?: return false
        if (formal.args.size!=projected.args.size) return false
        for (i in formal.args.indices) {
            val arg=formal.args[i]
            // Function input positions are contravariant. A block accepting a
            // supertype of the receiver must not widen the result of apply.
            val variance = if (invariant) Variance.INVARIANT else direction(formal,i)
            if (variance == Variance.IN) {
                val upper = projected.args[i]
                if (arg.variable && !arg.nullable && arg.parameter() in sol.target.vars) {
                    val previous = sol.ceiling(arg.parameter())
                    when {
                        previous == null || assign(upper,previous) -> sol.limit(arg.parameter(),upper)
                        !assign(previous,upper) -> return false
                    }
                    continue
                }
                val input = arg.sub(sol.vars)
                if (input == projected.args[i] || assign(input, projected.args[i])) continue
                if (!input.open) return false
            }
            val exact = variance == Variance.INVARIANT
            if (arg.key!="*" && !constrain(arg,projected.args[i],sol,exact)) return false
        }
        return true
    }
    private fun fit(c:Candidate,args:List<Arg>,expected:Ty,types:List<Ty>):Solution? {
        val d=c.d
        if ((d.origin=="java" || d.origin=="static") && args.any { it.label.isNotEmpty() }) return null
        val rest = d.shape.spread
        if (!d.shape.accepts(args.size) && (c.inheritedDefaults == 0L ||
            args.size > d.shape.maximum || d.shape.invalidType || d.shape.unsupported)) return null
        if (rest && args.any { it.lambda || it.label.isNotEmpty() }) return null
        val owner = c.viewed?.let { index.get(it.key)?.substitutions(it) }.orEmpty()
        // Binary metadata can use the same local name for a method and
        // class parameter. Method inference must start without that binding.
        val members = if (owner.isNotEmpty() && d.vars.keys.any { it in owner }) owner - d.vars.keys else owner
        val sol = Solution(c, if (args.isEmpty()) noSlots else IntArray(args.size), members, explicit = types.isNotEmpty())
        if (types.isNotEmpty()) {
            if (types.size!=d.vars.size || types.any { it.invalid }) return null
            var slot = 0
            for (key in d.vars.keys) sol.bind(key, types[slot++])
        }
        if (d.ext != null && !constrain(d.ext, c.extension ?: return null, sol)) return null
        var used=0L
        var named=false
        for ((i,arg) in args.withIndex()) {
            val j=when {
                arg.label!="" -> { named=true; d.params.indexOfFirst { it.name==arg.label } }
                arg.trailing && i==args.lastIndex -> d.params.lastIndex
                named -> return null
                rest -> minOf(i,d.params.lastIndex)
                else -> i
            }
            if (j<0 || !d.params[j].many && used and (1L shl j)!=0L) return null
            if (d.params[j].many && d.params[j].type.open && types.isEmpty() && arg.ty!=args[d.params.lastIndex].ty) return null
            used=used or (1L shl j)
            sol.slots[i]=j
            val p=d.params[j].type
            if (arg.lambda) {
                if (!p.lambda) return null
                continue
            }
            val actual=arg.ty
            if (actual.invalid || p.invalid) return null
            if (actual==p && !p.open) continue
            if (arg.literal!=null && p.acceptsIntegerLiteral() && actual==intType) {
                if (p.key=="kotlin/Byte" && arg.literal>127 || p.key=="kotlin/Short" && arg.literal>32767) return null
                continue
            }
            if (!constrain(p,actual,sol)) return null
        }
        for (j in d.params.indices) if (used and (1L shl j)==0L) {
            if (d.params[j].many) continue
            if (!d.params[j].optional && c.inheritedDefaults and (1L shl j) == 0L) return null
            sol.defaultsUsed++
        }
        // A target argument in an invariant position fixes the lower bound,
        // including mutableListOf(Dog()) assigned to MutableList<Animal>.
        if (d.type.open && d.type.key == expected.key && !expected.invalid && expected.closedOver(callerBounds.keys) &&
            d.type.args.size == expected.args.size) {
            for (i in expected.args.indices) {
                if (direction(d.type,i) != Variance.INVARIANT) continue
                val v = d.type.args[i]
                if (v.variable && v.parameter() in d.vars && !constrain(v,expected.args[i],sol,true)) return null
            }
        }
        if (args.none { it.lambda } && d.vars.isNotEmpty() && !expected.invalid && sol.vars.keys.containsAll(d.vars.keys).not()) {
            if (d.type.variable) {
                if (!constrain(d.type,expected,sol)) return null
            } else if (d.type.key == expected.key && d.type.args.size == expected.args.size) {
                // In a produced type, a fixed argument such as Nothing in
                // Result<T, Nothing> flows toward the contextual argument.
                for (i in d.type.args.indices) {
                    val formal = d.type.args[i]
                    if (formal.open && !constrain(formal,expected.args[i],sol)) return null
                }
                if (!assign(sol.result,expected)) return null
            }
        }
        for (key in d.vars.keys) {
            val upper = sol.ceiling(key) ?: continue
            val lower = sol.vars[key]
            if (lower == null) sol.bind(key,upper)
            else if (!assign(lower,upper)) return null
        }
        // A failed declared bound rules out this candidate before overload selection.
        if (choicesKnown(sol) && !complete(sol)) return null
        return sol
    }
    private fun choicesKnown(s: Solution) =
        s.target.vars.isNotEmpty() && s.target.vars.keys.all { s.vars[it]?.closedOver(callerBounds.keys) == true }

    // Compare declaration domains. Substituting a call's inferred String for an
    // unbounded T would make f(T) outrank f(Any?) for every String argument.
    private fun domain(candidate: Solution, formal: Ty): Ty {
        if (!formal.open) return formal
        val owner = formal.sub(candidate.members)
        return owner.sub(candidate.target.vars)
    }

    private fun atLeastAsSpecific(a: Solution, b: Solution, args: List<Arg>): Boolean {
        val x = a.target
        val y = b.target
        if (x.ext != null && y.ext != null && !assign(domain(a,x.ext), domain(b,y.ext))) return false
        for (i in args.indices) {
            val left = domain(a,x.params[a.slots[i]].type)
            val right = domain(b,y.params[b.slots[i]].type)
            if (left == right) continue
            if (args[i].literal != null && left.key == intType.key && right.acceptsIntegerLiteral()) continue
            if (!assign(left,right)) return false
        }
        return true
    }

    private fun dominates(a: Solution, b: Solution, args: List<Arg>): Boolean {

        val x = a.target
        val y = b.target
        if (!atLeastAsSpecific(a,b,args)) return false
        if (!atLeastAsSpecific(b,a,args)) return true
        if (x.shape.spread != y.shape.spread) return !x.shape.spread
        if (a.defaultsUsed != b.defaultsUsed) return a.defaultsUsed < b.defaultsUsed
        if (x.vars.isEmpty() != y.vars.isEmpty()) return x.vars.isEmpty()
        return false
    }

    fun solve(choices:List<Candidate>,args:List<Arg>,expected:Ty,explicit:List<Ty>):Solution? {
        if (choices.size == 1) return fit(choices[0],args,expected,explicit)
        var first: Solution? = null
        var applicable: ArrayList<Solution>? = null
        for (candidate in choices) {
            // Return context can constrain the winner, but cannot eliminate
            // a more specific overload in favor of a different declaration.
            val next = fit(candidate, args, unknown, explicit) ?: continue
            if (first == null) first = next
            else {
                if (applicable == null) applicable = arrayListOf(first)
                applicable.add(next)
            }
        }
        val all = applicable
        val chosen = if (all == null) first else all.singleOrNull { x ->
            all.all { y -> x === y || dominates(x,y,args) }
        }
        if (chosen == null || expected.invalid || !chosen.target.type.open) return chosen
        return fit(chosen.choice,args,expected,explicit)
    }
    fun complete(sol:Solution):Boolean {
        for ((name,limit) in sol.target.vars) {
            val ty=sol.vars[name] ?: return false
            if (ty.key == bottom.key && !sol.explicit) return false
            val ceiling = sol.ceiling(name)
            if (ceiling != null && !assign(ty,ceiling)) return false
            if (!assign(ty,limit.sub(sol.vars))) return false
        }
        return true
    }
}
