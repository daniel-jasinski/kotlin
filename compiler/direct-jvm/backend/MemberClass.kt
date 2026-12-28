import java.io.File
import org.jetbrains.kotlin.load.java.JvmAbi
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.org.objectweb.asm.Opcodes.*

private val literalParts = setOf("OPEN_QUOTE","CLOSING_QUOTE","LITERAL_STRING_TEMPLATE_ENTRY")
private val classTokens = setOf("MODIFIER_LIST","class","object","IDENTIFIER","CLASS_BODY")
internal val reservedNames = setOf("equals","hashCode","wait","notify","notifyAll","getClass","clone","finalize")

/** Final singletons and String-backed value classes. Each source declaration
 * drives both the class writer and the Kotlin metadata in the same order. */
internal class MemberClass(
    private val source: ClassDeclaration,
    private val input: MemberFile,
) {
    private val t = source.file.t
    private val file = File(t.file).name
    private val key = source.key
    private val node = source.node
    private val owner = key.binary()
    private val code = ClassCode(owner)
    private val abi = MemberAbi(source.file.index)
    private val value = t.modifier(node,"value")
    private val kind = ProtoBuf.Class.Kind.valueOf(source.info.flavor)
    private val meta = MemberMetadata(key,kind,value)
    private val inliner = PredicateInliner(source,abi,file,input)
    private val body = t.child(node,"CLASS_BODY")
    private val members = source.file.declarations.filter { it.home == key && it.kind != "C" }

    init {
        admit(body >= 0 && !key.startsWith('/') && source.info.parents.isEmpty() && source.info.params.isEmpty())
        admit(identifiers.matches(key.substringAfterLast('/').substringAfterLast('.')))
        t.each(node) {
            admit(t.kind[it] in classTokens ||
                value && t.kind[it] == "PRIMARY_CONSTRUCTOR")
        }
        checkMemberSyntax(t,node,members)
        val nodes = members.mapTo(HashSet()) { it.node }
        t.each(body) {
            when (t.kind[it]) {
                "LBRACE","RBRACE" -> Unit
                "FUNCTION","PROPERTY" -> admit(it in nodes)
                "OBJECT_DECLARATION" -> admit(value && t.mod(it) == "companion" && t.name(it).isEmpty())
                else -> decline("Unsupported class member ${t.kind[it]}")
            }
        }
        for (d in members) {
            admit(d.body >= 0 && d.ext == null && d.vars.isEmpty() && identifiers.matches(d.name))
            admit(d.params.all { !it.many && !it.optional && it.type == stringType } && d.params.size <= 1)
        }
    }

    private fun function(d: Def, bridges: ValueBridges? = null) {
        val operator = kind == ProtoBuf.Class.Kind.COMPANION_OBJECT
        val override = d.name == "toString"
        admit(t.has(d.node,"EQ"))
        when {
            operator -> admit(d.name == "invoke" && d.params.size == 1 && t.mod(d.node) == "operator" &&
                d.type == Ty(key.substringBeforeLast('.')) && t.kind[d.body] == "CALL_EXPRESSION" &&
                input.sites[d.body+1]?.def?.kind == "C")
            override -> admit(value && d.type == stringType && d.params.isEmpty() && t.mod(d.node) == "override")
            else -> admit(t.mod(d.node).isEmpty() && d.params.size == 1 && d.type == bool &&
                d.name !in reservedNames)
        }
        val name = abi.member(d)
        val desc = "(" + STRING.repeat(d.params.size + if (value) 1 else 0) + ")" + abi.desc(d.type)
        val locals = listOf(if (value) "arg0" to STRING else code.receiver) + d.params.map { it.name to STRING }
        val flags = (if (value) ACC_STATIC else 0) or (if (override) ACC_PUBLIC else PUBLIC_FINAL)
        val line = input.line(d.body)
        val start = if (value) 1 else 0
        code.method(flags,name,desc,*locals.toTypedArray(),line=line,nonNull=d.type != bool,params=start until start+d.params.size) {
            MemberBody(source,d,input,abi,this,inliner).write()
            visitInsn(if (d.type == bool) IRETURN else ARETURN)
        }
        meta.function(d.name,d.type,d.params,name,desc,override,operator)
        if (override) admitNotNull(bridges).toStringBridge(line)
    }

    private fun singleton() {
        admit(t.mod(node).isEmpty() && members.isNotEmpty())
        code.privateConstructor(input.line(t.child(node,"object")))
        meta.constructor(null)
        val fields = ArrayList<Def>()
        for (d in members) {
            if (d.kind == "F") {
                function(d)
                continue
            }
            admit(d.kind == "V" && t.mod(d.node).isEmpty() && d.name != "INSTANCE")
            admit(t.has(d.node,"val") && t.has(d.node,"EQ") && !t.has(d.node,"PROPERTY_ACCESSOR"))
            admit(t.kind[d.body] == "CALL_EXPRESSION" || t.kind[d.body] == "STRING_TEMPLATE")
            val literal = t.kind[d.body] == "STRING_TEMPLATE"
            if (literal) t.each(d.body) { admit(t.kind[it] in literalParts) }
            val name = abi.member(d)
            admit(name != "getClass")
            val desc = abi.desc(d.type)
            code.method(PUBLIC_FINAL,name,"()$desc",code.receiver,line=input.line(t.child(d.node,"val")),
                signature=abi.signature(d.type)?.let { "()$it" },nonNull=d.type != bool) {
                visitFieldInsn(GETSTATIC,owner,d.name,desc)
                visitInsn(if (d.type == bool) IRETURN else ARETURN)
            }
            meta.property(d.name,d.type,name,"()$desc",true,abi.value(d.type),literal)
            fields.add(d)
        }
        code.method(ACC_STATIC,"<clinit>","()V") {
            visitTypeInsn(NEW,owner)
            visitInsn(DUP)
            visitMethodInsn(INVOKESPECIAL,owner,"<init>","()V",false)
            visitFieldInsn(PUTSTATIC,owner,"INSTANCE",code.self)
            for (p in fields) {
                mark(input.line(t.child(p.node,"val")))
                MemberBody(source,p,input,abi,this).write()
                visitFieldInsn(PUTSTATIC,owner,p.name,abi.desc(p.type))
            }
            visitInsn(RETURN)
        }
        code.field(STATIC_FINAL,"INSTANCE",code.self)
        for (p in fields) code.field(ACC_PRIVATE or ACC_STATIC or ACC_FINAL,p.name,abi.desc(p.type),abi.signature(p.type))
    }

    private fun companion() {
        admit(t.mod(node) == "companion" && members.size == 1 && members.single().kind == "F")
        code.privateConstructor(input.line(node+1))
        meta.constructor(null)
        function(members.single())
        code.method(ACC_PUBLIC or ACC_SYNTHETIC,"<init>","($MARKER)V",code.receiver,"\$constructor_marker" to MARKER) {
            visitVarInsn(ALOAD,0)
            visitMethodInsn(INVOKESPECIAL,owner,"<init>","()V",false)
            visitInsn(RETURN)
        }
        abi.nested.add(key)
    }

    private fun valueClass(module: String, output: MutableMap<String,ByteArray>) {
        val mods = t.child(node,"MODIFIER_LIST")
        admit(value && t.nodes(mods,"ANNOTATION_ENTRY").size == 1 && t.nodes(mods,"value").size == 1)
        t.each(mods) { admit(t.kind[it] in setOf("ANNOTATION_ENTRY","value")) }
        val ctor = admitNotNull(source.primary)
        val param = admitNotNull(ctor.params.singleOrNull())
        admit(t.mod(ctor.node) == "private" && param.type == stringType && !param.many && !param.optional)
        admit(t.has(param.node,"val") && t.mod(param.node).isEmpty() && identifiers.matches(param.name))
        admit(t.nodes(body,"OBJECT_DECLARATION").size == 1 && source.info.companionName == "Companion")
        admit(members.none { it.kind == "V" && it.name == param.name } && param.name != "Companion")
        admit(members.count { it.kind == "F" && it.name == "toString" } == 1)
        val companion = admitNotNull(source.file.index.sources["$key.Companion"])
        MemberClass(companion,input).write(module,output)
        val nested = companion.key.binary()
        val line = input.line(t.child(node,"class"))
        val getter = JvmAbi.getterName(param.name)
        admit(getter != "getClass")
        meta.constructor(param)
        code.method(PUBLIC_FINAL,getter,"()$STRING",code.receiver,line=input.line(param.node),nonNull=true) {
            visitVarInsn(ALOAD,0)
            visitFieldInsn(GETFIELD,owner,param.name,STRING)
            visitInsn(ARETURN)
        }
        meta.property(param.name,stringType,getter,"()$STRING",true,false)
        val bridges = ValueBridges(code,param,meta)
        for (d in members) {
            if (d.kind == "F") function(d,bridges)
            else {
                val accessor = admitNotNull(t.nodes(d.node,"PROPERTY_ACCESSOR").singleOrNull())
                admit(d.kind == "V" && t.has(d.node,"val") && t.mod(d.node).isEmpty() && !t.has(d.node,"EQ"))
                admit(t.has(accessor,"get") && t.mod(accessor).isEmpty() && t.has(accessor,"EQ") && d.type == stringType)
                val result = t.child(accessor,"TYPE_REFERENCE")
                if (result >= 0) admit(source.file.type(result,key,emptySet()) == d.type)
                val name = abi.member(d)
                code.method(STATIC_FINAL,name,"($STRING)$STRING","arg0" to STRING,line=input.line(d.body),nonNull=true) {
                    MemberBody(source,d,input,abi,this).write()
                    visitInsn(ARETURN)
                }
                meta.property(d.name,stringType,name,"($STRING)$STRING",false,false)
            }
        }
        bridges.equality()
        bridges.conversions(line,input.line(mods))
        code.method(ACC_STATIC,"<clinit>","()V") {
            visitTypeInsn(NEW,nested)
            visitInsn(DUP)
            visitInsn(ACONST_NULL)
            visitMethodInsn(INVOKESPECIAL,nested,"<init>","($MARKER)V",false)
            visitFieldInsn(PUTSTATIC,owner,"Companion","L$nested;")
            visitInsn(RETURN)
        }
        code.field(ACC_PRIVATE or ACC_FINAL,param.name,STRING)
        code.field(STATIC_FINAL,"Companion","L$nested;")
        abi.nested.add(companion.key)
    }

    fun write(module: String, output: MutableMap<String,ByteArray>) {
        when (kind) {
            ProtoBuf.Class.Kind.CLASS -> valueClass(module,output)
            ProtoBuf.Class.Kind.OBJECT -> singleton()
            ProtoBuf.Class.Kind.COMPANION_OBJECT -> companion()
            else -> decline("Unsupported declaration kind")
        }
        meta.write(code.writer,module)
        abi.nested.forEach(code::nested)
        inliner.visitSource(code.writer)
        code.writer.visitEnd()
        admit(output.put("$owner.class",code.writer.toByteArray()) == null)
    }
}
