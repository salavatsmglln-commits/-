package ru.promtechsnab.pts.data

import ru.promtechsnab.pts.util.DayCell

/** Модели строк SQLite — поля один в один как в таблицах workshop_pro.db из PTSv15.py. */

data class User(
    val id: Long,
    val username: String,
    val password: String,
    val lastName: String,
    val firstName: String,
    val middleName: String,
    val birthDate: String,
    val role: String,
    val phone: String,
    val position: String,
    val skills: String,
    val bio: String,
    val avatar: String,
    val createdAt: String,
    val lastSeen: Long,
) {
    val fullName: String get() = "$lastName $firstName $middleName".trim()
    val shortName: String get() = "$firstName $lastName".trim()
    val isAdmin: Boolean get() = role == "Администратор"
    val initials: String get() = (lastName.take(1) + firstName.take(1)).ifEmpty { "?" }
}

data class Task(
    val id: Long,
    val tabSlug: String,
    val title: String,
    val quantity: String,
    val deadline: String,
    val customer: String,
    val comment: String,
    val status: String,
    val completedAt: String,
    val createdBy: String,
    val createdAt: String,
    val requiredQty: Double,
    val madeQty: Double,
    val debtQty: Double,
    val confirmNote: String,
    val metal: String,
    val availableQty: Double,
    val lClean: Double,
    val otpil: Double,
    val lTotal: Double,
    val stockUsedQty: Double,
    val surplusQty: Double,
    val files: List<Attachment> = emptyList(),
    val comments: List<TaskComment> = emptyList(),
    val isOverdue: Boolean = false,
    val isNew: Boolean = false,
)

data class TaskComment(val id: Long, val taskId: Long, val author: String, val text: String, val createdAt: String)

data class Attachment(val id: Long, val ownerType: String, val ownerId: Long, val origName: String, val fileName: String, val createdAt: String)

data class Need(
    val id: Long, val title: String, val quantity: String, val comment: String,
    val status: String, val createdBy: String, val createdAt: String, val completedAt: String,
)

data class StockItem(
    val id: Long, val title: String, val quantity: String, val qtyNum: Double,
    val comment: String, val source: String, val createdBy: String, val createdAt: String,
    val taskId: Long?,
    val files: List<Attachment> = emptyList(),
    val availableQty: Double = 0.0,
)

data class StockSuggestion(val title: String, val qtyNum: Double, val availableQty: Double) {
    val quantity: String get() = "${ru.promtechsnab.pts.util.Fmt.fmtNum(qtyNum)} шт."
}

data class Product(
    val id: Long, val title: String, val customer: String, val metal: String,
    val comment: String, val lClean: Double, val ordersCount: Int, val updatedAt: String,
)

data class CustomerGroup(val name: String, val products: List<Product>, val active: Int, val orders: Int)

data class CustomTab(val id: Long, val name: String, val slug: String)

data class ScheduleMeta(
    val periodTitle: String,
    val shift1Info: String, val shift2Info: String, val shift3Info: String,
    val shift1Staff: List<Long>, val shift2Staff: List<Long>, val shift3Staff: List<Long>,
    val tsStartDate: String, val tsDays: Int,
)

data class TimesheetWorker(
    val id: Long, val workerName: String, val position: String,
    val days: Map<String, DayCell>, val totalShifts: Int, val totalExtra: Double,
)

data class TimesheetArchive(
    val id: Long, val periodTitle: String, val startDate: String, val daysCount: Int,
    val label: String, val createdAt: String, val workers: List<TimesheetWorker>,
)

data class ChatMessage(
    val id: Long, val userId: Long?, val recipientId: Long?, val groupId: Long?,
    val senderName: String, val text: String, val replyToId: Long?, val replyPreview: String,
    val createdAt: String, val kind: String, val durationMs: Long,
    val files: List<Attachment> = emptyList(),
    val favorite: Boolean = false,
    val editedAt: String = "",
    val forwardedFrom: String = "",
    val pinned: Boolean = false,
    val reactions: List<ChatReaction> = emptyList(),
    val myReaction: String = "",
)

data class ChatReaction(val emoji: String, val count: Int)

data class ChatGroup(
    val id: Long, val name: String, val avatar: String, val ownerId: Long, val createdAt: String,
    val memberIds: List<Long> = emptyList(),
    val muted: Boolean = false,
    val lastMessage: ChatMessage? = null,
    val unread: Int = 0,
)

data class ChatPeer(
    val user: User, val lastMessage: ChatMessage?, val unread: Int, val muted: Boolean,
)

data class ChatUnread(val total: Int, val general: Int, val dm: Map<Long, Int>, val groups: Map<Long, Int>)

data class Favorite(
    val id: Long, val ownerId: Long, val messageId: Long, val senderName: String, val text: String,
    val kind: String, val durationMs: Long, val createdAt: String, val savedAt: String,
    val groupId: Long?, val peerId: Long?, val fileCount: Int,
    val files: List<Attachment> = emptyList(),
)

data class Counts(
    val active: Int, val overdue: Int, val completed: Int, val debt: Int,
    val needs: Int, val stock: Int, val customers: Int,
)

data class AppSettings(
    val newHours: Double = 24.0,
    val otpilAdd: Double = 3.0,
    val zapas: Double = 2.0,
    val chatPollSeconds: Double = 3.0,
    val stockWarningQty: Double = 5.0,
)

data class NotificationPrefs(
    val generalChat: Boolean = true,
    val personalChat: Boolean = true,
    val groupChat: Boolean = false,
    val workNewOrder: Boolean = false,
    val workOverdue: Boolean = false,
    val workCompleted: Boolean = false,
    val workNeeds: Boolean = false,
    val workSchedule: Boolean = false,
)

data class ProfilePhoto(val id: Long, val userId: Long, val fileName: String, val createdAt: String)

/** Фильтры списка заказов — порт build_task_sql. */
data class TaskFilter(
    val tab: String = "tasks",
    val q: String = "",
    val customer: String = "",
    val status: String = "",
    val dateFrom: String = "",
    val dateTo: String = "",
    val sort: String = "",
    val dir: String = "asc",
)
