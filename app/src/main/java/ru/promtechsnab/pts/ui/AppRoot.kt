package ru.promtechsnab.pts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import ru.promtechsnab.pts.data.Counts
import ru.promtechsnab.pts.data.CustomTab
import ru.promtechsnab.pts.data.chatUnread
import ru.promtechsnab.pts.data.customTabs
import ru.promtechsnab.pts.vm.AppVm

/**
 * Корень приложения: меню-шторка (сайбар), разделы, сквозной поиск и чат.
 * Свайп влево по рабочей области открывает мессенджер.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppRoot(vm: AppVm) {
    val pts = LocalPts.current
    val user = vm.user
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(DrawerValue.Closed)

    LaunchedEffect(vm.message) {
        vm.message?.let {
            snackbar.showSnackbar(it)
            vm.message = null
        }
    }

    if (user == null) {
        AuthScreen(vm)
        return
    }

    if (vm.chatOpen) {
        ChatRoot(vm)
        return
    }

    if (vm.searchOpen) {
        SearchScreen(vm)
        return
    }

    val counts = rememberLoaded(vm.revision) { vm.repo.counts() } ?: Counts(0, 0, 0, 0, 0, 0, 0)
    val tabs = rememberLoaded(vm.revision) { vm.repo.customTabs() } ?: emptyList()
    val unread = rememberLoaded(vm.revision, user.id) { vm.repo.chatUnread(user.id) }
    val sectionTitle = remember(vm.tab, tabs) { sectionTitle(vm.tab, tabs) }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(drawerContainerColor = pts.menuBg, modifier = Modifier.width(290.dp)) {
                DrawerContent(vm, tabs, counts) {
                    scope.launch { drawerState.close() }
                }
            }
        },
    ) {
        Scaffold(
            containerColor = pts.bg,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = pts.card, titleContentColor = pts.text),
                    title = {
                        Text(
                            sectionTitle, fontSize = 18.sp, fontWeight = FontWeight.Bold,
                            color = pts.text, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { scope.launch { drawerState.open() } }) {
                            Icon(Icons.Default.Menu, "Меню", tint = pts.text)
                        }
                    },
                    actions = {
                        // Лупа — в оформлении шестерёнки, слева от неё.
                        IconButton(onClick = { vm.searchOpen = true }) {
                            Icon(Icons.Default.Search, "Поиск по разделам", tint = pts.subtext)
                        }
                        IconButton(onClick = { vm.goSection("settings") }) {
                            Icon(Icons.Default.Settings, "Настройки", tint = pts.subtext)
                        }
                    },
                )
            },
            floatingActionButton = {
                ChatFloatingButton(
                    unread = unread?.total ?: 0,
                    busy = vm.busy,
                    onClick = { vm.chatOpen = true },
                )
            },
        ) { padding ->
            val swipeThreshold = with(LocalDensity.current) { 90.dp.toPx() }
            val drag = remember { mutableFloatStateOf(0f) }
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures(
                            onDragStart = { drag.floatValue = 0f },
                            onDragEnd = {
                                if (drag.floatValue < -swipeThreshold) vm.chatOpen = true
                                drag.floatValue = 0f
                            },
                            onDragCancel = { drag.floatValue = 0f },
                            onHorizontalDrag = { change, amount ->
                                change.consume()
                                drag.floatValue += amount
                            },
                        )
                    },
            ) {
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    when (vm.tab) {
                        "profile" -> ProfileScreen(vm)
                        "settings" -> SettingsScreen(vm)
                        "employees" -> EmployeesScreen(vm)
                        "users" -> UsersScreen(vm)
                        "customers" -> CustomersScreen(vm)
                        "needs" -> NeedsScreen(vm)
                        "stock" -> StockScreen(vm)
                        "schedule" -> ScheduleScreen(vm)
                        "new_tab" -> NewTabScreen(vm)
                        else -> TasksScreen(vm, vm.tab)
                    }
                    Spacer(Modifier.height(30.dp))
                }
            }
        }
    }
}

/** Название открытого раздела — единственная надпись в шапке. */
private fun sectionTitle(tab: String, tabs: List<CustomTab>): String = when (tab) {
    "tasks" -> "Заказы"
    "overdue" -> "Просроченные"
    "debt" -> "Долг"
    "completed" -> "Завершённые"
    "customers" -> "Заказчики"
    "stock" -> "Склад"
    "needs" -> "Закуп"
    "schedule" -> "График и табель"
    "employees" -> "Сотрудники цеха"
    "users" -> "Права и доступ"
    "profile" -> "Мой профиль"
    "settings" -> "Настройки"
    "new_tab" -> "Новая вкладка"
    else -> tabs.find { it.slug == tab }?.name ?: "ПромТехСнаб"
}

