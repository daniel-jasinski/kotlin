package org.jetbrains.kotlin.direct

import org.jetbrains.kotlin.name.CallableId
import org.jetbrains.kotlin.name.ClassId
import org.jetbrains.kotlin.name.FqName
import org.jetbrains.kotlin.name.Name
import org.jetbrains.kotlin.resolve.constants.evaluate.CompileTimeType
import org.jetbrains.kotlin.resolve.constants.evaluate.canEvalOp
import org.jetbrains.kotlin.resolve.constants.evaluate.evalBinaryOp
import org.jetbrains.kotlin.resolve.constants.evaluate.evalUnaryOp

/**
 * Evaluates expressions that K2 accepts as constants, with the operations of
 * K2 itself. A symbol holds the value of an unsigned constant as the signed
 * number of the class file. Here such a value has its own type.
 */
internal object Constants {
    /** The value of a constant of the given type as a class file has it, or null if [e] is not a constant. */
    fun of(e: Expr, type: Type): Any? = value(e)?.let { typed(it, type) }?.let(::raw)

    /** The value with the type it has in the program. */
    fun value(e: Expr): Any? = when (e) {
        is Const -> e.value?.let { typed(it, e.type) }
        is GetProp -> when {
            e.prop.isConst -> if (e.dispatch.let { it == null || it is ObjectRef || it is ThisRef }) e.prop.constantValue()?.let { typed(it, e.prop.type) } else null
            // A static final field of Java that the class file has a value for.
            e.prop.origin == Origin.JAVA && e.prop.constant != null -> e.prop.constant
            e.prop.isEnumName -> entryName(e)
            e.prop.name == "name" && e.prop.owner?.id == "kotlin/reflect/KCallable" -> when (val r = e.dispatch) {
                is FunctionRef -> if (r.bound != null) null else if (r.fn.isConstructor) "<init>" else r.fn.name
                is PropertyRef -> if (r.bound != null) null else r.prop.name
                else -> null
            }
            e.prop.name == "length" || e.prop.name == "code" -> (e.dispatch ?: e.receiver)?.let { operation(e.prop, e.prop.name, it, null, null) }
            else -> null
        }
        is Concat -> {
            val parts = e.parts.map { if (it is Const && it.value == null) "null" else value(it) }
            if (parts.any { it == null }) null else parts.joinToString("")
        }
        is Not -> (value(e.value) as? Boolean)?.not()
        is Logic -> (value(e.left) as? Boolean)?.let { a -> (value(e.right) as? Boolean)?.let { b -> if (e.and) a && b else a || b } }
        is Equals -> if (e.identity) null else equal(e.left, e.right)?.let { it != e.negated }
        is Compare -> {
            val order = if (e.byCall) value(e.left) as? Int else order(e.left, e.right)
            order?.let { when (e.op) { LT -> it < 0; GT -> it > 0; LTEQ -> it <= 0; else -> it >= 0 } }
        }
        is Call -> call(e)
        else -> null
    }

    /** The name of the enum entry that the expression names. K2 reads it without initializing the enum. */
    fun entryName(e: GetProp): String? =
        if (!e.prop.isEnumName) null else (e.dispatch as? GetProp)?.prop?.takeIf { it.enumEntry != null && it.owner === it.enumEntry }?.name

    private val PropertySymbol.isEnumName get() = name == "name" && owner?.id == "kotlin/Enum"

    private fun call(e: Call): Any? {
        val f = e.fn
        if (f.origin == Origin.SOURCE || f.origin == Origin.JAVA || f.params.size > 1) return null
        val self = e.dispatch ?: e.receiver
        val param = f.params.singleOrNull()
        val given = e.args.singleOrNull()
        // The only constant function without a receiver is `Char(code)`.
        return if (self == null) if (given == null) null else operation(f, f.name, null, param, given) else operation(f, f.name, self, param, given)
    }

    private fun operation(f: CallableSymbol, name: String, self: Expr?, param: Param?, given: Expr?): Any? {
        val a = self?.let { typed(value(it) ?: return null, defaulted(it.type)) ?: return null }
        val b = given?.let { value(it) ?: return null }
        val s = self?.let { kind(f.owner?.self ?: (f.receiver ?: return null)) ?: return null }
        val t = param?.let { kind(it.type) }
        val owner = f.owner
        val id = Name.identifier(name).let { n ->
            if (owner != null) CallableId(ClassId.topLevel(FqName(owner.id.replace('/', '.'))), n) else CallableId(FqName(f.pack.replace('/', '.')), n)
        }
        if (!canEvalOp(id, s, t)) return null
        val right = if (b == null) null else if (t == CompileTimeType.ANY) typed(b, defaulted(given.type)) else typed(b, param!!.type) ?: return null
        if (name == "trimMargin" && right is String && right.isBlank()) return null
        val result = try {
            when {
                a == null -> evalUnaryOp(name, t ?: return null, right!!)
                right == null -> evalUnaryOp(name, s!!, a)
                name == "equals" -> same(a, right)
                name == "compareTo" -> compared(a, right) ?: return null
                else -> evalBinaryOp(name, s!!, a, t ?: return null, right)
            }
        } catch (_: ArithmeticException) {
            null
        } catch (_: IndexOutOfBoundsException) {
            null
        }
        return result?.let(::normal)
    }

