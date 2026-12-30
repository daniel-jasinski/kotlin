package marked

@RequiresOptIn annotation class Marker

enum class Entries {
    @Marker MARKED,
    @Deprecated("", level = DeprecationLevel.ERROR) GONE,
    FINE
}
