import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile
import org.jetbrains.kotlin.metadata.ProtoBuf
import org.jetbrains.kotlin.metadata.jvm.JvmProtoBuf
import org.jetbrains.kotlin.metadata.deserialization.Flags
import org.jetbrains.kotlin.metadata.deserialization.NameResolver
import org.jetbrains.kotlin.metadata.deserialization.TypeTable
import org.jetbrains.kotlin.metadata.jvm.deserialization.JvmProtoBufUtil
import org.jetbrains.org.objectweb.asm.ClassReader
import org.jetbrains.org.objectweb.asm.Opcodes
import org.jetbrains.org.objectweb.asm.tree.ClassNode

private fun hiddenSignatures(cls: ClassNode): Set<String> {
    var hidden: MutableSet<String>? = null
    for (method in cls.methods) {
        val deprecated = method.visibleAnnotations?.find { it.desc == "Lkotlin/Deprecated;" } ?: continue
        val values = deprecated.values ?: continue
        for (i in values.indices step 2) {
            if (values[i] == "level" && (values[i + 1] as? Array<*>)?.getOrNull(1) == "HIDDEN") {
                if (hidden == null) hidden = HashSet()
                hidden.add(method.name + method.desc)
            }
        }
    }
    return hidden ?: emptySet()
}

/** Scoped to one immutable dependency snapshot. Load method bodies only
 * when needed, with the same classpath precedence as the signature reader. */
class LibraryBinaries(private val paths: List<String>) {
    private val cache = LinkedHashMap<String,ByteArray>(8,0.75f,true)
    private class ClassFacts(val returnOverloads: Set<String>, val permitted: List<String>)
    private val facts = HashMap<String, ClassFacts>()