    private fun equal(left: Expr, right: Expr): Boolean? {
        val a = value(left) ?: return null
        val b = value(right) ?: return null
        val s = if (left.type is LitType && right.type !is LitType) right.type else defaulted(left.type)
        val t = if (right.type is LitType && left.type !is LitType) left.type else defaulted(right.type)
        return same(typed(a, s) ?: return null, typed(b, t) ?: return null)
    }

    /** K2 compares floating point constants as objects and other values as numbers, so the two must agree. */
    private fun same(a: Any, b: Any): Boolean? = if (special(a) || special(b)) null else a == b

    private fun order(left: Expr, right: Expr): Int? {
        val s = defaulted(left.type)
        val t = defaulted(right.type)
        return compared(typed(value(left) ?: return null, s) ?: return null, typed(value(right) ?: return null, t) ?: return null)
    }

    private fun compared(a: Any, b: Any): Int? =
        if (special(a) || special(b)) null else evalBinaryOp("compareTo", kind(a) ?: return null, a, kind(b) ?: return null, b) as? Int

    private fun special(v: Any): Boolean = v is Double && (v.isNaN() || v == 0.0) || v is Float && (v.isNaN() || v == 0.0f)

    private fun defaulted(t: Type): Type = if (t is LitType) t.default() else t

    private fun normal(v: Any): Any = if (v is Float && v.isNaN()) Float.NaN else if (v is Double && v.isNaN()) Double.NaN else v

    /** A number that a literal or a class file has in another type than the program. */
    private fun typed(v: Any, type: Type): Any? = when (defaulted(type).classType?.takeIf { !it.nullable }?.symbol?.id) {
        "kotlin/Int" -> number(v)?.toInt()
        "kotlin/Long" -> number(v)
        "kotlin/Short" -> number(v)?.toShort()
        "kotlin/Byte" -> number(v)?.toByte()
        "kotlin/UInt" -> number(v)?.toUInt()
        "kotlin/ULong" -> number(v)?.toULong()
        "kotlin/UShort" -> number(v)?.toUShort()
        "kotlin/UByte" -> number(v)?.toUByte()
        "kotlin/Float" -> v as? Float
        "kotlin/Double" -> v as? Double
        "kotlin/Char" -> v as? Char
        "kotlin/Boolean" -> v as? Boolean
        "kotlin/String" -> v as? String
        else -> null
    }

    private fun number(v: Any): Long? = when (v) {
        is Float, is Double -> null
        is Number -> v.toLong()
        is UInt -> v.toLong()
        is ULong -> v.toLong()
        is UShort -> v.toLong()
        is UByte -> v.toLong()
        else -> null
    }

    private fun raw(v: Any): Any = when (v) {
        is UInt -> v.toInt()
        is ULong -> v.toLong()
        is UShort -> v.toShort()
        is UByte -> v.toByte()
        else -> v
    }

    private fun kind(v: Any): CompileTimeType? = when (v) {
        is Int -> CompileTimeType.INT
        is Long -> CompileTimeType.LONG
        is Short -> CompileTimeType.SHORT
        is Byte -> CompileTimeType.BYTE
        is UInt -> CompileTimeType.UINT
        is ULong -> CompileTimeType.ULONG
        is UShort -> CompileTimeType.USHORT
        is UByte -> CompileTimeType.UBYTE
        is Float -> CompileTimeType.FLOAT
        is Double -> CompileTimeType.DOUBLE
        is Char -> CompileTimeType.CHAR
        is Boolean -> CompileTimeType.BOOLEAN
        is String -> CompileTimeType.STRING
        else -> null
    }

    private fun kind(t: Type): CompileTimeType? = t.classType?.let { if (it.symbol.id == "kotlin/Any") CompileTimeType.ANY else if (it.nullable) null else kinds[it.symbol.id] }

    private val kinds = mapOf(
        "kotlin/Int" to CompileTimeType.INT, "kotlin/Long" to CompileTimeType.LONG, "kotlin/Short" to CompileTimeType.SHORT, "kotlin/Byte" to CompileTimeType.BYTE,
        "kotlin/UInt" to CompileTimeType.UINT, "kotlin/ULong" to CompileTimeType.ULONG, "kotlin/UShort" to CompileTimeType.USHORT, "kotlin/UByte" to CompileTimeType.UBYTE,
        "kotlin/Float" to CompileTimeType.FLOAT, "kotlin/Double" to CompileTimeType.DOUBLE, "kotlin/Char" to CompileTimeType.CHAR,
        "kotlin/Boolean" to CompileTimeType.BOOLEAN, "kotlin/String" to CompileTimeType.STRING,
    )
}

/** The value of a constant, resolving its initializer if nothing has yet. */
internal fun PropertySymbol.constantValue(): Any? {
    if (constant == null && isConst && origin == Origin.SOURCE) file!!.module.bodies.constant(this)
    return constant
}
