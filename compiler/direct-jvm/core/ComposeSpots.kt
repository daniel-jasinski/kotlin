package org.jetbrains.kotlin.direct

/** Where code stands, as far as it matters to what it composes. */
internal open class Spot(val outer: Spot?, val live: Boolean) {
    /** The function or lambda around it. */
    open val code: Routine? get() = outer?.code

    /** What the composable code here talks to. */
    open val composer: Local? get() = outer?.composer
}

/** The members of a class. They compose nothing of the code around it. */
internal class Inside(outer: Spot?) : Spot(outer, false)

/** A `try`. The composition cannot recover from what leaves its [body] early. */
internal class Attempt(outer: Spot, val body: Boolean) : Spot(outer, outer.live)

/** The arguments of a call. */
internal class Arguments(outer: Spot, val composable: Boolean, val catches: Boolean) : Spot(outer, outer.live)

/**
 * A part of composable code that may need a group of its own, so that the
 * composition can tell its content from what comes before and after it.
 */
internal open class Span(outer: Spot?, live: Boolean, private val transparent: Boolean = false) : Spot(outer, live) {
    /** Whether it calls something composable, and whether that puts groups in the composition. */
    var composes = false
    var groups = false

    /** Whether code in it leaves it. */
    var leaves = false

    /** The ends of groups that such code has to write first. */
    private val exits = ArrayList<MutableList<Expr>>()
    private val gaps = ArrayList<Gap>()

    fun leave(exit: MutableList<Expr>) { leaves = true; exits.add(exit) }

    private fun compose(grouped: Boolean) {
        composes = true
        if (grouped) groups = true
        gaps.lastOrNull()?.needed = true
    }

    /** Gives a group to every part that can have one. */
    fun needAll() { for (g in gaps) g.needed = true }
    fun settle() { for (g in gaps) g.settle() }
    open fun end(make: () -> Expr) { for (e in exits) e.add(make()) }

    /** Settles what is in it, which gets a group that [make] ends. */
    fun close(make: () -> Expr) { settle(); end(make) }

    companion object {
        /** Tells the code around that there is a composable call at [at], and whether it is one with groups. */
        fun composes(at: Spot, grouped: Boolean) {
            var p: Spot? = at
            var groups = grouped
            while (p != null && p !is Inside) {
                if (p is Span) { p.compose(groups); groups = true }
                if (p is Routine && !p.inlined) return
                p = p.outer
            }
        }

        fun add(gap: Gap, at: Spot) {
            var p: Spot? = at
            while (p != null) {
                if (p is Span && !p.transparent) {
                    p.gaps.add(gap)
                    if (p !is Routine || !p.inlined || p.own != null) return
                }
                p = p.outer
            }
        }

        /** Tells the nearest inline call around that a lambda of it has groups. */
        fun capture(at: Spot) { generateSequence(at.outer) { it.outer }.firstNotNullOfOrNull { it as? Lambdas }?.captures = true }
    }
}

/** A [span] that gets a group only if something else in the same place composes too. */
internal class Gap(private val span: Span, private val end: () -> Expr, private val realize: () -> Unit) {
    var needed = false
    private var done = false
    private var passed = false
    fun settle() {
        if (needed && !done) {
            done = true
            span.close(end)
            realize()
        } else if (!done && !passed) {
            passed = true
            span.settle()
        }
    }
}

/** The lambdas of a call of an inline function that is not composable. Each needs a group if the function has several ([grouped]). */
internal class Lambdas(outer: Spot, val grouped: Boolean) : Span(outer, outer.live) { var captures = false }

internal class Turns(outer: Spot, val loop: Loop) : Span(outer, outer.live) {
    private val jumps = ArrayList<MutableList<Expr>>()

    /** Whether some turns can end early, so that each needs a group. */
    var separate = false
        private set

    fun jump(j: Jump, exit: MutableList<Expr>) {
        if (j.loop !== loop) return leave(exit)
        leaves = true
        if (j.next) separate = true
        jumps.add(exit)
    }

    override fun end(make: () -> Expr) {
        super.end(make)
        if (!separate) return
        for (e in jumps) e.add(make())
        jumps.clear()
    }
}

/**
 * A function or lambda. It is composable if it has a composer of its [own]. If
 * it is [inlined], its code runs as part of that around it, and [keeps] says
 * whether that code can be composable because of it. Nothing in it may compose
 * if it is [silent]. Its parameter is `crossinline` if it [crosses].
 */
internal class Routine(outer: Spot?, val frame: Frame, val own: Local? = null, val inlined: Boolean = false, private val keeps: Boolean = false, val silent: Boolean = false, val crosses: Boolean = false, val composition: Composition? = null) :
    Span(outer, own != null || inlined && keeps && outer?.live == true) {
    override val code: Routine get() = this
    override val composer: Local? get() = own ?: outer?.composer

    /** The parameters in the order of their slots, the instance behind them if there is one. */
    var inputs: List<Local> = emptyList()
    var self: ClassSymbol? = null
    var used = BooleanArray(0)

    /** What the caller knows about them, and what is known once the code has compared them. They are the same if it does not. */
    var changed: List<Local> = emptyList()
    var words: List<Local> = emptyList()
    val compares: Boolean get() = words !== changed

    /** The parameters with a default that is not always the same. */
    val varying = HashSet<Local>()
    var groupRequired = false
    var returnsEarly = false

    /** Whether code in it leaves groups that only the runtime library knows. */
    var breaksOut = false
    var marker: Local? = null

    /** Whether parameters of it are known to a code further in, for which nothing between may run at another time. */
    val passes: Boolean get() = inlined && keeps
}
