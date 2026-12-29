package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.deserialization.TypeTable
import org.jetbrains.kotlin.metadata.deserialization.isInstanceType

/**
 * What a function promises to the code that calls it. Its parameters go by
 * number: 0 is the receiver, the others follow in the order of
 * [FunctionSymbol.params].
 */
class Contract(val effects: List<Effect>)

sealed class Effect

/** What is known after the function returned [value]. */
class Returns(val value: Returned, val condition: Condition) : Effect()

/** The function calls a parameter only while it runs. Without a [kind] nobody knows how often. */
class CallsInPlace(val param: Int, val kind: ProtoBuf.Effect.InvocationKind?) : Effect()

/** [condition] is true whenever the function calls a parameter. */
class HoldsIn(val param: Int, val condition: Condition) : Effect()

enum class Returned { ANY, TRUE, FALSE, NULL, NOT_NULL }

sealed class Condition
class IsNull(val param: Int, val negated: Boolean) : Condition()
class IsType(val param: Int, val type: Type, val negated: Boolean) : Condition()
class IsTrue(val param: Int) : Condition()
class Opposite(val condition: Condition) : Condition()
class Combined(val and: Boolean, val left: Condition, val right: Condition) : Condition()

/** The call of `contract` that starts a block, or -1. Whether it is the one of the standard library shows when it is resolved. */
internal fun contractCall(ast: Ast, block: Int): Int {
    if (block < 0) return -1
    val first = ast.first(block)
    if (first < 0 || ast.kind(first) != CALL_EXPRESSION) return -1
    val callee = ast.first(first)
    return if (ast.kind(callee) == REFERENCE_EXPRESSION && ast.name(callee) == "contract" && ast.has(first, LAMBDA_ARGUMENT) && !ast.has(first, VALUE_ARGUMENT_LIST)) first else -1
}

/** Operators that cannot have a contract. */
internal val uncontracted = setOf(
    "equals", "compareTo", "getValue", "setValue", "provideDelegate", "get", "set", "plus", "minus", "times", "div", "rem",
    "plusAssign", "minusAssign", "timesAssign", "divAssign", "remAssign", "of",
)

/** Reads a contract out of the resolved call of `contract` in a function or accessor. */
internal class ContractReader(private val frame: Frame, private val typeParams: List<TypeParam>, private val contexts: Int) {
    fun read(e: Expr): Contract {
        val lambda = (e as? Call)?.takeIf { it.fn.name == "contract" && it.fn.pack == "kotlin/contracts" && it.fn.origin == Origin.KOTLIN }?.args?.get(0)?.real as? LambdaExpr ?: decline("a function named contract")
        val effects = statements(lambda.frame.body!!).map(::effect)
        if (effects.isEmpty()) decline("empty contract")
        val called = effects.filterIsInstance<CallsInPlace>().map { it.param }
        if (called.toSet().size != called.size) decline("several contracts for the calls of a parameter")
        if (called.any { it in 1..contexts }) decline("contract for calls of a context parameter")
        return Contract(effects)
    }

    private fun statements(e: Expr): List<Expr> = when (e) {
        is Block -> e.body.flatMap { statements(it) }
        is Discard -> statements(e.value)
        is Return -> e.value?.let { statements(it) }.orEmpty()
        else -> listOf(e)
    }

    private fun effect(e: Expr): Effect {
        if (e !is Call || e.fn.owner?.id.let { it == null || !it.startsWith("kotlin/contracts/") }) decline("effect of a contract")
        return when (e.fn.name) {
            "callsInPlace" -> CallsInPlace(param(e.args[0]!!), kind(e.args[1]))
            "implies" -> {
                val value = e.dispatch as? Call ?: decline("effect of a contract")
                val returned = when (value.fn.name) {
                    "returns" -> if (value.args.isEmpty()) Returned.ANY else when ((value.args[0] as? Const ?: decline("value in a contract")).value) {
                        true -> Returned.TRUE
                        false -> Returned.FALSE
                        null -> Returned.NULL
                        else -> decline("value in a contract")
                    }
                    "returnsNotNull" -> Returned.NOT_NULL
                    else -> decline("effect of a contract")
                }
                Returns(returned, condition(e.args[0]!!))
            }
            "holdsIn" -> HoldsIn(param(e.args[0]!!), condition(e.receiver ?: e.args[1]!!))
            else -> decline("effect ${e.fn.name} of a contract")
        }
    }

