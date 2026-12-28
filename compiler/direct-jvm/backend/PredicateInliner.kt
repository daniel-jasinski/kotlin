import org.jetbrains.org.objectweb.asm.*
import org.jetbrains.org.objectweb.asm.Opcodes.*
import org.jetbrains.org.objectweb.asm.tree.*

/** Bound to one classpath snapshot. The admitted library has three
 * predicate methods. Labels and source positions always belong to a call. */
internal class PredicateTemplates(private val binaries: LibraryBinaries?) {
    class Template(val owner: String, val file: String, val method: MethodNode)
    private val cache = HashMap<LibraryMethod,Template>()
    fun lookup(target: LibraryMethod): Template {
        cache[target]?.let { return it }
        val template = read(target)
        if (cache.size == 3) cache.clear()
        cache[target] = template
        return template
    }

    private fun read(target: LibraryMethod): Template {
        val owner = admitNotNull(target.inlineOwner)
        admit(owner.startsWith("kotlin/collections/"))
        admit(target.name in setOf("any","all","none") &&
            target.descriptor == "(Ljava/lang/Iterable;Lkotlin/jvm/functions/Function1;)Z")
        var libraryFile: String? = null
        val bytes = admitNotNull(binaries?.read(owner))
        val reader = ClassReader(bytes)
        admit(reader.className == owner)
        var selected: MethodNode? = null
        reader.accept(object : ClassVisitor(ASM9) {
            override fun visitSource(name: String?, debug: String?) { libraryFile = admitNotNull(name) }
            override fun visitMethod(access: Int, name: String, desc: String, sig: String?, exceptions: Array<out String>?): MethodVisitor? {
                if (name != target.name || desc != target.descriptor) return null
                admit(access and ACC_STATIC != 0 && selected == null)
                return MethodNode(ASM9,access,name,desc,sig,exceptions).also { selected = it }
            }
        },ClassReader.SKIP_FRAMES)
        return Template(owner,admitNotNull(libraryFile),admitNotNull(selected))
    }
}

/** Inline the stdlib's unary Iterable predicates. Consume the selected
 * dependency method, including its branches, early exits and debug ranges.
 * Reject a changed invocation protocol instead of guessing its stack effects. */
