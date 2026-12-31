// K2: '@Volatile' annotation cannot be used on delegated properties. '@Volatile' annotation cannot be used on immutable properties.
class A { @delegate:Volatile val x by lazy { 1 }; }
