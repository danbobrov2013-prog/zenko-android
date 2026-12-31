package com.nexus.os

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
    LaunchedEffect(Unit) { while (true) { now = Date(); delay(1000) } }
    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val day = SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(now)
        .replaceFirstChar { it.uppercase(Locale("ru")) }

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

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF17213A), Ink, Ink)))) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(22.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("NEXUS", fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                Spacer(Modifier.width(9.dp))
                Text("OS / 0.1", color = Blue, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("⚙", color = Blue, fontSize = 21.sp,
                    modifier = Modifier.background(Panel, RoundedCornerShape(14.dp)).clickable {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS))
                    }.padding(10.dp))
            }
            Spacer(Modifier.height(38.dp))
            Text("ДОБРО ПОЖАЛОВАТЬ", color = Grey, fontSize = 11.sp, letterSpacing = 2.sp)
            Text(time, fontSize = 66.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp)
            Text(day, color = Blue, fontSize = 14.sp)
            Spacer(Modifier.height(27.dp))
            Row(
                Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(18.dp)).padding(15.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("⌕", color = Blue, fontSize = 23.sp)
                Spacer(Modifier.width(10.dp))
                BasicTextField(
                    value = query, onValueChange = { query = it }, singleLine = true,
                    modifier = Modifier.weight(1f),
                    textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 14.sp),
                    decorationBox = { field ->
                        if (query.isEmpty()) Text("Найти приложение", color = Grey, fontSize = 14.sp)
                        field()
                    }
                )
            }
            Spacer(Modifier.height(24.dp))
            Text("ПРИЛОЖЕНИЯ", color = Grey, fontSize = 11.sp, letterSpacing = 1.8.sp)
            Spacer(Modifier.height(12.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(4), modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(9.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(shortcuts.filter { it.title.contains(query, true) }) { item ->
                    Column(
                        Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(17.dp))
                            .clickable {
                                try {
                                    context.startActivity(item.intent())
                                } catch (_: Exception) {
                                    android.widget.Toast.makeText(context, "Приложение недоступно", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }.padding(vertical = 15.dp, horizontal = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(item.glyph, color = Blue, fontSize = 25.sp)
                        Spacer(Modifier.height(7.dp))
                        Text(item.title, color = Color.White, fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(21.dp)).padding(vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DockButton("⌂", "Главная") { query = "" }
                DockButton("▦", "Приложения") { query = "" }
                DockButton("⚙", "Настройки") { context.startActivity(Intent(Settings.ACTION_SETTINGS)) }
            }
        }
    }
}

@Composable
private fun DockButton(icon: String, title: String, action: () -> Unit) {
    Column(Modifier.clickable(onClick = action).padding(horizontal = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Text(icon, color = Blue, fontSize = 21.sp)
        Text(title, color = Grey, fontSize = 10.sp)
    }
}
