import java.io.File
import org.jetbrains.kotlin.codegen.state.md5base64
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*

internal val identifiers = Regex("(?!_+$)[A-Za-z_][A-Za-z0-9_]*")

private fun internalName(t: Ty): String {
    admit(!t.invalid && !t.variable && !t.platform && !t.enhanced)
    admit(!t.key.startsWith("kotlin/") && '/' in t.key)
    return t.key.replace('.', '$')
}
internal fun jvmType(t: Ty): String = when {
    t.variable || t.key == anyType.key -> OBJECT
    t == longType -> "J"
    t.key == "kotlin/String" -> "Ljava/lang/String;"
    t == intType -> "I"
    t == bool -> "Z"
    t.key == "kotlin/Char" && !t.nullable -> "C"
    else -> "L${internalName(t)};"
}
private val longType = Ty("kotlin/Long")
private fun Index.unboxes(t: Ty): Boolean {
    val field = get(t.key)?.underlying ?: return false
    admit(field == stringType && t.args.isEmpty())
    return true
}

private fun Index.storage(t: Ty) = if (unboxes(t)) STRING else jvmType(t)

internal fun Def.descriptor(index: Index? = null): String {
    fun desc(t: Ty) = index?.storage(t) ?: jvmType(t)
    return params.joinToString("", "("+ext?.let(::desc).orEmpty(), ")") { desc(it.type) } + desc(type)
}

private class MethodEntry(val name: String, val descriptor: String)

private fun Def.entry(index: Index): MethodEntry {
    val desc = descriptor(index)
    return MethodEntry(binaryName(index),desc)
}

private fun Def.binaryName(index: Index): String {
    if (params.none { index.unboxes(it.type) }) return name
    admit(ext == null && vars.isEmpty() && params.none { index.unboxes(it.type) && it.type.nullable })
    val input = params.joinToString("") {
        if (index.unboxes(it.type)) "L"+it.type.key.replace('/','.')+";" else "_"
    }
    return name+"-"+md5base64(input)
}
private fun Def.signature(): String? {
    if (vars.isEmpty() && type.args.isEmpty() && params.all { it.type.args.isEmpty() }) return null
    admit(ext == null)
    admit(vars.all { it.value == anyType.optional() && identifiers.matches(it.key.key) })
    fun signature(t: Ty) = if (t.variable) "T${t.key};" else classSignature(t)
    val prefix = if (vars.isEmpty()) "" else vars.keys.joinToString("", "<", ">") { "$it:Ljava/lang/Object;" }
    return prefix +
        params.joinToString("", "(", ")") { signature(it.type) } + signature(type)
}

private fun literal(t: Tree,node: Int): String {
    admit(t.kind[node]=="STRING_TEMPLATE")
    t.each(node) { admit(t.kind[it] in setOf("OPEN_QUOTE","CLOSING_QUOTE","LITERAL_STRING_TEMPLATE_ENTRY")) }
    val raw = t.raw(node)
    admit(!raw.startsWith("\"\"\""))
    return raw.substring(1,raw.lastIndex)
}

internal fun MethodVisitor.constant(value: Int) = when (value) {
        in -1..5 -> visitInsn(ICONST_0 + value)
        in -128..127 -> visitIntInsn(BIPUSH, value)
        in -32768..32767 -> visitIntInsn(SIPUSH, value)
        else -> visitLdcInsn(value)
    }

