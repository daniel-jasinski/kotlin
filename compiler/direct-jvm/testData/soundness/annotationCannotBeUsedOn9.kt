// K2: '@JvmSynthetic' annotation cannot be used on delegated properties.
class X { @delegate:JvmSynthetic val x by lazy { 1 } }
