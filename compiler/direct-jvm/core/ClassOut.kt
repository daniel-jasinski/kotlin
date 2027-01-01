package org.jetbrains.kotlin.direct

import org.jetbrains.org.objectweb.asm.AnnotationVisitor
import org.jetbrains.org.objectweb.asm.Attribute
import org.jetbrains.org.objectweb.asm.ClassVisitor
import org.jetbrains.org.objectweb.asm.FieldVisitor
import org.jetbrains.org.objectweb.asm.Handle
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.ModuleVisitor
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.RecordComponentVisitor
import org.jetbrains.org.objectweb.asm.Type as AsmType
import org.jetbrains.org.objectweb.asm.TypePath

private const val API = Opcodes.API_VERSION

private fun unsupported(what: String): Nothing = decline("$what in a class file")

/**
 * Writes one class file, with the frames that the JVM checks. [common] gives
 * the closest superclass of two classes.
 *
 * It takes the place of the `ClassWriter` of ASM, which needs more time as it
 * can do more. This one declines what the compiler never writes.
 */
internal class ClassOut(common: (String, String) -> String) : ClassVisitor(API) {
    val pool = ConstantPool()
    val frames by lazy(LazyThreadSafetyMode.NONE) { Frames(pool, common) }
    var name = ""
        private set
    private var version = 0
    private var access = 0
    private var self = 0
    private var parent = 0

    // These can come more than once, and the last one counts.
    private var source = 0
    private var outer = 0
    private var method = 0
    private var host = 0
    private var interfaces = IntArray(0)
    private val fields = ArrayList<FieldOut>()
    private val methods = ArrayList<MethodOut>()
    private val attributes = Attributes(pool)
    private val innerClasses = Bytes(0)
    private val known = HashSet<String>(0)
    private val members = Bytes(0)
    private val permitted = Bytes(0)
    private val components = Bytes(0)
    private var componentCount = 0
    private val spare = ArrayList<Bytes>()

    /** The members of other classes that the code uses, with their owners, if the class is for a JVM without nests. */
    val foreign = HashSet<Pair<String, String>>(0)

    fun use(owner: String, name: String, desc: String) { if (version < Opcodes.V11 && owner != this.name && !owner.startsWith("java/") && !owner.startsWith("kotlin/")) foreign.add(owner to name + desc) }

    override fun visit(version: Int, access: Int, name: String, signature: String?, superName: String?, interfaces: Array<out String>?) {
        this.version = version
        this.access = access
        this.name = name
        self = pool.classOf(name)
        attributes.signature(signature)
        parent = if (superName == null) 0 else pool.classOf(superName)
        this.interfaces = interfaces?.let { all -> IntArray(all.size) { pool.classOf(all[it]) } } ?: this.interfaces
    }

    override fun visitSource(source: String?, debug: String?) {
        this.source = if (source == null) 0 else pool.text(source)
        if (debug != null) unsupported("source map")
    }

    override fun visitOuterClass(owner: String, name: String?, descriptor: String?) {
        outer = pool.classOf(owner)
        method = if (name != null && descriptor != null) pool.nameAndType(name, descriptor) else 0
    }

    override fun visitInnerClass(name: String, outerName: String?, innerName: String?, access: Int) {
        if (!known.add(name)) return
        innerClasses.short(pool.classOf(name))
        innerClasses.short(if (outerName == null) 0 else pool.classOf(outerName))
        innerClasses.short(if (innerName == null) 0 else pool.text(innerName))
        innerClasses.short(access)
    }

    override fun visitNestHost(host: String) { this.host = pool.classOf(host) }
    override fun visitNestMember(member: String) = members.short(pool.classOf(member))
    override fun visitPermittedSubclass(name: String) = permitted.short(pool.classOf(name))
    override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = attributes.annotation(descriptor, visible)
    override fun visitField(access: Int, name: String, descriptor: String, signature: String?, value: Any?): FieldVisitor = FieldOut(pool, access, name, descriptor, signature, value).also(fields::add)
    override fun visitMethod(access: Int, name: String, descriptor: String, signature: String?, exceptions: Array<out String>?): MethodVisitor =
        MethodOut(this, access, name, descriptor, signature, exceptions).also(methods::add)

