package com.nexus.os

import android.app.Activity
import android.app.PendingIntent
import android.content.ComponentName
import android.net.Uri
import android.app.role.RoleManager
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Bundle
import android.service.notification.StatusBarNotification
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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

private val PaletteInk = mutableStateOf(Color(0xFF080B12))
private val PalettePanel = mutableStateOf(Color(0xFF151C29))
private val PaletteAccent = mutableStateOf(Color(0xFF83E6EF))
private val PaletteBackdrop = mutableStateOf(Color(0xFF101827))
private val Ink: Color get() = PaletteInk.value
private val Panel: Color get() = PalettePanel.value
private val Blue: Color get() = PaletteAccent.value
private val Backdrop: Color get() = PaletteBackdrop.value
private val Grey = Color(0xFF9EABBD)

private fun applyVisualTheme(theme: String) {
    when (theme) {
        "aurora" -> {
            PaletteInk.value = Color(0xFF071A1D)
            PalettePanel.value = Color(0xFF132E35)
            PaletteAccent.value = Color(0xFF70E1D0)
            PaletteBackdrop.value = Color(0xFF10363D)
        }
        "violet" -> {
            PaletteInk.value = Color(0xFF100C1A)
            PalettePanel.value = Color(0xFF28203D)
            PaletteAccent.value = Color(0xFFC4A2FF)
            PaletteBackdrop.value = Color(0xFF30204D)
        }
        "graphite" -> {
            PaletteInk.value = Color(0xFF101317)
            PalettePanel.value = Color(0xFF252B34)
            PaletteAccent.value = Color(0xFFE0C078)
            PaletteBackdrop.value = Color(0xFF202832)
        }
        else -> {
            PaletteInk.value = Color(0xFF080B12)
            PalettePanel.value = Color(0xFF151C29)
            PaletteAccent.value = Color(0xFF83E6EF)
            PaletteBackdrop.value = Color(0xFF101827)
        }
    }
}

class MainActivity : ComponentActivity() {
    private lateinit var widgetHost: AppWidgetHost

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        widgetHost = AppWidgetHost(this, 0x56454C)
        window.statusBarColor = android.graphics.Color.rgb(9, 13, 24)
        window.navigationBarColor = android.graphics.Color.rgb(9, 13, 24)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Blue, background = Ink, surface = Panel)) {
                HomeScreen(widgetHost)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        widgetHost.startListening()
    }

    override fun onStop() {
        widgetHost.stopListening()
        super.onStop()
    }
}

private data class InstalledApp(
    val packageName: String,
    val activityName: String,
    val title: String,
    val icon: Drawable
)

private fun isVeloraDefaultHome(context: Context): Boolean {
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

private fun hasVeloraNotificationAccess(context: Context): Boolean {
    val enabled = Settings.Secure.getString(
        context.contentResolver,
        "enabled_notification_listeners"
    ) ?: return false
    val component = ComponentName(context, VeloraNotificationListener::class.java).flattenToString()
    return enabled.split(':').any { it.equals(component, ignoreCase = true) }
}

private fun openApplicationSettings(context: Context, app: InstalledApp) {
    try {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                .setData(Uri.parse("package:" + app.packageName))
        )
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "Не удалось открыть сведения о приложении", android.widget.Toast.LENGTH_SHORT).show()
    }
}

private fun openNotificationContent(context: Context, item: VeloraNotification) {
    try {
        item.contentIntent?.send()
    } catch (_: PendingIntent.CanceledException) {
        android.widget.Toast.makeText(context, "Это уведомление уже нельзя открыть", android.widget.Toast.LENGTH_SHORT).show()
    } catch (_: Exception) {
        android.widget.Toast.makeText(context, "Не удалось открыть уведомление", android.widget.Toast.LENGTH_SHORT).show()
    }
}

