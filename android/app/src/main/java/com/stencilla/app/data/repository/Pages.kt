package com.stencilla.app.data.repository

private const val PAGE = 200

/** A whole list that the server sends in pages. [load] gets how many to ask for and the last id that is already here.
 * It also ends with a server that knows no pages and always sends everything. */
suspend fun <T> allPages(id: (T) -> Int, load: suspend (limit: Int, after: Int) -> List<T>): List<T> {
    val all = LinkedHashMap<Int, T>()
    do {
        val before = all.size
        val page = load(PAGE, all.keys.maxOrNull() ?: 0)
        page.associateByTo(all, id)
    } while (page.size == PAGE && all.size > before)
    return all.values.toList()
}
