package com.nexus.os

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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

private data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val title: String,
    val icon: Drawable
)

private fun isNexusDefaultHome(context: Context): Boolean {
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        val manager = context.getSystemService(RoleManager::class.java)
        manager != null && manager.isRoleHeld(RoleManager.ROLE_HOME)
    } else {
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = context.packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
        resolved?.activityInfo?.packageName == context.packageName
    }
}

private fun loadInstalledApps(context: Context): List<InstalledApp> {
    val pm = context.packageManager
    val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val activities = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.queryIntentActivities(
            launcherIntent,
            PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
        )
    } else {
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_ALL)
    }

    return activities.mapNotNull { info ->
        val activityInfo = info.activityInfo ?: return@mapNotNull null
        if (activityInfo.packageName == context.packageName) return@mapNotNull null
        InstalledApp(
            packageName = activityInfo.packageName,
            activityName = activityInfo.name,
            title = info.loadLabel(pm)?.toString() ?: activityInfo.packageName,
            icon = info.loadIcon(pm)
        )
    }.distinctBy { it.packageName }
        .sortedBy { it.title.lowercase(Locale.getDefault()) }
}

private fun launchInstalledApp(context: Context, app: InstalledApp) {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
        ?: Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setClassName(app.packageName, app.activityName)
    try {
        context.startActivity(launchIntent)
    } catch (_: Exception) {
        android.widget.Toast.makeText(
            context,
            "Не удалось открыть приложение",
            android.widget.Toast.LENGTH_SHORT
        ).show()
    }
}

