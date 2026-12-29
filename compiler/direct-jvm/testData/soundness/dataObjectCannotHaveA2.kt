// K2: data object cannot have a custom implementation of 'equals' or 'hashCode'.
data object O { override fun hashCode() = 1 }
