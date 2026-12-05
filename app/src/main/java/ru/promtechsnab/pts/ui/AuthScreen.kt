package ru.promtechsnab.pts.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.promtechsnab.pts.vm.AppVm

/** Вход и регистрация — как auth.html: первый зарегистрированный становится администратором. */
@Composable
fun AuthScreen(vm: AppVm) {
    val pts = LocalPts.current
    var mode by remember { mutableStateOf("login") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var lastName by remember { mutableStateOf("") }
    var firstName by remember { mutableStateOf("") }
    var middleName by remember { mutableStateOf("") }
    var birthDate by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(pts.bg).padding(16.dp), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(top = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier.clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(pts.menuFrom, pts.menuTo)))
                    .padding(horizontal = 22.dp, vertical = 14.dp),
            ) { Text("ПТС", color = pts.menuSelectedText, fontSize = 26.sp, fontWeight = FontWeight.Black) }
            Spacer(Modifier.height(10.dp))
            Text("ПромТехСнаб", color = pts.text, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Управление производством", color = pts.subtext, fontSize = 13.sp)
            Spacer(Modifier.height(20.dp))

            PtsCard {
                Text("Вход в систему", style = MaterialTheme.typography.titleMedium, color = pts.text, modifier = Modifier.padding(bottom = 12.dp))
                Row(Modifier.fillMaxWidth().padding(bottom = 14.dp), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)) {
                    AuthTab("Вход", mode == "login", Modifier.weight(1f)) { mode = "login"; error = null }
                    AuthTab("Регистрация", mode == "register", Modifier.weight(1f)) { mode = "register"; error = null }
                }
                error?.let {
                    Box(
                        Modifier.fillMaxWidth().padding(bottom = 10.dp).clip(RoundedCornerShape(8.dp))
                            .background(DangerRed.copy(alpha = 0.14f)).padding(10.dp),
                    ) { Text(it, color = DangerRed, fontSize = 13.sp) }
                }
                Field(username, { username = it }, "Логин")
                PasswordField(password, { password = it }, "Пароль")
                if (mode == "register") {
                    Field(lastName, { lastName = it }, "Фамилия *")
                    Field(firstName, { firstName = it }, "Имя *")
                    Field(middleName, { middleName = it }, "Отчество *")
                    DateField(birthDate, { birthDate = it }, "Дата рождения")
                }
                Spacer(Modifier.height(6.dp))
                PtsButton(
                    if (mode == "login") "Войти" else "Зарегистрироваться",
                    enabled = !working,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    working = true
                    error = null
                    vm.io({
                        if (mode == "login") vm.repo.login(username, password)
                        else vm.repo.register(username, password, lastName, firstName, middleName, birthDate)
                    }) { err ->
                        working = false
                        if (err != null) error = err else vm.reload()
                    }
                }
                if (mode == "register") {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Первый зарегистрированный пользователь получает роль «Администратор», остальные — «Оператор».",
                        color = pts.subtext, fontSize = 12.sp,
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun AuthTab(label: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val pts = LocalPts.current
    Box(
        modifier.clip(RoundedCornerShape(9.dp))
            .background(if (active) Brush.linearGradient(listOf(pts.menuFrom, pts.menuTo)) else Brush.linearGradient(listOf(pts.bg, pts.bg)))
            .clickable { onClick() }
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, color = if (active) pts.menuSelectedText else pts.subtext,
            fontWeight = FontWeight.SemiBold, fontSize = 14.sp,
        )
    }
}

@Composable
fun PasswordField(value: String, onValue: (String) -> Unit, label: String) {
    val pts = LocalPts.current
    androidx.compose.material3.OutlinedTextField(
        value = value, onValueChange = onValue,
        label = { Text(label, fontSize = 13.sp) },
        singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = pts.text),
        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
            focusedBorderColor = pts.accent, unfocusedBorderColor = pts.border,
            focusedLabelColor = pts.accent, unfocusedLabelColor = pts.subtext,
            cursorColor = pts.accent, focusedTextColor = pts.text, unfocusedTextColor = pts.text,
        ),
        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
    )
}
