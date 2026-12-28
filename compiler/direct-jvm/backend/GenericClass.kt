import java.io.File
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.org.objectweb.asm.ClassWriter
import org.jetbrains.org.objectweb.asm.Label
import org.jetbrains.org.objectweb.asm.MethodVisitor
import org.jetbrains.org.objectweb.asm.Opcodes.*

internal const val NULLABLE = "Lorg/jetbrains/annotations/Nullable;"
internal fun Ty.nullability() = if (nullable) NULLABLE else NOT_NULL

internal fun genericSignature(type: Ty): String {
    if (type.variable) return "T${type.key};"
    if (type.args.isEmpty()) return jvmType(type)
    return type.args.joinToString("", "L${type.key.binary()}<",">;",transform=::genericSignature)
}

private fun List<Ty>.signaturePrefix(): String =
    if (isEmpty()) "" else joinToString("", "<", ">") { "${it.key}:$OBJECT" }

/** Immutable generic classes with explicit non-null upper bounds.
 * The fields and methods share the same type slots as constructor inference. */
internal class GenericClass(
    private val source: ClassDeclaration,
    private val session: Session,
    private val sites: Map<Int,Site>,
    private val owners: Map<Tree,String>,
    private val contracts: InterfaceContracts,
    private val outer: ClassDeclaration? = null,
) {
    private val file = source.file
    private val t = file.t
    private val owner = source.key.binary()
    private val vars = source.info.params
    private val companion = outer != null
    private val writer = ClassWriter(ClassWriter.COMPUTE_FRAMES)
    private val meta = MemberMetadata(source.key,
        if (companion) ProtoBuf.Class.Kind.COMPANION_OBJECT else ProtoBuf.Class.Kind.CLASS,
        false,vars,outer?.info?.params?.size ?: 0)
    private val signatures = hashSetOf<String>()
    private val primary = source.primary
    private val body = t.child(source.node,"CLASS_BODY")
    private val methods = file.declarations.filter { it.home == source.key && it.kind == "F" }
    private val constructors = file.declarations.filter { it.home == source.key && it.kind == "C" }
    private val nested = file.index.sources[source.key+".Companion"]?.takeIf { it.info.flavor=="COMPANION_OBJECT" }
    private fun line(node: Int) = 1+t.text.take(t.begin[node]).count { it == '\n' }

    private fun validate(type: Ty, visible: Set<Ty>) {
        admit(!type.invalid && type.closedOver(visible) && !type.lambda && !type.platform)
        if (type.variable || type==intType || type==bool || type.key==anyType.key || type.key==stringType.key) return
        val target = admitNotNull(file.index.sources[type.key])
        admit(target.info.params.size == type.args.size && type.args.isNotEmpty())
        for (arg in type.args) admit(arg.variable && !arg.nullable && arg in visible)
    }

    private fun validate() {
        val n = source.node
        admit(source.info.parents.isEmpty() && source.info.enclosingReceiver == null)
        if (companion) {
            admit(t.mod(n)=="companion" && t.name(n).isEmpty() && nested == null)
        } else {
            admit(identifiers.matches(t.name(n)) && t.mod(n).isEmpty() && primary != null)
            admit(vars.isNotEmpty() && vars.distinctBy { it.key }.size == vars.size)
            admit(source.bounds.values.all { it == anyType } && source.bounds.size == vars.size)
            for (p in t.vars(n)) admit(t.mod(p).isEmpty() && identifiers.matches(t.name(p)))
            val params = admitNotNull(primary).params
            admit(params.isNotEmpty() && params.size == source.fields.size)
        }
        t.each(n) {
            admit(t.kind[it] in setOf("MODIFIER_LIST","class","object","IDENTIFIER","TYPE_PARAMETER_LIST","PRIMARY_CONSTRUCTOR","CLASS_BODY"))
        }
        t.each(body) {
            admit(t.kind[it] in setOf("LBRACE","RBRACE","FUNCTION","SECONDARY_CONSTRUCTOR") || nested?.node == it)
        }
        for (d in constructors + methods) {
            val ctor = d.kind == "C"
            admit(d.ext == null && d.params.size < 254 && d.params.distinctBy { it.name }.size == d.params.size)
            admit(t.mod(d.node).isEmpty() || ctor && t.mod(d.node)=="private")
            admit(d.vars.values.all { it == anyType })
            val visible = source.bounds.keys + d.vars.keys
            for (p in d.params) {
                admit(!p.many && !p.optional && identifiers.matches(p.name))
                validate(p.type,visible)
                if (d === primary) {
                    admit(t.has(p.node,"val") && t.mod(p.node) in setOf("","private"))
                    t.each(p.node) { admit(t.kind[it] in setOf("MODIFIER_LIST","val","IDENTIFIER","COLON","TYPE_REFERENCE")) }
                } else admit(t.mod(p.node).isEmpty() && !t.has(p.node,"val") && !t.has(p.node,"var"))
            }
            if (!ctor) {
                admit(d.body >= 0 && identifiers.matches(d.name) && d.name !in reservedNames)
                validate(d.type,visible)
            } else if (d !== primary) admit(session.delegations[d] === primary)
        }
    }

    private fun newMethod(access: Int, name: String, desc: String, signature: String?): MethodVisitor {
        admit(signatures.add(name+desc.substringBefore(')'))) { "Conflicting JVM method $name" }
        return writer.visitMethod(access,name,desc,signature,null)
    }

    private fun MethodVisitor.finish(start: Label, params: List<Parameter>, marker: Boolean = false) {
        val end = mark()
        visitLocalVariable("this","L$owner;",null,start,end,0)
        for ((i,p) in params.withIndex()) visitLocalVariable(p.name,jvmType(p.type),null,start,end,i+1)
        if (marker) visitLocalVariable("\$constructor_marker",MARKER,null,start,end,params.size+1)
        visitMaxs(0,0)
        visitEnd()
    }

    private fun constructor(d: Def?, bridge: Boolean = false) {
        val params = d?.params.orEmpty()
        val desc = constructorDescriptor(params)
        val hidden = d == null || d.restricted
        val access = if (bridge) ACC_PUBLIC or ACC_SYNTHETIC else if (hidden) ACC_PRIVATE else ACC_PUBLIC
        val signature = if (bridge || params.none { it.type.open }) null else
            params.joinToString("","(",")V") { genericSignature(it.type) }
        val binary = if (bridge) desc.replace(")","$MARKER)") else desc
        with(newMethod(access,"<init>",binary,signature)) {
            if (!bridge && !hidden) for ((i,p) in params.withIndex()) {
                if (p.type.referenceField) visitParameterAnnotation(i,p.type.nullability(),false).visitEnd()
            }
            visitCode()
            val first = if (bridge) 0 else line(if (d == null || d === primary) source.node+1 else d.node)
            val start = mark(first)
            visitVarInsn(ALOAD,0)
            when {
                bridge -> {
                    for ((i,p) in params.withIndex()) visitVarInsn(if (p.type.referenceField) ALOAD else ILOAD,i+1)
                    visitMethodInsn(INVOKESPECIAL,owner,"<init>",desc,false)
                }
                d != null && d !== primary -> {
                    val call = t.child(d.node,"CONSTRUCTOR_DELEGATION_CALL")
                    val args = t.nodes(t.child(call,"VALUE_ARGUMENT_LIST"),"VALUE_ARGUMENT")
                    val target = admitNotNull(primary)
                    admit(args.size == target.params.size && args.none { t.has(it,"VALUE_ARGUMENT_NAME") || t.has(it,"MUL") })
                    val expressions = MethodBody(file,this,d,sites,owners,contracts,source)
                    for ((i,arg) in args.withIndex()) {
                        val value = t.last(arg)
                        admit(t.kind[value] in setOf("REFERENCE_EXPRESSION","INTEGER_CONSTANT","BOOLEAN_CONSTANT","STRING_TEMPLATE"))
                        if (t.kind[value] == "REFERENCE_EXPRESSION") admit(sites[value]?.def?.local == true)
                        admit(expressions.emit(value) == target.params[i].type)
                    }
                    visitMethodInsn(INVOKESPECIAL,owner,"<init>",constructorDescriptor(target.params),false)
                }
                else -> {
                    visitMethodInsn(INVOKESPECIAL,"java/lang/Object","<init>","()V",false)
                    var current = first
                    for ((i,p) in params.withIndex()) {
                        val at = line(p.node)
                        if (at != current) { mark(at); current = at }
                        visitVarInsn(ALOAD,0)
                        visitVarInsn(if (p.type.referenceField) ALOAD else ILOAD,i+1)
                        visitFieldInsn(PUTFIELD,owner,p.name,jvmType(p.type))
                    }
                    if (current != first) mark(first)
                }
            }
            visitInsn(RETURN)
            finish(start,params,bridge)
        }
        if (!bridge) {
            if (d == null) meta.constructor(null) else if (d === primary) meta.constructor(d,false)
        }
    }

    private fun getter(p: Parameter) {
        if (t.modifier(p.node,"private")) {
            meta.privateField(p)
            return
        }
        val getter = JvmAbi.getterName(p.name)
        admit(getter != "getClass")
        val desc = "()"+jvmType(p.type)
        val signature = if (p.type.open) "()"+genericSignature(p.type) else null
        with(newMethod(PUBLIC_FINAL,getter,desc,signature)) {
            if (p.type.referenceField) visitAnnotation(p.type.nullability(),false).visitEnd()
            visitCode()
            val start = mark(line(p.node))
            visitVarInsn(ALOAD,0)
            visitFieldInsn(GETFIELD,owner,p.name,jvmType(p.type))
            visitInsn(if (p.type.referenceField) ARETURN else IRETURN)
            finish(start,emptyList())
        }
        meta.property(p.name,p.type,getter,desc,true,p.type.variable)
    }

    private fun function(d: Def) {
        val desc = d.descriptor()
        val generic = d.vars.isNotEmpty() || d.type.open || d.params.any { it.type.open }
        val signature = if (!generic) null else d.vars.keys.toList().signaturePrefix() +
            d.params.joinToString("","(",")") { genericSignature(it.type) } + genericSignature(d.type)
        val m = newMethod(PUBLIC_FINAL,d.name,desc,signature)
        MethodBody(file,m,d,sites,owners,contracts,source).write()
        meta.function(d.name,d.type,d.params,d.name,desc,parameters=d.vars.keys)
    }

    fun write(module: String, output: MutableMap<String,ByteArray>) {
        validate()
        val signature = if (vars.isEmpty()) null else vars.signaturePrefix() + OBJECT
        writer.visit(69,PUBLIC_FINAL or ACC_SUPER,owner,signature,"java/lang/Object",null)
        constructor(primary)
        val fields = primary?.params.orEmpty()
        for (d in constructors) if (d !== primary) meta.constructor(d,true)
        for (p in fields) getter(p)
        for (d in constructors) if (d !== primary) constructor(d)
        for (d in methods) function(d)
        if (companion || primary?.restricted == true && nested != null &&
            sites.values.any { it.def === primary && t.begin[it.at] in t.begin[nested.node] until t.end[nested.node] })
            constructor(primary,true)
        nested?.let {
            val inner = it.key.binary()
            with(newMethod(ACC_STATIC,"<clinit>","()V",null)) {
                visitCode()
                visitTypeInsn(NEW,inner)
                visitInsn(DUP)
                visitInsn(ACONST_NULL)
                visitMethodInsn(INVOKESPECIAL,inner,"<init>","($MARKER)V",false)
                visitFieldInsn(PUTSTATIC,owner,"Companion","L$inner;")
                visitInsn(RETURN)
                visitMaxs(0,0)
                visitEnd()
            }
            GenericClass(it,session,sites,owners,contracts,source).write(module,output)
            meta.companion()
        }
        for (p in fields) {
            val sig = if (p.type.open) genericSignature(p.type) else null
            val field = writer.visitField(ACC_PRIVATE or ACC_FINAL,p.name,jvmType(p.type),sig,null)
            if (p.type.referenceField) field.visitAnnotation(p.type.nullability(),false).visitEnd()
            field.visitEnd()
        }
        if (nested != null) {
            val field = writer.visitField(STATIC_FINAL,"Companion","L${nested.key.binary()};",null,null)
            field.visitAnnotation(NOT_NULL,false).visitEnd()
            field.visitEnd()
        }
        meta.write(writer,module)
        if (companion || nested != null) {
            val parent = outer?.key?.binary() ?: owner
            writer.visitInnerClass(parent+"\$Companion",parent,"Companion",STATIC_FINAL)
        }
        writer.visitSource(File(t.file).name,null)
        writer.visitEnd()
        admit(output.put("$owner.class",writer.toByteArray()) == null)
    }
}
