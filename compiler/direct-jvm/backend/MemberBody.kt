import org.jetbrains.org.objectweb.asm.*
import org.jetbrains.org.objectweb.asm.Opcodes.*

private val concat = Handle(H_INVOKESTATIC,"java/lang/invoke/StringConcatFactory","makeConcatWithConstants",
    "(Ljava/lang/invoke/MethodHandles\$Lookup;$STRING" +
        "Ljava/lang/invoke/MethodType;$STRING[$OBJECT)Ljava/lang/invoke/CallSite;",false)

/** Expression lowering for single-expression instance members and initializers.
 * Bindings come from the checked source tree. No names are resolved here. */
internal class MemberBody(
    private val source: ClassDeclaration,
    private val d: Def,
    private val input: MemberFile,
    private val abi: MemberAbi,
    private val m: MethodVisitor,
    private val inliner: PredicateInliner? = null,
) {
    private val t = source.file.t
    private val index = source.file.index
    private val owner = source.key.binary()
    private val initializer = d.kind == "V" && source.info.flavor == "OBJECT"
    private var lambda = -1
    private var elementSlot = -1

    fun write() = abi.coerce(m,emit(d.body),d.type)

    private fun site(n: Int) = admitNotNull(input.sites[n]) { "Missing call at ${t.begin[n]}" }

    private fun emit(n: Int): Ty {
        val result = when (t.kind[n]) {
            "REFERENCE_EXPRESSION" -> reference(site(n))
            "CALL_EXPRESSION" -> call(n,null)
            "DOT_QUALIFIED_EXPRESSION" -> {
                val receiver = emit(n+1)
                val target = t.last(n)
                if (t.kind[target] == "CALL_EXPRESSION") call(target,receiver) else getter(site(target),receiver)
            }
            "STRING_TEMPLATE" -> template(n)
            "BINARY_EXPRESSION" -> binary(n)
            else -> decline("Unsupported member expression ${t.kind[n]}")
        }
        admit(t.inferred[n] == result) { "Inconsistent type for ${t.raw(n)}" }
        return result
    }

    private fun reference(binding: Site): Ty {
        val def = binding.def
        admit(def.tree === t && def.type == binding.type)
        when {
            def.local -> {
                val slot = if (lambda >= 0 && def.node == lambda && def.name == "it") elementSlot else {
                    val p = d.params.indexOfFirst { it.node == def.node && it.type == def.type }
                    admit(p >= 0)
                    p + 1
                }
                m.visitVarInsn(ALOAD,slot)
            }
            def.home != source.key || def.kind != "V" -> decline("Unsupported implicit receiver")
            source.info.flavor == "OBJECT" -> {
                if (initializer) {
                    admit(def.node < d.node) { "Forward reference in initializer" }
                    m.visitFieldInsn(GETSTATIC,owner,"INSTANCE","L$owner;")
                    m.visitInsn(POP)
                }
                m.visitFieldInsn(GETSTATIC,owner,def.name,abi.desc(def.type))
            }
            else -> {
                admit(abi.value(source.info.self) && def.type == stringType)
                m.visitVarInsn(ALOAD,0)
                if (def !in source.fields) m.visitMethodInsn(INVOKESTATIC,owner,abi.member(def),"($STRING)$STRING",false)
            }
        }
        return binding.type
    }

    private fun getter(binding: Site, receiver: Ty): Ty {
        val def = binding.def
        val method = admitNotNull(def.jvm)
        admit(binding.dispatch == receiver && binding.extension == null && def.kind == "V")
        admit(!abi.value(receiver) && index.asParent(receiver,def.home) != null)
        admit(binding.type == stringType && method.descriptor == "()$STRING")
        val viaInterface = index.get(receiver.key)?.flavor == "INTERFACE"
        m.visitMethodInsn(if (viaInterface) INVOKEINTERFACE else INVOKEVIRTUAL,
            abi.owner(receiver),method.name,method.descriptor,viaInterface)
        return binding.type
    }

    private fun template(n: Int): Ty {
        admit(!t.raw(n).startsWith("\"\"\""))
        val recipe = StringBuilder()
        var count = 0
        t.each(n) { i ->
            when (t.kind[i]) {
                "OPEN_QUOTE","CLOSING_QUOTE" -> Unit
                "LITERAL_STRING_TEMPLATE_ENTRY" -> {
                    val s = t.raw(i)
                    admit('\u0001' !in s && '\u0002' !in s)
                    recipe.append(s)
                }
                "SHORT_STRING_TEMPLATE_ENTRY" -> {
                    admit(emit(t.last(i)) == stringType)
                    recipe.append('\u0001')
                    count++
                }
                else -> decline("Unsupported template entry")
            }
        }
        if (count == 0) m.visitLdcInsn(recipe.toString()) else {
            admit(count < 200)
            m.visitInvokeDynamicInsn(concat.name,"(${STRING.repeat(count)})$STRING",concat,recipe.toString())
        }
        return stringType
    }

    private fun binary(n: Int): Ty {
        fun op(i: Int) = t.raw(t.child(i,"OPERATION_REFERENCE"))
        when (op(n)) {
            "in","!in" -> {
                val call = site(t.child(n,"OPERATION_REFERENCE"))
                val receiver = emit(t.last(n))
                admit(call.dispatch == receiver && call.extension == null && call.def.name == "contains")
                admit(receiver.isSequenceContainer())
                val item = emit(n+1)
                admit(item == receiver.args.singleOrNull())
                abi.box(m,item)
                m.visitMethodInsn(INVOKEINTERFACE,abi.owner(receiver),"contains","($OBJECT)Z",true)
                if (op(n) == "!in") {
                    val no = Label()
                    val end = Label()
                    m.visitJumpInsn(IFNE,no)
                    m.visitInsn(ICONST_1)
                    m.visitJumpInsn(GOTO,end)
                    m.visitLabel(no)
                    m.visitInsn(ICONST_0)
                    m.visitLabel(end)
                }
            }
            "==" -> {
                admit(emit(n+1) == stringType && emit(t.last(n)) == stringType)
                m.equalObjects()
            }
            "||" -> {
                val yes = Label()
                val no = Label()
                val end = Label()
                fun test(i: Int) {
                    if (t.kind[i] == "BINARY_EXPRESSION" && op(i) == "||") {
                        test(i+1)
                        m.visitJumpInsn(IFNE,yes)
                        test(t.last(i))
                    } else admit(emit(i) == bool)
                }
                test(n)
                m.visitJumpInsn(IFEQ,no)
                m.visitLabel(yes)
                m.visitInsn(ICONST_1)
                m.visitJumpInsn(GOTO,end)
                m.visitLabel(no)
                m.visitInsn(ICONST_0)
                m.visitLabel(end)
            }
            else -> decline("Unsupported member operation")
        }
        return bool
    }

    private fun call(n: Int, receiver: Ty?): Ty {
        val binding = site(n+1)
        val target = binding.def
        admit(!t.has(n,"TYPE_ARGUMENT_LIST") && (!target.restricted || target.kind == "C"))
        val args = t.nodes(t.child(n,"VALUE_ARGUMENT_LIST"),"VALUE_ARGUMENT")
        admit(args.all { !t.has(it,"VALUE_ARGUMENT_NAME") })
        if (t.has(n,"LAMBDA_ARGUMENT")) {
            admit(receiver != null && binding.extension == receiver && args.isEmpty() && lambda < 0 && !initializer)
            admit(t.nodes(n,"LAMBDA_ARGUMENT").size == 1)
            val expression = t.last(t.child(n,"LAMBDA_ARGUMENT"))
            val literal = t.child(expression,"FUNCTION_LITERAL")
            val block = t.child(literal,"BLOCK")
            admit(block >= 0 && !t.has(literal,"VALUE_PARAMETER_LIST") && t.last(block) == block+1)
            val element = admitNotNull(receiver?.args?.singleOrNull())
            lambda = expression
            admitNotNull(inliner).expand(m,admitNotNull(target.jvm),element,d,input.line(n),input.line(block+1)) {
                elementSlot = it
                admit(emit(block+1) == bool)
            }
            lambda = -1
            return bool
        }
        if (target.params.any { it.many }) {
            admit(receiver == null && initializer && binding.dispatch == null)
            return collection(binding,args)
        }
        admit(binding.names == target.params.take(args.size).map { it.name } && args.size <= target.params.size)
        admit(target.vars.isEmpty() && target.type == binding.type)
        val method = target.jvm
        val constructor = target.kind == "C"
        val own = binding.dispatch == source.info.self && target.home == source.key && receiver == null
        val factory = !own && binding.dispatch != null && receiver == null
        val staticValue = receiver != null && binding.dispatch == receiver && abi.value(receiver)
        when {
            constructor -> admit(source.key == target.home+".Companion" && target === index.sources[target.home]?.primary)
            own -> {
                admit(source.info.flavor == "OBJECT" && target.tree === t && target.kind == "F")
                admit(target.params.size == args.size && target.type == bool && target.ext == null)
                if (initializer) m.visitFieldInsn(GETSTATIC,owner,"INSTANCE","L$owner;")
                else m.visitVarInsn(ALOAD,0)
            }
            factory -> {
                val companion = admitNotNull(binding.dispatch)
                val outer = companion.key.removeSuffix(".Companion")
                admit(companion.key != outer && target.home == companion.key && target.name == "invoke" && target.operator)
                admit(t.raw(n+1) == outer.substringAfterLast('/') && target.ext == null && args.size == target.params.size)
                m.visitFieldInsn(GETSTATIC,outer.binary(),"Companion","L${abi.owner(companion)};")
            }
            staticValue -> admit(target.home == receiver.key && target.tree != null && target.ext == null)
            else -> admit(binding.dispatch == null && target.ext == receiver && method != null && target.home.endsWith('/'))
        }
        val descriptor = buildString {
            append('(')
            if (receiver != null) append(abi.desc(receiver))
            for ((i,p) in target.params.withIndex()) {
                append(abi.desc(p.type))
                if (i < args.size) abi.coerce(m,emit(t.last(args[i])),p.type)
                else {
                    admit(!constructor && !factory && !staticValue && p.optional && p.type == bool && i == target.params.lastIndex && i < Int.SIZE_BITS)
                    m.visitInsn(ICONST_0)
                    m.constant(1 shl i)
                    m.visitInsn(ACONST_NULL)
                }
            }
            append(')')
            append(abi.desc(binding.type))
        }
        if (constructor) m.visitMethodInsn(INVOKESTATIC,target.home.binary(),"access\$constructor-impl",descriptor,false)
        else {
            val name = if (method != null) {
                admit(method.descriptor == descriptor && method.inlineOwner == null)
                if (factory) admit(method.owner == target.home.binary())
                method.name
            } else {
                admit(target.tree != null && (own || factory || staticValue))
                abi.member(target)
            }
            val default = args.size < target.params.size
            val sig = if (default) descriptor.replace(")","I$OBJECT)") else descriptor
            m.visitMethodInsn(if (own || factory) INVOKEVIRTUAL else INVOKESTATIC,method?.owner ?: target.home.binary(),
                if (default) name+"\$default" else name,sig,false)
        }
        return binding.type
    }

    private fun collection(binding: Site, args: List<Int>): Ty {
        val method = admitNotNull(binding.def.jvm)
        val type = binding.type
        val element = admitNotNull(type.args.singleOrNull())
        admit(binding.def.id in setOf("kotlin/collections/listOf","kotlin/collections/setOf"))
        admit(method.descriptor == "([$OBJECT)${abi.desc(type)}" && args.size in 2..127)
        m.constant(args.size)
        m.visitTypeInsn(ANEWARRAY,abi.owner(element))
        m.visitVarInsn(ASTORE,0)
        for ((i,arg) in args.withIndex()) {
            m.visitVarInsn(ALOAD,0)
            m.constant(i)
            val value = t.last(arg)
            admit(t.kind[value] == "REFERENCE_EXPRESSION" && emit(value) == element)
            abi.box(m,element)
            m.visitInsn(AASTORE)
        }
        m.visitVarInsn(ALOAD,0)
        m.visitMethodInsn(INVOKESTATIC,method.owner,method.name,method.descriptor,false)
        return type
    }
}
