import java.io.File
import org.jetbrains.kotlin.parsing.DirectParser

fun main(args: Array<String>) {
    val library = ResidentLibraries().acquire(BuildSnapshot.capture(File(args[0]).readText()))
    val parser = DirectParser()
    fun analyze(file: String): Session {
        val tree = readTree(file, parser)
        return Session(Module(listOf(tree), library)).apply { analyze() }
    }

    val valid = Session(Module(listOf(readTree(args[1], parser), readTree(args[2], parser)), library))
    valid.analyze()
    check(valid.issues.isEmpty()) { valid.issues }
    check(valid.bodies.size == 7 && valid.bodies.all { it.checked })
    check(valid.bodies.single { it.d.name == "shadow" }.result == intType)
    check(valid.delegations.size == 1)
    val put = valid.bodies.single { it.d.name == "put" }.d
    val nested = valid.sites.single { it.def.kind == "C" && it.def.name == "Row" && it.t.begin[it.at] in put.start until put.finish }
    check(nested.type.args == put.vars.keys.toList())
    val flow = analyze(args[3])
    check(flow.issues.isEmpty() && flow.bodies.all { it.checked }) { flow.issues }
    check(flow.bodies.associate { it.d.name to it.result } == mapOf(
        "reverseGuard" to intType, "elvisExit" to intType, "grouped" to intType,
        "optional" to stringType.optional(), "choose" to stringType.optional(), "fallback" to stringType.optional(), "label" to stringType,
    ))
    val calls = analyze(args[4])
    check(calls.issues.isEmpty() && calls.bodies.all { it.checked }) {
        "${calls.issues} ${calls.bodies.filterNot { it.checked }.map { it.d.name }}"
    }
    val member = calls.sites.filter { it.def.name == "unaryPlus" }
    check(member.size == 2 && member.all {
        it.dispatch == Ty("sample/receivers/Sink", listOf(stringType)) && it.extension == stringType &&
                it.extensionSignature(calls.index) == stringType && it.type == intType
    })
    val concatenate = calls.sites.single { it.def.id == "kotlin/collections/plus" }
    check(concatenate.type == Ty("kotlin/collections/Set", listOf(stringType)))
    val transforms = calls.sites.filter { it.def.name == "flatMap" }
    check(transforms.map { it.inputs.single().args.last().key } == listOf("kotlin/collections/Iterable", "kotlin/sequences/Sequence"))
    check(transforms.all { it.type == Ty("kotlin/collections/List", listOf(stringType)) })
    for (invalid in args.drop(5)) {
        val rejected = analyze(invalid)
        check(rejected.issues.isNotEmpty() || rejected.bodies.any { !it.checked }) { invalid }
    }
    println("PASS scoped variables, constructor arguments and rejected constraints")
}