    // Keep only small immutable facts from binary declarations. Inspect
    // annotations on the inline body even if calls target a public facade.
    private fun facts(owner: String): ClassFacts? = facts.getOrPut(owner) {
        val bytes = read(owner) ?: return null
        val node = ClassNode()
        ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG or ClassReader.SKIP_CODE or ClassReader.SKIP_FRAMES)
        val annotation = "Lkotlin/OverloadResolutionByLambdaReturnType;"
        val overloads = node.methods.filter { m -> m.invisibleAnnotations?.any { it.desc == annotation } == true }
            .mapTo(HashSet()) { it.name + it.desc }
        val permitted = if (node.access and Opcodes.ACC_ABSTRACT == 0) emptyList()
            else node.permittedSubclasses.orEmpty().map { it.replace('$', '.') }
        ClassFacts(overloads, permitted)
    }

    fun byLambdaReturn(method: LibraryMethod): Boolean {
        val owner = method.inlineOwner ?: method.owner
        return facts(owner)?.returnOverloads?.contains(method.name + method.descriptor) == true
    }

    fun permitted(key: String) = facts(key.replace('.', '$'))?.permitted.orEmpty()

    fun read(owner: String): ByteArray? {
        cache[owner]?.let { return it }
        require(owner.split('/').none { it == ".." || it.isEmpty() })
        val name = "$owner.class"
        for (root in paths) {
            val file = File(root)
            val bytes = when {
                file.isDirectory -> File(file,name).takeIf { it.isFile }?.readBytes()
                file.extension == "jar" -> ZipFile(file).use { zip ->
                    zip.getEntry(name)?.let { zip.getInputStream(it).use { input -> input.readBytes() } }
                }
                else -> null
            } ?: continue
            if (cache.size == 16) cache.remove(cache.keys.first())
            cache[owner] = bytes
            return bytes
        }
        return null
    }
}
private class Decoder(val index:Index, val names:NameResolver, val types:TypeTable, val home:String, val hidden:Set<String>,
                      val binary: String, val facade: String = binary) {
    private val classParams = HashMap<Int,String>()
    private fun visible(flags:Int) = Flags.VISIBILITY.get(flags) == ProtoBuf.Visibility.PUBLIC
    private fun type(t:ProtoBuf.Type, params: Map<Int,String> = classParams): Ty {
        if (t.hasFlexibleTypeCapabilitiesId()) return unknown
        val receiver=t.annotationCount==1 && names.getQualifiedClassName(t.getAnnotation(0).id)=="kotlin/ExtensionFunctionType"
        if (!receiver && t.annotationCount>0) return unknown
        val id = when {
            t.hasClassName() -> names.getQualifiedClassName(t.className)
            t.hasTypeParameter() -> params[t.typeParameter] ?: return unknown
            t.hasTypeParameterName() -> names.getString(t.typeParameterName)
            else -> return unknown
        }
        val sub = if (t.argumentCount==0) emptyList() else t.argumentList.map {
            when (it.projection) {
                ProtoBuf.Type.Argument.Projection.STAR -> Ty("*")
                ProtoBuf.Type.Argument.Projection.INV -> type(if (it.hasTypeId()) types[it.typeId] else it.type,params)
                else -> unknown
            }
        }
        if (receiver && (!id.startsWith("kotlin/Function") || sub.size<2)) return unknown
        if (Flags.SUSPEND_TYPE.get(t.flags)) {
            if (sub.size < 2 || !id.startsWith("kotlin/Function") || sub.last() != anyType.optional()) return unknown
            val continuation = sub[sub.lastIndex - 1]
            if (continuation.key != "kotlin/coroutines/Continuation") return unknown
            val result = continuation.args.singleOrNull() ?: return unknown
            return function(sub.dropLast(2), result, suspending = true).copy(nullable=t.nullable, receiverFunction=receiver)
        }
        if (Flags.DEFINITELY_NOT_NULL_TYPE.get(t.flags)) {
            if (t.nullable || '/' in id || sub.isNotEmpty()) return unknown
            return Ty("$id & Any")
        }
        return Ty(id,sub,t.nullable,receiverFunction=receiver)
    }
    private fun value(p:ProtoBuf.ValueParameter, vars:Map<Int,String>) = Parameter(names.getString(p.name),
        type(when {
            p.hasVarargElementTypeId() -> types[p.varargElementTypeId]
            p.hasVarargElementType() -> p.varargElementType
            p.hasTypeId() -> types[p.typeId]
            else -> p.type
        },vars),Flags.DECLARES_DEFAULT_VALUE.get(p.flags),
        p.hasVarargElementType() || p.hasVarargElementTypeId())
    private fun bound(p: ProtoBuf.TypeParameter, params: Map<Int,String>): Ty = when {
        p.upperBoundCount + p.upperBoundIdCount > 1 -> upperBound(
            p.upperBoundList.map { type(it,params) } + p.upperBoundIdList.map { type(types[it],params) }
        )
        p.upperBoundCount == 1 -> type(p.getUpperBound(0),params)
        p.upperBoundIdCount == 1 -> type(types[p.getUpperBoundId(0)],params)
        else -> anyType.optional()
    }

    private fun functions(fs:List<ProtoBuf.Function>,ps:List<ProtoBuf.Property>) {
        for (f in fs) if (visible(f.flags)) {
            if (hidden.isNotEmpty()) {
                val sig = JvmProtoBufUtil.getJvmMethodSignature(f, names, types)
                if (sig != null && sig.name + sig.desc in hidden) continue
            }
            val vars = if (f.typeParameterCount==0) classParams else HashMap(classParams).apply {
                for (p in f.typeParameterList) put(p.id,names.getString(p.name))
            }
            val bounds = f.typeParameterList.associate { p ->
                Ty(names.getString(p.name)) to bound(p,vars)
            }
            val receiver = when {
                f.hasReceiverType() -> type(f.receiverType,vars)
                f.hasReceiverTypeId() -> type(types[f.receiverTypeId],vars)
                else -> null
            }
            val result = type(if (f.hasReturnTypeId()) types[f.returnTypeId] else f.returnType,vars)
            val method = JvmProtoBufUtil.getJvmMethodSignature(f,names,types)?.let {
                LibraryMethod(facade,it.name,it.desc,if (Flags.IS_INLINE.get(f.flags)) binary else null, Flags.IS_OPERATOR.get(f.flags))
            }
            index.add(Def(home,names.getString(f.name),"F",result,f.valueParameterList.map { value(it,vars) },receiver,bounds,jvm=method))
        }
        for (p in ps) if (visible(p.flags)) {
            val vars = if (p.typeParameterCount==0) classParams else HashMap(classParams).apply {
                for (v in p.typeParameterList) put(v.id,names.getString(v.name))
            }
            val bounds = p.typeParameterList.associate { Ty(names.getString(it.name)) to bound(it,vars) }
            val receiver = when {
                p.hasReceiverType() -> type(p.receiverType,vars)
                p.hasReceiverTypeId() -> type(types[p.receiverTypeId],vars)
                else -> null
            }
            val sig = p.getExtension(JvmProtoBuf.propertySignature)
            val method = if (sig.hasGetter() && sig.getter.hasName() && sig.getter.hasDesc()) {
                LibraryMethod(facade,names.getString(sig.getter.name),names.getString(sig.getter.desc),null)
            } else null
            index.add(Def(home,names.getString(p.name),"V",type(if (p.hasReturnTypeId()) types[p.returnTypeId] else p.returnType,vars),ext=receiver,vars=bounds,jvm=method))
        }
    }
    fun file(pkg:ProtoBuf.Package) {
        functions(pkg.functionList,pkg.propertyList)
        for (a in pkg.typeAliasList) if (visible(a.flags)) {
            val id=home+names.getString(a.name)
            val params=a.typeParameterList.associate { it.id to names.getString(it.name) }
            val expanded=type(if (a.hasExpandedTypeId()) types[a.expandedTypeId] else a.expandedType,params)
            if (params.isNotEmpty()) {
                if (expanded.invalid) continue
                index.define(ClassInfo(id,params.values.map { Ty(it) },"ALIAS"))
            } else index.names[id]=id
            index.aliases[id]=expanded
        }
    }
    fun klass(k:ProtoBuf.Class) {
        if (!visible(k.flags) || names.isLocalClassName(k.fqName) || index.get(home)!=null) return
        val vars=k.typeParameterList.map { names.getString(it.name).also { s -> classParams[it.id]=s } }
        val c=ClassInfo(home,vars.map { Ty(it) },Flags.CLASS_KIND.get(k.flags).name)
        c.variance = k.typeParameterList.map {
            when (it.variance) {
                ProtoBuf.TypeParameter.Variance.OUT -> Variance.OUT
                ProtoBuf.TypeParameter.Variance.IN -> Variance.IN
                else -> Variance.INVARIANT
            }
        }
        index.define(c)
        if (Flags.IS_VALUE_CLASS.get(k.flags) && k.hasInlineClassUnderlyingPropertyName()) {
            val field = k.propertyList.singleOrNull { it.name == k.inlineClassUnderlyingPropertyName }
            c.underlying = field?.let { type(if (it.hasReturnTypeId()) types[it.returnTypeId] else it.returnType) } ?: unknown
        }
        if (k.hasCompanionObjectName()) c.companionName = names.getString(k.companionObjectName)
        for (p in k.supertypeList) c.parents.add(type(p))
        for (p in k.supertypeIdList) c.parents.add(type(types[p]))
        for (e in k.enumEntryList) index.add(Def(home,names.getString(e.name),"E",c.self))
        if (c.flavor=="CLASS" && Flags.MODALITY.get(k.flags)!=ProtoBuf.Modality.ABSTRACT) {
            val name=home.substringAfterLast('/').substringAfterLast('.')
            for (p in k.constructorList) if (visible(p.flags)) index.add(Def(home,name,"C",c.self,p.valueParameterList.map { value(it,classParams) },vars=k.typeParameterList.associate { Ty(names.getString(it.name)) to bound(it,classParams) }))
        }
        functions(k.functionList,k.propertyList)
    }
}

