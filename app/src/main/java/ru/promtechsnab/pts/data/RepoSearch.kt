package ru.promtechsnab.pts.data

/**
 * Сквозной поиск по всем разделам приложения, кроме чата.
 * Результат — список попаданий: название найденного и раздел, в котором оно лежит.
 */
data class SearchHit(
    val title: String,
    val section: String,
    val detail: String,
    val tab: String,
    val query: String,
)

private fun likePattern(query: String): String {
    val escaped = query.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    return "%$escaped%"
}

fun Repo.globalSearch(rawQuery: String, perSection: Int = 10): List<SearchHit> {
    val query = rawQuery.trim()
    if (query.length < 2) return emptyList()
    val pattern = likePattern(query)
    return read { db ->
        val hits = ArrayList<SearchHit>()

        // ---- Заказы ----
        db.list(
            """SELECT id, title, customer, metal, status, deadline, tab_slug FROM tasks
               WHERE title LIKE ? ESCAPE '\' OR customer LIKE ? ESCAPE '\'
                  OR metal LIKE ? ESCAPE '\' OR comment LIKE ? ESCAPE '\'
               ORDER BY id DESC LIMIT $perSection""",
            listOf(pattern, pattern, pattern, pattern),
        ) { c ->
            val status = c.str("status")
            val tab = when {
                status == "Готово" -> "completed"
                status == "Долг" -> "debt"
                else -> c.str("tab_slug").ifEmpty { "tasks" }
            }
            val section = when {
                status == "Готово" -> "Завершённые заказы"
                status == "Долг" -> "Долг"
                else -> "Заказы"
            }
            hits += SearchHit(
                title = c.str("title"),
                section = section,
                detail = listOf(c.str("customer"), c.str("metal"), c.str("deadline"))
                    .filter { it.isNotBlank() }.joinToString(" · "),
                tab = tab,
                query = query,
            )
        }

        // ---- Заказчики и изделия ----
        db.list(
            """SELECT title, customer FROM products
               WHERE title LIKE ? ESCAPE '\' OR customer LIKE ? ESCAPE '\'
               ORDER BY orders_count DESC, id DESC LIMIT $perSection""",
            listOf(pattern, pattern),
        ) { c ->
            val title = c.str("title")
            val customer = c.str("customer")
            hits += SearchHit(
                title = title.ifEmpty { customer },
                section = "Заказчики",
                detail = if (title.isNotEmpty() && customer.isNotEmpty()) customer else "",
                tab = "customers",
                query = title.ifEmpty { customer },
            )
        }

        // ---- Склад ----
        db.list(
            """SELECT title, quantity, comment FROM stock_items
               WHERE title LIKE ? ESCAPE '\' OR comment LIKE ? ESCAPE '\'
               ORDER BY id DESC LIMIT $perSection""",
            listOf(pattern, pattern),
        ) { c ->
            hits += SearchHit(
                title = c.str("title"),
                section = "Склад",
                detail = c.str("quantity"),
                tab = "stock",
                query = c.str("title"),
            )
        }

        // ---- Закуп ----
        db.list(
            """SELECT title, quantity, status FROM workshop_needs
               WHERE title LIKE ? ESCAPE '\' OR comment LIKE ? ESCAPE '\'
               ORDER BY id DESC LIMIT $perSection""",
            listOf(pattern, pattern),
        ) { c ->
            hits += SearchHit(
                title = c.str("title"),
                section = "Закуп",
                detail = listOf(c.str("status"), c.str("quantity")).filter { it.isNotBlank() }.joinToString(" · "),
                tab = "needs",
                query = c.str("title"),
            )
        }

        // ---- Сотрудники ----
        db.list(
            """SELECT id, last_name, first_name, middle_name, position, role FROM users
               WHERE last_name LIKE ? ESCAPE '\' OR first_name LIKE ? ESCAPE '\'
                  OR middle_name LIKE ? ESCAPE '\' OR position LIKE ? ESCAPE '\'
               ORDER BY last_name, first_name LIMIT $perSection""",
            listOf(pattern, pattern, pattern, pattern),
        ) { c ->
            val name = listOf(c.str("last_name"), c.str("first_name"), c.str("middle_name"))
                .filter { it.isNotBlank() }.joinToString(" ")
            hits += SearchHit(
                title = name,
                section = "Сотрудники",
                detail = c.str("position").ifEmpty { c.str("role") },
                tab = "employees",
                query = name,
            )
        }

        // ---- Табель ----
        db.list(
            """SELECT worker_name, position FROM timesheet_workers
               WHERE worker_name LIKE ? ESCAPE '\' OR position LIKE ? ESCAPE '\'
               ORDER BY worker_name LIMIT $perSection""",
            listOf(pattern, pattern),
        ) { c ->
            hits += SearchHit(
                title = c.str("worker_name"),
                section = "График и табель",
                detail = c.str("position"),
                tab = "schedule",
                query = c.str("worker_name"),
            )
        }

        hits
    }
}