    override fun visitTypeAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean) = unsupported("annotation of a type")
    override fun visitAttribute(attribute: Attribute) = unsupported("attribute")
    override fun visitModule(name: String, access: Int, version: String?): ModuleVisitor = unsupported("module")
    override fun visitRecordComponent(name: String, descriptor: String, signature: String?): RecordComponentVisitor? {
        componentCount++
        components.short(pool.text(name))
        components.short(pool.text(descriptor))
        Attributes(pool).also { it.signature(signature) }.write(0, components)
        return null
    }

    /** Room for the code of a method, which [recycle] gives back. */
    fun room(): Bytes = spare.removeLastOrNull() ?: Bytes(512)
    fun recycle(b: Bytes) { b.clear(); spare.add(b) }

    fun toByteArray(): ByteArray {
        val body = Bytes(4096)
        body.short(fields.size)
        for (f in fields) f.write(body)
        body.short(methods.size)
        for (m in methods) m.write(body)
        fun list(name: String, entries: Bytes, size: Int) { if (entries.size > 0) attributes.start(name, entries.size + 2).run { short(entries.size / size); add(entries) } }
        if (source != 0) attributes.start("SourceFile", 2).short(source)
        if (outer != 0) attributes.start("EnclosingMethod", 4).run { short(outer); short(method) }
        if (host != 0) attributes.start("NestHost", 2).short(host)
        list("InnerClasses", innerClasses, 8)
        list("NestMembers", members, 2)
        list("PermittedSubclasses", permitted, 2)
        if (componentCount > 0) attributes.start("Record", components.size + 2).run { short(componentCount); add(components) }
        if (pool.bootstrapCount > 0) attributes.start("BootstrapMethods", pool.bootstraps.size + 2).run { short(pool.bootstrapCount); add(pool.bootstraps) }
        attributes.write(access, body)
        val head = 24 + 2 * interfaces.size - 6
        val out = Bytes(head + pool.out.size + body.size)
        out.int(0xCAFEBABE.toInt())
        out.int(version)
        out.short(pool.count)
        out.add(pool.out)
        out.short(access)
        out.short(self)
        out.short(parent)
        out.short(interfaces.size)
        for (i in interfaces) out.short(i)
        out.add(body)
        return if (out.size == out.data.size) out.data else out.data.copyOf(out.size)
    }
}

/** The attributes of a class or member. */
internal class Attributes(private val pool: ConstantPool) {
    private var out: Bytes? = null
    private var count = 0
    private var visible: AnnotationList? = null
    private var invisible: AnnotationList? = null

    /** Starts an attribute of [size] bytes, which the caller writes to the result. */
    fun start(name: String, size: Int): Bytes {
        val out = out ?: Bytes(32).also { out = it }
        out.short(pool.text(name))
        out.int(size)
        count++
        return out
    }

    fun signature(s: String?) { if (s != null) start("Signature", 2).short(pool.text(s)) }

    fun annotation(desc: String, visible: Boolean): AnnotationVisitor =
        (if (visible) this.visible ?: AnnotationList(pool).also { this.visible = it } else invisible ?: AnnotationList(pool).also { invisible = it }).add(desc)

    fun write(access: Int, to: Bytes) {
        if (access and Opcodes.ACC_DEPRECATED != 0) start("Deprecated", 0)
        visible?.let { start("RuntimeVisibleAnnotations", it.out.size + 2).run { short(it.count); add(it.out) } }
        invisible?.let { start("RuntimeInvisibleAnnotations", it.out.size + 2).run { short(it.count); add(it.out) } }
        to.short(count)
        out?.let(to::add)
    }
}

/** Annotations that stand next to each other. */
private class AnnotationList(private val pool: ConstantPool) {
    val out = Bytes()
    var count = 0
        private set

    fun add(desc: String): AnnotationVisitor {
        count++
        out.short(pool.text(desc))
        out.short(0)
        return Values(pool, out, true)
    }
}

/** The values of an annotation, which are [named], or those of an array. Their number is right before them. */
private class Values(private val pool: ConstantPool, private val out: Bytes, private val named: Boolean) : AnnotationVisitor(API) {
    private val at = out.size - 2
    private var count = 0