internal class PredicateInliner(
    private val source: ClassDeclaration,
    private val abi: MemberAbi,
    private val file: String,
    private val input: MemberFile,
) {
    private val ranges = ArrayList<Range>()
    private val span = input.span
    private var next = span + 1
    private var libraryFile: String? = null
    private var binary: String? = null
    private var previous: Def? = null
    private data class Range(val start: Int, val count: Int, val output: Int, val call: Int)

    fun expand(m: MethodVisitor, target: LibraryMethod, element: Ty, d: Def,
               call: Int, body: Int, predicate: (Int) -> Unit) {
        admit(d !== previous && d.params.size == 1 && d.type == bool)
        previous = d
        val template = input.templates.lookup(target)
        admit(binary == null || binary == template.owner)
        binary = template.owner
        libraryFile = template.file
        val method = template.method
        admit(method.tryCatchBlocks.isEmpty() && method.maxLocals == 5)
        val instructions = method.instructions.toArray()
        val lines = instructions.filterIsInstance<LineNumberNode>()
        val first = lines.minOf { it.line }
        val count = lines.maxOf { it.line } - first + 1
        val output = next
        ranges.add(Range(first,count,output,call))
        next += count
        admit(next < 65536 && count > 1)
        val labels = HashMap<LabelNode,Label>()
        fun label(node: LabelNode) = labels.getOrPut(node) { Label() }
        val end = Label()
        // Receiver and a single String parameter occupy slots 0 and 1.
        // The inline argument never occupies a slot in the destination.
        fun slot(i: Int) = when (i) {
            0 -> 2
            in 2..4 -> i+1
            else -> decline("Unexpected inline variable")
        }
        m.visitTypeInsn(CHECKCAST,"java/lang/Iterable")
        m.visitVarInsn(ASTORE,slot(0))
        var i = 0
        fun nextInstruction(): AbstractInsnNode = admitNotNull(instructions.getOrNull(i++))
        fun load(v: Int) {
            val insn = nextInstruction()
            admit(insn is VarInsnNode && insn.opcode == ALOAD && insn.`var` == v)
        }
        fun invocation(op: Int, owner: String, name: String, desc: String) {
            val insn = nextInstruction()
            admit(insn is MethodInsnNode && insn.opcode == op && insn.owner == owner && insn.name == name && insn.desc == desc)
        }
        // Both actual arguments are non-null by construction.
        while (instructions.getOrNull(i) is LabelNode) m.visitLabel(label(nextInstruction() as LabelNode))
        for (v in 0..1) {
            load(v)
            admit(nextInstruction() is LdcInsnNode)
            invocation(INVOKESTATIC,"kotlin/jvm/internal/Intrinsics","checkNotNullParameter","($OBJECT$STRING)V")
        }
        val lastReturn = instructions.indexOfLast { it.opcode >= 0 }
        var expanded = false
        var line = 0
        while (i < instructions.size) {
            when (val insn = nextInstruction()) {
                is LabelNode -> m.visitLabel(label(insn))
                is LineNumberNode -> {
                    line = output + insn.line - first
                    m.visitLineNumber(line,label(insn.start))
                }
                is JumpInsnNode -> m.visitJumpInsn(insn.opcode,label(insn.label))
                is VarInsnNode -> {
                    if (insn.`var` != 1) {
                        m.visitVarInsn(insn.opcode,slot(insn.`var`))
                        continue
                    }
                    admit(insn.opcode == ALOAD && !expanded && line > 0)
                    expanded = true
                    load(4)
                    invocation(INVOKEINTERFACE,"kotlin/jvm/functions/Function1","invoke","($OBJECT)$OBJECT")
                    val cast = nextInstruction()
                    admit(cast is TypeInsnNode && cast.opcode == CHECKCAST && cast.desc == "java/lang/Boolean")
                    invocation(INVOKEVIRTUAL,"java/lang/Boolean","booleanValue","()Z")
                    m.visitVarInsn(ALOAD,slot(4))
                    m.visitTypeInsn(CHECKCAST,abi.owner(element))
                    if (abi.value(element)) m.visitMethodInsn(INVOKEVIRTUAL,abi.owner(element),"unbox-impl","()$STRING",false)
                    m.visitVarInsn(ASTORE,6)
                    val itStart = m.mark()
                    m.visitInsn(ICONST_0)
                    m.visitVarInsn(ISTORE,7)
                    val start = m.mark(body)
                    predicate(6)
                    val finish = m.mark(line)
                    val className = source.key.substringAfterLast('/')
                    val marker = "\$i\$a\$-${target.name}-$className\$${d.name}\$1"
                    m.visitLocalVariable(marker,"I",null,start,finish,7)
                    m.visitLocalVariable("it",abi.desc(element),null,itStart,finish,6)
                }
                is InsnNode -> if (insn.opcode == IRETURN) {
                    if (i-1 != lastReturn) m.visitJumpInsn(GOTO,end)
                } else insn.accept(m)
                is MethodInsnNode, is TypeInsnNode -> insn.accept(m)
                else -> decline("Unknown inline instruction")
            }
        }
        admit(expanded && instructions[lastReturn].opcode == IRETURN)
        m.visitLabel(end)
        m.visitLineNumber(call,end)
        for (local in method.localVariables) {
            if (local.index == 1) continue
            val name = if (local.name.startsWith("\$i\$f\$")) local.name else local.name+"\$iv"
            m.visitLocalVariable(name,local.desc,null,label(local.start),label(local.end),slot(local.index))
        }
    }

    fun visitSource(writer: ClassWriter) {
        if (ranges.isEmpty()) { writer.visitSource(file,null); return }
        val text = buildString {
            val entry = "*F\n+ 1 $file\n${source.key.binary()}\n"
            append("SMAP\n$file\nKotlin\n*S Kotlin\n$entry+ 2 $libraryFile\n$binary\n*L\n1#1,$span:1\n")
            for (r in ranges) append("${r.start}#2,${r.count}:${r.output}\n")
            append("*S KotlinDebug\n${entry}*L\n")
            for (r in ranges) append("${r.call}#1:${r.output},${r.count}\n")
            append("*E\n")
        }
        writer.visitSource(file,text)
        val annotation = writer.visitAnnotation("Lkotlin/jvm/internal/SourceDebugExtension;",false)
        val values = annotation.visitArray("value")
        values.visit(null,text)
        values.visitEnd()
        annotation.visitEnd()

    }
}