@Composable
private fun HomeScreen(widgetHost: AppWidgetHost) {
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
    var isHomeLauncher by remember { mutableStateOf(isVeloraDefaultHome(context)) }
    var setupSkipped by remember {
        mutableStateOf(preferences.getBoolean("launcher_setup_skipped", false))
    }
    var showAppLabels by remember {
        mutableStateOf(preferences.getBoolean("show_app_labels", true))
    }
    var showNotesWidget by remember {
        mutableStateOf(preferences.getBoolean("show_notes_widget", true))
    }
    var appearanceTheme by remember {
        mutableStateOf(preferences.getString("appearance_theme", "midnight") ?: "midnight")
    }
    var homeGridColumns by remember {
        mutableIntStateOf(preferences.getInt("home_grid_columns", 4).coerceIn(3, 5))
    }
    var quickNote by remember {
        mutableStateOf(preferences.getString("quick_note", "") ?: "")
    }
    var widgetIds by remember {
        mutableStateOf<List<Int>>(
            preferences.getString("android_widget_ids", "")
                ?.split("|")
                ?.mapNotNull { it.toIntOrNull() }
                ?: emptyList<Int>()
        )
    }
    var pendingWidgetId by remember { mutableIntStateOf(-1) }
    var desktopPage by remember {
        mutableIntStateOf(preferences.getInt("desktop_page", 0).coerceAtLeast(0))
    }
    var notificationAccess by remember { mutableStateOf(hasVeloraNotificationAccess(context)) }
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

    fun saveWidgetIds(ids: List<Int>) {
        widgetIds = ids.distinct()
        preferences.edit().putString("android_widget_ids", widgetIds.joinToString("|")).apply()
    }

    fun keepWidget(id: Int) {
        if (!widgetIds.contains(id)) saveWidgetIds(widgetIds + id)
    }

    fun removeWidget(id: Int) {
        saveWidgetIds(widgetIds.filterNot { it == id })
        widgetHost.deleteAppWidgetId(id)
    }

    fun removeAllWidgets() {
        widgetIds.forEach { widgetHost.deleteAppWidgetId(it) }
        saveWidgetIds(emptyList())
    }

    val configureWidgetLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && pendingWidgetId >= 0) {
            keepWidget(pendingWidgetId)
        } else if (pendingWidgetId >= 0) {
            widgetHost.deleteAppWidgetId(pendingWidgetId)
        }
        pendingWidgetId = -1
    }

    val widgetPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val returnedId = result.data?.getIntExtra(
                AppWidgetManager.EXTRA_APPWIDGET_ID,
                pendingWidgetId
            ) ?: pendingWidgetId
            pendingWidgetId = returnedId
            val providerInfo = AppWidgetManager.getInstance(context).getAppWidgetInfo(returnedId)
            if (providerInfo == null) {
                widgetHost.deleteAppWidgetId(returnedId)
                pendingWidgetId = -1
                android.widget.Toast.makeText(context, "Не удалось добавить виджет", android.widget.Toast.LENGTH_SHORT).show()
            } else if (providerInfo.configure != null) {
                val configureIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_CONFIGURE)
                    .setComponent(providerInfo.configure)
                    .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, returnedId)
                configureWidgetLauncher.launch(configureIntent)
            } else {
                keepWidget(returnedId)
                pendingWidgetId = -1
            }
        } else if (pendingWidgetId >= 0) {
            widgetHost.deleteAppWidgetId(pendingWidgetId)
            pendingWidgetId = -1
        }
    }

    val addAndroidWidget: () -> Unit = {
        val newId = widgetHost.allocateAppWidgetId()
        pendingWidgetId = newId
        val pickIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_PICK)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, newId)
        try {
            widgetPickerLauncher.launch(pickIntent)
        } catch (_: Exception) {
            widgetHost.deleteAppWidgetId(newId)
            pendingWidgetId = -1
            android.widget.Toast.makeText(context, "Системный выбор виджетов недоступен", android.widget.Toast.LENGTH_LONG).show()
        }
    }

    val roleRequest = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isHomeLauncher = isVeloraDefaultHome(context)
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

    val requestVeloraAsHome: () -> Unit = {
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

    LaunchedEffect(appearanceTheme) {
        applyVisualTheme(appearanceTheme)
    }

    LaunchedEffect(Unit) {
        refreshApps()
        while (true) {
            now = Date()
            notificationAccess = hasVeloraNotificationAccess(context)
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
    val appsPerDesktopPage = homeGridColumns * 2
    val desktopPageCount = maxOf(
        2,
        ((visibleHomeApps.size + appsPerDesktopPage - 1) / appsPerDesktopPage)
    ).coerceAtMost(5)
    val appsOnDesktopPage = visibleHomeApps
        .drop(desktopPage * appsPerDesktopPage)
        .take(appsPerDesktopPage)

    LaunchedEffect(desktopPageCount) {
        if (desktopPage >= desktopPageCount) {
            desktopPage = desktopPageCount - 1
            preferences.edit().putInt("desktop_page", desktopPage).apply()
        }
    }

    BackHandler(
        enabled = isLocked || showQuickSettings || currentPage != "home" || editHomeApps
    ) {
        when {
            isLocked -> Unit
            showQuickSettings -> showQuickSettings = false
            editHomeApps -> editHomeApps = false
            currentPage != "home" -> {
                currentPage = "home"
                query = ""
            }
        }
    }

    Box(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(Backdrop, Ink, Ink)))
    ) {
        when {
            !isHomeLauncher && !setupSkipped -> {
                LauncherSetupScreen(
                    onChooseLauncher = requestVeloraAsHome,
                    onContinue = {
                        setupSkipped = true
                        preferences.edit().putBoolean("launcher_setup_skipped", true).apply()
                    }
                )
            }

            isLocked -> {
                LockScreen(time = time, day = day, onUnlock = { isLocked = false })
            }

            currentPage == "notifications" -> {
                NotificationCenterScreen(
                    items = VeloraNotificationRepository.notifications,
                    accessGranted = notificationAccess,
                    onRequestAccess = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    },
                    onOpen = { openNotificationContent(context, it) },
                    onDismiss = { VeloraNotificationListener.dismiss(it.key) },
                    onClearAll = { VeloraNotificationListener.clearAll() },
                    onBack = { currentPage = "home" }
                )
            }

            currentPage == "apps" -> {
                AppDrawerScreen(
                    apps = visibleDrawerApps,
                    searchQuery = query,
                    onSearchChange = { query = it },
                    favoritePackages = homeOrder.toSet(),
                    onToggleFavorite = ::toggleFavorite,
                    onLaunch = { launchInstalledApp(context, it) },
                    onManage = { openApplicationSettings(context, it) },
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
                VeloraSettingsScreen(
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
                    appearanceTheme = appearanceTheme,
                    onAppearanceThemeChange = {
                        appearanceTheme = it
                        preferences.edit().putString("appearance_theme", it).apply()
                    },
                    homeGridColumns = homeGridColumns,
                    onHomeGridColumnsChange = {
                        homeGridColumns = it.coerceIn(3, 5)
                        preferences.edit().putInt("home_grid_columns", homeGridColumns).apply()
                    },
                    appCount = installedApps.size,
                    onRefreshApps = ::refreshApps,
                    onSetAsLauncher = {
                        if (isHomeLauncher) chooseHomeInAndroidSettings() else requestVeloraAsHome()
                    },
                    onOpenSystemSettings = {
                        context.startActivity(Intent(Settings.ACTION_SETTINGS))
                    },
                    onPreviewLock = { isLocked = true },
                    notificationAccess = notificationAccess,
                    onOpenNotificationSettings = {
                        try {
                            context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                        } catch (_: Exception) {
                            context.startActivity(Intent(Settings.ACTION_SETTINGS))
                        }
                    },
                    widgetCount = widgetIds.size,
                    onAddWidget = addAndroidWidget,
                    onRemoveAllWidgets = ::removeAllWidgets,
                    onBack = { currentPage = "home" }
                )
            }

            else -> {
                Column(
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(22.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.size(42.dp)
                                    .background(
                                        Brush.linearGradient(listOf(Blue, Color(0xFF8A72FF))),
                                        RoundedCornerShape(15.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("V", color = Ink, fontSize = 25.sp, fontWeight = FontWeight.Black)
                            }
                            Spacer(Modifier.width(11.dp))
                            Column {
                                Text("VELORA", fontSize = 20.sp, fontWeight = FontWeight.Black, letterSpacing = 1.6.sp)
                                Text("PERSONAL SPACE", color = Grey, fontSize = 8.sp, letterSpacing = 1.8.sp)
                            }
                        }
                        Spacer(Modifier.weight(1f))
                        Text(
                            if (VeloraNotificationRepository.notifications.isEmpty()) "♧" else "♧ " + VeloraNotificationRepository.notifications.size,
                            color = Blue,
                            fontSize = 16.sp,
                            modifier = Modifier
                                .background(Panel, RoundedCornerShape(14.dp))
                                .clickable { currentPage = "notifications" }
                                .padding(horizontal = 9.dp, vertical = 10.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            if (editHomeApps) "✓" else "✎",
                            color = Blue,
                            fontSize = 19.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .background(Panel, RoundedCornerShape(14.dp))
                                .clickable {
                                    editHomeApps = !editHomeApps
                                    draggingPackage = null
                                }
                                .padding(10.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "☷",
                            color = Blue,
                            fontSize = 20.sp,
                            modifier = Modifier
                                .background(Panel, RoundedCornerShape(14.dp))
                                .clickable { showQuickSettings = true }
                                .padding(10.dp)
                        )
                        Spacer(Modifier.width(7.dp))
                        Text(
                            "▣",
                            color = Blue,
                            fontSize = 20.sp,
                            modifier = Modifier
                                .background(Panel, RoundedCornerShape(14.dp))
                                .clickable { isLocked = true }
                                .padding(10.dp)
                        )
                    }

                    Spacer(Modifier.height(18.dp))
                    Column(
                        Modifier.fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(Color(0xFF1B354B), Color(0xFF20213A), Color(0xFF172337))
                                ),
                                RoundedCornerShape(26.dp)
                            )
                            .padding(horizontal = 20.dp, vertical = 18.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("ВАШЕ ПРОСТРАНСТВО", color = Color(0xFFC7D5E4), fontSize = 9.sp, letterSpacing = 1.7.sp)
                            Spacer(Modifier.weight(1f))
                            Text("● ACTIVE", color = Blue, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        }
                        Spacer(Modifier.height(9.dp))
                        Text(time, color = Color.White, fontSize = 65.sp, fontWeight = FontWeight.Light, letterSpacing = (-3).sp)
                        Text(day, color = Color(0xFFC7D5E4), fontSize = 13.sp)
                    }

                    if (widgetIds.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("ANDROID WIDGETS", color = Grey, fontSize = 9.sp, letterSpacing = 1.6.sp)
                            Spacer(Modifier.weight(1f))
                            Text("＋ ДОБАВИТЬ", color = Blue, fontSize = 9.sp,
                                modifier = Modifier.clickable(onClick = addAndroidWidget).padding(5.dp))
                        }
                        Column(
                            Modifier.fillMaxWidth()
                                .heightIn(max = 220.dp)
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            widgetIds.forEach { widgetId ->
                                AndroidWidgetCard(
                                    widgetHost = widgetHost,
                                    widgetId = widgetId,
                                    onRemove = { removeWidget(widgetId) }
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.height(8.dp))
                        Row(
                            Modifier.fillMaxWidth()
                                .background(Panel, RoundedCornerShape(14.dp))
                                .clickable(onClick = addAndroidWidget)
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("＋", color = Blue, fontSize = 20.sp)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text("Добавить Android-виджет", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                Text("Календарь, погода, часы и другие виджеты из установленных приложений", color = Grey, fontSize = 9.sp)
                            }
                            Text("›", color = Blue, fontSize = 22.sp)
                        }
                    }

                    Spacer(Modifier.height(15.dp))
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

                    Box(
                        Modifier.weight(1f)
                            .fillMaxWidth()
                            .pointerInput(desktopPage, desktopPageCount) {
                                var dragDistance = 0f
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { change, dragAmount ->
                                        dragDistance += dragAmount
                                        change.consume()
                                    },
                                    onDragEnd = {
                                        if (dragDistance < -48f && desktopPage < desktopPageCount - 1) {
                                            desktopPage += 1
                                            preferences.edit().putInt("desktop_page", desktopPage).apply()
                                        } else if (dragDistance > 48f && desktopPage > 0) {
                                            desktopPage -= 1
                                            preferences.edit().putInt("desktop_page", desktopPage).apply()
                                        }
                                        dragDistance = 0f
                                    },
                                    onDragCancel = { dragDistance = 0f }
                                )
                            }
                    ) {
                        if (appsOnDesktopPage.isEmpty()) {
                            Column(
                                Modifier.fillMaxSize(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text("Эта страница свободна", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                                Spacer(Modifier.height(7.dp))
                                Text(
                                    "Добавь сюда приложения через каталог или размести Android-виджет выше.",
                                    color = Grey,
                                    fontSize = 11.sp,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(homeGridColumns),
                                modifier = Modifier.fillMaxSize(),
                                horizontalArrangement = Arrangement.spacedBy(9.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                items(appsOnDesktopPage, key = { it.packageName }) { app ->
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
                    }

                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        repeat(desktopPageCount) { pageIndex ->
                            Text(
                                if (pageIndex == desktopPage) "●" else "○",
                                color = if (pageIndex == desktopPage) Blue else Grey,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable {
                                    desktopPage = pageIndex
                                    preferences.edit().putInt("desktop_page", desktopPage).apply()
                                }.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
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
                },
                onOpenDisplaySettings = {
                    showQuickSettings = false
                    context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
                },
                onOpenSoundSettings = {
                    showQuickSettings = false
                    context.startActivity(Intent(Settings.ACTION_SOUND_SETTINGS))
                }
            )
        }
    }
}

@Composable
private fun AndroidWidgetCard(
    widgetHost: AppWidgetHost,
    widgetId: Int,
    onRemove: () -> Unit
) {
    val context = LocalContext.current
    val appWidgetManager = remember { AppWidgetManager.getInstance(context) }
    val providerInfo = remember(widgetId) {
        appWidgetManager.getAppWidgetInfo(widgetId)
    }

    Column(
        Modifier.fillMaxWidth()
            .background(Panel, RoundedCornerShape(18.dp))
            .padding(8.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 5.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                providerInfo?.loadLabel(context.packageManager)?.toString() ?: "Android-виджет",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.weight(1f)
            )
            Text(
                "УБРАТЬ",
                color = Blue,
                fontSize = 9.sp,
                modifier = Modifier.clickable(onClick = onRemove).padding(5.dp)
            )
        }

        if (providerInfo == null) {
            Text(
                "Виджет больше недоступен. Удали его и добавь другой.",
                color = Grey,
                fontSize = 10.sp,
                modifier = Modifier.padding(8.dp)
            )
        } else {
            AndroidView(
                modifier = Modifier.fillMaxWidth().heightIn(min = 90.dp, max = 220.dp),
                factory = { viewContext ->
                    widgetHost.createView(viewContext, widgetId, providerInfo).apply {
                        setAppWidget(widgetId, providerInfo)
                    }
                },
                update = { view ->
                    if (view.appWidgetId != widgetId) {
                        view.setAppWidget(widgetId, providerInfo)
                    }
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
                if (editMode) Color(0xFF203044) else Color.Transparent,
                RoundedCornerShape(18.dp)
            )
            .clickable(enabled = !editMode, onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AppIcon(
            app,
            Modifier.size(48.dp)
                .background(Color(0xFF1B2635), RoundedCornerShape(16.dp))
                .padding(7.dp)
        )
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
private fun NotificationCenterScreen(
    items: List<VeloraNotification>,
    accessGranted: Boolean,
    onRequestAccess: () -> Unit,
    onOpen: (VeloraNotification) -> Unit,
    onDismiss: (VeloraNotification) -> Unit,
    onClearAll: () -> Unit,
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
                Text("VELORA CONTROL", color = Grey, fontSize = 10.sp, letterSpacing = 1.8.sp)
                Text("Уведомления", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
            }
            if (accessGranted && items.isNotEmpty()) {
                Text(
                    "ОЧИСТИТЬ",
                    color = Blue,
                    fontSize = 9.sp,
                    modifier = Modifier.clickable(onClick = onClearAll).padding(7.dp)
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        if (!accessGranted) {
            Column(
                Modifier.fillMaxWidth()
                    .background(Panel, RoundedCornerShape(22.dp))
                    .padding(18.dp)
            ) {
                Text("Доступ ещё не включён", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Android не разрешает сторонним лаунчерам читать уведомления без отдельного согласия. Включи VELORA в системном разделе доступа к уведомлениям.",
                    color = Grey,
                    fontSize = 11.sp,
                    lineHeight = 17.sp
                )
                Spacer(Modifier.height(15.dp))
                Text(
                    "ОТКРЫТЬ НАСТРОЙКИ ДОСТУПА",
                    modifier = Modifier.fillMaxWidth()
                        .background(Color(0xFF354A7C), RoundedCornerShape(13.dp))
                        .clickable(onClick = onRequestAccess)
                        .padding(14.dp),
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        } else if (items.isEmpty()) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text("♧", color = Blue, fontSize = 42.sp)
                Spacer(Modifier.height(12.dp))
                Text("Пока нет уведомлений", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Новые уведомления появятся здесь, когда приложения их отправят.",
                    color = Grey,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            Text(
                items.size.toString() + " активных уведомлений",
                color = Grey,
                fontSize = 10.sp,
                modifier = Modifier.padding(bottom = 10.dp)
            )
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(9.dp)
            ) {
                items.forEach { item ->
                    Row(
                        Modifier.fillMaxWidth()
                            .background(Panel, RoundedCornerShape(18.dp))
                            .clickable { onOpen(item) }
                            .padding(13.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    item.appName,
                                    color = Blue,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(item.postTime)),
                                    color = Grey,
                                    fontSize = 9.sp
                                )
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(item.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 2)
                            if (item.text.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(item.text, color = Grey, fontSize = 11.sp, lineHeight = 15.sp, maxLines = 4)
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(item.packageName, color = Grey.copy(alpha = 0.72f), fontSize = 8.sp, maxLines = 1)
                        }
                        Text(
                            "×",
                            color = Grey,
                            fontSize = 19.sp,
                            modifier = Modifier.clickable { onDismiss(item) }.padding(start = 10.dp, top = 2.dp)
                        )
                    }
                }
            }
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
    onManage: (InstalledApp) -> Unit,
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
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                if (favoritePackages.contains(app.packageName)) "★" else "☆",
                                color = Blue,
                                fontSize = 17.sp,
                                modifier = Modifier.clickable { onToggleFavorite(app.packageName) }
                            )
                            Text(
                                "ⓘ",
                                color = Grey,
                                fontSize = 15.sp,
                                modifier = Modifier.clickable { onManage(app) }
                            )
                        }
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
        Text("VELORA", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Black, letterSpacing = 4.sp)
        Text("OS", color = Blue, fontSize = 18.sp, fontWeight = FontWeight.Bold, letterSpacing = 8.sp)
        Spacer(Modifier.height(45.dp))
        Text(
            "Сделать VELORA главным экраном?",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(13.dp))
        Text(
            "Выбери VELORA OS вместо стандартной оболочки Android. После подтверждения кнопка «Домой» будет открывать наш главный экран.",
            color = Grey,
            fontSize = 14.sp,
            lineHeight = 21.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(32.dp))
        Text(
            "ВЫБРАТЬ VELORA OS",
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
            "Android сам покажет системное подтверждение. VELORA OS не меняет оболочку без твоего согласия.",
            color = Grey,
            fontSize = 10.sp,
            lineHeight = 15.sp,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun VeloraSettingsScreen(
    isHomeLauncher: Boolean,
    showAppLabels: Boolean,
    onShowLabelsChange: (Boolean) -> Unit,
    showNotesWidget: Boolean,
    onShowNotesChange: (Boolean) -> Unit,
    appearanceTheme: String,
    onAppearanceThemeChange: (String) -> Unit,
    homeGridColumns: Int,
    onHomeGridColumnsChange: (Int) -> Unit,
    appCount: Int,
    onRefreshApps: () -> Unit,
    onSetAsLauncher: () -> Unit,
    onOpenSystemSettings: () -> Unit,
    onPreviewLock: () -> Unit,
    notificationAccess: Boolean,
    onOpenNotificationSettings: () -> Unit,
    widgetCount: Int,
    onAddWidget: () -> Unit,
    onRemoveAllWidgets: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier.fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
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
                Text("VELORA", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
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
        Text("УВЕДОМЛЕНИЯ", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        SettingAction(
            title = if (notificationAccess) "Доступ к уведомлениям включён" else "Разрешить доступ к уведомлениям",
            subtitle = if (notificationAccess) "Изменить разрешение в настройках Android" else "Откроется системное подтверждение Android",
            action = onOpenNotificationSettings
        )
        Spacer(Modifier.height(6.dp))
        Text(
            "Содержимое уведомлений будет показываться только внутри VELORA на этом устройстве. Доступ можно отключить в настройках Android.",
            color = Grey,
            fontSize = 9.sp,
            lineHeight = 13.sp
        )

        Spacer(Modifier.height(17.dp))
        Text("ANDROID-ВИДЖЕТЫ", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        SettingAction(
            title = "Добавить виджет",
            subtitle = "Открыть системный выбор виджетов Android",
            action = onAddWidget
        )
        if (widgetCount > 0) {
            Spacer(Modifier.height(7.dp))
            SettingAction(
                title = "Удалить все виджеты (" + widgetCount + ")",
                subtitle = "Убрать добавленные виджеты с рабочего стола",
                action = onRemoveAllWidgets
            )
        }

        Spacer(Modifier.height(17.dp))
        Text("ТЕМА ОФОРМЛЕНИЯ", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ThemeOption("midnight", "Midnight", appearanceTheme, onAppearanceThemeChange, Modifier.weight(1f))
            ThemeOption("aurora", "Aurora", appearanceTheme, onAppearanceThemeChange, Modifier.weight(1f))
        }
        Spacer(Modifier.height(7.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            ThemeOption("violet", "Violet", appearanceTheme, onAppearanceThemeChange, Modifier.weight(1f))
            ThemeOption("graphite", "Graphite", appearanceTheme, onAppearanceThemeChange, Modifier.weight(1f))
        }

        Spacer(Modifier.height(17.dp))
        Text("КОЛОНКИ РАБОЧЕГО СТОЛА", color = Grey, fontSize = 10.sp, letterSpacing = 1.4.sp)
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (3..5).forEach { count ->
                Text(
                    count.toString(),
                    modifier = Modifier.weight(1f)
                        .background(
                            if (homeGridColumns == count) Blue else Panel,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { onHomeGridColumnsChange(count) }
                        .padding(vertical = 13.dp),
                    color = if (homeGridColumns == count) Ink else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }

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
        Text("БЛОКИРОВКА", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        SettingAction(
            title = "Экран блокировки VELORA",
            subtitle = "Открыть экран блокировки внутри лаунчера",
            action = onPreviewLock
        )
        Spacer(Modifier.height(7.dp))
        Text(
            "За системную блокировку устройства, PIN-код и биометрию отвечает Android.",
            color = Grey,
            fontSize = 9.sp,
            lineHeight = 13.sp
        )

        Spacer(Modifier.height(17.dp))
        Text("О ПРОЕКТЕ", color = Grey, fontSize = 10.sp, letterSpacing = 1.7.sp)
        Spacer(Modifier.height(8.dp))
        Column(
            Modifier.fillMaxWidth()
                .background(Panel, RoundedCornerShape(18.dp))
                .padding(15.dp)
        ) {
            Text("VELORA", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(5.dp))
            Text("Версия 0.6.0 • Android launcher prototype", color = Grey, fontSize = 10.sp)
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
private fun ThemeOption(
    themeId: String,
    title: String,
    selectedTheme: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val selected = selectedTheme == themeId
    Text(
        title,
        modifier = modifier
            .background(
                if (selected) Blue else Panel,
                RoundedCornerShape(13.dp)
            )
            .clickable { onSelect(themeId) }
            .padding(vertical = 13.dp, horizontal = 6.dp),
        color = if (selected) Ink else Color.White,
        fontSize = 11.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        textAlign = TextAlign.Center
    )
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
    var dragDistance by remember { mutableFloatStateOf(0f) }

    Box(
        Modifier.fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1B304B), Color(0xFF101827), Color(0xFF080B12))
                )
            )
    ) {
        Box(
            Modifier.align(Alignment.TopEnd)
                .padding(top = 54.dp, end = 2.dp)
                .size(220.dp)
                .background(
                    Brush.radialGradient(
                        listOf(Blue.copy(alpha = 0.22f), Color.Transparent)
                    ),
                    RoundedCornerShape(120.dp)
                )
        )

        Column(
            Modifier.fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 25.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        Modifier.size(36.dp)
                            .background(
                                Brush.linearGradient(listOf(Blue, Color(0xFF8A72FF))),
                                RoundedCornerShape(12.dp)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("V", color = Ink, fontSize = 21.sp, fontWeight = FontWeight.Black)
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("VELORA", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                    Spacer(Modifier.weight(1f))
                    Text("LOCK SCREEN", color = Grey, fontSize = 9.sp, letterSpacing = 1.2.sp)
                }

                Spacer(Modifier.height(86.dp))
                Text(
                    day.uppercase(Locale("ru")),
                    color = Color(0xFFCFD9E8),
                    fontSize = 11.sp,
                    letterSpacing = 1.8.sp
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    time,
                    color = Color.White,
                    fontSize = 86.sp,
                    fontWeight = FontWeight.ExtraLight,
                    letterSpacing = (-5).sp
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(50.dp))
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("●", color = Blue, fontSize = 8.sp)
                    Spacer(Modifier.width(7.dp))
                    Text("VELORA • HOME", color = Color(0xFFD8E1ED), fontSize = 9.sp, letterSpacing = 1.3.sp)
                }
            }

            Column(
                Modifier.fillMaxWidth()
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(
                            onVerticalDrag = { change, dragAmount ->
                                change.consume()
                                if (dragAmount < 0f) {
                                    dragDistance += -dragAmount
                                    if (dragDistance > 72f) {
                                        dragDistance = 0f
                                        onUnlock()
                                    }
                                }
                            },
                            onDragEnd = { dragDistance = 0f },
                            onDragCancel = { dragDistance = 0f }
                        )
                    }
                    .clickable(onClick = onUnlock)
                    .background(Color.White.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 18.dp, vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("⌃", color = Blue, fontSize = 28.sp, fontWeight = FontWeight.Light)
                Spacer(Modifier.height(4.dp))
                Text("Проведи вверх, чтобы открыть", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(5.dp))
                Text("или коснись этого блока", color = Grey, fontSize = 10.sp)
            }

            Text(
                "Это экран блокировки оболочки. Системную защиту телефона по-прежнему обеспечивает Android.",
                color = Grey,
                fontSize = 9.sp,
                textAlign = TextAlign.Center,
                lineHeight = 14.sp
            )
        }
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
    onOpenSettings: () -> Unit,
    onOpenDisplaySettings: () -> Unit,
    onOpenSoundSettings: () -> Unit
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
                    Text("VELORA Control", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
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
            Spacer(Modifier.height(18.dp))
            Text("БЫСТРЫЙ ДОСТУП", color = Grey, fontSize = 10.sp, letterSpacing = 1.5.sp)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(
                    Modifier.weight(1f)
                        .background(Color(0xFF222D45), RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenDisplaySettings)
                        .padding(12.dp)
                ) {
                    Text("☼", color = Blue, fontSize = 20.sp)
                    Spacer(Modifier.height(5.dp))
                    Text("Экран", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text("Яркость и дисплей", color = Grey, fontSize = 8.sp)
                }
                Column(
                    Modifier.weight(1f)
                        .background(Color(0xFF222D45), RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenSoundSettings)
                        .padding(12.dp)
                ) {
                    Text("♫", color = Blue, fontSize = 20.sp)
                    Spacer(Modifier.height(5.dp))
                    Text("Звук", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text("Громкость и режимы", color = Grey, fontSize = 8.sp)
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "Плитки Wi-Fi, Bluetooth и режимов здесь пока демонстрационные. Реальные параметры изменяются в системных настройках Android.",
                color = Grey,
                fontSize = 9.sp,
                lineHeight = 13.sp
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