    private fun next(name: String?) {
        out.short(at, ++count)
        if (named) out.short(pool.text(name!!))
    }

    override fun visit(name: String?, value: Any) {
        next(name)
        when (value) {
            is String -> out.wide('s'.code, pool.text(value))
            is AsmType -> out.wide('c'.code, pool.text(value.descriptor))
            is Boolean, is Byte, is Char, is Short, is Int, is Long, is Float, is Double -> scalar(value)
            is ByteArray -> array(value.size) { value[it] }
            is BooleanArray -> array(value.size) { value[it] }
            is ShortArray -> array(value.size) { value[it] }
            is CharArray -> array(value.size) { value[it] }
            is IntArray -> array(value.size) { value[it] }
            is LongArray -> array(value.size) { value[it] }
            is FloatArray -> array(value.size) { value[it] }
            is DoubleArray -> array(value.size) { value[it] }
            else -> unsupported("value of an annotation")
        }
    }

    private fun array(size: Int, get: (Int) -> Any) {
        out.wide('['.code, size)
        for (i in 0 until size) scalar(get(i))
    }

    private fun scalar(v: Any) = out.wide(when (v) { is Boolean -> 'Z'; is Byte -> 'B'; is Char -> 'C'; is Short -> 'S'; is Int -> 'I'; is Long -> 'J'; is Float -> 'F'; else -> 'D' }.code, pool.value(v))

    override fun visitEnum(name: String?, descriptor: String, value: String) {
        next(name)
        out.wide('e'.code, pool.text(descriptor))
        out.short(pool.text(value))
    }

    override fun visitAnnotation(name: String?, descriptor: String): AnnotationVisitor {
        next(name)
        out.wide('@'.code, pool.text(descriptor))
        out.short(0)
        return Values(pool, out, true)
    }

    override fun visitArray(name: String?): AnnotationVisitor {
        next(name)
        out.wide('['.code, 0)
        return Values(pool, out, false)
    }
}

private class FieldOut(pool: ConstantPool, private val access: Int, name: String, desc: String, signature: String?, value: Any?) : FieldVisitor(API) {
    private val name = pool.text(name)
    private val desc = pool.text(desc)
    private val attributes = Attributes(pool)

    init {
        if (value != null) attributes.start("ConstantValue", 2).short(pool.value(value))
        attributes.signature(signature)
    }

    override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = attributes.annotation(descriptor, visible)
    override fun visitTypeAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean) = unsupported("annotation of a type")
    override fun visitAttribute(attribute: Attribute) = unsupported("attribute")

    fun write(to: Bytes) {
        to.short(access)
        to.short(name)
        to.short(desc)
        attributes.write(access, to)
    }
}

/** What the writer of a method knows about a label. */
private class Place {
    /** The offset in the code, or -1 before the label is there. */
    var offset = -1

    /** Whether a jump or handler leads here. */
    var target = false

    /** Whether the range of a handler starts or ends here. */
    var border = false

    /** The number that [Frames] has for it. */
    var number = 0
}

private class Handler(val start: Place, val end: Place, val handler: Place, val type: Int)

/** Writes one method. Its labels must not be in use for the tree of another one. */
private class MethodOut(private val cls: ClassOut, private val access: Int, private val methodName: String, private val desc: String, signature: String?, exceptions: Array<out String>?) : MethodVisitor(API) {
    private val pool = cls.pool
    private val name = pool.text(methodName)
    private val descriptor = pool.text(desc)
    private val attributes = Attributes(pool)
    private var visible: Array<AnnotationList?>? = null
    private var invisible: Array<AnnotationList?>? = null
    private var visibleCount = -1
    private var invisibleCount = -1
    private var default: Bytes? = null

    private var maxLocals = ConstantPool.argumentSize(desc) + if (access and Opcodes.ACC_STATIC != 0) 0 else 1
    private var code = NONE
    private val places = ArrayList<Place>()

    /** The jumps to places that are further on: the offset of the instruction, that of the operand with a sign for four bytes, and the place. */
    private var jumps = IntArray(0)
    private var jumpTargets = arrayOfNulls<Place>(0)
    private var jumpCount = 0
    private val handlers = ArrayList<Handler>(0)
    private var lines: Bytes? = null
    private var variables: Bytes? = null
    private var generics: Bytes? = null

