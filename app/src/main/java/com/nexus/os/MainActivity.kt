package com.nexus.os

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val Ink = Color(0xFF090D18)
private val Panel = Color(0xFF192238)
private val Blue = Color(0xFF91A0FF)
private val Grey = Color(0xFFAAB3C7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(9, 13, 24)
        window.navigationBarColor = android.graphics.Color.rgb(9, 13, 24)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Blue, background = Ink, surface = Panel)) {
                HomeScreen()
            }
        }
    }
}

private data class Shortcut(val title: String, val glyph: String, val intent: () -> Intent)

@Composable
private fun HomeScreen() {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(Date()) }
    var isLocked by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }

    // These switches are visual controls in this prototype. Real radio controls stay in Android Settings.
    var wifiEnabled by remember { mutableStateOf(true) }
    var bluetoothEnabled by remember { mutableStateOf(false) }
    var doNotDisturb by remember { mutableStateOf(false) }
    var autoRotate by remember { mutableStateOf(true) }
    var brightness by remember { mutableFloatStateOf(0.72f) }

    LaunchedEffect(Unit) {
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val day = SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(now)
        .replaceFirstChar { it.uppercase(Locale("ru")) }

    BackHandler(enabled = isLocked || showQuickSettings) {
        when {
            showQuickSettings -> showQuickSettings = false
            isLocked -> isLocked = false
        }
    }

    val shortcuts = listOf(
        Shortcut("Телефон", "☎") { Intent(Intent.ACTION_DIAL) },
        Shortcut("Сообщения", "✉") { Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING) },
        Shortcut("Камера", "◉") { Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE) },
        Shortcut("Галерея", "▧") { Intent(Intent.ACTION_GET_CONTENT).setType("image/*") },
        Shortcut("Браузер", "◎") { Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://www.google.com")) },
        Shortcut("Калькулятор", "＋") { Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALCULATOR) },
        Shortcut("Настройки", "⚙") { Intent(Settings.ACTION_SETTINGS) },
        Shortcut("Файлы", "▤") { Intent(Intent.ACTION_GET_CONTENT).setType("*/*") }
    )

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF17213A), Ink, Ink)))
    ) {
        if (isLocked) {
            LockScreen(time = time, day = day, onUnlock = { isLocked = false })
        } else {
            Column(
                Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(22.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("NEXUS", fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                    Spacer(Modifier.width(9.dp))
                    Text("OS / 0.2", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.weight(1f))
                    Text(
                        "☷",
                        color = Blue,
                        fontSize = 21.sp,
                        modifier = Modifier
                            .background(Panel, RoundedCornerShape(14.dp))
                            .clickable { showQuickSettings = true }
                            .padding(10.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "▣",
                        color = Blue,
                        fontSize = 21.sp,
                        modifier = Modifier
                            .background(Panel, RoundedCornerShape(14.dp))
                            .clickable { isLocked = true }
                            .padding(10.dp)
                    )
                }

                Spacer(Modifier.height(34.dp))
                Text("ДОБРО ПОЖАЛОВАТЬ", color = Grey, fontSize = 11.sp, letterSpacing = 2.sp)
                Text(time, fontSize = 66.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp)
                Text(day, color = Blue, fontSize = 14.sp)

                Spacer(Modifier.height(25.dp))
                Row(
                    Modifier.fillMaxWidth()
                        .background(Panel, RoundedCornerShape(18.dp))
                        .padding(15.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("⌕", color = Blue, fontSize = 23.sp)
                    Spacer(Modifier.width(10.dp))
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                        textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 14.sp),
                        decorationBox = { field ->
                            if (query.isEmpty()) Text("Найти приложение", color = Grey, fontSize = 14.sp)
                            field()
                        }
                    )
                }

                Spacer(Modifier.height(22.dp))
                Text("ПРИЛОЖЕНИЯ", color = Grey, fontSize = 11.sp, letterSpacing = 1.8.sp)
                Spacer(Modifier.height(12.dp))

                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(9.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(shortcuts.filter { it.title.contains(query, true) }) { item ->
                        Column(
                            Modifier.fillMaxWidth()
                                .background(Panel, RoundedCornerShape(17.dp))
                                .clickable {
                                    try {
                                        context.startActivity(item.intent())
                                    } catch (_: Exception) {
                                        android.widget.Toast.makeText(
                                            context,
                                            "Приложение недоступно",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                                .padding(vertical = 15.dp, horizontal = 2.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(item.glyph, color = Blue, fontSize = 25.sp)
                            Spacer(Modifier.height(7.dp))
                            Text(item.title, color = Color.White, fontSize = 10.sp, maxLines = 1)
                        }
                    }
                }

                Row(
                    Modifier.fillMaxWidth()
                        .background(Panel, RoundedCornerShape(21.dp))
                        .padding(vertical = 11.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    DockButton("⌂", "Главная") { query = "" }
                    DockButton("▦", "Приложения") { query = "" }
                    DockButton("▣", "Блокировка") { isLocked = true }
                    DockButton("⚙", "Настройки") {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS))
                    }
                }
            }
        }

        if (showQuickSettings && !isLocked) {
            QuickSettingsPanel(
                wifiEnabled = wifiEnabled,
                onWifiChange = { wifiEnabled = it },
                bluetoothEnabled = bluetoothEnabled,
                onBluetoothChange = { bluetoothEnabled = it },
                doNotDisturb = doNotDisturb,
                onDoNotDisturbChange = { doNotDisturb = it },
                autoRotate = autoRotate,
                onAutoRotateChange = { autoRotate = it },
                brightness = brightness,
                onBrightnessChange = { brightness = it },
                onClose = { showQuickSettings = false },
                onOpenSettings = {
                    showQuickSettings = false
                    context.startActivity(Intent(Settings.ACTION_SETTINGS))
                }
            )
        }
    }
}

@Composable
private fun LockScreen(time: String, day: String, onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF293B68), Color(0xFF111A30), Ink)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("NEXUS OS", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
        Spacer(Modifier.height(34.dp))
        Text(time, color = Color.White, fontSize = 76.sp, fontWeight = FontWeight.ExtraLight, letterSpacing = (-4).sp)
        Text(day, color = Grey, fontSize = 15.sp)
        Spacer(Modifier.height(82.dp))
        Text("ЭКРАН БЛОКИРОВКИ", color = Grey, fontSize = 11.sp, letterSpacing = 2.sp)
        Spacer(Modifier.height(18.dp))
        Text(
            "Разблокировать  →",
            modifier = Modifier.fillMaxWidth()
                .background(Blue, RoundedCornerShape(18.dp))
                .clickable(onClick = onUnlock)
                .padding(vertical = 17.dp),
            color = Ink,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(20.dp))
        Text(
            "Демонстрационный экран внутри приложения. Он не заменяет системную блокировку Android.",
            color = Grey,
            fontSize = 10.sp,
            textAlign = TextAlign.Center,
            lineHeight = 15.sp
        )
    }
}

@Composable
private fun QuickSettingsPanel(
    wifiEnabled: Boolean,
    onWifiChange: (Boolean) -> Unit,
    bluetoothEnabled: Boolean,
    onBluetoothChange: (Boolean) -> Unit,
    doNotDisturb: Boolean,
    onDoNotDisturbChange: (Boolean) -> Unit,
    autoRotate: Boolean,
    onAutoRotateChange: (Boolean) -> Unit,
    brightness: Float,
    onBrightnessChange: (Float) -> Unit,
    onClose: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Box(
        Modifier.fillMaxSize()
            .background(Color.Black.copy(alpha = 0.58f))
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { }
    ) {
        Column(
            Modifier.align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 15.dp, vertical = 10.dp)
                .background(Color(0xFF151E32), RoundedCornerShape(26.dp))
                .padding(19.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text("БЫСТРЫЕ НАСТРОЙКИ", color = Grey, fontSize = 10.sp, letterSpacing = 1.8.sp)
                    Text("NEXUS Control", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "✕",
                    color = Blue,
                    fontSize = 20.sp,
                    modifier = Modifier.clickable(onClick = onClose).padding(8.dp)
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile("Wi-Fi", "◉", wifiEnabled, { onWifiChange(!wifiEnabled) }, Modifier.weight(1f))
                QuickTile("Bluetooth", "ᛒ", bluetoothEnabled, { onBluetoothChange(!bluetoothEnabled) }, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile("Не беспокоить", "☾", doNotDisturb, { onDoNotDisturbChange(!doNotDisturb) }, Modifier.weight(1f))
                QuickTile("Автоповорот", "⟳", autoRotate, { onAutoRotateChange(!autoRotate) }, Modifier.weight(1f))
            }

            Spacer(Modifier.height(22.dp))
            Text("ЯРКОСТЬ ЭКРАНА", color = Grey, fontSize = 10.sp, letterSpacing = 1.5.sp)
            Slider(
                value = brightness,
                onValueChange = onBrightnessChange,
                valueRange = 0.1f..1f,
                colors = SliderDefaults.colors(
                    thumbColor = Blue,
                    activeTrackColor = Blue,
                    inactiveTrackColor = Color(0xFF39445C)
                )
            )

            Spacer(Modifier.height(8.dp))
            Text(
                "Переключатели пока демонстрационные. Для реального управления радиомодулями и режимами открой системные настройки.",
                color = Grey,
                fontSize = 10.sp,
                lineHeight = 15.sp
            )
            Spacer(Modifier.height(15.dp))
            Text(
                "Открыть системные настройки  →",
                modifier = Modifier.fillMaxWidth()
                    .background(Color(0xFF293B68), RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenSettings)
                    .padding(14.dp),
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    glyph: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier.height(92.dp)
            .background(
                if (enabled) Color(0xFF354A7C) else Color(0xFF222D45),
                RoundedCornerShape(17.dp)
            )
            .clickable(onClick = onClick)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(glyph, color = if (enabled) Color.White else Blue, fontSize = 21.sp)
        Column {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(if (enabled) "ВКЛ" else "ВЫКЛ", color = Grey, fontSize = 9.sp)
        }
    }
}

@Composable
private fun DockButton(icon: String, title: String, action: () -> Unit) {
    Column(
        Modifier.clickable(onClick = action).padding(horizontal = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(icon, color = Blue, fontSize = 21.sp)
        Text(title, color = Grey, fontSize = 9.sp)
    }
}