fun readLibrary(cp:String):Index {
    val index=Index()
    installBuiltins(index)
    readPlatform(index)
    val seen=HashSet<String>()
    fun load(path:String,bytes:()->ByteArray) {
        if (!path.endsWith(".class") || path.startsWith("META-INF/") || !seen.add(path)) return
        val id=path.removeSuffix(".class")
        index.names.putIfAbsent(id.replace('$','/'),id.replace('$','.'))
        if ("$$" in id || id.contains("$"+"DefaultImpls")) return
        val cls=ClassNode()
        ClassReader(bytes()).accept(cls,ClassReader.SKIP_DEBUG or ClassReader.SKIP_CODE or ClassReader.SKIP_FRAMES)
        val meta=cls.visibleAnnotations?.find { it.desc=="Lkotlin/Metadata;" }?.values ?: return addJava(index,cls)
        fun field(name:String):Any? {
            for (i in meta.indices step 2) if (meta[i]==name) return meta[i+1]
            return null
        }
        fun strings(name:String)=(field(name) as? List<*>)?.map { it as String }?.toTypedArray() ?: emptyArray()
        val kind=field("k") ?: 1
        if (kind!=1 && kind!=2 && kind!=5) return
        val d1=strings("d1")
        if (d1.isEmpty()) return
        val d2=strings("d2")
        if (kind==1) {
            val (resolver,k)=JvmProtoBufUtil.readClassDataFrom(d1,d2)
            Decoder(index,resolver,TypeTable(k.typeTable),resolver.getQualifiedClassName(k.fqName),hiddenSignatures(cls),id).klass(k)
        } else {
            val (resolver,pkg)=JvmProtoBufUtil.readPackageDataFrom(d1,d2)
            val pack=(field("pn") as? String)?.replace('.','/') ?: id.substringBeforeLast('/')
            Decoder(index,resolver,TypeTable(pkg.typeTable),pack+"/",hiddenSignatures(cls),id,if (kind==5) field("xs") as? String ?: id else id).file(pkg)
        }
    }
    for (entry in cp.trim().split(File.pathSeparator)) {
        val root=Path.of(entry)
        if (Files.isDirectory(root)) {
            Files.walk(root).use { paths ->
                paths.filter { it.toString().endsWith(".class") }.sorted().forEach { p ->
                    load(root.relativize(p).toString()) { Files.readAllBytes(p) }
                }
            }
        } else if (entry.endsWith(".jar")) {
            ZipFile(entry).use { zip ->
                for (e in zip.entries()) load(e.name) { zip.getInputStream(e).use { it.readBytes() } }
            }
        }
    }
    index.binaries=LibraryBinaries(cp.trim().split(File.pathSeparator))
    return index
}
fun main(args:Array<String>) {
    val idx=readLibrary(File("work/"+args[0]+".cp").readText())
    println("classes="+idx.classes.size+" members="+idx.total)
    for (k in args.drop(1)) {
        for (d in idx.group(k.substringBeforeLast('/')+"/",k.substringAfterLast('/')).take(4))
            println(d.id+" "+d.ext+" "+d.params+" "+d.type)
    }
}