    /** The attribute with the code, once that is complete. */
    private var done: Bytes? = null

    init {
        attributes.signature(signature)
        if (!exceptions.isNullOrEmpty()) attributes.start("Exceptions", 2 + 2 * exceptions.size).run { short(exceptions.size); for (e in exceptions) short(pool.classOf(e)) }
    }

    override fun visitParameter(name: String?, access: Int) = unsupported("name of a parameter")
    override fun visitAnnotationDefault(): AnnotationVisitor = Bytes().let { default = it; it.short(0); Default(it) }
    override fun visitAnnotation(descriptor: String, visible: Boolean): AnnotationVisitor = attributes.annotation(descriptor, visible)
    override fun visitAnnotableParameterCount(parameterCount: Int, visible: Boolean) { if (visible) visibleCount = parameterCount else invisibleCount = parameterCount }
    override fun visitParameterAnnotation(parameter: Int, descriptor: String, visible: Boolean): AnnotationVisitor {
        val all = (if (visible) this.visible else invisible) ?: arrayOfNulls<AnnotationList>(AsmType.getArgumentCount(desc)).also { if (visible) this.visible = it else invisible = it }
        return (all[parameter] ?: AnnotationList(pool).also { all[parameter] = it }).add(descriptor)
    }

    override fun visitTypeAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean) = unsupported("annotation of a type")
    override fun visitInsnAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean) = unsupported("annotation of a type")
    override fun visitTryCatchAnnotation(typeRef: Int, typePath: TypePath?, descriptor: String, visible: Boolean) = unsupported("annotation of a type")
    override fun visitLocalVariableAnnotation(typeRef: Int, typePath: TypePath?, start: Array<out Label>, end: Array<out Label>, index: IntArray, descriptor: String, visible: Boolean) = unsupported("annotation of a type")
    override fun visitAttribute(attribute: Attribute) = unsupported("attribute")

    private inner class Default(private val to: Bytes) : AnnotationVisitor(API) {
        private val values = Values(pool, to, false)
        override fun visit(name: String?, value: Any) = values.visit(null, value)
        override fun visitEnum(name: String?, descriptor: String, value: String) = values.visitEnum(null, descriptor, value)
        override fun visitAnnotation(name: String?, descriptor: String): AnnotationVisitor = values.visitAnnotation(null, descriptor)
        override fun visitArray(name: String?): AnnotationVisitor = values.visitArray(null)
    }

    override fun visitCode() { code = cls.room() }

    private fun place(l: Label): Place = l.info as? Place ?: Place().also { l.info = it }

    override fun visitLabel(label: Label) {
        val p = place(label)
        p.offset = code.size
        places.add(p)
    }

    override fun visitLineNumber(line: Int, start: Label) {
        val lines = lines ?: Bytes(128).also { lines = it }
        lines.short(place(start).offset)
        lines.short(line)
    }

    private fun uses(end: Int) { if (end > maxLocals) maxLocals = end }

    override fun visitInsn(opcode: Int) = code.byte(opcode)
    override fun visitIntInsn(opcode: Int, operand: Int) = if (opcode == Opcodes.SIPUSH) code.wide(opcode, operand) else { code.byte(opcode); code.byte(operand) }

    override fun visitVarInsn(opcode: Int, varIndex: Int) {
        when {
            varIndex < 4 -> code.byte((if (opcode < Opcodes.ISTORE) 26 + (opcode - Opcodes.ILOAD) * 4 else 59 + (opcode - Opcodes.ISTORE) * 4) + varIndex)
            varIndex < 256 -> { code.byte(opcode); code.byte(varIndex) }
            else -> { code.byte(WIDE); code.wide(opcode, varIndex) }
        }
        uses(varIndex + if (opcode == Opcodes.LLOAD || opcode == Opcodes.DLOAD || opcode == Opcodes.LSTORE || opcode == Opcodes.DSTORE) 2 else 1)
    }

    override fun visitTypeInsn(opcode: Int, type: String) = code.wide(opcode, pool.classOf(type))
    override fun visitFieldInsn(opcode: Int, owner: String, name: String, descriptor: String) {
        cls.use(owner, name, descriptor)
        code.wide(opcode, pool.member(ConstantPool.FIELD, owner, name, descriptor))
    }

    override fun visitMethodInsn(opcode: Int, owner: String, name: String, descriptor: String, isInterface: Boolean) {
        cls.use(owner, name, descriptor)
        val m = pool.member(if (isInterface) ConstantPool.INTERFACE_METHOD else ConstantPool.METHOD, owner, name, descriptor)
        code.wide(opcode, m)
        if (opcode == Opcodes.INVOKEINTERFACE) { code.byte(pool.arguments[m] + 1); code.byte(0) }
    }

    override fun visitInvokeDynamicInsn(name: String, descriptor: String, bootstrap: Handle, vararg arguments: Any?) {
        code.wide(Opcodes.INVOKEDYNAMIC, pool.dynamic(ConstantPool.CALL, name, descriptor, bootstrap, arguments))
        code.short(0)
    }

    private fun jump(from: Int, to: Label, long: Boolean) {
        val p = place(to)
        p.target = true
        if (jumpCount == jumpTargets.size) {
            jumpTargets = jumpTargets.copyOf(jumpCount * 2 + 8)
            jumps = jumps.copyOf(jumpTargets.size * 2)
        }
        jumps[jumpCount * 2] = from
        jumps[jumpCount * 2 + 1] = if (long) -code.size else code.size
        jumpTargets[jumpCount++] = p
        if (long) code.int(0) else code.short(0)
    }

    override fun visitJumpInsn(opcode: Int, label: Label) {
        val from = code.size
        code.byte(opcode)
        jump(from, label, false)
    }

    private fun switch(opcode: Int, default: Label): Int {
        val from = code.size
        code.byte(opcode)
        while (code.size and 3 != 0) code.byte(0)
        jump(from, default, true)
        return from
    }

    override fun visitTableSwitchInsn(min: Int, max: Int, dflt: Label, vararg labels: Label) {
        val from = switch(Opcodes.TABLESWITCH, dflt)
        code.int(min)
        code.int(max)
        for (l in labels) jump(from, l, true)
    }

    override fun visitLookupSwitchInsn(dflt: Label, keys: IntArray, labels: Array<out Label>) {
        val from = switch(Opcodes.LOOKUPSWITCH, dflt)
        code.int(labels.size)
        for ((i, l) in labels.withIndex()) { code.int(keys[i]); jump(from, l, true) }
    }

    override fun visitLdcInsn(value: Any) {
        val i = pool.value(value)
        val type = pool.loaded(i)
        if (type == ConstantPool.LONG || type == ConstantPool.DOUBLE) code.wide(20, i) else if (i > 255) code.wide(19, i) else { code.byte(18); code.byte(i) }
    }

    override fun visitIincInsn(varIndex: Int, increment: Int) {
        if (varIndex > 255 || increment > 127 || increment < -128) { code.byte(WIDE); code.wide(Opcodes.IINC, varIndex); code.short(increment) }
        else { code.byte(Opcodes.IINC); code.byte(varIndex); code.byte(increment) }
        uses(varIndex + 1)
    }

    override fun visitMultiANewArrayInsn(descriptor: String, numDimensions: Int) { code.wide(Opcodes.MULTIANEWARRAY, pool.classOf(descriptor)); code.byte(numDimensions) }

    override fun visitTryCatchBlock(start: Label, end: Label, handler: Label, type: String?) {
        handlers.add(Handler(place(start).also { it.border = true }, place(end).also { it.border = true }, place(handler).also { it.target = true }, if (type == null) 0 else pool.classOf(type)))
    }

    override fun visitLocalVariable(name: String, descriptor: String, signature: String?, start: Label, end: Label, index: Int) {
        fun entry(to: Bytes, type: String) {
            val from = place(start).offset
            to.short(from)
            to.short(place(end).offset - from)
            to.short(pool.text(name))
            to.short(pool.text(type))
            to.short(index)
        }
        entry(variables ?: Bytes(128).also { variables = it }, descriptor)
        if (signature != null) entry(generics ?: Bytes().also { generics = it }, signature)
        uses(index + if (descriptor == "J" || descriptor == "D") 2 else 1)
    }

    override fun visitMaxs(maxStack: Int, maxLocals: Int) {
        if (code.size > 65535) decline("method too large")
        if (code.size > FAR && (0 until jumpCount).any { jumps[it * 2 + 1] > 0 && isFar(jumpTargets[it]!!.offset - jumps[it * 2]) }) widen()
        for (i in 0 until jumpCount) {
            val at = jumps[i * 2 + 1]
            val by = jumpTargets[i]!!.offset - jumps[i * 2]
            if (at < 0) code.int(-at, by) else code.short(at, by)
        }
        val frames = cls.frames
        frames.begin()
        for (p in places) if (p.target || p.border) p.number = frames.place(p.offset, if (p.target) Frames.TARGET else 0)
        val ranges = ArrayList<Range>(handlers.size)
        for (h in handlers) if (h.start.offset < h.end.offset) ranges.add(Range(h.start.number, h.end.number, h.handler.number, h.type, if (h.type == 0) pool.typeOf("java/lang/Throwable") else pool.types[h.type]))
        val self = pool.typeOf(cls.name)
        val first = IntArray(this.maxLocals + 1)
        frames.solve(code, first, parameters(first, self), this.maxLocals, ranges, self)
        finish(frames, ranges)
    }

    private fun isFar(by: Int) = by > FAR || by < -FAR - 1

    /** Writes the code again with instructions that reach further where two bytes are not enough for a jump. */
    private fun widen() {
        val old = code
        val far = BooleanArray(jumpCount)
        val moved = IntArray(old.size + 1)
        fun from(i: Int) = jumps[i * 2]
        fun isSwitch(i: Int) = jumps[i * 2 + 1] < 0
        fun opcode(i: Int) = old.data[from(i)].toInt() and 255
        // Each round moves code apart, and that can take more jumps too far.
        do {
            var at = 0
            var by = 0
            for (i in 0 until jumpCount) {
                // The ways out of a switch have one instruction.
                if (i > 0 && from(i) == from(i - 1)) continue
                while (at <= from(i)) moved[at] = by + at++
                if (isSwitch(i)) by += padding(from(i) + by) - padding(from(i))
                else if (far[i]) by += if (opcode(i) == Opcodes.GOTO) 2 else 5
            }
            while (at <= old.size) moved[at] = by + at++
            var again = false
            for (i in 0 until jumpCount) if (!isSwitch(i) && !far[i] && isFar(moved[jumpTargets[i]!!.offset] - moved[from(i)])) {
                far[i] = true
                again = true
            }
        } while (again)
        if (moved[old.size] > 65535) decline("method too large")
        for (p in places) p.offset = moved[p.offset]
        val to = cls.room()
        var copied = 0
        for (i in 0 until jumpCount) {
            val from = from(i)
            val operand = jumps[i * 2 + 1]
            jumps[i * 2] = moved[from]
            if (far[i]) {
                to.add(old, copied, from)
                copied = from + 3
                val op = old.data[from].toInt() and 255
                if (op != Opcodes.GOTO) {
                    // The opposite condition leads around the jump.
                    to.wide(if (op >= Opcodes.IFNULL) op xor 1 else (op + 1 xor 1) - 1, 8)
                    places.add(Place().also { it.offset = moved[copied]; it.target = true })
                }
                jumps[i * 2] = to.size
                to.byte(GOTO_W)
                jumps[i * 2 + 1] = -to.size
                to.int(0)
            } else if (operand < 0) {
                if (copied <= from) {
                    to.add(old, copied, from + 1)
                    repeat(padding(moved[from])) { to.byte(0) }
                    copied = from + 1 + padding(from)
                }
                jumps[i * 2 + 1] = -moved[-operand]
            } else jumps[i * 2 + 1] = moved[operand]
        }
        to.add(old, copied, old.size)
        places.sortBy { it.offset }
        lines?.let { for (at in 0 until it.size step 4) it.short(at, moved[it.shortAt(at)]) }
        for (variables in listOf(variables, generics)) if (variables != null) for (at in 0 until variables.size step 10) {
            val start = variables.shortAt(at)
            val end = start + variables.shortAt(at + 2)
            variables.short(at, moved[start])
            variables.short(at + 2, moved[end] - moved[start])
        }
        code = to
        cls.recycle(old)
    }

    /** How many bytes follow the opcode of a switch at [offset] before its numbers. */
    private fun padding(offset: Int) = 3 - (offset and 3)

    /** Puts the types of the parameters into [to] and returns where they end. */
    private fun parameters(to: IntArray, self: Int): Int {
        var n = 0
        if (access and Opcodes.ACC_STATIC == 0) to[n++] = if (methodName == "<init>") ConstantPool.EARLY_THIS else self
        var at = 1
        while (desc[at] != ')') {
            val t = pool.valueType(desc, at)
            to[n] = t
            n += if (t == ConstantPool.LONG || t == ConstantPool.DOUBLE) 2 else 1
            while (desc[at] == '[') at++
            at = if (desc[at] == 'L') desc.indexOf(';', at) + 1 else at + 1
        }
        return n
    }

    private fun finish(frames: Frames, ranges: List<Range>) {
        val out = Bytes(code.size + 64 + frames.table.size + (lines?.size ?: 0) + (variables?.size ?: 0))
        out.short(frames.maxStack)
        out.short(maxLocals)
        out.int(code.size)
        out.add(code)
        val count = out.size
        out.short(0)
        var n = 0
        for (r in ranges) live(frames.offsets[r.start], frames.offsets[r.end], frames.dead) { from, to ->
            out.short(from)
            out.short(to)
            out.short(frames.offsets[r.handler])
            out.short(r.constant)
            n++
        }
        out.short(count, n)
        val tables = out.size
        out.short(0)
        n = 0
        fun table(name: String, entries: Bytes?, count: Int) {
            if (entries == null || count == 0) return
            out.short(pool.text(name))
            out.int(entries.size + 2)
            out.short(count)
            out.add(entries)
            n++
        }
        table("StackMapTable", frames.table, frames.entries)
        table("LineNumberTable", lines, (lines?.size ?: 0) / 4)
        table("LocalVariableTable", variables, (variables?.size ?: 0) / 10)
        table("LocalVariableTypeTable", generics, (generics?.size ?: 0) / 10)
        out.short(tables, n)
        done = out
        cls.recycle(code)
        code = NONE
        places.clear()
        jumpTargets = arrayOfNulls(0)
    }

    /** Leaves the parts in [dead] out of the code from [start] to [end]. */
    private inline fun live(start: Int, end: Int, dead: List<Int>, each: (Int, Int) -> Unit) {
        var from = start
        for (i in dead.indices step 2) {
            if (dead[i + 1] <= from || dead[i] >= end) continue
            if (dead[i] > from) each(from, dead[i])
            from = dead[i + 1]
        }
        if (from < end) each(from, end)
    }

    fun write(to: Bytes) {
        done?.let { attributes.start("Code", it.size).add(it) }
        parameterAnnotations("RuntimeVisibleParameterAnnotations", visible, visibleCount)
        parameterAnnotations("RuntimeInvisibleParameterAnnotations", invisible, invisibleCount)
        // The value stands alone, without the number that an array has.
        default?.let { d -> attributes.start("AnnotationDefault", d.size - 2).let { out -> for (i in 2 until d.size) out.byte(d.data[i].toInt()) } }
        to.short(access)
        to.short(name)
        to.short(descriptor)
        attributes.write(access, to)
    }

    private fun parameterAnnotations(name: String, all: Array<AnnotationList?>?, count: Int) {
        if (all == null) return
        val n = if (count > 0) count else all.size
        attributes.start(name, 1 + (0 until n).sumOf { 2 + (all[it]?.out?.size ?: 0) }).run {
            byte(n)
            for (i in 0 until n) { val a = all[i]; short(a?.count ?: 0); if (a != null) add(a.out) }
        }
    }

    private companion object {
        const val WIDE = 196
        const val GOTO_W = 200

        /** How far most jumps can reach. */
        const val FAR = 32767
        val NONE = Bytes(0)
    }
}
