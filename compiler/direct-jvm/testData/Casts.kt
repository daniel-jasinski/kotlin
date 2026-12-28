package sample.cast

class Packet(val id: Int)

fun packet(value: Any?): Packet? = value as? Packet
fun label(value: Any): String? = value as? String
fun force(value: Any?): String = value as String
fun forcePacket(value: Any?): Packet = value as Packet
fun assertPacket(value: Any): Packet = value as Packet
fun nullablePacket(value: Any?): Packet? = value as Packet?