internal class MethodBody(
    val file: FileInfo,
    val method: MethodVisitor,
    val def: Def,
    val sites: Map<Int, Site>,
    val owners: Map<Tree, String>,
    private val contracts: InterfaceContracts,
    private val instance: ClassDeclaration? = null,
) {
    private val t = file.t
    private val index = file.index
    private val base = if (def.ext == null && instance == null) 0 else 1
    private val slots = IntArray(def.params.size + 1).apply {
        this[0] = base
        for ((i,p) in def.params.withIndex()) this[i+1] = this[i] + if (p.type == longType) 2 else 1
    }
    private class Local(val slot: Int, val name: String, val type: Ty, val start: Label)
    private val locals = LinkedHashMap<Int, Local>()
    private var nextSlot = slots.last()

    private fun position(node: Int): Label {
        val line = t.text.substring(0,t.begin[node]).count { it == '\n' } + 1
        val label = Label()
        method.visitLabel(label)
        method.visitLineNumber(line,label)
        return label
    }

    fun write() {
        fun annotation(t: Ty): String? = when {
            t.variable && instance == null || !index.storage(t).startsWith("L") -> null
            t.nullable -> "Lorg/jetbrains/annotations/Nullable;"
            else -> "Lorg/jetbrains/annotations/NotNull;"
        }
        annotation(def.type)?.let { method.visitAnnotation(it,false).visitEnd() }
        def.ext?.let {
            admit(!it.open && def.vars.isEmpty() && jvmType(it).startsWith("L"))
            annotation(it)?.let { a -> method.visitParameterAnnotation(0,a,false).visitEnd() }
        }
        def.params.forEachIndexed { i,p ->
            annotation(p.type)?.let { method.visitParameterAnnotation(if (instance == null) base+i else i,it,false).visitEnd() }
        }
        method.visitCode()
        val start = if (t.kind[def.body]=="BLOCK") Label().also(method::visitLabel) else position(def.body)
        if (t.kind[def.body]=="BLOCK") statements(def.body)
        else returnValue(def.body)
        val end = Label()
        method.visitLabel(end)
        for (local in locals.values) {
            method.visitLocalVariable(local.name,jvmType(local.type),null,local.start,end,local.slot)
        }
        instance?.let { method.visitLocalVariable("this","L${it.key.binary()};",null,start,end,0) }
        def.ext?.let {
            method.visitLocalVariable("\$this\$${def.name}",jvmType(it),null,start,end,0)
        }
        def.params.forEachIndexed { i,p ->
            method.visitLocalVariable(p.name,index.storage(p.type),null,start,end,slots[i])
        }
        method.visitMaxs(0,0)
        method.visitEnd()
    }

    private fun returnValue(node: Int) {
        val result = emit(node)
        admit(result == def.type || result.optional() == def.type)
        method.visitInsn(when {
            result == longType -> LRETURN
            index.storage(result).startsWith('L') -> ARETURN
            else -> IRETURN
        })
    }

    private fun statements(block: Int) {
        var terminated = false
        t.each(block) { node ->
            when (t.kind[node]) {
                "LBRACE","RBRACE","SEMICOLON" -> Unit
                "PROPERTY" -> {
                    admit(!terminated && t.has(node,"val") && t.has(node,"EQ") && t.mod(node).isEmpty())
                    admit(!t.has(node,"TYPE_REFERENCE"))
                    position(node)
                    val value = emit(t.last(node))
                    if (t.kind[t.last(node)] != "DOT_QUALIFIED_EXPRESSION" ||
                        t.kind[t.last(t.last(node))] == "CALL_EXPRESSION") position(node)
                    admit(value != longType && !index.unboxes(value))
                    val slot = nextSlot++
                    method.visitVarInsn(if (jvmType(value).startsWith('L')) ASTORE else ISTORE,slot)
                    val start = Label().also(method::visitLabel)
                    locals[node] = Local(slot,t.name(node),value,start)
                }
                "IF" -> {
                    admit(!terminated && !t.has(node,"ELSE"))
                    position(node)
                    val exit = Label()
                    branchIfFalse(t.last(t.child(node,"CONDITION")),exit)
                    val arm = t.last(t.child(node,"THEN"))
                    val then = if (t.kind[arm] != "BLOCK") arm else {
                        val statements = t.nodes(arm,"RETURN")
                        t.each(arm) { admit(t.kind[it] in setOf("LBRACE","RETURN","RBRACE")) }
                        admitNotNull(statements.singleOrNull())
                    }
                    admit(t.kind[then] == "RETURN" && !t.has(then,"LABEL_QUALIFIER"))
                    if (t.text.indexOf('\n',t.begin[node]) in t.begin[node] until t.begin[then]) position(then)
                    returnValue(t.last(then))
                    method.visitLabel(exit)
                }
                "RETURN" -> {
                    admit(!terminated && !t.has(node,"LABEL_QUALIFIER"))
                    position(node)
                    returnValue(t.last(node))
                    terminated = true
                }
                else -> decline("Unsupported statement ${t.kind[node]}")
            }
        }
        admit(terminated)
    }

    private fun literal(node: Int) = literal(t,node)

    // Group literals by hash. String equality within a bucket is mandatory,
    // including the last case and distinct strings sharing the same hash.
    private fun stringWhen(node: Int): Ty {
        val slot = nextSlot++
        val subject = t.child(node,"REFERENCE_EXPRESSION")
        admit(subject >= 0 && emit(subject) == stringType)
        method.visitVarInsn(ASTORE,slot)
        val entries = t.nodes(node,"WHEN_ENTRY")
        admit(entries.size >= 2 && t.has(entries.last(),"else"))
        val targets = Array(entries.size) { Label() }
        val fallback = targets.last()
        class Bucket(val label: Label = Label(), val cases: MutableList<Pair<String,Label>> = ArrayList())
        val buckets = HashMap<Int,Bucket>()
        val seen = HashSet<String>()
        for (i in 0 until entries.lastIndex) {
            val entry = entries[i]
            val tests = t.nodes(entry,"WHEN_CONDITION_WITH_EXPRESSION")
            admit(tests.isNotEmpty())
            t.each(entry) { admit(it == t.last(entry) || t.kind[it] in setOf("WHEN_CONDITION_WITH_EXPRESSION","ARROW","COMMA")) }
            for (test in tests) {
                val value = literal(t.last(test))
                admit(seen.add(value))
                buckets.getOrPut(value.hashCode()) { Bucket() }.cases.add(value to targets[i])
            }
        }
        method.visitVarInsn(ALOAD,slot)
        method.visitMethodInsn(INVOKEVIRTUAL,"java/lang/String","hashCode","()I",false)
        val keys = buckets.keys.toIntArray().apply { sort() }
        method.visitLookupSwitchInsn(fallback,keys,Array(keys.size) { buckets.getValue(keys[it]).label })
        var remaining = seen.size
        for (bucket in buckets.values) {
            method.visitLabel(bucket.label)
            for ((value,destination) in bucket.cases) {
                method.visitVarInsn(ALOAD,slot)
                method.visitLdcInsn(value)
                method.visitMethodInsn(INVOKEVIRTUAL,"java/lang/String","equals","(Ljava/lang/Object;)Z",false)
                if (--remaining == 0 && destination === targets.first()) {
                    method.visitJumpInsn(IFEQ,fallback)
                } else {
                    method.visitJumpInsn(IFNE,destination)
                    if (remaining == 0) method.visitJumpInsn(GOTO,fallback)
                }
            }
            if (remaining != 0) method.visitJumpInsn(GOTO,fallback)
        }
        val end = Label()
        var type: Ty? = null
        for ((i,entry) in entries.withIndex()) {
            method.visitLabel(targets[i])
            position(t.last(entry))
            val value = emit(t.last(entry))
            admit(type == null || value == type)
            type = value
            if (i != entries.lastIndex) method.visitJumpInsn(GOTO,end)
        }
        method.visitLabel(end)
        position(if (t.kind[t.up[node]] == "RETURN") t.up[node] else t.last(node))
        return admitNotNull(type)
    }

    private fun constant(value: Int) = method.constant(value)

    // Intrinsic comparisons, qualifiers and Elvis expressions need no callable
    // symbol. Only request a binding after identifying a supported operation.
    private fun binding(node: Int) = admitNotNull(sites[node]) {
        "Unsupported ${t.kind[node]} at ${t.begin[node]}"
    }

    private fun branchIfFalse(condition: Int, otherwise: Label) {
        if (t.kind[condition] == "BINARY_EXPRESSION") {
            val op = t.raw(t.child(condition,"OPERATION_REFERENCE"))
            val leftNode = condition+1
            val rightNode = t.last(condition)
            if (op == "||") {
                val pass = Label()
                admit(t.kind[leftNode] == "BINARY_EXPRESSION" && t.raw(t.child(leftNode,"OPERATION_REFERENCE")) == "==")
                admit(t.kind[t.last(leftNode)] == "NULL" && index.storage(emit(leftNode+1)).startsWith('L'))
                method.visitJumpInsn(IFNULL,pass)
                branchIfFalse(rightNode,otherwise)
                method.visitLabel(pass)
                return
            }
            if (op in setOf("<",">","<=",">=")) {
                val compare = binding(t.child(condition,"OPERATION_REFERENCE"))
                admit(compare.def.name == "compareTo" && compare.def.home == longType.key)
                admit(emit(leftNode) == longType && emit(rightNode) == longType)
                method.visitInsn(LCMP)
                method.visitJumpInsn(when (op) { "<" -> IFGE; ">" -> IFLE; "<=" -> IFGT; else -> IFLT },otherwise)
                return
            }
            if (op == "==" || op == "!=" || op == "===" || op == "!==") {
                val equal = op == "==" || op == "==="
                val a = condition + 1
                val b = t.last(condition)
                // JVM single-operand branches test against zero. Only omit a
                // literal with matching type, never an expression with effects.
                fun zero(n: Int) = when (t.kind[n]) {
                    "INTEGER_CONSTANT" -> t.raw(n) == "0" && t.inferred[n] == intType
                    "BOOLEAN_CONSTANT" -> t.raw(n) == "false" && t.inferred[n] == bool
                    else -> false
                }
                if (op.length == 2 && (zero(b) || zero(a))) {
                    val literal = if (zero(b)) b else a
                    admit(emit(if (literal == b) a else b) == t.inferred[literal])
                    method.visitJumpInsn(if (equal) IFNE else IFEQ,otherwise)
                    return
                }
                val left = emit(a)
                if (t.kind[b] == "NULL") {
                    admit(index.storage(left).startsWith('L'))
                    method.visitJumpInsn(if (equal) IFNONNULL else IFNULL,otherwise)
                    return
                }
                if (index.unboxes(left)) {
                    admit(op == "!=" && t.kind[b] == "REFERENCE_EXPRESSION" && binding(b).def.local)
                    val unequal = Label()
                    if (left.nullable) {
                        val nonNull = Label()
                        method.visitInsn(DUP)
                        method.visitJumpInsn(IFNONNULL,nonNull)
                        method.visitInsn(POP)
                        method.visitJumpInsn(GOTO,unequal)
                        method.visitLabel(nonNull)
                    }
                    admit(emit(b) == left.optional(false))
                    method.visitMethodInsn(INVOKESTATIC,left.key.binary(),"equals-impl0","($STRING$STRING)Z",false)
                    method.visitJumpInsn(IFNE,otherwise)
                    if (left.nullable) method.visitLabel(unequal)
                    return
                }
                admit(emit(b) == left)
                val opcode = when {
                    file.index.get(left.key)?.flavor == "ENUM_CLASS" -> if (equal) IF_ACMPNE else IF_ACMPEQ
                    op.length != 2 -> decline("Unsupported identity comparison")
                    left == intType || left == bool || left == Ty("kotlin/Char") -> if (equal) IF_ICMPNE else IF_ICMPEQ
                    left == stringType -> {
                        method.visitMethodInsn(INVOKESTATIC,"kotlin/jvm/internal/Intrinsics","areEqual",
                            "(Ljava/lang/Object;Ljava/lang/Object;)Z",false)
                        if (equal) IFEQ else IFNE
                    }
                    else -> decline("Unsupported equality operands")
                }
                method.visitJumpInsn(opcode,otherwise)
                return
            }
        }
        admit(emit(condition) == bool)
        method.visitJumpInsn(IFEQ,otherwise)
    }

    private fun enumEntry(n: Int, entry: Def): Ty {
        val qualifier = n + 1
        admit(t.kind[qualifier] == "REFERENCE_EXPRESSION" && sites[qualifier] == null)
        admit(file.typeName(t.raw(qualifier),def.home) == entry.home)
        admit(entry.type.key == entry.home && file.index.sources[entry.home]?.info?.flavor == "ENUM_CLASS")
        method.visitFieldInsn(GETSTATIC,internalName(entry.type),entry.name,jvmType(entry.type))
        return entry.type
    }

    fun emit(n: Int): Ty {
        val type = admitNotNull(t.inferred[n]) { "Missing type at ${t.begin[n]}" }
        val value = when (t.kind[n]) {
            "REFERENCE_EXPRESSION" -> {
                val local = binding(n).def
                if (!local.local) {
                    val self = admitNotNull(instance)
                    admit(local in self.fields && local.type == type)
                    method.visitVarInsn(ALOAD,0)
                    method.visitFieldInsn(GETFIELD,self.key.binary(),local.name,jvmType(type))
                    return type
                }
                admit(local.tree === t)
                val variable = locals[local.node]
                val slot = if (variable != null) {
                    admit(variable.type == type)
                    variable.slot
                } else {
                    val parameter = def.params.indexOfFirst { it.node == local.node }
                    admit(parameter >= 0 && def.params[parameter].type == type)
                    slots[parameter]
                }
                val opcode = when {
                    type == longType -> LLOAD
                    index.storage(type).startsWith('L') -> ALOAD
                    else -> ILOAD
                }
                method.visitVarInsn(opcode,slot)
                type
            }
            "NULL" -> { method.visitInsn(ACONST_NULL); bottom.optional() }
            "BINARY_WITH_TYPE" -> cast(n,type)
            "WHEN" -> stringWhen(n)
            "THIS_EXPRESSION" -> {
                admit(t.raw(n)=="this" && def.ext==type)
                method.visitVarInsn(ALOAD,0)
                type
            }
            "IS_EXPRESSION" -> {
                val target = file.type(t.last(n),def.home,def.vars.keys)
                admit(!target.nullable && target.args.isEmpty() && file.index.get(target.key) != null)
                contracts.validateType(target)
                admit(jvmType(emit(n+1)).startsWith('L'))
                method.visitTypeInsn(INSTANCEOF,internalName(target))
                when (t.raw(t.child(n,"OPERATION_REFERENCE"))) {
                    "is" -> Unit
                    "!is" -> { constant(1); method.visitInsn(IXOR) }
                    else -> decline("Unsupported type test")
                }
                bool
            }
            "INTEGER_CONSTANT" -> {
                admit(type == intType) { "Unsupported integral literal type $type" }
                val value = t.raw(n).replace("_","").toIntOrNull()
                constant(admitNotNull(value) { "Unsupported integer spelling at ${t.begin[n]}" })
                intType
            }
            "CHARACTER_CONSTANT" -> {
                val literal = t.raw(n)
                admit(literal.length == 3)
                constant(literal[1].code)
                Ty("kotlin/Char")
            }
            "BOOLEAN_CONSTANT" -> { constant(if (t.raw(n).toBooleanStrict()) 1 else 0); bool }
            "STRING_TEMPLATE" -> {
                method.visitLdcInsn(literal(n))
                stringType
            }
            "PARENTHESIZED" -> emit(n + 2)
            "BINARY_EXPRESSION" -> {
                val op = t.child(n, "OPERATION_REFERENCE")
                if (t.raw(op) in setOf("===","!==")) {
                    val left = emit(n+1)
                    val right = emit(t.last(n))
                    admit(left.referenceField && right.referenceField && !index.unboxes(left) && !index.unboxes(right))
                    admit(left == right || left.key == anyType.key || right.key == anyType.key)
                    val no = Label()
                    val end = Label()
                    method.visitJumpInsn(if (t.raw(op) == "===") IF_ACMPNE else IF_ACMPEQ,no)
                    method.visitInsn(ICONST_1)
                    method.visitJumpInsn(GOTO,end)
                    method.visitLabel(no)
                    method.visitInsn(ICONST_0)
                    method.visitLabel(end)
                    admit(type == bool)
                    return bool
                }
                val call = binding(op)
                admit(call.def.home == intType.key && call.def.tree == null)
                admit(emit(n+1) == intType && emit(t.last(n)) == intType)
                val opcode = when (call.def.name) {
                    "plus" -> IADD
                    "minus" -> ISUB
                    "times" -> IMUL
                    "div" -> IDIV
                    "rem" -> IREM
                    else -> decline("Unsupported Int operator")
                }
                method.visitInsn(opcode)
                intType
            }
            "IF" -> {
                val otherwise = Label()
                val done = Label()
                branchIfFalse(t.last(t.child(n,"CONDITION")),otherwise)
                val yes = t.last(t.child(n,"THEN"))
                val no = t.last(t.child(n,"ELSE"))
                admit(yes >= 0 && no >= 0)
                if (t.text.indexOf('\n',t.begin[n]) in t.begin[n] until t.begin[yes]) position(yes)
                val a = emit(yes)
                method.visitJumpInsn(GOTO,done)
                method.visitLabel(otherwise)
                if (t.text.indexOf('\n',t.begin[yes]) in t.begin[yes] until t.begin[no]) position(no)
                val b = emit(no)
                fun compatible(value: Ty) = value == type || type.nullable &&
                    (value == bottom.optional() || value.optional() == type)
                admit(compatible(a) && compatible(b))
                method.visitLabel(done)
                type
            }
            "SAFE_ACCESS_EXPRESSION" -> {
                val target = binding(t.last(n))
                val receiver = emit(n+1)
                admit(receiver.nullable && target.type.referenceField && type == target.type.optional())
                val absent = Label()
                val done = Label()
                method.visitInsn(DUP)
                method.visitJumpInsn(IFNULL,absent)
                property(receiver.optional(false),target)
                method.visitJumpInsn(GOTO,done)
                method.visitLabel(absent)
                method.visitInsn(POP)
                method.visitInsn(ACONST_NULL)
                method.visitLabel(done)
                type
            }
            "DOT_QUALIFIED_EXPRESSION" -> {
                val target = t.last(n)
                if (t.kind[target] == "CALL_EXPRESSION") {
                    val constructor = sites[target+1]?.def?.takeIf { it.kind == "C" }
                    if (constructor != null) {
                        // A classifier qualifier produces no operand. Never drop an expression receiver.
                        val qualifier = n+1
                        admit(t.kind[qualifier] == "REFERENCE_EXPRESSION" && sites[qualifier] == null)
                        val owner = constructor.home.substringBeforeLast('.', "")
                        admit(owner.isNotEmpty() && file.typeName(t.raw(qualifier),def.home) == owner)
                        call(target,null)
                    } else if (sites[target+1]?.def?.origin == "static") {
                        val site = binding(target+1)
                        val d = site.def
                        admit(t.kind[n+1] == "REFERENCE_EXPRESSION" && sites[n+1] == null)
                        admit(file.typeName(t.raw(n+1),def.home) == d.home && d.home.startsWith("java/lang/"))
                        admit(d.type == intType && d.params.all { it.type == intType })
                        val args = t.nodes(t.child(target,"VALUE_ARGUMENT_LIST"),"VALUE_ARGUMENT")
                        JvmCall.plan(site,args,INVOKESTATIC,d.home,d.name,d.descriptor()).emit(method) { arg, expected ->
                            admit(emit(arg) == expected)
                        }
                    } else call(target,emit(n+1))
                } else if (sites[target]?.def?.kind == "E") {
                    enumEntry(n,binding(target).def)
                } else {
                    val receiver = emit(n+1)
                    val resolved = binding(target)
                    property(receiver,resolved)
                    resolved.type
                }
            }
            "CALL_EXPRESSION" -> call(n,null)
            else -> decline("Unsupported expression ${t.kind[n]} in ${def.id}")
        }
        admit(value == type) { "Type mismatch at ${t.begin[n]} $value != $type" }
        return value
    }

    private fun cast(n: Int, result: Ty): Ty {
        val operand = n+1
        val safe = t.raw(t.child(n,"OPERATION_REFERENCE")) == "as?"
        val target = file.type(t.last(n),def.home,def.vars.keys)
        admit(target.args.isEmpty() && !target.invalid && !target.open && !index.unboxes(target))
        admit(result == if (safe) target.optional() else target)
        // K2 reloads a stable local after the test. An expression with effects
        // requires its own temporary, even if the two reads have equal types.
        admit(t.kind[operand] == "REFERENCE_EXPRESSION" && binding(operand).def.local)
        val input = emit(operand)
        admit(input.key == anyType.key && input.args.isEmpty())
        val owner = if (target.key == stringType.key) "java/lang/String" else {
            admit(index.sources[target.key]?.info?.flavor == "CLASS")
            internalName(target)
        }
        if (safe) {
            admit(!target.nullable)
            val failed = Label()
            val done = Label()
            method.visitTypeInsn(INSTANCEOF,owner)
            method.visitJumpInsn(IFEQ,failed)
            emit(operand)
            method.visitTypeInsn(CHECKCAST,owner)
            method.visitJumpInsn(GOTO,done)
            method.visitLabel(failed)
            method.visitInsn(ACONST_NULL)
            method.visitLabel(done)
        } else {
            if (!target.nullable) {
                val name = target.key.replace('/','.')
                method.visitLdcInsn("null cannot be cast to non-null type $name")
                method.visitMethodInsn(INVOKESTATIC,"kotlin/jvm/internal/Intrinsics","checkNotNull","($OBJECT$STRING)V",false)
                emit(operand)
            }
            method.visitTypeInsn(CHECKCAST,owner)
        }
        return result
    }

    private fun property(receiver: Ty, site: Site) {
        val d = site.def
        val dispatch = admitNotNull(site.dispatch)
        admit(dispatch == receiver || dispatch.optional() == receiver)
        if (d.jvm != null) {
            val getter = admitNotNull(d.jvm)
            admit(d.kind == "V" && d.home == receiver.key && site.extension == null && d.type == site.type)
            admit(index.get(d.home)?.flavor == "CLASS" && getter.owner == d.home.binary())
            admit(getter.descriptor == "()"+index.storage(site.type))
            method.visitMethodInsn(INVOKEVIRTUAL,getter.owner,getter.name,getter.descriptor,false)
        } else if (dispatch.open) {
            val c = admitNotNull(index.sources[dispatch.key])
            admit(d in c.fields && !d.restricted && site.type == d.type.sub(c.info.substitutions(dispatch)))
            admit(jvmType(d.type) == jvmType(site.type))
            method.visitMethodInsn(INVOKEVIRTUAL,d.home.binary(),JvmAbi.getterName(d.name),"()"+jvmType(d.type),false)
        } else method.readProperty(internalName(receiver),d,receiver,site.type,contracts)
    }

    private fun call(n: Int, receiver: Ty?): Ty {
        admit(t.kind[n] == "CALL_EXPRESSION" && !t.has(n,"LAMBDA_ARGUMENT"))
        val site = binding(n+1)
        val target = site.def
        val args = t.nodes(t.child(n,"VALUE_ARGUMENT_LIST"), "VALUE_ARGUMENT")
        admit(site.dispatch == null && site.extension == receiver)
        val origin = target.tree
        if (origin != null) {
            admit(receiver == null && target.params.size == args.size)
            val call = if (target.kind == "C") {
                admit(site.type.key==target.home && origin.kind[target.node]=="PRIMARY_CONSTRUCTOR")
                val marker = target.restricted && def.home != target.home
                if (marker) admit(def.home == target.home+".Companion")
                JvmCall.plan(site,args,INVOKESPECIAL,internalName(site.type),"<init>",constructorDescriptor(target.params),marker)
            } else {
                val entry = target.entry(index)
                JvmCall.plan(site,args,INVOKESTATIC,owners.getValue(origin),entry.name,entry.descriptor)
            }
            call.emit(method) { node, formal ->
                val actual = emit(node)
                val expected = if (target.kind == "C") formal.sub(admitNotNull(index.get(target.home)).substitutions(site.type)) else formal
                if (actual == bottom.optional()) admit(expected.nullable && expected.referenceField)
                else if (formal.variable) admit(!index.unboxes(actual) && actual.referenceField &&
                    (target.kind != "C" || actual == expected || actual.optional() == expected))
                else admit(actual == expected || actual.optional() == expected)
            }
            if (target.type.variable && !site.type.variable) {
                admit(site.type.key == stringType.key)
                method.visitTypeInsn(CHECKCAST,"java/lang/String")
            }
            return site.type
        }
        if (receiver == null && target.home.endsWith('/') && target.ext == null) {
            val binary = admitNotNull(target.jvm)
            admit(target.vars.isEmpty() && target.type == site.type && !target.restricted)
            val call = JvmCall.plan(site,args,INVOKESTATIC,binary.owner,binary.name,target.descriptor())
            return call.emit(method) { node, formal -> admit(emit(node) == formal) }
        }
        admit(receiver == stringType && target.origin == "library")
        val owner = "kotlin/text/StringsKt"
        if (target.id=="kotlin/text/lowercase" && target.ext == stringType) {
            admit(target.params.isEmpty() && args.isEmpty())
            method.visitFieldInsn(GETSTATIC,"java/util/Locale","ROOT","Ljava/util/Locale;")
            method.visitMethodInsn(INVOKEVIRTUAL,"java/lang/String","toLowerCase","(Ljava/util/Locale;)Ljava/lang/String;",false)
            method.visitInsn(DUP)
            method.visitLdcInsn("toLowerCase(...)")
            method.visitMethodInsn(INVOKESTATIC,"kotlin/jvm/internal/Intrinsics","checkNotNullExpressionValue","(Ljava/lang/Object;Ljava/lang/String;)V",false)
            return stringType
        }
        val stringMatch = target.ext == stringType && target.params.firstOrNull()?.type == stringType
        if (!stringMatch) method.visitTypeInsn(CHECKCAST,"java/lang/CharSequence")
        when (target.id) {
            "kotlin/text/trimStart", "kotlin/text/trimEnd", "kotlin/text/trim" -> {
                admit(args.isEmpty() && target.params.isEmpty() && target.ext == stringType)
                method.visitMethodInsn(INVOKESTATIC,owner,target.name,"(Ljava/lang/CharSequence;)Ljava/lang/CharSequence;",false)
                method.visitMethodInsn(INVOKEVIRTUAL,"java/lang/Object","toString","()Ljava/lang/String;",false)
                return stringType
            }
            "kotlin/text/startsWith", "kotlin/text/endsWith" -> {
                if (!stringMatch) position(n)
                admit((stringMatch || target.ext == Ty("kotlin/CharSequence")) && target.params.size == 2 && target.params[1].optional)
                val prefix = if (stringMatch) "(Ljava/lang/String;Ljava/lang/String;" else "(Ljava/lang/CharSequence;C"
                val call = JvmCall.plan(site,args,INVOKESTATIC,owner,target.name,prefix+"Z)Z")
                return call.emit(method) { node, formal -> admit(emit(node) == formal) }
            }
            else -> decline("Unsupported library target ${target.id}")
        }
    }
}