    private fun kind(e: Expr?): ProtoBuf.Effect.InvocationKind? {
        if (e == null) return null
        return when ((e as? GetProp)?.prop?.takeIf { it.enumEntry != null }?.name) {
            "AT_MOST_ONCE" -> ProtoBuf.Effect.InvocationKind.AT_MOST_ONCE
            "AT_LEAST_ONCE" -> ProtoBuf.Effect.InvocationKind.AT_LEAST_ONCE
            "EXACTLY_ONCE" -> ProtoBuf.Effect.InvocationKind.EXACTLY_ONCE
            "UNKNOWN" -> null
            else -> decline("number of calls in a contract")
        }
    }

    private fun condition(e: Expr): Condition = when (e) {
        is Not -> Opposite(condition(e.value))
        is Logic -> Combined(e.and, condition(e.left), condition(e.right))
        is Is -> {
            if (e.target.let { it is ParamType && it.param !in typeParams }) decline("type parameter in a contract")
            IsType(param(e.value), e.target, e.negated)
        }
        is Equals -> if ((e.right as? Const)?.let { it.value == null } == true) IsNull(param(e.left), e.negated) else decline("comparison in a contract")
        is GetLocal, is ThisRef -> IsTrue(param(e).also { if (declared(e) != Builtins.boolean) decline("condition of a contract") })
        else -> decline("condition of a contract")
    }

    private fun declared(e: Expr): Type = if (e is GetLocal) e.local.type else e.type

    private fun param(e: Expr): Int {
        if (e is ThisRef && frame.receiver == null && e.owner === frame.owner) return 0
        if (e is GetLocal) {
            if (e.local === frame.receiver) return 0
            val i = frame.params.indexOf(e.local)
            if (i >= 0) return i + 1
        }
        decline("contract for something else than a parameter")
    }
}

/** Reads a contract from the metadata of a library. What is not known here is left out as a whole. */
internal class ContractLoader(private val table: TypeTable, private val contexts: Int, private val types: List<Type>, private val receiver: Type?, private val type: (ProtoBuf.Type) -> Type) {
    fun load(p: ProtoBuf.Contract): Contract? = p.effectList.mapNotNull(::effect).takeIf { it.isNotEmpty() }?.let { Contract(it) }

    private fun effect(e: ProtoBuf.Effect): Effect? {
        val first = e.effectConstructorArgumentList.firstOrNull()
        if (e.hasConditionKind()) when (e.conditionKind) {
            ProtoBuf.Effect.EffectConditionKind.HOLDSIN_CONDITION -> return HoldsIn(param(first ?: return null) ?: return null, condition(e.conclusionOfConditionalEffect) ?: return null)
            ProtoBuf.Effect.EffectConditionKind.RETURNS_CONDITION -> return null
            else -> Unit
        }
        if (!e.hasEffectType()) return null
        if (!e.hasConclusionOfConditionalEffect()) return if (e.effectType == ProtoBuf.Effect.EffectType.CALLS) CallsInPlace(param(first ?: return null) ?: return null, if (e.hasKind()) e.kind else null) else null
        val value = when (e.effectType) {
            ProtoBuf.Effect.EffectType.RETURNS_NOT_NULL -> Returned.NOT_NULL
            ProtoBuf.Effect.EffectType.RETURNS_CONSTANT -> if (first == null) Returned.ANY else if (!first.hasConstantValue()) return null else when (first.constantValue) {
                ProtoBuf.Expression.ConstantValue.TRUE -> Returned.TRUE
                ProtoBuf.Expression.ConstantValue.FALSE -> Returned.FALSE
                else -> Returned.NULL
            }
            else -> return null
        }
        return Returns(value, condition(e.conclusionOfConditionalEffect) ?: return null)
    }

    private fun condition(e: ProtoBuf.Expression): Condition? {
        val and = e.andArgumentCount > 0
        if (and && e.orArgumentCount > 0) return null
        var out = simple(e)
        for (arg in if (and) e.andArgumentList else e.orArgumentList) {
            val next = condition(arg) ?: return null
            out = out?.let { Combined(and, it, next) } ?: next
        }
        return out
    }

    private fun simple(e: ProtoBuf.Expression): Condition? {
        val param = param(e) ?: return null
        val negated = Flags.IS_NEGATED.get(e.flags)
        e.isInstanceType(table)?.let { return IsType(param, type(it), negated) }
        if (Flags.IS_NULL_CHECK_PREDICATE.get(e.flags)) return IsNull(param, negated)
        if ((if (param == 0) receiver else types[param - 1]) != Builtins.boolean) return null
        return if (negated) Opposite(IsTrue(param)) else IsTrue(param)
    }

    private fun param(e: ProtoBuf.Expression): Int? {
        if (!e.hasValueParameterReference()) return null
        val n = e.valueParameterReference
        val values = types.size - contexts
        return if (n == 0) 0.takeIf { receiver != null } else if (n <= values) n + contexts else (n - values).takeIf { it <= contexts }
    }
}
