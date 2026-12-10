package ir.tehranweather.test.ui

/**
 * Pure collapse state of the station list. Provinces start collapsed; favorites are always open;
 * while a search query is active every matching province is shown expanded.
 */
data class ProvinceCollapse(val expanded: Set<String> = emptySet()) {
    fun isExpanded(province: String, query: String): Boolean = query.isNotBlank() || province in expanded

    fun toggle(province: String): ProvinceCollapse =
        ProvinceCollapse(if (province in expanded) expanded - province else expanded + province)

    companion object {
        const val FAVORITES_EXPANDED = true
    }
}
