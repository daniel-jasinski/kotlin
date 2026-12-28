import java.io.File
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*

internal val identifiers = Regex("(?!_+$)[A-Za-z_][A-Za-z0-9_]*")

private fun internalName(t: Ty): String {
    admit(!t.invalid && !t.open && !t.platform && !t.enhanced)
    admit(!t.key.startsWith("kotlin/") && '/' in t.key)
    return t.key.replace('.', '$')
}
internal fun jvmType(t: Ty): String = when {
    t.variable -> "Ljava/lang/Object;"
    t.key == "kotlin/String" -> "Ljava/lang/String;"
    t == intType -> "I"
    t == bool -> "Z"
    t.key == "kotlin/Char" && !t.nullable -> "C"
    else -> "L${internalName(t)};"
}
private fun Def.descriptor(): String {
    val receiver = ext?.let { jvmType(it) }.orEmpty()
    return params.joinToString("", "($receiver", ")") { jvmType(it.type) } + jvmType(type)
}
private fun Def.signature(): String? {
    if (vars.isEmpty() && type.args.isEmpty() && params.all { it.type.args.isEmpty() }) return null
    admit(ext == null)
    admit(vars.all { it.value == anyType.optional() && identifiers.matches(it.key) })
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

private class MethodBody(
    val file: FileInfo,
    val method: MethodVisitor,
    val def: Def,
    val sites: Map<Int, Site>,
    val owners: Map<Tree, String>,
    val contracts: InterfaceContracts,
) {
    private val t = file.t
    private val base = if (def.ext == null) 0 else 1
    private class Local(val slot: Int, val name: String, val type: Ty, val start: Label)
    private val locals = LinkedHashMap<Int, Local>()
    private var nextSlot = base + def.params.size

    private fun position(node: Int): Label {
        val line = t.text.substring(0,t.begin[node]).count { it == '\n' } + 1
        val label = Label()
        method.visitLabel(label)
        method.visitLineNumber(line,label)
        return label
    }

    fun write() {
        fun annotation(t: Ty): String? = when {
            t.variable || !jvmType(t).startsWith("L") -> null
            t.nullable -> "Lorg/jetbrains/annotations/Nullable;"
            else -> "Lorg/jetbrains/annotations/NotNull;"
        }
        annotation(def.type)?.let { method.visitAnnotation(it,false).visitEnd() }
        def.ext?.let {
            admit(!it.open && def.vars.isEmpty() && jvmType(it).startsWith("L"))
            annotation(it)?.let { a -> method.visitParameterAnnotation(0,a,false).visitEnd() }
        }
        def.params.forEachIndexed { i,p ->
            annotation(p.type)?.let { method.visitParameterAnnotation(base+i,it,false).visitEnd() }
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
        def.ext?.let {
            method.visitLocalVariable("\$this\$${def.name}",jvmType(it),null,start,end,0)
        }
        def.params.forEachIndexed { i,p ->
            method.visitLocalVariable(p.name,jvmType(p.type),null,start,end,base+i)
        }
        method.visitMaxs(0,0)
        method.visitEnd()
    }

    private fun returnValue(node: Int) {
        val result = emit(node)
        admit(result == def.type || result.optional() == def.type)
        method.visitInsn(if (jvmType(result).startsWith('L')) ARETURN else IRETURN)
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
                    position(node)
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
                    val then = t.last(t.child(node,"THEN"))
                    admit(t.kind[then] == "RETURN" && !t.has(then,"LABEL_QUALIFIER"))
                    position(then)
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

    private fun emit(n: Int): Ty {
        val type = admitNotNull(t.inferred[n]) { "Missing type at ${t.begin[n]}" }
        val value = when (t.kind[n]) {
            "REFERENCE_EXPRESSION" -> {
                val local = binding(n).def
                admit(local.local && local.tree === t)
                val variable = locals[local.node]
                val slot = if (variable != null) {
                    admit(variable.type == type)
                    variable.slot
                } else {
                    val parameter = def.params.indexOfFirst { it.node == local.node }
                    admit(parameter >= 0 && def.params[parameter].type == type)
                    parameter + base
                }
                method.visitVarInsn(if (jvmType(type).startsWith('L')) ALOAD else ILOAD, slot)
                type
            }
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
                admit(emit(no) == a)
                method.visitLabel(done)
                a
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
                    } else call(target,emit(n+1))
                } else if (sites[target]?.def?.kind == "E") {
                    enumEntry(n,binding(target).def)
                } else {
                    val receiver = emit(n+1)
                    val resolved = binding(target)
                    method.readProperty(internalName(receiver),resolved.def,receiver,resolved.type,contracts)
                    resolved.type
                }
            }
            "CALL_EXPRESSION" -> call(n,null)
            else -> decline("Unsupported expression ${t.kind[n]} in ${def.id}")
        }
        admit(value == type) { "Type mismatch at ${t.begin[n]} $value != $type" }
        return value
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
            admit(site.names == target.params.map { it.name })
            if (target.kind == "C") {
                admit(site.type.key==target.home && origin.kind[target.node]=="PRIMARY_CONSTRUCTOR")
                method.visitTypeInsn(NEW,internalName(site.type))
                method.visitInsn(DUP)
            }
            for ((i, arg) in args.withIndex()) {
                val actual = emit(t.last(arg))
                val formal = target.params[i].type
                if (formal.variable) admit(jvmType(actual).startsWith("L"))
                else admit(actual == formal || actual.optional() == formal)
            }
            if (target.kind == "C") {
                method.visitMethodInsn(INVOKESPECIAL,internalName(site.type),"<init>",constructorDescriptor(target.params),false)
                return site.type
            }
            method.visitMethodInsn(INVOKESTATIC,owners.getValue(origin),target.name,target.descriptor(),false)
            if (target.type.variable && !site.type.variable) {
                admit(site.type.key == stringType.key)
                method.visitTypeInsn(CHECKCAST,"java/lang/String")
            }
            return site.type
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
                admit(args.size in 1..2 && site.names == target.params.take(args.size).map { it.name })
                admit(emit(t.last(args.first())) == if (stringMatch) stringType else Ty("kotlin/Char"))
                if (args.size == 2) {
                    admit(emit(t.last(args.last())) == bool)
                    method.visitMethodInsn(INVOKESTATIC,owner,target.name,prefix+"Z)Z",false)
                } else {
                    constant(0)
                    constant(2)
                    method.visitInsn(ACONST_NULL)
                    method.visitMethodInsn(INVOKESTATIC,owner,target.name+"\$default",prefix+"ZILjava/lang/Object;)Z",false)
                }
                return bool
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
        val definitions = file.declarations.filter { it.kind == "F" }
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
            for (p in d.params) contracts.validateType(p.type)
            admit(d.ext?.args.isNullOrEmpty())
            d.ext?.let(contracts::validateType)
            val desc = d.descriptor()
            admit(signatures.add(d.id+desc.substringBefore(')')))
            val visitor = writer.visitMethod(ACC_PUBLIC or ACC_STATIC or ACC_FINAL,d.name,desc,d.signature(),null)
            MethodBody(file,visitor,d,byNode,owners,contracts).write()
            meta.add(d,desc)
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