/** Stage the complete module in memory. An unsupported declaration invalidates the entire request. */
fun emitModule(session: Session, module: String): Map<String,ByteArray> =
    emitModule(session,module,PredicateTemplates(session.index.binaries))

internal fun emitModule(session: Session, module: String, templates: PredicateTemplates): Map<String,ByteArray> {
    admit(module.matches(Regex("[A-Za-z0-9_.-]+")))
    val files = session.module.files
    val facades = files.filter { it.t.has(0,"FUNCTION") || it.t.has(0,"PROPERTY") }
    val owners = facades.associate { file ->
        val name = File(file.t.file).nameWithoutExtension
        admit(identifiers.matches(name))
        val prefix = file.pack.removeSuffix("/")
        admit(prefix.isEmpty() || prefix.split('/').all { identifiers.matches(it) })
        file.t to (if (prefix.isEmpty()) "" else "$prefix/") + name.replaceFirstChar { it.uppercase() } + "Kt"
    }
    admit(owners.values.toSet().size == facades.size && files.isNotEmpty())
    admit(session.bodies.all { it.checked } && session.issues.isEmpty()) { "Incomplete resolution ${session.issues}" }
    val complete = session.bodies.map { it.d }.toSet()
    val sites = session.sites.groupBy { it.t }
    val signatures = HashSet<String>()
    checkDeclarationConflicts(files)
    val contracts = InterfaceContracts(session.module.index)
    val output = linkedMapOf<String,ByteArray>()
    // The legacy descriptor path cannot represent unboxed arguments.
    val hasValues = session.index.sources.values.any { it.file.t.modifier(it.node,"value") }
    for (file in files) {
        val t = file.t
        checkDeclarations(file)
        admit(file.pack.removeSuffix("/").split('/').all { identifiers.matches(it) } || file.pack == "/")
        if (hasValues) admit(t !in owners) { "Unsupported mixed value class module" }
        var memberFile: MemberFile? = null
        for (node in t.nodes(0,"CLASS") + t.nodes(0,"OBJECT_DECLARATION")) {
            val info = file.classAt.getValue(node)
            admit(!info.key.startsWith('/')) { "Default-package classes are unsupported" }
            if (t.modifier(node,"value") || info.flavor == "OBJECT") {
                if (memberFile == null) memberFile = MemberFile(t,sites[t].orEmpty().associateBy { it.at },templates)
                MemberClass(file.index.sources.getValue(info.key),memberFile).write(module,output)
                continue
            }
            admit(!hasValues)
            if (info.flavor == "CLASS" && info.params.isNotEmpty()) {
                GenericClass(file.index.sources.getValue(info.key),session,sites[t].orEmpty().associateBy { it.at },owners,contracts).write(module,output)
                continue
            }
            if (info.flavor == "INTERFACE") {
                InterfaceFile(file,node,contracts).write(module,output)
                continue
            }
            val bytes = when (info.flavor) {
                "ENUM_CLASS" -> EnumClass(file,node).write(module,output)
                "CLASS" -> ValueFields(file,node,contracts).write(module)
                else -> decline("Unsupported class kind")
            }
            admit(output.put(info.key+".class",bytes) == null)
        }
        if (t !in owners) {
            admit(t.has(0,"CLASS") || t.has(0,"OBJECT_DECLARATION"))
            continue
        }
        val definitions = file.declarations.filter { it.kind == "F" && it.home == file.pack }
        admit(definitions.size == t.nodes(0,"FUNCTION").size)
        val properties = file.declarations.filter { it.kind == "V" && it.home == file.pack }
        admit(properties.size == t.nodes(0,"PROPERTY").size)
        val owner = owners.getValue(t)
        val writer = ClassWriter(ClassWriter.COMPUTE_FRAMES)
        writer.visit(69,ACC_PUBLIC or ACC_FINAL or ACC_SUPER,owner,null,"java/lang/Object",null)
        val meta = FileMetadata()
        val byNode = sites[t].orEmpty().associateBy { it.at }
        for (d in definitions) {
            admit(d in complete && d.kind=="F" && identifiers.matches(d.name))
            admit(t.mod(d.node) in setOf("", "public"))
            admit(d.params.none { it.optional || it.many || t.mod(it.node).isNotEmpty() })
            admit(d.params.map { it.name }.toSet().size == d.params.size)
            contracts.validateType(d.type)
            for (p in d.params) if (!file.index.unboxes(p.type)) contracts.validateType(p.type)
            admit(d.ext?.args.isNullOrEmpty())
            d.ext?.let(contracts::validateType)
            val entry = d.entry(file.index)
            val desc = entry.descriptor
            val binary = entry.name
            admit(signatures.add(d.home+binary+desc.substringBefore(')')))
            val visitor = writer.visitMethod(ACC_PUBLIC or ACC_STATIC or ACC_FINAL,binary,desc,d.signature(),null)
            MethodBody(file,visitor,d,byNode,owners,contracts).write()
            meta.add(d,desc,binary)
        }
        for (p in properties) {
            admit(identifiers.matches(p.name))
            admit(t.mod(p.node) == "const" && t.has(p.node,"val") && t.has(p.node,"EQ"))
            admit(p.ext == null && p.type == stringType && p.body >= 0)
            t.each(p.node) { admit(t.kind[it] in setOf("MODIFIER_LIST","val","IDENTIFIER","COLON","TYPE_REFERENCE","EQ","STRING_TEMPLATE")) }
            val field = writer.visitField(ACC_PUBLIC or ACC_STATIC or ACC_FINAL,p.name,jvmType(stringType),null,literal(t,p.body))
            field.visitAnnotation("Lorg/jetbrains/annotations/NotNull;",false).visitEnd()
            field.visitEnd()
            meta.constant(p.name)
        }
        meta.write(writer,module)
        recordNestedClasses(file,writer,definitions,byNode.values)
        writer.visitSource(File(t.file).name,null)
        writer.visitEnd()
        admit(output.put("$owner.class",writer.toByteArray()) == null)
    }
    output["META-INF/$module.kotlin_module"] = moduleInfo(owners.values)
    return output
}


// The JVM records the enclosing class for nested types in signatures and
// constructor calls. A type used only by an INSTANCEOF has no such entry.
private fun recordNestedClasses(file: FileInfo, writer: ClassWriter, functions: List<Def>, sites: Collection<Site>) {
    val nested = sortedSetOf<String>()
    fun record(type: Ty) {
        if ('.' in type.key && type.key in file.index.classes) nested.add(type.key)
    }
    for (d in functions) {
        record(d.type)
        d.ext?.let(::record)
        for (p in d.params) record(p.type)
    }
    for (site in sites) if (site.def.kind == "C") record(site.type)
    for (key in nested) {
        val outer = key.substringBeforeLast('.')
        writer.visitInnerClass(key.replace('.', '$'),outer,key.substringAfterLast('.'),ACC_PUBLIC or ACC_STATIC or ACC_FINAL)
    }
}