@Composable
private fun HomeScreen() {
    val context = LocalContext.current
    val preferences = remember {
        context.getSharedPreferences("nexus_settings", Context.MODE_PRIVATE)
    }

    var query by remember { mutableStateOf("") }
    var now by remember { mutableStateOf(Date()) }
    var installedApps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var homeOrder by remember { mutableStateOf(
        preferences.getString("home_app_order", null)?.split("|")?.filter { it.isNotBlank() } ?: emptyList()
    ) }
    var isLocked by remember { mutableStateOf(false) }
    var showQuickSettings by remember { mutableStateOf(false) }
    var currentPage by remember { mutableStateOf("home") }
    var isHomeLauncher by remember { mutableStateOf(isNexusDefaultHome(context)) }
    var setupSkipped by remember {
        mutableStateOf(preferences.getBoolean("launcher_setup_skipped", false))
    }
    var showAppLabels by remember {
        mutableStateOf(preferences.getBoolean("show_app_labels", true))
    }
    var showNotesWidget by remember {
        mutableStateOf(preferences.getBoolean("show_notes_widget", true))
    }
    var quickNote by remember {
        mutableStateOf(preferences.getString("quick_note", "") ?: "")
    }
    var editHomeApps by remember { mutableStateOf(false) }
    var draggingPackage by remember { mutableStateOf<String?>(null) }
    var dragCenter by remember { mutableStateOf(Offset.Zero) }
    var lastDragTarget by remember { mutableStateOf<String?>(null) }
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }

    // These quick-setting tiles are UI previews. Android owns the real radio and system controls.
    var wifiEnabled by remember { mutableStateOf(true) }
    var bluetoothEnabled by remember { mutableStateOf(false) }
    var doNotDisturb by remember { mutableStateOf(false) }
    var autoRotate by remember { mutableStateOf(true) }
    var brightness by remember { mutableFloatStateOf(0.72f) }

    fun saveHomeOrder(order: List<String>) {
        homeOrder = order
        preferences.edit().putString("home_app_order", order.joinToString("|")).apply()
    }

    fun moveHomeApp(fromPackage: String, toPackage: String) {
        val from = homeOrder.indexOf(fromPackage)
        val to = homeOrder.indexOf(toPackage)
        if (from < 0 || to < 0 || from == to) return
        val reordered = homeOrder.toMutableList()
        val moved = reordered.removeAt(from)
        reordered.add(to, moved)
        saveHomeOrder(reordered)
    }

    fun toggleFavorite(packageName: String) {
        val updated = if (homeOrder.contains(packageName)) {
            homeOrder.filterNot { it == packageName }
        } else {
            homeOrder + packageName
        }
        saveHomeOrder(updated)
    }

    fun refreshApps() {
        installedApps = loadInstalledApps(context)
        val knownPackages = installedApps.map { it.packageName }.toSet()
        val cleaned = homeOrder.filter { knownPackages.contains(it) }
        if (cleaned != homeOrder) saveHomeOrder(cleaned)

        if (homeOrder.isEmpty() && !preferences.contains("home_app_order")) {
            val preferredHints = listOf(
                "dialer", "contacts", "messaging", "camera", "gallery",
                "chrome", "browser", "calendar", "clock", "photos"
            )
            val preferred = preferredHints.mapNotNull { hint ->
                installedApps.firstOrNull {
                    it.packageName.contains(hint, true) || it.title.contains(hint, true)
                }?.packageName
            }.distinct()
            val starter = (preferred + installedApps.map { it.packageName })
                .distinct().take(8)
            if (starter.isNotEmpty()) saveHomeOrder(starter)
        }
    }

    val roleRequest = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isHomeLauncher = isNexusDefaultHome(context)
        if (isHomeLauncher) {
            setupSkipped = false
            preferences.edit().putBoolean("launcher_setup_skipped", false).apply()
        }
    }

    val chooseHomeInAndroidSettings: () -> Unit = {
        try {
            roleRequest.launch(Intent(Settings.ACTION_HOME_SETTINGS))
        } catch (_: Exception) {
            roleRequest.launch(Intent(Settings.ACTION_SETTINGS))
        }
    }

    val requestNexusAsHome: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val manager = context.getSystemService(RoleManager::class.java)
            if (manager != null && manager.isRoleAvailable(RoleManager.ROLE_HOME)) {
                roleRequest.launch(manager.createRequestRoleIntent(RoleManager.ROLE_HOME))
            } else {
                chooseHomeInAndroidSettings()
            }
        } else {
            chooseHomeInAndroidSettings()
        }
    }

    LaunchedEffect(Unit) {
        refreshApps()
        while (true) {
            now = Date()
            delay(1000)
        }
    }

    val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
    val day = SimpleDateFormat("EEEE, d MMMM", Locale("ru")).format(now)
        .replaceFirstChar { it.uppercase(Locale("ru")) }
    val visibleHomeApps = homeOrder.mapNotNull { packageName ->
        installedApps.firstOrNull { it.packageName == packageName }
    }
    val visibleDrawerApps = installedApps.filter { it.title.contains(query, true) }

    BackHandler(
        enabled = isLocked || showQuickSettings || currentPage != "home" || editHomeApps
    ) {
        when {
            showQuickSettings -> showQuickSettings = false
            isLocked -> isLocked = false
            editHomeApps -> editHomeApps = false
            currentPage != "home" -> {
                currentPage = "home"
                query = ""
            }
        }
    }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF17213A), Ink, Ink)))
    ) {
        when {
            !isHomeLauncher && !setupSkipped -> {
                LauncherSetupScreen(
                    onChooseLauncher = requestNexusAsHome,
                    onContinue = {
                        setupSkipped = true
                        preferences.edit().putBoolean("launcher_setup_skipped", true).apply()
                    }
                )
            }

            isLocked -> {
                LockScreen(time = time, day = day, onUnlock = { isLocked = false })
            }

            currentPage == "apps" -> {
                AppDrawerScreen(
                    apps = visibleDrawerApps,
                    searchQuery = query,
                    onSearchChange = { query = it },
                    favoritePackages = homeOrder.toSet(),
                    onToggleFavorite = ::toggleFavorite,
                    onLaunch = { launchInstalledApp(context, it) },
                    onRefresh = {
                        refreshApps()
                        query = ""
                    },
                    onBack = {
                        currentPage = "home"
                        query = ""
                    }
                )
            }

            currentPage == "settings" -> {
                NexusSettingsScreen(
                    isHomeLauncher = isHomeLauncher,
                    showAppLabels = showAppLabels,
                    onShowLabelsChange = {
                        showAppLabels = it
                        preferences.edit().putBoolean("show_app_labels", it).apply()
                    },
                    showNotesWidget = showNotesWidget,
                    onShowNotesChange = {
                        showNotesWidget = it
                        preferences.edit().putBoolean("show_notes_widget", it).apply()
                    },
                    appCount = installedApps.size,
                    onRefreshApps = ::refreshApps,
                    onSetAsLauncher = {
                        if (isHomeLauncher) chooseHomeInAndroidSettings() else requestNexusAsHome()
                    },
                    onOpenSystemSettings = {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS))
                    },
                    onBack = { currentPage = "home" }
                )
            }

            else -> {
                Column(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(22.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text("NEXUS", fontSize = 25.sp, fontWeight = FontWeight.Black, letterSpacing = 2.sp)
                            Text("OS / 0.4", color = Blue, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (editHomeApps) "ГОТОВО" else "✎",
                            color = Blue,
                            fontSize = if (editHomeApps) 11.sp else 21.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Panel, RoundedCornerShape(14.dp))
                                .clickable {
                                    editHomeApps = !editHomeApps
                                    draggingPackage = null
                                }
                                .padding(10.dp)
                        )
                        Spacer(Modifier.width(8.dp))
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

                    Spacer(Modifier.height(24.dp))
                    Text("ДОБРО ПОЖАЛОВАТЬ", color = Grey, fontSize = 11.sp, letterSpacing = 2.sp)
                    Text(time, fontSize = 62.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp)
                    Text(day, color = Blue, fontSize = 13.sp)

                    if (showNotesWidget) {
                        Spacer(Modifier.height(17.dp))
                        Column(
                            Modifier.fillMaxWidth()
                                .background(Panel, RoundedCornerShape(17.dp))
                                .padding(14.dp)
                        ) {
                            Text("БЫСТРАЯ ЗАМЕТКА", color = Blue, fontSize = 9.sp, letterSpacing = 1.6.sp)
                            Spacer(Modifier.height(7.dp))
                            BasicTextField(
                                value = quickNote,
                                onValueChange = {
                                    quickNote = it
                                    preferences.edit().putString("quick_note", it).apply()
                                },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 34.dp, max = 68.dp),
                                textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 13.sp),
                                decorationBox = { field ->
                                    if (quickNote.isEmpty()) {
                                        Text("Оставь заметку для себя…", color = Grey, fontSize = 13.sp)
                                    }
                                    field()
                                }
                            )
                        }
                    }

                    Spacer(Modifier.height(18.dp))
                    Row(
                        Modifier.fillMaxWidth()
                            .background(Panel, RoundedCornerShape(16.dp))
                            .padding(horizontal = 13.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("⌕", color = Blue, fontSize = 22.sp)
                        Spacer(Modifier.width(9.dp))
                        BasicTextField(
                            value = query,
                            onValueChange = { query = it },
                            singleLine = true,
                            modifier = Modifier.weight(1f),
                            textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 13.sp),
                            decorationBox = { field ->
                                if (query.isEmpty()) Text("Найти приложение", color = Grey, fontSize = 13.sp)
                                field()
                            }
                        )
                    }

                    Spacer(Modifier.height(17.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("РАБОЧИЙ СТОЛ", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (editHomeApps) "Удерживай и перетаскивай" else "ИЗБРАННОЕ",
                            color = Blue,
                            fontSize = 9.sp
                        )
                    }
                    if (editHomeApps) {
                        Spacer(Modifier.height(5.dp))
                        Text(
                            "Перетащи значок на место другого. Добавлять и удалять избранное можно в разделе приложений.",
                            color = Grey,
                            fontSize = 9.sp,
                            lineHeight = 13.sp
                        )
                    }
                    Spacer(Modifier.height(9.dp))

                    if (visibleHomeApps.isEmpty()) {
                        Column(
                            Modifier.weight(1f).fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text("На рабочем столе пока пусто", color = Color.White, fontSize = 15.sp)
                            Spacer(Modifier.height(8.dp))
                            Text(
                                "Открой «Приложения» и добавь значки в избранное.",
                                color = Grey,
                                fontSize = 11.sp,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(4),
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(9.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(visibleHomeApps, key = { it.packageName }) { app ->
                                DesktopAppTile(
                                    app = app,
                                    showLabel = showAppLabels,
                                    editMode = editHomeApps,
                                    isDragging = draggingPackage == app.packageName,
                                    itemBounds = itemBounds,
                                    onDragStart = {
                                        draggingPackage = app.packageName
                                        dragCenter = itemBounds[app.packageName]?.center ?: Offset.Zero
                                        lastDragTarget = app.packageName
                                    },
                                    onDrag = { change, amount ->
                                        change.consume()
                                        dragCenter += amount
                                        val target = itemBounds.entries.firstOrNull { entry ->
                                            entry.key != app.packageName && entry.value.contains(dragCenter)
                                        }?.key
                                        if (target != null && target != lastDragTarget) {
                                            val current = draggingPackage
                                            if (current != null) moveHomeApp(current, target)
                                            lastDragTarget = target
                                        }
                                    },
                                    onDragEnd = {
                                        draggingPackage = null
                                        lastDragTarget = null
                                    },
                                    onClick = { launchInstalledApp(context, app) }
                                )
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
                        DockButton("⌂", "Главная") {
                            currentPage = "home"
                            query = ""
                        }
                        DockButton("▦", "Приложения") {
                            currentPage = "apps"
                            query = ""
                            editHomeApps = false
                        }
                        DockButton("▣", "Блокировка") { isLocked = true }
                        DockButton("⚙", "Настройки") { currentPage = "settings" }
                    }
                }
            }
        }

        if (showQuickSettings && !isLocked && currentPage == "home" && (isHomeLauncher || setupSkipped)) {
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
private fun AppIcon(app: InstalledApp, modifier: Modifier = Modifier) {
    AndroidView(
        modifier = modifier,
        factory = { viewContext ->
            ImageView(viewContext).apply {
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageDrawable(app.icon)
            }
        },
        update = { imageView -> imageView.setImageDrawable(app.icon) }
    )
}

@Composable
private fun DesktopAppTile(
    app: InstalledApp,
    showLabel: Boolean,
    editMode: Boolean,
    isDragging: Boolean,
    itemBounds: SnapshotStateMap<String, Rect>,
    onDragStart: () -> Unit,
    onDrag: (androidx.compose.ui.input.pointer.PointerInputChange, Offset) -> Unit,
    onDragEnd: () -> Unit,
    onClick: () -> Unit
) {
    Column(
        Modifier.fillMaxWidth()
            .onGloballyPositioned { itemBounds[app.packageName] = it.boundsInRoot() }
            .pointerInput(app.packageName, editMode) {
                if (editMode) {
                    detectDragGesturesAfterLongPress(
                        onDragStart = { onDragStart() },
                        onDrag = { change, amount -> onDrag(change, amount) },
                        onDragEnd = onDragEnd,
                        onDragCancel = onDragEnd
                    )
                }
            }
            .alpha(if (isDragging) 0.55f else 1f)
            .background(
                if (editMode) Color(0xFF243451) else Panel,
                RoundedCornerShape(16.dp)
            )
            .clickable(enabled = !editMode, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(app, Modifier.size(42.dp))
        if (showLabel) {
            Spacer(Modifier.height(6.dp))
            Text(
                app.title,
                color = Color.White,
                fontSize = 9.sp,
                maxLines = 1,
                textAlign = TextAlign.Center
            )
        }
        if (editMode) {
            Spacer(Modifier.height(4.dp))
            Text("⋮⋮", color = Blue, fontSize = 11.sp)
        }
    }
}

@Composable
private fun AppDrawerScreen(
    apps: List<InstalledApp>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    favoritePackages: Set<String>,
    onToggleFavorite: (String) -> Unit,
    onLaunch: (InstalledApp) -> Unit,
    onRefresh: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹",
                color = Blue,
                fontSize = 32.sp,
                modifier = Modifier.clickable(onClick = onBack).padding(end = 10.dp)
            )
            Column(Modifier.weight(1f)) {
                Text("КАТАЛОГ", color = Grey, fontSize = 10.sp, letterSpacing = 2.sp)
                Text("Все приложения", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
            Text(
                "↻",
                color = Blue,
                fontSize = 23.sp,
                modifier = Modifier.clickable(onClick = onRefresh).padding(9.dp)
            )
        }

        Spacer(Modifier.height(17.dp))
        Row(
            Modifier.fillMaxWidth()
                .background(Panel, RoundedCornerShape(16.dp))
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("⌕", color = Blue, fontSize = 22.sp)
            Spacer(Modifier.width(8.dp))
            BasicTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                singleLine = true,
                modifier = Modifier.weight(1f),
                textStyle = LocalTextStyle.current.copy(color = Color.White, fontSize = 13.sp),
                decorationBox = { field ->
                    if (searchQuery.isEmpty()) Text("Поиск по приложениям", color = Grey, fontSize = 13.sp)
                    field()
                }
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            apps.size.toString() + " приложений • Нажми ☆, чтобы добавить на рабочий стол",
            color = Grey,
            fontSize = 10.sp
        )
        Spacer(Modifier.height(10.dp))

        if (apps.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Приложения не найдены", color = Grey, fontSize = 14.sp)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(apps, key = { it.packageName }) { app ->
                    Column(
                        Modifier.fillMaxWidth()
                            .background(Panel, RoundedCornerShape(15.dp))
                            .clickable { onLaunch(app) }
                            .padding(vertical = 11.dp, horizontal = 3.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AppIcon(app, Modifier.size(40.dp))
                        Spacer(Modifier.height(6.dp))
                        Text(
                            app.title,
                            color = Color.White,
                            fontSize = 9.sp,
                            maxLines = 2,
                            textAlign = TextAlign.Center,
                            minLines = 2
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            if (favoritePackages.contains(app.packageName)) "★" else "☆",
                            color = Blue,
                            fontSize = 17.sp,
                            modifier = Modifier.clickable { onToggleFavorite(app.packageName) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LauncherSetupScreen(
    onChooseLauncher: () -> Unit,
    onContinue: () -> Unit
) {
    Column(
        Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("NEXUS", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
        Text("OS", color = Blue, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 8.sp)
        Spacer(Modifier.height(45.dp))
        Text(
            "Сделать NEXUS главным экраном?",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(13.dp))
        Text(
            "Выбери NEXUS OS вместо стандартной оболочки Android. После подтверждения кнопка «Домой» будет открывать наш главный экран.",
            color = Grey,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))
        Text(
            "ВЫБРАТЬ NEXUS OS",
            modifier = Modifier.fillMaxWidth()
                .background(Blue, RoundedCornerShape(17.dp))
                .clickable(onClick = onChooseLauncher)
                .padding(vertical = 18.dp),
            color = Ink,
            fontSize = 14.sp,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(13.dp))
        Text(
            "Продолжить без переключения",
            modifier = Modifier.clickable(onClick = onContinue).padding(14.dp),
            color = Grey,
            fontSize = 12.sp
        )
        Spacer(Modifier.height(18.dp))
        Text(
            "Android сам покажет системное подтверждение. NEXUS OS не меняет оболочку без твоего согласия.",
            color = Grey,
            fontSize = 10.sp,
            lineHeight = 15.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NexusSettingsScreen(
    isHomeLauncher: Boolean,
    showAppLabels: Boolean,
    onShowLabelsChange: (Boolean) -> Unit,
    showNotesWidget: Boolean,
    onShowNotesChange: (Boolean) -> Unit,
    appCount: Int,
    onRefreshApps: () -> Unit,
    onSetAsLauncher: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(22.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "‹",
                modifier = Modifier.clickable(onClick = onBack).padding(end = 12.dp),
                color = Blue,
                fontSize = 32.sp
            )
            Column {
                Text("НАСТРОЙКИ", color = Grey, fontSize = 10.sp, letterSpacing = 2.sp)
                Text("NEXUS", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(Modifier.height(20.dp))
        Text("ОБОЛОЧКА", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.fillMaxWidth()
                .background(Panel, RoundedCornerShape(18.dp))
                .padding(15.dp)
        ) {
            Text(
                if (isHomeLauncher) "Выбрана по умолчанию" else "Не выбрана по умолчанию",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                if (isHomeLauncher) "ОТКРЫТЬ НАСТРОЙКИ ОБОЛОЧКИ" else "СДЕЛАТЬ ГЛАВНЫМ ЭКРАНОМ",
                modifier = Modifier.fillMaxWidth()
                    .background(Color(0xFF354A7C), RoundedCornerShape(12.dp))
                    .clickable(onClick = onSetAsLauncher)
                    .padding(12.dp),
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(17.dp))
        Text("РАБОЧИЙ СТОЛ", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        SettingsSwitchRow(
            title = "Подписи приложений",
            subtitle = "Показывать названия под значками",
            checked = showAppLabels,
            onCheckedChange = onShowLabelsChange
        )
        Spacer(Modifier.height(8.dp))
        SettingsSwitchRow(
            title = "Виджет заметок",
            subtitle = "Показывать заметку на главном экране",
            checked = showNotesWidget,
            onCheckedChange = onShowNotesChange
        )

        Spacer(Modifier.height(17.dp))
        Text("ПРИЛОЖЕНИЯ", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        SettingAction(
            title = appCount.toString() + " приложений обнаружено",
            subtitle = "Обновить каталог установленных приложений",
            action = onRefreshApps
        )

        Spacer(Modifier.height(17.dp))
        Text("СИСТЕМА", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        SettingAction(
            title = "Настройки Android",
            subtitle = "Сеть, экран, звук и разрешения",
            action = onOpenSystemSettings
        )

        Spacer(Modifier.height(17.dp))
        Text("О ПРОЕКТЕ", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.fillMaxWidth()
                .background(Panel, RoundedCornerShape(18.dp))
                .padding(15.dp)
        ) {
            Text("NEXUS", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text("Версия 0.4.0 • Android launcher prototype", color = Grey, fontSize = 10.sp)
            Spacer(Modifier.height(7.dp))
            Text(
                "Оболочка главного экрана Android. Не заменяет ядро или саму операционную систему.",
                color = Grey,
                fontSize = 10.sp,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .background(Panel, RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 12.sp)
            Text(subtitle, color = Grey, fontSize = 9.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Blue,
                checkedTrackColor = Color(0xFF354A7C)
            )
        )
    }
}

@Composable
private fun SettingAction(
    title: String,
    subtitle: String,
    action: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth()
            .background(Panel, RoundedCornerShape(16.dp))
            .clickable(onClick = action)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = Grey, fontSize = 9.sp)
        }
        Text("›", color = Blue, fontSize = 23.sp)
    }
}

@Composable
private fun LockScreen(time: String, day: String, onUnlock: () -> Unit) {
    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF293B68), Color(0xFF111A30), Ink)))
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("NEXUS", color = Blue, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp)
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
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.58f))) {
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
                Text("✕", color = Blue, fontSize = 20.sp,
                    modifier = Modifier.clickable(onClick = onClose).padding(8.dp))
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
                "Переключатели пока демонстрационные. Для реального управления системными режимами открой настройки Android.",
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
