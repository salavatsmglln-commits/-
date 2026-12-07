package ru.promtechsnab.pts.vm

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import ru.promtechsnab.pts.PtsApp
import ru.promtechsnab.pts.data.Repo
import ru.promtechsnab.pts.data.User
import ru.promtechsnab.pts.ui.Appearance
import ru.promtechsnab.pts.util.Notify

/** Состояние приложения: сессия, текущий раздел, обновление данных, уведомления. */
class AppVm(app: Application) : AndroidViewModel(app) {
    val repo: Repo = (app as PtsApp).repo

    var user by mutableStateOf<User?>(null)
        private set
    var revision by mutableIntStateOf(0)
        private set
    var tab by mutableStateOf("tasks")
    var chatOpen by mutableStateOf(false)
    var message by mutableStateOf<String?>(null)
    var appearance by mutableStateOf(Appearance.load(app))
        private set
    var busy by mutableStateOf(false)
        private set
    var prefill by mutableStateOf<ru.promtechsnab.pts.data.Product?>(null)

    /** Сквозной поиск по разделам (иконка лупы в шапке). */
    var searchOpen by mutableStateOf(false)

    /** Значение, найденное сквозным поиском: раздел откроется уже отфильтрованным. */
    var sectionQuery by mutableStateOf("")

    /** Открыть раздел из результатов поиска. */
    fun openSection(tab: String, query: String = "") {
        searchOpen = false
        sectionQuery = query
        this.tab = tab
    }

    /** Обычный переход по меню — сбрасывает найденный запрос. */
    fun goSection(tab: String) {
        sectionQuery = ""
        searchOpen = false
        this.tab = tab
    }

    init {
        reload()
    }

    fun reload() {
        viewModelScope.launch {
            val u = withContext(Dispatchers.IO) {
                repo.currentUser()?.also { repo.touchPresence(it.id) }
            }
            user = u
            revision++
            if (u != null) withContext(Dispatchers.IO) { Notify.checkOverdue(repo) }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val u = withContext(Dispatchers.IO) { repo.currentUser() }
            user = u
            revision++
        }
    }

    /** Действие над БД в фоне + обновление интерфейса. */
    fun act(block: () -> Unit) {
        viewModelScope.launch {
            busy = true
            try {
                withContext(Dispatchers.IO) { block() }
            } catch (e: Exception) {
                message = "Ошибка: ${e.message}"
            } finally {
                busy = false
                refresh()
            }
        }
    }

    /** Действие, возвращающее текст ошибки (null — успех). */
    fun actMsg(success: String? = null, block: () -> String?) {
        viewModelScope.launch {
            busy = true
            try {
                val err = withContext(Dispatchers.IO) { block() }
                message = err ?: success
            } catch (e: Exception) {
                message = "Ошибка: ${e.message}"
            } finally {
                busy = false
                refresh()
            }
        }
    }

    fun <T> io(block: () -> T, done: (T) -> Unit) {
        viewModelScope.launch {
            val r = withContext(Dispatchers.IO) { block() }
            done(r)
        }
    }

    fun updateAppearance(a: Appearance) {
        appearance = a
        Appearance.save(getApplication(), a)
    }

    fun logout() {
        repo.logout()
        user = null
        tab = "tasks"
        chatOpen = false
        searchOpen = false
        sectionQuery = ""
        revision++
    }

    fun notify(msg: String) {
        message = msg
    }
}