@Composable
private fun ChatFloatingButton(unread: Int, busy: Boolean, onClick: () -> Unit) {
    val pts = LocalPts.current
    Box(
        Modifier
            .size(60.dp)
            .shadow(10.dp, CircleShape)
            .clip(CircleShape)
            .background(Brush.linearGradient(listOf(pts.menuFrom, pts.menuTo)))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (busy) {
            CircularProgressIndicator(
                Modifier.size(25.dp),
                color = Color.White,
                strokeWidth = 2.dp,
            )
        } else {
            Icon(
                Icons.AutoMirrored.Filled.Chat,
                contentDescription = "Открыть чаты",
                tint = Color.White,
                modifier = Modifier.size(27.dp),
            )
        }
        if (unread > 0) {
            Badge(
                containerColor = DangerRed,
                contentColor = Color.White,
                modifier = Modifier.align(Alignment.TopEnd).padding(top = 1.dp, end = 1.dp),
            ) {
                Text(if (unread > 99) "99+" else unread.toString(), fontSize = 9.sp)
            }
        }
    }
}

@Composable
private fun DrawerContent(vm: AppVm, tabs: List<CustomTab>, counts: Counts, close: () -> Unit) {
    val pts = LocalPts.current
    val user = vm.user ?: return
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(
            Modifier.fillMaxWidth().clickable { vm.goSection("profile"); close() }.padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Avatar(user, 44)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(user.fullName, fontWeight = FontWeight.Bold, color = pts.text, fontSize = 15.sp)
                Text(user.role, color = pts.subtext, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(Modifier.fillMaxWidth().height(1.dp).background(pts.border))
        SectionLabel("Разделы")
        DrawerItem("Мой профиль", "profile", vm, close)
        DrawerItem("Заказы", "tasks", vm, close, counts.active)
        DrawerItem("Просроченные", "overdue", vm, close, counts.overdue, warn = true)
        DrawerItem("Долг", "debt", vm, close, counts.debt, amber = true)
        DrawerItem("Завершённые", "completed", vm, close, counts.completed)
        DrawerItem("Заказчики", "customers", vm, close, counts.customers)
        DrawerItem("Склад", "stock", vm, close, counts.stock)
        DrawerItem("Закуп", "needs", vm, close, counts.needs)
        DrawerItem("График и табель", "schedule", vm, close)
        DrawerItem("Сотрудники", "employees", vm, close)
        if (tabs.isNotEmpty()) {
            SectionLabel("Дополнительные вкладки")
            tabs.forEach { t -> DrawerItem("📁 ${t.name}", t.slug, vm, close) }
        }
        if (user.isAdmin) {
            SectionLabel("Управление")
            DrawerItem("➕ Добавить вкладку", "new_tab", vm, close)
            DrawerItem("Права и доступ", "users", vm, close)
        }
        SectionLabel("Приложение")
        DrawerItem("Настройки", "settings", vm, close)
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp))
                .clickable { vm.logout(); close() }.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, null, tint = DangerRed, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Выйти", color = DangerRed, fontWeight = FontWeight.Medium)
        }
        Spacer(Modifier.height(16.dp))
        Text("mobile-chat-v20", color = pts.subtext, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 14.dp))
    }
}

@Composable
private fun DrawerItem(
    label: String, tab: String, vm: AppVm, close: () -> Unit,
    badge: Int? = null, warn: Boolean = false, amber: Boolean = false,
) {
    val pts = LocalPts.current
    val active = vm.tab == tab
    val bg = if (active) Brush.linearGradient(listOf(pts.menuFrom, pts.menuTo))
    else Brush.linearGradient(listOf(Color.Transparent, Color.Transparent))
    Row(
        Modifier.fillMaxWidth().padding(bottom = 3.dp).clip(RoundedCornerShape(10.dp))
            .background(bg).clickable { vm.goSection(tab); close() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            label, color = if (active) pts.menuSelectedText else pts.text,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
            fontSize = 14.sp, modifier = Modifier.weight(1f),
        )
        if (badge != null) {
            val badgeColor = when {
                warn -> StatusLate
                amber -> StatusWork
                else -> pts.accent
            }
            Box(
                Modifier.clip(RoundedCornerShape(10.dp)).background(badgeColor.copy(alpha = 0.2f))
                    .padding(horizontal = 7.dp, vertical = 1.dp),
            ) { Text(badge.toString(), color = badgeColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}
