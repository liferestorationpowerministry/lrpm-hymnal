package org.lrpm.hymnal

import android.os.Bundle
import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.speech.tts.TextToSpeech
import java.util.Locale
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.roundToInt
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.layout.ContentScale
import org.lrpm.hymnal.auth.AccountScreen
import org.lrpm.hymnal.auth.LrpmAccountService
import org.lrpm.hymnal.auth.HymnalAnnouncement

private val Navy = Color(0xFF08172C)
private val NavyLight = Color(0xFF142B49)
private val Gold = Color(0xFFD8B56D)
private val GoldLight = Color(0xFFF2DDAA)
private val Ivory = Color(0xFFFFFCF5)
private val Ink = Color(0xFF17243A)
private val Muted = Color(0xFF718096)

class MainActivity : ComponentActivity() {
    private var authCallbackVersion by mutableIntStateOf(0)
    private var passwordRecoveryLink by mutableStateOf(false)

    private fun isPasswordRecoveryIntent(intent: Intent?): Boolean {
        val uri = intent?.data ?: return false
        val fragmentType = Regex("(?:^|&)type=([^&]+)").find(uri.fragment.orEmpty())?.groupValues?.getOrNull(1)
        return uri.getQueryParameter("type") == "recovery" || fragmentType == "recovery"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        passwordRecoveryLink = isPasswordRecoveryIntent(intent)
        runCatching { LrpmAccountService.handleDeepLink(intent) }
        // A cold-start auth return arrives through onCreate rather than onNewIntent.
        if (intent?.data != null) authCallbackVersion = 1
        setContent { LrpmHymnalApp(authCallbackVersion, passwordRecoveryLink) }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        passwordRecoveryLink = isPasswordRecoveryIntent(intent)
        runCatching { LrpmAccountService.handleDeepLink(intent) }
        authCallbackVersion++
    }
}

private enum class Tab(val label: String) {
    HOME("Home"), HYMNS("Hymns"), GIDEON_AI("GIDEON AI"), PROFILE("Profile"), MINISTRY("Ministry")
}

private enum class Screen { MAIN, SCRIPTURE, SETTINGS, HYMN_CREDITS, LISTENING_SETTINGS, HYMNS_LIST, HYMN_DETAIL, PLAYER, INSTRUMENTAL_LISTEN, ACCOUNT }

private data class Hymn(
    val id: String,
    val number: String? = null,
    val lrpmTag: String? = null,
    val title: String,
    val firstLine: String,
    val language: String,
    val category: String,
    val author: String? = null,
    val composer: String? = null,
    val tune: String? = null,
    val meter: String? = null,
    val scriptureReference: String? = null,
    val translator: String? = null,
    val year: String? = null,
    val source: String? = null,
    val lyrics: String = "",
    val history: String? = null,
    val license: String? = null,
    val licenseVersion: String? = null,
    val licenseUrl: String? = null,
    val tags: List<String> = emptyList()
)

// The list intentionally starts empty: no unverified or third-party hymn lyrics are bundled.
@Composable
private fun LrpmHymnalApp(authCallbackVersion: Int, passwordRecoveryLink: Boolean) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lrpm_hymnal_state", android.content.Context.MODE_PRIVATE) }
    var guestId by remember { mutableStateOf(prefs.getString("guest_id", null)) }
    var signedIn by remember { mutableStateOf(LrpmAccountService.isSignedIn()) }
    var memberNumber by remember { mutableStateOf<String?>(null) }
    var accountName by remember { mutableStateOf(LrpmAccountService.currentFullName()) }
    var accountEmail by remember { mutableStateOf(LrpmAccountService.currentEmail()) }
    val scope = rememberCoroutineScope()
    var showSplash by remember { mutableStateOf(System.currentTimeMillis() - prefs.getLong("last_opened_at", 0L) >= 10L * 60L * 1000L) }
    val splashMessages = listOf(
        "The Lord is my strength and my song.",
        "Sing to the Lord a new song.",
        "Let everything that has breath praise the Lord.",
        "His mercies are new every morning.",
        "Worship in spirit and in truth.",
        "The joy of the Lord is your strength."
    )
    val entryNumber = prefs.getInt("splash_entry_count", 0)
    val identityKey = if (signedIn) LrpmAccountService.currentUserId().orEmpty() else guestId ?: "visitor"
    val splashVariant = Math.floorMod(identityKey.hashCode() + entryNumber, 20)
    val seasonalSplash = seasonalSplashContent(java.time.LocalDate.now())
    val splashMessage = seasonalSplash?.second ?: splashMessages[Math.floorMod(identityKey.hashCode() + entryNumber, splashMessages.size)]
    val splashLabel = seasonalSplash?.first ?: "A SEASON OF WORSHIP"
    LaunchedEffect(Unit) {
        prefs.edit().putInt("splash_entry_count", prefs.getInt("splash_entry_count", 0) + 1).putLong("last_opened_at", System.currentTimeMillis()).apply()
        if (signedIn) {
            runCatching { LrpmAccountService.currentMemberNumber()?.let { memberNumber = it.toString() } }
        }
        if (showSplash) {
            delay(8000)
            showSplash = false
        }
    }
    var selectedTab by remember { mutableStateOf(Tab.HOME) }
    var passwordRecoveryMode by remember(passwordRecoveryLink) { mutableStateOf(passwordRecoveryLink) }
    var screen by remember(passwordRecoveryLink) {
        mutableStateOf(
            when {
                passwordRecoveryLink -> Screen.ACCOUNT
                signedIn || guestId != null -> Screen.MAIN
                !prefs.getBoolean("scripture_welcome_seen_v1", false) -> Screen.SCRIPTURE
                else -> Screen.ACCOUNT
            }
        )
    }
    LaunchedEffect(authCallbackVersion) {
        // Recovery links must stay on the password form even after Supabase restores a session.
        if (passwordRecoveryLink) {
            passwordRecoveryMode = true
            screen = Screen.ACCOUNT
            return@LaunchedEffect
        }
        // Give the Supabase SDK a moment to restore its saved session before choosing the entry screen.
        delay(350)
        if (LrpmAccountService.isSignedIn()) {
            signedIn = true
            screen = Screen.MAIN
            guestId = null
            prefs.edit().remove("guest_id").apply()
            accountName = LrpmAccountService.currentFullName()
            accountEmail = LrpmAccountService.currentEmail()
            runCatching {
                LrpmAccountService.currentMemberNumber()?.let { memberNumber = it.toString() }
            }
        }
    }
    var selectedLanguage by remember { mutableStateOf(prefs.getString("app_language", "English") ?: "English") }
    var selectedHymnLanguage by remember { mutableStateOf("English") }
    var pendingLanguage by remember { mutableStateOf("English") }
    var languageDialog by remember { mutableStateOf(false) }
    var selectedHymn by remember { mutableStateOf<Hymn?>(null) }
    var playing by remember { mutableStateOf(false) }
    var hasOpenedPlayer by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val favorites = remember {
        mutableStateListOf<String>().apply {
            addAll(context.getSharedPreferences("lrpm_hymnal_local", android.content.Context.MODE_PRIVATE)
                .getStringSet("favorites", emptySet()).orEmpty())
        }
    }
    LaunchedEffect(favorites.toList()) {
        context.getSharedPreferences("lrpm_hymnal_local", android.content.Context.MODE_PRIVATE)
            .edit().putStringSet("favorites", favorites.toSet()).apply()
    }
    val recentHymnIds = remember {
        mutableStateListOf<String>().apply {
            addAll(prefs.getString("recent_hymn_ids", "").orEmpty().split("|").filter { it.isNotBlank() }.take(20))
        }
    }
    LaunchedEffect(recentHymnIds.toList()) {
        prefs.edit().putString("recent_hymn_ids", recentHymnIds.joinToString("|")).apply()
    }
    val hymns = remember { mutableStateListOf<Hymn>() }
    val announcements = remember { mutableStateListOf<HymnalAnnouncement>() }
    LaunchedEffect(Unit) {
        runCatching { LrpmAccountService.fetchPublishedAnnouncements() }.onSuccess { rows ->
            announcements.clear()
            announcements.addAll(rows)
        }
    }
    LaunchedEffect(Unit) {
        if (hymns.isEmpty()) {
            listOf("en" to "English", "twi" to "Twi", "ewe" to "Ewe", "ga" to "Ga").forEach { (code, language) ->
                runCatching {
                    val root = context.assets.open("hymns/$code.json").bufferedReader().use { org.json.JSONObject(it.readText()) }
                    val rows = root.optJSONArray("hymns") ?: org.json.JSONArray()
                    for (index in 0 until rows.length()) {
                        val item = rows.optJSONObject(index) ?: continue
                        val title = item.optString("title", "").trim()
                        if (title.isBlank()) continue
                        val lyrics = item.optString("lyrics", "")
                        hymns.add(
                            Hymn(
                                id = item.optString("id", "$code-${index + 1}"),
                                number = item.optString("number").takeIf { it.isNotBlank() },
                                lrpmTag = item.optString("lrpmTag").takeIf { it.isNotBlank() },
                                title = title,
                                firstLine = item.optString("firstLine", lyrics.lineSequence().firstOrNull().orEmpty()),
                                language = language,
                                category = item.optString("category", "General"),
                                author = item.optString("author").takeIf { it.isNotBlank() },
                                composer = item.optString("composer").takeIf { it.isNotBlank() },
                                tune = item.optString("tune").takeIf { it.isNotBlank() },
                                meter = item.optString("meter").takeIf { it.isNotBlank() },
                                scriptureReference = item.optString("scriptureReference", item.optString("scripture")).takeIf { it.isNotBlank() },
                                translator = item.optString("translator").takeIf { it.isNotBlank() },
                                year = item.optString("year").takeIf { it.isNotBlank() },
                                source = item.optString("source").takeIf { it.isNotBlank() },
                                lyrics = lyrics,
                                history = item.optString("history").takeIf { it.isNotBlank() },
                                license = item.optString("license").takeIf { it.isNotBlank() },
                                licenseVersion = item.optString("licenseVersion").takeIf { it.isNotBlank() },
                                licenseUrl = item.optString("licenseUrl").takeIf { it.isNotBlank() },
                                tags = (item.optJSONArray("lrpmTags") ?: item.optJSONArray("tags") ?: org.json.JSONArray()).let { tagArray ->
                                    (0 until tagArray.length()).map { tagArray.optString(it) }.filter { it.isNotBlank() }
                                }
                            )
                        )
                    }
                }
            }
        }
    }

    val recentHymns = recentHymnIds.mapNotNull { id -> hymns.firstOrNull { it.id == id } }
    val openHymn: (Hymn) -> Unit = { hymn ->
        recentHymnIds.remove(hymn.id)
        recentHymnIds.add(0, hymn.id)
        while (recentHymnIds.size > 20) recentHymnIds.removeAt(recentHymnIds.lastIndex)
        if (signedIn) scope.launch {
            runCatching { LrpmAccountService.recordHymnalHistory(hymn.language, hymn.number ?: hymn.id) }
        }
        selectedHymn = hymn
        screen = Screen.HYMN_DETAIL
    }
    val toggleFavorite: (String) -> Unit = { hymnId ->
        val hymn = hymns.firstOrNull { it.id == hymnId }
        val wasSaved = favorites.contains(hymnId)
        if (wasSaved) favorites.remove(hymnId) else favorites.add(hymnId)
        if (signedIn && hymn != null) scope.launch {
            runCatching { LrpmAccountService.setHymnalFavorite(hymn.language, hymn.number ?: hymn.id, !wasSaved) }
        }
    }
    LaunchedEffect(signedIn, hymns.size) {
        if (signedIn && hymns.isNotEmpty()) {
            runCatching {
                val remote = LrpmAccountService.fetchHymnalFavorites()
                remote.forEach { (language, number) ->
                    hymns.firstOrNull { it.language == language && (it.number ?: it.id) == number }?.let { hymn ->
                        if (!favorites.contains(hymn.id)) favorites.add(hymn.id)
                    }
                }
                favorites.mapNotNull { id -> hymns.firstOrNull { it.id == id } }.forEach { hymn ->
                    LrpmAccountService.setHymnalFavorite(hymn.language, hymn.number ?: hymn.id, true)
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Navy, onPrimary = Ivory, secondary = Gold, onSecondary = Navy,
            background = Ivory, surface = Ivory, onSurface = Ink
        ),
        typography = Typography(
            displayLarge = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
            headlineLarge = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
            headlineMedium = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
            titleLarge = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold),
            bodyLarge = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.SansSerif),
            bodyMedium = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.SansSerif),
            bodySmall = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.SansSerif),
            labelLarge = androidx.compose.ui.text.TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold)
        )
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().background(Ivory)) {
            if (showSplash) {
                SplashScreen(message = splashMessage, displayName = accountName ?: if (guestId != null) "Guest worshipper" else null, variant = splashVariant, seasonLabel = splashLabel)
            } else when (screen) {
                Screen.SCRIPTURE -> ScriptureWelcomeScreen(
                    onContinue = {
                        prefs.edit().putBoolean("scripture_welcome_seen_v1", true).apply()
                        screen = Screen.ACCOUNT
                    }
                )
                Screen.SETTINGS -> SettingsScreen(
                    selectedLanguage, pendingLanguage,
                    onPending = { pendingLanguage = it },
                    onConfirm = { selectedLanguage = pendingLanguage; prefs.edit().putString("app_language", pendingLanguage).apply(); screen = Screen.MAIN },
                    onHymnCredits = { screen = Screen.HYMN_CREDITS },
                    onBack = { screen = Screen.MAIN }
                )
                Screen.HYMN_CREDITS -> HymnCreditsScreen(onBack = { screen = Screen.SETTINGS })
                Screen.LISTENING_SETTINGS -> ListeningSettingsScreen(onBack = { screen = Screen.MAIN })
                Screen.HYMNS_LIST -> HymnsScreen(
                    language = selectedHymnLanguage, search = search, onSearch = { search = it },
                    category = selectedCategory, onCategory = { selectedCategory = it },
                    hymns = hymns, favorites = favorites,
                    onOpen = openHymn,
                    onToggleFavorite = toggleFavorite,
                    onBack = { screen = Screen.MAIN }
                )
                Screen.HYMN_DETAIL -> selectedHymn?.let { hymn ->
                    val languageHymns = hymns.filter { it.language == hymn.language }
                    val hymnIndex = languageHymns.indexOfFirst { it.id == hymn.id }
                    HymnDetailScreen(hymn, favorites.contains(hymn.id),
                        canPrevious = hymnIndex > 0,
                        canNext = hymnIndex >= 0 && hymnIndex < languageHymns.lastIndex,
                        onFavorite = { toggleFavorite(hymn.id) },
                        onInstrumentalListen = { playing = false; hasOpenedPlayer = false; screen = Screen.INSTRUMENTAL_LISTEN },
                        onPrevious = { if (hymnIndex > 0) selectedHymn = languageHymns[hymnIndex - 1] },
                        onNext = { if (hymnIndex >= 0 && hymnIndex < languageHymns.lastIndex) selectedHymn = languageHymns[hymnIndex + 1] },
                        onBack = { screen = Screen.HYMNS_LIST })
                } ?: run { screen = Screen.HYMNS_LIST }
                Screen.ACCOUNT -> AccountScreen(
                    authCallbackVersion = authCallbackVersion,
                    isPasswordRecovery = passwordRecoveryMode,
                    onPasswordResetCompleted = {
                        passwordRecoveryMode = false
                        if (LrpmAccountService.isSignedIn()) {
                            signedIn = true
                            guestId = null
                            prefs.edit().remove("guest_id").apply()
                            accountName = LrpmAccountService.currentFullName()
                            accountEmail = LrpmAccountService.currentEmail()
                            screen = Screen.MAIN
                            selectedTab = Tab.PROFILE
                            scope.launch { runCatching { LrpmAccountService.currentMemberNumber()?.let { memberNumber = it.toString() } } }
                        } else {
                            screen = Screen.ACCOUNT
                        }
                    },
                    onBack = { if (!passwordRecoveryMode && (signedIn || guestId != null)) screen = Screen.MAIN },
                    onSignedIn = {
                        signedIn = true
                        guestId = null
                        prefs.edit().remove("guest_id").apply()
                        accountName = LrpmAccountService.currentFullName()
                        accountEmail = LrpmAccountService.currentEmail()
                        screen = Screen.MAIN
                        selectedTab = Tab.PROFILE
                        scope.launch { runCatching { LrpmAccountService.currentMemberNumber()?.let { memberNumber = it.toString() } } }
                    },
                    onGuest = {
                        val newGuestId = guestId ?: "GUEST-" + UUID.randomUUID().toString().replace("-", "").take(8).uppercase()
                        guestId = newGuestId
                        prefs.edit().putString("guest_id", newGuestId).apply()
                        screen = Screen.MAIN
                        selectedTab = Tab.PROFILE
                    },
                    onRegistrationSubmitted = {
                        guestId = null
                        prefs.edit().remove("guest_id").apply()
                    }
                )
                Screen.PLAYER -> PlayerScreen(
                    hymn = selectedHymn, playing = playing,
                    onToggle = { playing = !playing },
                    onStop = { playing = false; hasOpenedPlayer = false; screen = Screen.HYMN_DETAIL },
                    onClose = { playing = false; hasOpenedPlayer = false; screen = Screen.HYMN_DETAIL }
                )
                Screen.INSTRUMENTAL_LISTEN -> InstrumentalListenScreen(hymn = selectedHymn, onBack = { screen = Screen.HYMN_DETAIL })
                Screen.MAIN -> MainShell(
                    selectedTab = selectedTab,
                    onTab = { selectedTab = it },
                    onOpenSettings = { pendingLanguage = selectedLanguage; screen = Screen.SETTINGS },
                    onOpenHymns = { selectedCategory = "All"; screen = Screen.HYMNS_LIST },
                    onOpenFavorites = { selectedCategory = "Favorites"; search = ""; screen = Screen.HYMNS_LIST },
                    onSelectHymnLanguage = { selectedHymnLanguage = it; selectedCategory = "All"; search = ""; screen = Screen.HYMNS_LIST },
                    onOpenSignIn = { screen = Screen.ACCOUNT },
                    onOpenListeningSettings = { screen = Screen.LISTENING_SETTINGS },
                    hasPlayer = hasOpenedPlayer,
                    playerTitle = selectedHymn?.title,
                    isPlaying = playing,
                    onPlayer = { screen = Screen.PLAYER },
                    onClearPlayer = { playing = false; hasOpenedPlayer = false },
                    favoritesCount = favorites.size,
                    recentHymns = recentHymns,
                    onOpenRecentHymn = openHymn,
                    featuredHymn = hymns.getOrNull(java.time.LocalDate.now().dayOfYear % (hymns.size.coerceAtLeast(1))),
                    hymnCounts = hymns.groupingBy { it.language }.eachCount(),
                    hymnsTotal = hymns.size,
                    announcements = announcements,
                    hymns = hymns.toList(), onOpenHymn = openHymn,
                    isSignedIn = signedIn,
                    memberId = memberNumber?.let { "LRPM-" + it.padStart(6, '0') },
                    accountName = accountName,
                    accountEmail = accountEmail,
                    guestId = guestId,
                    onLogout = {
                        scope.launch {
                            runCatching { LrpmAccountService.signOut() }
                            signedIn = false
                            accountName = null
                            accountEmail = null
                                    memberNumber = null
                            guestId = null
                            prefs.edit().remove("guest_id").apply()
                            screen = Screen.ACCOUNT
                        }
                    }
                )
            }
            // Global draggable GIDEON shortcut. Coordinates are clamped to the app window;
            // on main tabs its lower boundary is above the bottom navigation at all times.
            val density = androidx.compose.ui.platform.LocalDensity.current
            val bubbleSizePx = with(density) { 58.dp.roundToPx() }
            val edgeMarginPx = with(density) { 12.dp.roundToPx() }
            val bottomClearancePx = with(density) {
                if (screen == Screen.MAIN) 96.dp.roundToPx() else 18.dp.roundToPx()
            }
            val maxBubbleX = (with(density) { maxWidth.roundToPx() } - bubbleSizePx - edgeMarginPx).coerceAtLeast(edgeMarginPx)
            val maxBubbleY = (with(density) { maxHeight.roundToPx() } - bubbleSizePx - bottomClearancePx).coerceAtLeast(edgeMarginPx)
            var bubblePosition by remember { mutableStateOf<IntOffset?>(null) }
            val defaultBubblePosition = IntOffset(maxBubbleX, maxBubbleY)
            if (!showSplash && (signedIn || guestId != null) &&
                !(screen == Screen.MAIN && selectedTab == Tab.GIDEON_AI)
            ) {
                val currentBubblePosition = (bubblePosition ?: defaultBubblePosition).let {
                    IntOffset(
                        it.x.coerceIn(edgeMarginPx, maxBubbleX),
                        it.y.coerceIn(edgeMarginPx, maxBubbleY)
                    )
                }
                FloatingActionButton(
                    onClick = {
                        selectedTab = Tab.GIDEON_AI
                        screen = Screen.MAIN
                    },
                    modifier = Modifier
                        .offset { currentBubblePosition }
                        .size(58.dp)
                        .pointerInput(screen, maxWidth, maxHeight) {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val latest = bubblePosition ?: defaultBubblePosition
                                bubblePosition = IntOffset(
                                    (latest.x + dragAmount.x.roundToInt()).coerceIn(edgeMarginPx, maxBubbleX),
                                    (latest.y + dragAmount.y.roundToInt()).coerceIn(edgeMarginPx, maxBubbleY)
                                )
                            }
                        }
                        .border(1.dp, GoldLight, CircleShape),
                    containerColor = Gold,
                    contentColor = Navy,
                    shape = CircleShape
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = "Drag or open GIDEON AI")
                }
            }
            if (languageDialog) {
                AlertDialog(
                    onDismissRequest = { languageDialog = false },
                    title = { Text("Confirm language change") },
                    text = { Text("Change the app language to $pendingLanguage? This affects the app interface, not hymn-language availability.") },
                    confirmButton = { TextButton(onClick = { selectedLanguage = pendingLanguage; prefs.edit().putString("app_language", pendingLanguage).apply(); languageDialog = false }) { Text("Confirm") } },
                    dismissButton = { TextButton(onClick = { pendingLanguage = selectedLanguage; languageDialog = false }) { Text("Cancel") } }
                )
            }
        }
    }
}


private fun seasonalSplashContent(today: java.time.LocalDate): Pair<String, String>? {
    val month = today.monthValue
    val day = today.dayOfMonth
    if (month == 12 && day in 20..26) {
        return "CHRISTMAS WORSHIP EDITION" to "Merry Christmas! May the joy of Christ fill your heart with songs of praise."
    }
    if ((month == 12 && day >= 27) || (month == 1 && day <= 7)) {
        return "NEW YEAR WORSHIP EDITION" to "Happy New Year in Advance! May God crown the coming year with His goodness."
    }
    val year = today.year
    val a = year % 19
    val b = year / 100
    val c = year % 100
    val d = b / 4
    val e = b % 4
    val f = (b + 8) / 25
    val g = (b - f + 1) / 3
    val h = (19 * a + b - d - g + 15) % 30
    val i = c / 4
    val k = c % 4
    val l = (32 + 2 * e + 2 * i - h - k) % 7
    val m = (a + 11 * h + 22 * l) / 451
    val easterMonth = (h + l - 7 * m + 114) / 31
    val easterDay = ((h + l - 7 * m + 114) % 31) + 1
    val easter = java.time.LocalDate.of(year, easterMonth, easterDay)
    if (!today.isBefore(easter.minusDays(2)) && !today.isAfter(easter.plusDays(1))) {
        return "EASTER WORSHIP EDITION" to "He is risen! Celebrate the risen Christ with songs of hope and praise."
    }
    return null
}

@Composable
private fun ScriptureWelcomeScreen(onContinue: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(Navy, Color(0xFF173657), Color(0xFF071426)))
        ).padding(horizontal = 26.dp, vertical = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Filled.MenuBook, contentDescription = null, tint = GoldLight, modifier = Modifier.size(58.dp))
        Spacer(Modifier.height(22.dp))
        Text("A MOMENT IN THE WORD", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.8.sp)
        Spacer(Modifier.height(18.dp))
        Text(
            "Sing to the LORD a new song; sing to the LORD, all the earth.",
            color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center, lineHeight = 34.sp
        )
        Spacer(Modifier.height(12.dp))
        Text("Psalm 96:1", color = GoldLight, fontSize = 14.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(22.dp))
        Text(
            "May every hymn draw your heart closer to God, strengthen your faith and fill your life with praise.",
            color = Color.White.copy(alpha = .82f), fontSize = 14.sp,
            textAlign = TextAlign.Center, lineHeight = 22.sp
        )
        Spacer(Modifier.height(34.dp))
        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth().height(54.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text("Continue to LRPM HYMNAL", fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(16.dp))
        Text("LIFE RESTORATION POWER MINISTRY", color = GoldLight.copy(alpha = .75f), fontSize = 10.sp, letterSpacing = 1.2.sp)
    }
}

@Composable
private fun SplashScreen(message: String, displayName: String?, variant: Int, seasonLabel: String) {
    val backgrounds = listOf(
        listOf(Navy, Color(0xFF102746), Color(0xFF061326)),
        listOf(Color(0xFF101E38), Color(0xFF314968), Color(0xFF071321)),
        listOf(Color(0xFF171A32), Color(0xFF55452F), Color(0xFF08172C)),
        listOf(Color(0xFF0B2630), Color(0xFF214B50), Color(0xFF071923)),
        listOf(Color(0xFF251A35), Color(0xFF49364F), Color(0xFF0A172B)),
        listOf(Color(0xFF061B2D), Color(0xFF23506A), Color(0xFF071321)),
        listOf(Color(0xFF261C13), Color(0xFF71532C), Color(0xFF101A29)),
        listOf(Color(0xFF102A24), Color(0xFF35634B), Color(0xFF071923)),
        listOf(Color(0xFF20152E), Color(0xFF68466C), Color(0xFF0A172B)),
        listOf(Color(0xFF14243B), Color(0xFF53647C), Color(0xFF08172C)),
        listOf(Color(0xFF2A1B18), Color(0xFF754A3A), Color(0xFF111827)),
        listOf(Color(0xFF092B36), Color(0xFF28717A), Color(0xFF071923)),
        listOf(Color(0xFF1C2038), Color(0xFF4C5274), Color(0xFF091528)),
        listOf(Color(0xFF2B2113), Color(0xFF80643A), Color(0xFF111B2B)),
        listOf(Color(0xFF0D2435), Color(0xFF315C78), Color(0xFF08172C)),
        listOf(Color(0xFF1B2630), Color(0xFF53636B), Color(0xFF0B1724)),
        listOf(Color(0xFF2B1830), Color(0xFF76506D), Color(0xFF101728)),
        listOf(Color(0xFF0D2A25), Color(0xFF39705B), Color(0xFF071923)),
        listOf(Color(0xFF202B43), Color(0xFF66718B), Color(0xFF0B1728)),
        listOf(Color(0xFF302315), Color(0xFF8A6B3E), Color(0xFF101A29))
    )
    Box(
        Modifier.fillMaxSize().background(
            Brush.verticalGradient(backgrounds[Math.floorMod(variant, backgrounds.size)])
        ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Image(
                painter = painterResource(id = org.lrpm.hymnal.R.drawable.lrpm_hymnal_foreground),
                contentDescription = "LRPM HYMNAL emblem",
                modifier = Modifier.size(124.dp).clip(RoundedCornerShape(28.dp))
            )
            Text("LRPM HYMNAL", color = Ivory, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 2.sp)
            Text(seasonLabel, color = GoldLight, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
            displayName?.let { Text("Welcome, $it", color = GoldLight, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
            Text(message, color = Color.White, fontSize = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 28.dp))
            Text("LIFE RESTORATION POWER MINISTRY", color = Color.White.copy(alpha = .7f), fontSize = 10.sp, letterSpacing = 1.4.sp)
        }
        Text(
            "Restoring Lives. Raising Destinies. Releasing Power.",
            color = Color.White.copy(alpha = .65f), fontSize = 10.sp,
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 32.dp)
        )
    }
}

// Kept separate so the main shell owns all navigation and each visible action has a destination.
@Composable
private fun MainShell(
    selectedTab: Tab, onTab: (Tab) -> Unit, onOpenSettings: () -> Unit,
    onOpenHymns: () -> Unit, onOpenFavorites: () -> Unit, onSelectHymnLanguage: (String) -> Unit, onOpenSignIn: () -> Unit, onOpenListeningSettings: () -> Unit,
    hasPlayer: Boolean, playerTitle: String?, isPlaying: Boolean, onPlayer: () -> Unit, onClearPlayer: () -> Unit, favoritesCount: Int,
    recentHymns: List<Hymn>, onOpenRecentHymn: (Hymn) -> Unit, featuredHymn: Hymn?,
    hymnCounts: Map<String, Int>, hymnsTotal: Int, announcements: List<HymnalAnnouncement>,
    hymns: List<Hymn>, onOpenHymn: (Hymn) -> Unit,
    isSignedIn: Boolean, memberId: String?, accountName: String?, accountEmail: String?,
    guestId: String?, onLogout: () -> Unit
) {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    var showAbout by remember { mutableStateOf(false) }
    var showPrivacyRights by remember { mutableStateOf(false) }
    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = selectedTab == Tab.HOME,
        scrimColor = Navy.copy(alpha = .48f),
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Navy,
                drawerContentColor = Ivory
            ) {
                Column(
                    Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color(0xFF193657), Navy)))
                        .padding(horizontal = 18.dp, vertical = 20.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("LRPM HYMNAL", color = GoldLight, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .7.sp)
                            Text("LIFE RESTORATION POWER MINISTRY", color = Ivory.copy(alpha = .72f), fontSize = 9.sp, letterSpacing = 1.sp)
                        }
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = .09f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .65f))
                        ) {
                            IconButton(
                                onClick = {
                                    drawerScope.launch {
                                        runCatching { drawerState.close() }
                                    }
                                },
                                modifier = Modifier.size(42.dp)
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Close menu", tint = GoldLight)
                            }
                        }
                    }
                    Spacer(Modifier.height(17.dp))
                    Surface(
                        shape = RoundedCornerShape(15.dp),
                        color = Color.White.copy(alpha = .06f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .28f))
                    ) {
                        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = Gold, modifier = Modifier.size(21.dp))
                            Spacer(Modifier.width(10.dp))
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("YOUR WORSHIP SPACE", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                                Text("Quick access to your hymnal tools", color = Ivory.copy(alpha = .72f), fontSize = 10.sp)
                            }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    Text("QUICK ACCESS", color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.3.sp)
                }
                @Composable
                fun drawerItem(label: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, action: () -> Unit) {
                    NavigationDrawerItem(
                        icon = { Icon(icon, null, tint = GoldLight) },
                        label = {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(label, color = Ivory, fontWeight = FontWeight.SemiBold)
                                Text(subtitle, color = Ivory.copy(alpha = .62f), fontSize = 10.sp)
                            }
                        },
                        selected = false,
                        onClick = {
                            drawerScope.launch {
                                runCatching { drawerState.close() }
                                runCatching { action() }
                            }
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = NavigationDrawerItemDefaults.colors(
                            unselectedContainerColor = Color.Transparent,
                            selectedContainerColor = NavyLight
                        )
                    )
                }
                drawerItem("Browse hymn collections", "English, Twi, Ewe and Ga repositories", Icons.Filled.LibraryMusic) { onTab(Tab.HYMNS) }
                drawerItem("GIDEON AI", "Ask about hymns, Scripture and worship", Icons.Filled.AutoAwesome) { onTab(Tab.GIDEON_AI) }
                drawerItem("My favourites", "$favoritesCount saved hymns", Icons.Filled.Favorite, onOpenFavorites)
                drawerItem("Recently opened", if (recentHymns.isEmpty()) "Your recent hymns will appear here" else "${recentHymns.size} recently viewed hymns", Icons.Filled.History) {
                    recentHymns.firstOrNull()?.let(onOpenRecentHymn) ?: onTab(Tab.HYMNS)
                }
                drawerItem("My profile", "Guest or registered member details", Icons.Filled.Person) { onTab(Tab.PROFILE) }
                drawerItem("Ministry", "LRPM identity, services and contacts", Icons.Filled.Church) { onTab(Tab.MINISTRY) }
                Divider(color = Gold.copy(alpha = .25f), modifier = Modifier.padding(horizontal = 18.dp, vertical = 7.dp))
                drawerItem("Listening settings", "Choose instruments, tempo and playback preferences", Icons.Filled.Equalizer, onOpenListeningSettings)
                drawerItem("Settings", "Language and app preferences", Icons.Filled.Settings, onOpenSettings)
                drawerItem("Help & support", "Visit the official LRPM website", Icons.Filled.HelpOutline) {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse("https://lrpm.floot.app"))) }
                }
                drawerItem("Share LRPM HYMNAL", "Invite someone to explore the hymnal", Icons.Filled.Share) {
                    val share = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, "Explore LRPM HYMNAL — the hymn and worship companion of LIFE RESTORATION POWER MINISTRY. https://lrpm.floot.app")
                    }
                    runCatching { context.startActivity(Intent.createChooser(share, "Share LRPM HYMNAL")) }
                }
                drawerItem("About LRPM HYMNAL", "App information and credits", Icons.Filled.Info) { showAbout = true }
                drawerItem("Privacy & hymn rights", "Privacy summary and third-party hymn ownership", Icons.Filled.Lock) { showPrivacyRights = true }
                Spacer(Modifier.weight(1f))
                Text(
                    "Restoring Lives. Raising Destinies. Releasing Power.",
                    color = GoldLight.copy(alpha = .72f), fontSize = 10.sp,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 22.dp),
                    textAlign = TextAlign.Center
                )
            }
        }
    ) {
        Scaffold(
            containerColor = Ivory,
            bottomBar = {
                NavigationBar(containerColor = Navy, contentColor = Gold) {
                    Tab.values().forEach { tab ->
                        NavigationBarItem(
                            selected = selectedTab == tab,
                            onClick = { onTab(tab) },
                            icon = {
                                Icon(when (tab) {
                                    Tab.HOME -> Icons.Filled.Home
                                    Tab.HYMNS -> Icons.Filled.LibraryMusic
                                    Tab.GIDEON_AI -> Icons.Filled.AutoAwesome
                                    Tab.PROFILE -> Icons.Filled.Person
                                    Tab.MINISTRY -> Icons.Filled.Church
                                }, contentDescription = tab.label)
                            },
                            label = { Text(tab.label, fontSize = 10.sp) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = GoldLight, selectedTextColor = GoldLight,
                                indicatorColor = NavyLight, unselectedIconColor = Color.LightGray,
                                unselectedTextColor = Color.LightGray
                            )
                        )
                    }
                }
            }
        ) { padding ->
            Column(Modifier.fillMaxSize().padding(padding)) {
                when (selectedTab) {
                    Tab.HOME -> HomeScreen(
                        onOpenHymns, onOpenFavorites, onSelectHymnLanguage, onOpenSettings,
                        { onTab(Tab.GIDEON_AI) }, { onTab(Tab.PROFILE) },
                        { drawerScope.launch { drawerState.open() } },
                        favoritesCount, accountName, guestId, recentHymns, onOpenRecentHymn,
                        featuredHymn, hymnCounts, hymnsTotal, announcements
                    )
                    Tab.HYMNS -> HymnsLanding(onSelectHymnLanguage, hymnCounts)
                    Tab.GIDEON_AI -> GideonAiScreen(hymns = hymns, onOpenHymn = onOpenHymn)
                    Tab.PROFILE -> ProfileScreen(
                        onOpenSettings, onOpenFavorites, favoritesCount, onOpenSignIn, isSignedIn,
                        memberId, accountName, accountEmail, guestId, onLogout
                    )
                    Tab.MINISTRY -> MinistryScreen()
                }
                if (hasPlayer) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable(onClick = onPlayer),
                        color = NavyLight, shadowElevation = 8.dp
                    ) {
                        Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.MusicNote, null, tint = Gold)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(playerTitle ?: "HYMN READ-ALOUD", color = GoldLight, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, maxLines = 1)
                                Text(if (isPlaying) "Reading lyrics aloud" else "Read-aloud paused · Tap to open", color = Color.White, fontSize = 11.sp)
                            }
                            Icon(Icons.Filled.PlayArrow, "Open read-aloud player", tint = Gold)
                            IconButton(onClick = onClearPlayer, modifier = Modifier.size(34.dp)) {
                                Icon(Icons.Filled.Close, "Dismiss mini player", tint = Color.White.copy(alpha = .8f), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
    if (showPrivacyRights) {
        AlertDialog(
            onDismissRequest = { showPrivacyRights = false },
            title = { Text("Privacy & Hymn Rights", color = Navy) },
            text = {
                Column(
                    Modifier.heightIn(max = 360.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    Text("THIRD-PARTY OWNERSHIP", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Hymn words, translations and arrangements remain the work and property of their respective authors and rights holders. LRPM HYMNAL does not claim ownership.", color = Ink, fontSize = 12.sp)
                    Text("SOURCE & CREDIT", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Sources: Project Gutenberg, WorshipCommons and Hymnary.org.", color = Ink, fontSize = 11.sp)
                    Text("ACCOUNT PRIVACY", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("Account information supports sign-in and account features in LRPM HYMNAL. Bundled hymn texts remain available offline.", color = Ink, fontSize = 12.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showPrivacyRights = false }) { Text("Close") } }
        )
    }
    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            title = { Text("About LRPM HYMNAL", color = Navy) },
            text = {
                Column(
                    Modifier.heightIn(max = 440.dp).verticalScroll(androidx.compose.foundation.rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("ABOUT THE APP", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(
                        "LRPM HYMNAL is the hymn and worship companion of LIFE RESTORATION POWER MINISTRY. It is being developed to help worshippers discover and read hymns, explore the four language collections, build a personal worship library and grow through worship and learning.",
                        color = Ink
                    )
                    Text("ABOUT THE DEVELOPER", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text(
                        "GIDEON GALLEY-FIADONU\nIT DEPARTMENT · LIFE RESTORATION POWER MINISTRY",
                        color = Navy, fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Gideon Galley-Fiadonu is a Ghanaian technology enthusiast, web and mobile app developer, and digital creator serving in the IT Department of Life Restoration Power Ministry. He designed and developed LRPM HYMNAL, built the LRPM BIBLE Android app, and designed and developed the LRPM ministry website.",
                        color = Ink
                    )
                    Text("OTHER LRPM DIGITAL WORK", color = Gold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    Text("LRPM BIBLE · Android application\nLRPM Ministry Website · https://lrpm.floot.app", color = Ink)
                    Text("Restoring Lives. Raising Destinies. Releasing Power.", color = Muted, fontSize = 11.sp)
                }
            },
            confirmButton = { TextButton(onClick = { showAbout = false }) { Text("Close") } }
        )
    }
}

@Composable
private fun HomeScreen(
    onHymns: () -> Unit, onFavorites: () -> Unit, onSelectLanguage: (String) -> Unit,
    onSettings: () -> Unit, onGideon: () -> Unit, onProfile: () -> Unit, onMenu: () -> Unit,
    favorites: Int, accountName: String?, guestId: String?,
    recentHymns: List<Hymn>, onOpenRecentHymn: (Hymn) -> Unit, featuredHymn: Hymn?,
    hymnCounts: Map<String, Int>, hymnsTotal: Int, announcements: List<HymnalAnnouncement>
) {
    val context = LocalContext.current
    val greeting = when (java.time.LocalTime.now().hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        else -> "Good evening"
    }
    val dailyReadings = listOf(
        "The LORD is my shepherd; I shall not want. — Psalm 23:1 (KJV)",
        "O sing unto the LORD a new song: sing unto the LORD, all the earth. — Psalm 96:1 (KJV)",
        "I will bless the LORD at all times: his praise shall continually be in my mouth. — Psalm 34:1 (KJV)",
        "Let every thing that hath breath praise the LORD. — Psalm 150:6 (KJV)",
        "The joy of the LORD is your strength. — Nehemiah 8:10 (KJV)",
        "Serve the LORD with gladness: come before his presence with singing. — Psalm 100:2 (KJV)",
        "Great is the LORD, and greatly to be praised. — Psalm 48:1 (KJV)"
    )
    val dailyReading = dailyReadings[Math.floorMod(java.time.LocalDate.now().dayOfYear, dailyReadings.size)]
    LazyColumn(
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onMenu) { Icon(Icons.Filled.Menu, "Open app menu", tint = Navy) }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text("LIFE RESTORATION POWER MINISTRY", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text("LRPM HYMNAL", color = Navy, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
                    Text("$greeting${accountName?.takeIf { it.isNotBlank() }?.let { ", $it" } ?: if (guestId != null) ", Guest worshipper" else ""}", color = Muted, fontSize = 12.sp)
                }
                IconButton(onClick = onHymns) { Icon(Icons.Filled.Search, "Search hymns", tint = Navy) }
                IconButton(onClick = onProfile) { Icon(Icons.Filled.Person, "Your profile", tint = Navy) }
            }
        }
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(
                    Brush.linearGradient(listOf(Color(0xFF071426), Color(0xFF173657), Color(0xFF66512F)))
                ).padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text("WELCOME TO A PLACE OF WORSHIP", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    Text("Sing with faith.\nWorship with joy.", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, lineHeight = 34.sp)
                    Text("A home for the songs of our faith, created to help you worship, learn and grow in the Word of God.", color = Color.White.copy(alpha = .84f), fontSize = 13.sp, lineHeight = 19.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(onClick = onHymns, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)) {
                            Text("Explore hymns", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(5.dp)); Icon(Icons.Filled.ArrowForward, null)
                        }
                        Text("OFFLINE COLLECTION", color = Color.White.copy(alpha = .75f), fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        item {
            Surface(
                Modifier.fillMaxWidth().clickable(onClick = onHymns),
                color = Color.White, shape = RoundedCornerShape(17.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .35f))
            ) {
                Row(Modifier.padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Search, null, tint = Gold)
                    Spacer(Modifier.width(11.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Search the hymn collection", color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                        Text("Find a hymn by title, number or remembered words", color = Muted, fontSize = 10.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                }
            }
        }
        if (featuredHymn != null) item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                SectionHeading("Hymn of the Day", "A hymn selected from the available collection")
                Surface(
                    Modifier.fillMaxWidth().clickable { onOpenRecentHymn(featuredHymn) },
                    color = Color(0xFFF3EBD9), shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .35f))
                ) {
                    Row(Modifier.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(14.dp)).background(Navy), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.MusicNote, null, tint = GoldLight, modifier = Modifier.size(26.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("TODAY'S FEATURED HYMN", color = Color(0xFF9A7437), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                            Text(listOfNotNull(featuredHymn.number?.let { "No. $it" }, featuredHymn.title).joinToString(" · "), color = Navy, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            Text("${featuredHymn.language} · ${featuredHymn.category}", color = Muted, fontSize = 10.sp)
                            Text(featuredHymn.firstLine, color = Ink, fontSize = 11.sp, maxLines = 2)
                        }
                        Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeading("Explore by language", "Four separate hymn collections")
                listOf("English", "Twi", "Ewe", "Ga").chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        pair.forEach { language ->
                            Surface(
                                Modifier.weight(1f).clickable { onSelectLanguage(language) },
                                color = Color.White, shape = RoundedCornerShape(16.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .32f))
                            ) {
                                Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(language, color = Navy, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                        Text("${hymnCounts[language] ?: 0} hymns", color = Muted, fontSize = 10.sp)
                                        Text(if ((hymnCounts[language] ?: 0) > 0) "Available offline" else "Collection in preparation", color = Muted, fontSize = 9.sp)
                                    }
                                    Icon(Icons.Filled.LibraryMusic, null, tint = Gold, modifier = Modifier.size(21.dp))
                                }
                            }
                        }
                    }
                }
                Text("$hymnsTotal verified hymns currently available", color = Muted, fontSize = 10.sp)
            }
        }
        if (recentHymns.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                SectionHeading("Continue worship", "Recently opened hymns")
                recentHymns.take(4).forEach { hymn ->
                    Surface(Modifier.fillMaxWidth().clickable { onOpenRecentHymn(hymn) }, color = Color.White, shape = RoundedCornerShape(14.dp)) {
                        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.History, null, tint = Gold)
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(hymn.title, color = Navy, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                Text("${hymn.language} · ${hymn.firstLine}", color = Muted, fontSize = 10.sp, maxLines = 1)
                            }
                            Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                SectionHeading("Your personal library", "Keep the hymns that matter close")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FeatureTile("Favourites", "$favorites saved", Icons.Filled.Favorite, Modifier.weight(1f), onFavorites)
                    FeatureTile("My worship", "Prayer and worship tools", Icons.Filled.AutoAwesome, Modifier.weight(1f), onGideon)
                }
            }
        }
        item { HomeWorshipTools() }
        item {
            Surface(
                Modifier.fillMaxWidth().clickable(onClick = onGideon),
                color = Navy, shape = RoundedCornerShape(20.dp)
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AutoAwesome, null, tint = GoldLight, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Meet GIDEON AI", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Text("Explore hymns, Scripture and worship with your AI companion.", color = Color.White.copy(alpha = .82f), fontSize = 11.sp)
                    }
                    Icon(Icons.Filled.ArrowForward, null, tint = GoldLight)
                }
            }
        }
        item {
            Surface(color = Color(0xFFF3EBD9), shape = RoundedCornerShape(18.dp)) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("A WORD FOR TODAY", color = Color(0xFF9A7437), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                    Text(dailyReading, color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 19.sp)
                    Text("Pause, reflect and let the Word guide your worship.", color = Muted, fontSize = 10.sp)
                }
            }
        }
        if (announcements.isNotEmpty()) item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                SectionHeading("Ministry announcements", "Updates from LIFE RESTORATION POWER MINISTRY")
                announcements.take(3).forEach { announcement ->
                    Surface(Modifier.fillMaxWidth().clickable {
                        val target = announcement.actionUrl.orEmpty()
                        val uri = android.net.Uri.parse(target)
                        if (uri.scheme == "https" || uri.scheme == "http") {
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        }
                    }, color = Color.White, shape = RoundedCornerShape(14.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .22f))) {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(announcement.title, color = Navy, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            if (announcement.body.isNotBlank()) Text(announcement.body, color = Ink, fontSize = 11.sp, lineHeight = 16.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeWorshipTools() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lrpm_hymnal_worship", android.content.Context.MODE_PRIVATE) }
    val today = java.time.LocalDate.now().toString()
    var savedDate by remember { mutableStateOf(prefs.getString("checklist_date", "") ?: "") }
    var worshipChecks by remember { mutableStateOf(if (savedDate == today) prefs.getString("checklist_items", "") ?: "" else "") }
    var intention by remember { mutableStateOf(prefs.getString("worship_intention", "") ?: "") }
    var focus by remember { mutableStateOf(prefs.getString("worship_focus", "Praise") ?: "Praise") }
    var reflection by remember { mutableStateOf(prefs.getString("worship_reflection", "") ?: "") }
    var streak by remember { mutableIntStateOf(prefs.getInt("worship_streak", 0)) }
    val tasks = listOf("Read or meditate on Scripture", "Sing or reflect on a hymn", "Spend time in prayer", "Encourage someone today")
    val completed = tasks.count { worshipChecks.split("|").contains(it) }
    fun saveChecks(next: String) {
        worshipChecks = next
        savedDate = today
        prefs.edit().putString("checklist_date", today).putString("checklist_items", next).apply()
        if (tasks.all { next.split("|").contains(it) } && prefs.getString("streak_completed_date", "") != today) {
            val previous = prefs.getString("streak_completed_date", "")
            val yesterday = java.time.LocalDate.now().minusDays(1).toString()
            streak = if (previous == yesterday) streak + 1 else 1
            prefs.edit().putInt("worship_streak", streak).putString("streak_completed_date", today).apply()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionHeading("Daily worship journey", "Small, consistent moments with God")
        Surface(color = Navy, shape = RoundedCornerShape(22.dp)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LocalFireDepartment, null, tint = GoldLight, modifier = Modifier.size(25.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("$streak-day worship streak", color = Color.White, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("$completed/${tasks.size}", color = GoldLight, fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(progress = { completed.toFloat() / tasks.size }, modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(10.dp)), color = Gold, trackColor = Color.White.copy(alpha = .2f))
                tasks.forEach { task ->
                    val checked = worshipChecks.split("|").contains(task)
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color.White.copy(alpha = .07f)).clickable {
                        val next = worshipChecks.split("|").filter { it.isNotBlank() }.toMutableSet()
                        if (checked) next.remove(task) else next.add(task)
                        saveChecks(next.joinToString("|"))
                    }.padding(horizontal = 9.dp, vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = checked, onCheckedChange = {
                            val next = worshipChecks.split("|").filter { it.isNotBlank() }.toMutableSet()
                            if (it) next.add(task) else next.remove(task)
                            saveChecks(next.joinToString("|"))
                        }, colors = CheckboxDefaults.colors(checkedColor = Gold, uncheckedColor = Color.White))
                        Text(task, color = Color.White, fontSize = 12.sp)
                    }
                }
                Text("Your checklist resets automatically each new day. Your streak is stored on this device.", color = Color.White.copy(alpha = .65f), fontSize = 10.sp)
            }
        }
        Surface(color = Color(0xFFF4EBD8), shape = RoundedCornerShape(18.dp)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("My worship intention", color = Navy, fontWeight = FontWeight.Bold)
                Text("Choose a focus for today's worship", color = Muted, fontSize = 11.sp)
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(listOf("Praise", "Gratitude", "Faith", "Hope", "Prayer", "Service", "Peace")) { option ->
                        FilterChip(selected = focus == option, onClick = { focus = option; prefs.edit().putString("worship_focus", option).apply() }, label = { Text(option, fontSize = 11.sp) })
                    }
                }
                Text("Personal intention", color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                OutlinedTextField(value = intention, onValueChange = { intention = it; prefs.edit().putString("worship_intention", it).apply() }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("What are you bringing before God today?") }, minLines = 2, maxLines = 3, shape = RoundedCornerShape(13.dp))
                Text("Reflection journal · saved on this device", color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                OutlinedTextField(value = reflection, onValueChange = { reflection = it; prefs.edit().putString("worship_reflection", it).apply() }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Write a thought, prayer or lesson from today…") }, minLines = 3, maxLines = 5, shape = RoundedCornerShape(13.dp))
                Text("Focus: $focus · Private to this device", color = Muted, fontSize = 10.sp)
            }
        }
        WorshipFocusTimer()
        LocalPrayerList()
        LocalWorshipSetLibrary()
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            WorshipMiniCard("Daily focus", "Praise & thanksgiving", Icons.Filled.Celebration, Modifier.weight(1f))
            WorshipMiniCard("Worship reminder", "Make time to sing", Icons.Filled.NotificationsActive, Modifier.weight(1f))
        }
    }
}

@Composable
private fun LocalWorshipSetLibrary() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lrpm_hymnal_hymn_notes", android.content.Context.MODE_PRIVATE) }
    var revision by remember { mutableIntStateOf(0) }
    val sets = remember(revision) {
        runCatching { org.json.JSONObject(prefs.getString("worship_sets", "{}") ?: "{}") }
            .getOrDefault(org.json.JSONObject())
    }
    val namesArray = sets.names()
    val names = if (namesArray == null) emptyList() else
        (0 until namesArray.length()).map { namesArray.optString(it) }.filter { it.isNotBlank() }.sorted()
    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
        SectionHeading("My worship sets", "Build offline collections of hymns for services and personal worship")
        if (names.isEmpty()) {
            Surface(color = Color.White, shape = RoundedCornerShape(15.dp)) {
                Text("No worship sets yet. Open any hymn and choose “Add to a worship set” to create your first collection.", color = Muted, fontSize = 12.sp, modifier = Modifier.fillMaxWidth().padding(14.dp))
            }
        } else {
            names.forEach { name ->
                val count = sets.optJSONArray(name)?.length() ?: 0
                Surface(color = Color.White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .2f))) {
                    Row(Modifier.fillMaxWidth().padding(start = 13.dp, end = 4.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.QueueMusic, null, tint = Gold)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text("$count hymns · saved on this device", color = Muted, fontSize = 10.sp)
                        }
                        IconButton(onClick = {
                            val updated = runCatching { org.json.JSONObject(prefs.getString("worship_sets", "{}") ?: "{}") }.getOrDefault(org.json.JSONObject())
                            updated.remove(name)
                            prefs.edit().putString("worship_sets", updated.toString()).apply()
                            revision++
                        }) { Icon(Icons.Filled.DeleteOutline, "Delete worship set", tint = Muted) }
                    }
                }
            }
        }
        Text("Worship sets store hymn selections offline. Licensed music recordings are managed separately.", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun WorshipFocusTimer() {
    var selectedMinutes by remember { mutableIntStateOf(10) }
    var remaining by remember { mutableIntStateOf(600) }
    var running by remember { mutableStateOf(false) }
    LaunchedEffect(running) {
        while (running && remaining > 0) {
            delay(1000)
            remaining -= 1
            if (remaining <= 0) running = false
        }
    }
    val minutes = remaining / 60
    val seconds = remaining % 60
    Surface(color = Navy, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Timer, null, tint = GoldLight)
                Spacer(Modifier.width(8.dp))
                Text("Quiet-time worship timer", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text(String.format(java.util.Locale.ROOT, "%02d:%02d", minutes, seconds), color = GoldLight, fontSize = 38.sp, fontWeight = FontWeight.Bold, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            if (!running && remaining == 0) Text("Your quiet-time session is complete. Grace and peace.", color = Color.White, fontSize = 12.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                listOf(5, 10, 15, 30).forEach { value ->
                    FilterChip(
                        selected = selectedMinutes == value,
                        onClick = { selectedMinutes = value; remaining = value * 60; running = false },
                        label = { Text("${value}m") },
                        enabled = !running,
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Gold, selectedLabelColor = Navy)
                    )
                    Spacer(Modifier.width(5.dp))
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Button(onClick = { if (remaining <= 0) remaining = selectedMinutes * 60; running = !running }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Navy)) {
                    Icon(if (running) Icons.Filled.Pause else Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(5.dp)); Text(if (running) "Pause" else if (remaining == 0) "Start again" else "Start")
                }
                OutlinedButton(onClick = { running = false; remaining = selectedMinutes * 60 }) {
                    Icon(Icons.Filled.Refresh, "Reset", tint = GoldLight); Text("Reset", color = GoldLight)
                }
            }
            Text("A simple on-screen timer for prayer, reflection or singing. It does not play audio.", color = Color.White.copy(alpha = .7f), fontSize = 10.sp)
        }
    }
}

@Composable
private fun LocalPrayerList() {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lrpm_hymnal_prayers", android.content.Context.MODE_PRIVATE) }
    val prayers = remember {
        mutableStateListOf<String>().apply {
            addAll(prefs.getString("items", "").orEmpty().split("\n").filter { it.isNotBlank() })
        }
    }
    var draft by remember { mutableStateOf("") }
    var expanded by remember { mutableStateOf(false) }
    fun persist() = prefs.edit().putString("items", prayers.joinToString("\n")).apply()
    Surface(color = Color(0xFFF4EBD8), shape = RoundedCornerShape(18.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("My prayer list", color = Navy, fontWeight = FontWeight.Bold)
                    Text("${prayers.size} personal prayer entr${if (prayers.size == 1) "y" else "ies"} · stored on this phone", color = Muted, fontSize = 10.sp)
                }
                TextButton(onClick = { expanded = !expanded }) { Text(if (expanded) "Hide" else "Open", color = Navy) }
            }
            if (expanded) {
                OutlinedTextField(value = draft, onValueChange = { draft = it }, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Add a prayer point…") }, minLines = 2, maxLines = 3)
                Button(onClick = {
                    val clean = draft.trim()
                    if (clean.isNotEmpty()) { prayers.add(clean); persist(); draft = "" }
                }, enabled = draft.isNotBlank(), colors = ButtonDefaults.buttonColors(containerColor = Navy)) {
                    Icon(Icons.Filled.Add, null); Spacer(Modifier.width(5.dp)); Text("Add prayer point")
                }
                if (prayers.isEmpty()) Text("Your prayer points will appear here. They remain private on this device.", color = Muted, fontSize = 11.sp)
                prayers.forEachIndexed { index, prayer ->
                    Row(Modifier.fillMaxWidth().background(Color.White, RoundedCornerShape(12.dp)).padding(start = 11.dp, end = 4.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(prayer, color = Ink, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { prayers.removeAt(index); persist() }) { Icon(Icons.Filled.DeleteOutline, "Delete prayer point", tint = Muted) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WorshipMiniCard(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier = Modifier) {
    Surface(modifier, color = Color.White, shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .25f))) {
        Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, tint = Gold, modifier = Modifier.size(22.dp))
            Text(title, color = Navy, fontWeight = FontWeight.Bold, fontSize = 12.sp)
            Text(subtitle, color = Muted, fontSize = 10.sp)
        }
    }
}
@Composable
private fun HymnsLanding(onBrowse: (String) -> Unit, hymnCounts: Map<String, Int>) {
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Text("Hymns", color = Navy, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Text("Choose a language to explore its own verified collection. The app will never substitute a hymn from another language.", color = Muted)
        listOf("English", "Twi", "Ewe", "Ga").forEach { language ->
            Surface(
                modifier = Modifier.fillMaxWidth().clickable { onBrowse(language) },
                shape = RoundedCornerShape(18.dp), color = Color.White,
                border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .35f))
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LibraryMusic, null, tint = Gold)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(language, color = Navy, fontWeight = FontWeight.SemiBold)
                        Text(if ((hymnCounts[language] ?: 0) > 0) "${hymnCounts[language]} hymns available offline" else "Collection being prepared", color = Muted, fontSize = 10.sp)
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                }
            }
        }
        Surface(color = Color(0xFFF4EBD8), shape = RoundedCornerShape(16.dp)) {
            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Verified, null, tint = Color(0xFF9A7437))
                Spacer(Modifier.width(10.dp))
                Text("Each language stays separate. Hymn wording, author, composer and year are shown only when verified.", color = Ink, fontSize = 12.sp)
            }
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun HymnsScreen(
    language: String, search: String, onSearch: (String) -> Unit,
    category: String, onCategory: (String) -> Unit, hymns: List<Hymn>,
    favorites: List<String>, onOpen: (Hymn) -> Unit, onToggleFavorite: (String) -> Unit, onBack: () -> Unit
) {
    val context = LocalContext.current
    val searchPrefs = remember { context.getSharedPreferences("lrpm_hymnal_search", android.content.Context.MODE_PRIVATE) }
    val recentSearches = remember {
        mutableStateListOf<String>().apply {
            addAll(searchPrefs.getString("recent_queries", "").orEmpty().split("|").filter { it.isNotBlank() }.take(8))
        }
    }
    LaunchedEffect(search) {
        val query = search.trim()
        if (query.length >= 3) {
            delay(900)
            if (query == search.trim()) {
                recentSearches.remove(query)
                recentSearches.add(0, query)
                while (recentSearches.size > 8) recentSearches.removeAt(recentSearches.lastIndex)
                searchPrefs.edit().putString("recent_queries", recentSearches.joinToString("|")).apply()
            }
        }
    }
    var sortMode by remember { mutableStateOf("A–Z") }
    val availableCategories = hymns.filter { category == "Favorites" || it.language == language }.map { it.category }.distinct().sorted()
    val categories = listOf("All", "Favorites") + availableCategories.filter { it != "All" && it != "Favorites" }
    var metadataFilter by remember { mutableStateOf("Any hymn") }
    val normalizedQuery = java.text.Normalizer.normalize(search.trim(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
    fun matchesQuery(value: String?): Boolean {
        val normalizedValue = java.text.Normalizer.normalize(value.orEmpty(), java.text.Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "").lowercase()
        return normalizedQuery.isBlank() || normalizedValue.contains(normalizedQuery)
    }
    val filtered = hymns.filter {
        (category == "Favorites" || it.language == language) && (category == "All" || (category == "Favorites" && favorites.contains(it.id)) || it.category == category) &&
            (matchesQuery(it.title) || matchesQuery(it.firstLine) || matchesQuery(it.number) || matchesQuery(it.author) ||
                matchesQuery(it.composer) || matchesQuery(it.tune) || matchesQuery(it.scriptureReference) ||
                matchesQuery(it.translator) || matchesQuery(it.source) || matchesQuery(it.year) || matchesQuery(it.history) || matchesQuery(it.category) || matchesQuery(it.lrpmTag) || matchesQuery(it.lyrics)) &&
            when (metadataFilter) {
                "Has lyrics" -> it.lyrics.isNotBlank()
                "Has author" -> !it.author.isNullOrBlank()
                "Has composer" -> !it.composer.isNullOrBlank()
                "Has tune" -> !it.tune.isNullOrBlank()
                "Has Scripture" -> !it.scriptureReference.isNullOrBlank()
                "Has history" -> !it.history.isNullOrBlank()
                "Has source" -> !it.source.isNullOrBlank()
                "Has year" -> !it.year.isNullOrBlank()
                "Has number" -> !it.number.isNullOrBlank()
                "Has translator" -> !it.translator.isNullOrBlank()
                else -> true
            }
    }
    val ordered = when (sortMode) {
        "Z–A" -> filtered.sortedByDescending { it.title.lowercase() }
        "Recently added" -> filtered.sortedByDescending { it.id }
        "Hymn number" -> filtered.sortedWith(compareBy({ it.number?.toIntOrNull() ?: Int.MAX_VALUE }, { it.title.lowercase() }))
        "Category" -> filtered.sortedWith(compareBy({ it.category.lowercase() }, { it.title.lowercase() }))
        "Author" -> filtered.sortedWith(compareBy({ it.author.orEmpty().lowercase() }, { it.title.lowercase() }))
        "Year (newest)" -> filtered.sortedByDescending { it.year?.toIntOrNull() ?: 0 }
        "Year (oldest)" -> filtered.sortedBy { it.year?.toIntOrNull() ?: Int.MAX_VALUE }
        "Longest lyrics" -> filtered.sortedByDescending { it.lyrics.length }
        "Shortest lyrics" -> filtered.sortedBy { it.lyrics.length }
        "Most verses" -> filtered.sortedByDescending { it.lyrics.split(Regex("\\n\\s*\\n")).size }
        "Fewest verses" -> filtered.sortedBy { it.lyrics.split(Regex("\\n\\s*\\n")).size }
        "Tune" -> filtered.sortedWith(compareBy({ it.tune.orEmpty().lowercase() }, { it.title.lowercase() }))
        "Source" -> filtered.sortedWith(compareBy({ it.source.orEmpty().lowercase() }, { it.title.lowercase() }))
        "Title length" -> filtered.sortedBy { it.title.length }
        else -> filtered.sortedBy { it.title.lowercase() }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
            Column {
                Text("Hymn collection", color = Navy, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(if (category == "Favorites") "All languages" else language, color = Muted, fontSize = 12.sp)
                Text("Search, organise, save and share your worship library", color = Muted, fontSize = 10.sp)
            }
        }
        OutlinedTextField(
            value = search, onValueChange = onSearch, modifier = Modifier.fillMaxWidth(),
            placeholder = { Text("Search number, title, lyrics, author, tune, Scripture…") },
            leadingIcon = { Icon(Icons.Filled.Search, null) },
            trailingIcon = { if (search.isNotBlank()) IconButton(onClick = { onSearch("") }) { Icon(Icons.Filled.Close, "Clear search") } },
            singleLine = true, shape = RoundedCornerShape(16.dp)
        )
        if (recentSearches.isNotEmpty() && search.isBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Recent searches", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        recentSearches.clear()
                        searchPrefs.edit().remove("recent_queries").apply()
                    }) { Text("Clear", fontSize = 11.sp) }
                }
                androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    items(recentSearches) { query ->
                        AssistChip(onClick = { onSearch(query) }, label = { Text(query, maxLines = 1) })
                    }
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(categories) { item ->
                FilterChip(selected = category == item, onClick = { onCategory(item) }, label = { Text(if (item == "Favorites") "Favorites (${hymns.count { favorites.contains(it.id) }})" else item) })
            }
        }
        Spacer(Modifier.height(8.dp))
        androidx.compose.foundation.lazy.LazyRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            items(listOf("Any hymn", "Has lyrics", "Has author", "Has composer", "Has tune", "Has Scripture", "Has history", "Has source", "Has year", "Has number", "Has translator")) { filter ->
                FilterChip(selected = metadataFilter == filter, onClick = { metadataFilter = filter }, label = { Text(filter, fontSize = 10.sp) })
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { if (ordered.isNotEmpty()) onOpen(ordered.random()) }, enabled = ordered.isNotEmpty()) {
                Icon(Icons.Filled.Shuffle, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("Surprise me")
            }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { onSearch(""); onCategory("All"); metadataFilter = "Any hymn" }) {
                Icon(Icons.Filled.FilterAltOff, null, modifier = Modifier.size(16.dp)); Text("Reset")
            }
        }
        Spacer(Modifier.height(4.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (category == "Favorites") "${filtered.size} saved hymns across all languages" else "${filtered.size} results · ${hymns.count { it.language == language }} in $language", color = Muted, fontSize = 11.sp, modifier = Modifier.weight(1f))
            var sortExpanded by remember { mutableStateOf(false) }
            Box {
                TextButton(onClick = { sortExpanded = true }) { Icon(Icons.Filled.Sort, null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text(sortMode, fontSize = 11.sp) }
                DropdownMenu(expanded = sortExpanded, onDismissRequest = { sortExpanded = false }) {
                    listOf("A–Z", "Z–A", "Recently added", "Hymn number", "Category", "Author", "Year (newest)", "Year (oldest)", "Longest lyrics", "Shortest lyrics", "Most verses", "Fewest verses", "Tune", "Source", "Title length").forEach { option ->
                        DropdownMenuItem(text = { Text(option) }, onClick = { sortMode = option; sortExpanded = false })
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Filled.LibraryMusic, null, tint = Gold, modifier = Modifier.size(48.dp))
                    val emptyTitle = when {
                        search.isNotBlank() -> "No matching hymns"
                        category == "Favorites" -> "No favourite hymns saved yet"
                        else -> "The $language collection is being prepared"
                    }
                    val emptyMessage = when {
                        search.isNotBlank() -> "No hymns match \"$search\". Try another title, lyric, author, translator or source."
                        category == "Favorites" -> "Tap the heart beside any hymn to save it here. Favourites can include every language."
                        else -> "Only ministry-approved texts with a checked source and usage status will appear here."
                    }
                    Text(emptyTitle, color = Navy, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                    Text(emptyMessage, color = Muted, textAlign = TextAlign.Center, fontSize = 13.sp)
                }
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(ordered, key = { it.id }) { hymn ->
                    val shareModifier = Modifier.fillMaxWidth().combinedClickable(
                        onClick = { onOpen(hymn) },
                        onLongClick = {
                            val shareText = buildString {
                                append(hymn.number?.let { "Hymn $it · " }.orEmpty())
                                append(hymn.title).append("\n\n").append(hymn.lyrics)
                                hymn.author?.let { append("\n\nAuthor: ").append(it) }
                                hymn.composer?.let { append("\nComposer: ").append(it) }
                                hymn.year?.let { append("\nYear: ").append(it) }
                                hymn.tune?.let { append("\nTune: ").append(it) }
                                hymn.scriptureReference?.let { append("\nScripture: ").append(it) }
                                append("\n\nLRPM HYMNAL · LIFE RESTORATION POWER MINISTRY")
                            }
                            context.startActivity(
                                Intent.createChooser(
                                    Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareText)
                                    },
                                    "Share hymn"
                                )
                            )
                        }
                    )
                    Surface(
                        modifier = shareModifier,
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.MusicNote, null, tint = Gold)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    listOfNotNull(hymn.number?.let { "$it." }, hymn.title).joinToString(" "),
                                    color = Navy,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(hymn.firstLine, color = Muted, fontSize = 12.sp, maxLines = 1)
                                Text(hymn.category, color = Muted.copy(alpha = .85f), fontSize = 10.sp, maxLines = 1)
                            }
                            IconButton(onClick = { onToggleFavorite(hymn.id) }) {
                                Icon(
                                    if (favorites.contains(hymn.id)) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                    if (favorites.contains(hymn.id)) "Remove from favourites" else "Add to favourites",
                                    tint = if (favorites.contains(hymn.id)) Color(0xFFB34C55) else Muted
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HymnDetailScreen(hymn: Hymn, favorite: Boolean, canPrevious: Boolean, canNext: Boolean, onFavorite: () -> Unit, onInstrumentalListen: () -> Unit, onPrevious: () -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    val context = LocalContext.current
    val notePrefs = remember { context.getSharedPreferences("lrpm_hymnal_hymn_notes", android.content.Context.MODE_PRIVATE) }
    var personalNote by remember(hymn.id) { mutableStateOf(notePrefs.getString(hymn.id, "") ?: "") }
    var lyricFontSize by remember(hymn.id) {
        mutableFloatStateOf(notePrefs.getFloat("lyric_font_size", 16f).coerceIn(14f, 28f))
    }
    var lyricLineSpacing by remember(hymn.id) {
        mutableFloatStateOf(notePrefs.getFloat("lyric_line_spacing", 1.55f).coerceIn(1.2f, 2.2f))
    }
    var keepScreenAwake by remember(hymn.id) {
        mutableStateOf(notePrefs.getBoolean("keep_screen_awake", false))
    }
    val readerView = androidx.compose.ui.platform.LocalView.current
    androidx.compose.runtime.DisposableEffect(readerView, keepScreenAwake) {
        readerView.keepScreenOn = keepScreenAwake
        onDispose { readerView.keepScreenOn = false }
    }
    val verseBookmarks = remember(hymn.id) {
        mutableStateListOf<String>().apply {
            addAll(notePrefs.getStringSet("verse_bookmarks", emptySet()).orEmpty())
        }
    }
    fun toggleVerseBookmark(index: Int) {
        val key = "${hymn.id}::${index}"
        if (verseBookmarks.contains(key)) verseBookmarks.remove(key) else verseBookmarks.add(key)
        notePrefs.edit().putStringSet("verse_bookmarks", verseBookmarks.toSet()).apply()
    }
    var showWorshipSets by remember { mutableStateOf(false) }
    var newSetName by remember { mutableStateOf("") }
    var worshipSetsRevision by remember { mutableIntStateOf(0) }
    fun readWorshipSets(): org.json.JSONObject = runCatching {
        org.json.JSONObject(notePrefs.getString("worship_sets", "{}") ?: "{}")
    }.getOrDefault(org.json.JSONObject())
    fun addHymnToSet(setName: String) {
        val sets = readWorshipSets()
        val entries = sets.optJSONArray(setName) ?: org.json.JSONArray()
        val hymnKey = hymn.id
        if ((0 until entries.length()).none { entries.optString(it) == hymnKey }) entries.put(hymnKey)
        sets.put(setName, entries)
        notePrefs.edit().putString("worship_sets", sets.toString()).apply()
        worshipSetsRevision++
    }
    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(22.dp)) {
        IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
        Spacer(Modifier.height(16.dp))
        Text(hymn.language.uppercase(), color = Gold, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(hymn.title, color = Navy, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(24.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Hymn text", color = Navy, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Surface(color = Color(0xFFF4EBD8), shape = RoundedCornerShape(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)) {
                    TextButton(
                        onClick = { lyricFontSize = (lyricFontSize - 1f).coerceAtLeast(14f); notePrefs.edit().putFloat("lyric_font_size", lyricFontSize).apply() },
                        enabled = lyricFontSize > 14f,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) { Text("A−", color = Navy, fontWeight = FontWeight.Bold) }
                    Text("${lyricFontSize.toInt()}", color = Navy, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    TextButton(
                        onClick = { lyricFontSize = (lyricFontSize + 1f).coerceAtMost(28f); notePrefs.edit().putFloat("lyric_font_size", lyricFontSize).apply() },
                        enabled = lyricFontSize < 28f,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                    ) { Text("A+", color = Navy, fontWeight = FontWeight.Bold) }
                }
            }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Line spacing", color = Muted, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(String.format(java.util.Locale.US, "%.1fx", lyricLineSpacing), color = Muted, fontSize = 11.sp)
        }
        Slider(value = lyricLineSpacing, onValueChange = {
            lyricLineSpacing = it
            notePrefs.edit().putFloat("lyric_line_spacing", it).apply()
        }, valueRange = 1.2f..2.2f, modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Keep screen awake", color = Navy, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                Text("Prevent the display from sleeping while this hymn is open.", color = Muted, fontSize = 11.sp)
            }
            Switch(checked = keepScreenAwake, onCheckedChange = {
                keepScreenAwake = it
                notePrefs.edit().putBoolean("keep_screen_awake", it).apply()
            })
        }
        val verseBlocks = remember(hymn.id, hymn.lyrics) {
            hymn.lyrics.trim().split(Regex("\\n\\s*\\n+")).filter { it.isNotBlank() }
        }
        if (hymn.lyrics.isBlank()) {
            Text("Approved lyrics will appear here when the ministry's source text has been supplied and verified.", color = Muted, modifier = Modifier.padding(top = 8.dp), fontSize = lyricFontSize.sp)
        } else {
            Text("${verseBlocks.size} verse section${if (verseBlocks.size == 1) "" else "s"}", color = Muted, fontSize = 11.sp)
            verseBlocks.forEachIndexed { index, verse ->
                Surface(color = Color.White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .18f))) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Verse ${index + 1}", color = Color(0xFF9A7437), fontWeight = FontWeight.Bold, fontSize = 11.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { toggleVerseBookmark(index) }, modifier = Modifier.size(30.dp)) {
                                Icon(
                                    if (verseBookmarks.contains("${hymn.id}::${index}")) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                    if (verseBookmarks.contains("${hymn.id}::${index}")) "Remove verse bookmark" else "Bookmark verse",
                                    tint = if (verseBookmarks.contains("${hymn.id}::${index}")) Gold else Muted,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                        Text(verse, color = Ink, fontSize = lyricFontSize.sp, lineHeight = (lyricFontSize * lyricLineSpacing).sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
        Divider(color = Gold.copy(alpha = .45f), thickness = 1.dp)
        Spacer(Modifier.height(18.dp))
        Text("Hymn information", color = Navy, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        Text(hymn.category, color = Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
        MetadataLine("Hymn number", hymn.number)
        val lrpmLanguageCode = when (hymn.language) { "English" -> "EN"; "Twi" -> "TW"; "Ewe" -> "EW"; "Ga" -> "GA"; else -> hymn.language.take(2).uppercase() }
        val lrpmTag = hymn.lrpmTag ?: "LRPM-HYMN-$lrpmLanguageCode-${(hymn.number ?: "1").padStart(4, '0')}"
        Surface(color = Color(0xFFF4EBD8), shape = RoundedCornerShape(10.dp), modifier = Modifier.padding(top = 8.dp)) {
            Text(lrpmTag, color = Color(0xFF795B2C), fontSize = 10.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp))
        }
        MetadataLine("Author", hymn.author)
        MetadataLine("Composer", hymn.composer)
        MetadataLine("Tune", hymn.tune)
        MetadataLine("Meter", hymn.meter)
        MetadataLine("Scripture reference", hymn.scriptureReference)
        MetadataLine("Translator", hymn.translator)
        MetadataLine("Year", hymn.year)
        MetadataLine("Source", hymn.source)
        MetadataLine("Licence", listOfNotNull(hymn.license, hymn.licenseVersion).joinToString(" ").takeIf { it.isNotBlank() })
        if (!hymn.licenseUrl.isNullOrBlank()) {
            TextButton(onClick = {
                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(hymn.licenseUrl))) }
            }) { Text("View licence terms", color = Color(0xFF795B2C), fontSize = 12.sp) }
        }
        if (!hymn.history.isNullOrBlank()) {
            Spacer(Modifier.height(14.dp))
            Text("History", color = Navy, fontWeight = FontWeight.SemiBold)
            Text(hymn.history!!, color = Ink, fontSize = 13.sp, modifier = Modifier.padding(top = 6.dp), lineHeight = 20.sp)
        }
        Spacer(Modifier.height(18.dp))
        Text("My private hymn notes", color = Navy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Text("These notes are saved only on this device.", color = Muted, fontSize = 11.sp)
        OutlinedTextField(value = personalNote, onValueChange = {
            personalNote = it
            notePrefs.edit().putString(hymn.id, it).apply()
        }, modifier = Modifier.fillMaxWidth(), minLines = 3, maxLines = 7,
            placeholder = { Text("Write a reflection, teaching note or prayer connected to this hymn…") }, shape = RoundedCornerShape(14.dp))
        if (personalNote.isNotBlank()) TextButton(onClick = { personalNote = ""; notePrefs.edit().remove(hymn.id).apply() }) {
            Icon(Icons.Filled.DeleteOutline, null); Spacer(Modifier.width(5.dp)); Text("Clear my note")
        }
        Spacer(Modifier.height(18.dp))
        OutlinedButton(onClick = { showWorshipSets = true }, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Filled.QueueMusic, null); Spacer(Modifier.width(7.dp)); Text("Add to a worship set")
        }
        if (showWorshipSets) {
            val sets = readWorshipSets()
            val nameArray = sets.names()
            val names = if (nameArray == null) emptyList() else (0 until nameArray.length()).map { nameArray.optString(it) }.filter { it.isNotBlank() }.sorted()
            AlertDialog(
                onDismissRequest = { showWorshipSets = false },
                title = { Text("Add to worship set") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Text("Choose an existing set or create a new one. Sets are saved on this device.", color = Muted, fontSize = 12.sp)
                        OutlinedTextField(value = newSetName, onValueChange = { newSetName = it }, modifier = Modifier.fillMaxWidth(), label = { Text("New worship set name") }, singleLine = true)
                        Button(onClick = {
                            val name = newSetName.trim()
                            if (name.isNotEmpty()) { addHymnToSet(name); newSetName = ""; showWorshipSets = false }
                        }, enabled = newSetName.isNotBlank(), modifier = Modifier.fillMaxWidth()) { Text("Create set and add hymn") }
                        if (names.isNotEmpty()) {
                            Text("Existing sets", color = Navy, fontWeight = FontWeight.SemiBold)
                            names.forEach { name ->
                                val count = sets.optJSONArray(name)?.length() ?: 0
                                TextButton(onClick = { addHymnToSet(name); showWorshipSets = false }, modifier = Modifier.fillMaxWidth()) {
                                    Text("$name · $count hymns", modifier = Modifier.fillMaxWidth())
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { showWorshipSets = false }) { Text("Close") } }
            )
        }
        Spacer(Modifier.height(18.dp))
        Divider(color = Gold.copy(alpha = .35f), thickness = 1.dp)
        Text("Hymn actions", color = Navy, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onPrevious, enabled = canPrevious, modifier = Modifier.weight(1f)) {
                Icon(Icons.Filled.ChevronLeft, null); Spacer(Modifier.width(3.dp)); Text("Previous")
            }
            OutlinedButton(onClick = onNext, enabled = canNext, modifier = Modifier.weight(1f)) {
                Text("Next"); Spacer(Modifier.width(3.dp)); Icon(Icons.Filled.ChevronRight, null)
            }
        }
        OutlinedButton(onClick = onFavorite, modifier = Modifier.fillMaxWidth()) {
            Icon(if (favorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder, null)
            Spacer(Modifier.width(5.dp)); Text(if (favorite) "Favourited" else "Add to favourites")
        }
        OutlinedButton(
            onClick = {
                val shareText = buildString {
                    append("Hymn No. ").append(hymn.number ?: "—").append(" · ").append(hymn.title)
                    append("\n").append(lrpmTag)
                    append("\n\n").append(hymn.lyrics)
                    hymn.author?.let { append("\n\nAuthor: ").append(it) }
                    hymn.composer?.let { append("\nComposer: ").append(it) }
                    hymn.tune?.let { append("\nTune: ").append(it) }
                    hymn.meter?.let { append("\nMeter: ").append(it) }
                    hymn.scriptureReference?.let { append("\nScripture: ").append(it) }
                    hymn.translator?.let { append("\nTranslator: ").append(it) }
                    hymn.year?.let { append("\nYear: ").append(it) }
                    hymn.source?.let { append("\nSource: ").append(it) }
                    append("\n\nLRPM HYMNAL · LIFE RESTORATION POWER MINISTRY")
                }
                val send = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, shareText)
                }
                runCatching { context.startActivity(Intent.createChooser(send, "Share complete hymn")) }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Filled.Share, null); Spacer(Modifier.width(7.dp)); Text("Share complete hymn")
        }
        Button(onClick = onInstrumentalListen, modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Navy)) {
            Icon(Icons.Filled.MusicNote, null); Spacer(Modifier.width(8.dp)); Text("Listen")
        }
    }
}


@Composable
private fun ListeningSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lrpm_hymnal_listening", android.content.Context.MODE_PRIVATE) }
    val instruments = listOf(
        "Piano", "Keyboard", "Church organ", "Pipe organ", "Acoustic guitar", "Electric guitar",
        "Violin", "Viola", "Cello", "Double bass", "Flute", "Piccolo", "Clarinet", "Oboe",
        "Saxophone", "Trumpet", "Trombone", "French horn", "Tuba", "Harp", "Banjo",
        "Mandolin", "Accordion", "Drums", "Percussion", "Strings", "Brass", "Woodwinds",
        "Choir pad", "Synthesizer"
    )
    var instrument by remember { mutableStateOf(prefs.getString("instrument", "Piano") ?: "Piano") }
    var pendingInstrument by remember { mutableStateOf(instrument) }
    var showInstrumentConfirm by remember { mutableStateOf(false) }
    var tempo by remember { mutableFloatStateOf(prefs.getFloat("tempo", 100f).coerceIn(50f, 160f)) }
    var key by remember { mutableStateOf(prefs.getString("key", "Original key") ?: "Original key") }
    var repeatMode by remember { mutableStateOf(prefs.getString("repeat", "Off") ?: "Off") }
    var syncLyrics by remember { mutableStateOf(prefs.getBoolean("sync_lyrics", true)) }
    var backgroundPlayback by remember { mutableStateOf(prefs.getBoolean("background", true)) }
    var wifiOnly by remember { mutableStateOf(prefs.getBoolean("wifi_only", false)) }
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy, NavyLight, Color(0xFF09182B))))
            .verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(15.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White) }
            Column {
                Text("LISTENING SETTINGS", color = GoldLight, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Your default instrumental sound", color = Color.White.copy(alpha = .7f), fontSize = 11.sp)
            }
        }
        Surface(
            color = Color.White.copy(alpha = .07f), shape = RoundedCornerShape(22.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .48f))
        ) {
            Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("DEFAULT INSTRUMENT", color = GoldLight, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text(instrument, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Text("Choose the sound that should be used whenever you press Listen. You can change it here at any time.", color = Color.White.copy(alpha = .72f), fontSize = 12.sp, lineHeight = 18.sp)
                instruments.chunked(3).forEach { group ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        group.forEach { name ->
                            FilterChip(
                                selected = instrument == name,
                                onClick = { if (name != instrument) { pendingInstrument = name; showInstrumentConfirm = true } },
                                label = { Text(name, fontSize = 10.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = Gold, selectedLabelColor = Navy,
                                    labelColor = Color.White
                                )
                            )
                        }
                    }
                }
            }
        }
        Surface(
            color = Color.White.copy(alpha = .07f), shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .35f))
        ) {
            Column(Modifier.fillMaxWidth().padding(17.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                Text("TEMPO", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Text("${tempo.roundToInt()} BPM", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Slider(value = tempo, onValueChange = { tempo = it; prefs.edit().putFloat("tempo", it).apply() }, valueRange = 50f..160f,
                    colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold, inactiveTrackColor = Color.White.copy(alpha = .2f)))
                Text("Slower worship  ·  Moderate  ·  Lively praise", color = Color.White.copy(alpha = .65f), fontSize = 10.sp)
                Text("MUSICAL KEY", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                var keyExpanded by remember { mutableStateOf(false) }
                Box {
                    OutlinedButton(onClick = { keyExpanded = true }) { Text(key, color = Color.White); Icon(Icons.Filled.ExpandMore, null, tint = GoldLight) }
                    DropdownMenu(expanded = keyExpanded, onDismissRequest = { keyExpanded = false }) {
                        listOf("Original key", "C", "C♯ / D♭", "D", "D♯ / E♭", "E", "F", "F♯ / G♭", "G", "G♯ / A♭", "A", "A♯ / B♭", "B").forEach { value ->
                            DropdownMenuItem(text = { Text(value) }, onClick = { key = value; prefs.edit().putString("key", value).apply(); keyExpanded = false })
                        }
                    }
                }
                Text("REPEAT", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("Off", "Whole hymn", "Current verse").forEach { value ->
                        FilterChip(selected = repeatMode == value, onClick = { repeatMode = value; prefs.edit().putString("repeat", value).apply() }, label = { Text(value, fontSize = 10.sp) })
                    }
                }
            }
        }
        Surface(color = Color.White.copy(alpha = .07f), shape = RoundedCornerShape(20.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .3f))) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("PLAYBACK BEHAVIOUR", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                SettingSwitch("Synchronise hymn highlighting", "Highlight the line or verse being played.", syncLyrics) {
                    syncLyrics = it; prefs.edit().putBoolean("sync_lyrics", it).apply()
                }
                SettingSwitch("Continue in background", "Keep instrumental playback active when you leave the hymn.", backgroundPlayback) {
                    backgroundPlayback = it; prefs.edit().putBoolean("background", it).apply()
                }
                SettingSwitch("Wi-Fi only for audio downloads", "Prevent audio downloads from using mobile data.", wifiOnly) {
                    wifiOnly = it; prefs.edit().putBoolean("wifi_only", it).apply()
                }
            }
        }
        Text("These are your saved defaults. A hymn's Listen button will use them; changing an instrument requires confirmation.", color = Color.White.copy(alpha = .68f), fontSize = 11.sp, lineHeight = 17.sp)
    }
    if (showInstrumentConfirm) {
        AlertDialog(
            onDismissRequest = { showInstrumentConfirm = false; pendingInstrument = instrument },
            title = { Text("Change listening instrument?") },
            text = { Text("Are you sure you want to change the default instrument to $pendingInstrument? This will be used by future hymn playback.") },
            confirmButton = { TextButton(onClick = {
                instrument = pendingInstrument
                prefs.edit().putString("instrument", instrument).apply()
                showInstrumentConfirm = false
            }) { Text("Yes, change it") } },
            dismissButton = { TextButton(onClick = { pendingInstrument = instrument; showInstrumentConfirm = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SettingSwitch(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text(description, color = Color.White.copy(alpha = .65f), fontSize = 10.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun MetadataLine(label: String, value: String?) {
    if (!value.isNullOrBlank()) Row(Modifier.padding(top = 6.dp)) {
        Text("$label: ", color = Muted, fontSize = 13.sp); Text(value, color = Ink, fontSize = 13.sp)
    }
}

@Composable
private fun InstrumentalListenScreen(hymn: Hymn?, onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lrpm_hymnal_listening", android.content.Context.MODE_PRIVATE) }
    val instrument = prefs.getString("instrument", "Piano") ?: "Piano"
    val tempo = prefs.getFloat("tempo", 100f).roundToInt()
    val key = prefs.getString("key", "Original key") ?: "Original key"
    val repeatMode = prefs.getString("repeat", "Off") ?: "Off"
    val syncLyrics = prefs.getBoolean("sync_lyrics", true)
    Column(
        Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy, NavyLight, Color(0xFF071426))))
            .padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Return to hymn", tint = Color.White) }
            Text("HYMN INSTRUMENTAL PLAYER", color = GoldLight, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
        }
        Spacer(Modifier.weight(1f))
        Box(
            Modifier.size(174.dp).clip(RoundedCornerShape(36.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF365579), Color(0xFF8B7045), Color(0xFF182B43))))
                .border(1.dp, Gold.copy(alpha = .7f), RoundedCornerShape(36.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.MusicNote, null, tint = GoldLight, modifier = Modifier.size(76.dp))
        }
        Spacer(Modifier.height(26.dp))
        Text(hymn?.number?.let { "HYMN $it" } ?: "SELECTED HYMN", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.5.sp)
        Text(hymn?.title ?: "No hymn selected", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(hymn?.language ?: "", color = GoldLight, fontSize = 12.sp)
        Spacer(Modifier.height(22.dp))
        Surface(
            Modifier.fillMaxWidth(), color = Color.White.copy(alpha = .07f),
            shape = RoundedCornerShape(20.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .42f))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("YOUR LISTENING PRESET", color = GoldLight, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("$instrument  ·  $tempo BPM  ·  $key", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text("Repeat: $repeatMode", color = Color.White.copy(alpha = .72f), fontSize = 11.sp)
                Text(if (syncLyrics) "Synchronized hymn highlighting: On" else "Synchronized hymn highlighting: Off", color = Color.White.copy(alpha = .72f), fontSize = 11.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Surface(
            Modifier.fillMaxWidth(), color = Color(0xFF392D1B),
            shape = RoundedCornerShape(16.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .55f))
        ) {
            Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("INSTRUMENTAL AUDIO IS NOT CONNECTED YET", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                Text("This player will use a verified instrumental arrangement matched to this exact hymn. No unrelated recording or spoken Read Aloud audio will be substituted.", color = Color.White, fontSize = 12.sp, lineHeight = 18.sp)
            }
        }
        Spacer(Modifier.height(18.dp))
        Slider(value = 0f, onValueChange = {}, enabled = false, colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0:00", color = Color.White.copy(alpha = .65f), fontSize = 10.sp)
            Text("—:—", color = Color.White.copy(alpha = .65f), fontSize = 10.sp)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(30.dp)) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.Close, "Close player", tint = Color.White, modifier = Modifier.size(27.dp)) }
            FilledIconButton(
                onClick = {}, enabled = false, modifier = Modifier.size(68.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Gold, disabledContainerColor = Gold.copy(alpha = .4f))
            ) { Icon(Icons.Filled.PlayArrow, "Play unavailable until audio is connected", tint = Navy, modifier = Modifier.size(36.dp)) }
            IconButton(onClick = onBack) { Icon(Icons.Filled.StopCircle, "Stop and return", tint = Color.White, modifier = Modifier.size(29.dp)) }
        }
        Spacer(Modifier.weight(1f))
        Text("Change instruments, tempo and playback preferences from Home → menu → Listening settings.", color = Color.White.copy(alpha = .68f), fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun PlayerScreen(hymn: Hymn?, playing: Boolean, onToggle: () -> Unit, onStop: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    var speechReady by remember { mutableStateOf(false) }
    var speechRate by remember { mutableFloatStateOf(1f) }
    var sleepMinutes by remember { mutableIntStateOf(15) }
    var sleepRemaining by remember { mutableIntStateOf(0) }
    var sleepTimerRunning by remember { mutableStateOf(false) }
    LaunchedEffect(sleepTimerRunning) {
        while (sleepTimerRunning && sleepRemaining > 0) {
            delay(1000)
            sleepRemaining -= 1
            if (sleepRemaining <= 0) {
                sleepTimerRunning = false
                onStop()
            }
        }
    }
    val speechEngine = remember {
        TextToSpeech(context) { status -> speechReady = status == TextToSpeech.SUCCESS }
    }
    DisposableEffect(speechEngine) { onDispose { speechEngine.stop(); speechEngine.shutdown() } }
    LaunchedEffect(playing, hymn?.id, speechReady, speechRate) {
        if (playing && speechReady && !hymn?.lyrics.isNullOrBlank()) {
            val locale = when (hymn?.language) {
                "Twi" -> Locale("tw")
                "Ewe" -> Locale("ee")
                "Ga" -> Locale("gaa")
                else -> Locale.US
            }
            val languageSupport = speechEngine.isLanguageAvailable(locale)
            if (languageSupport < TextToSpeech.LANG_AVAILABLE) {
                speechEngine.stop()
                android.widget.Toast.makeText(context, "Your phone does not currently have a read-aloud voice for ${hymn?.language}. You can install a compatible voice in Android text-to-speech settings.", android.widget.Toast.LENGTH_LONG).show()
            } else {
                speechEngine.language = locale
                speechEngine.setSpeechRate(speechRate)
                speechEngine.speak(hymn?.lyrics.orEmpty(), TextToSpeech.QUEUE_FLUSH, null, "lrpm-hymn-${hymn?.id}")
            }
        } else speechEngine.stop()
    }
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Navy, NavyLight))).padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close player", tint = Color.White) }
            Spacer(Modifier.weight(1f))
            Text("LRPM HYMNAL · READ ALOUD", color = GoldLight, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.weight(1f))
            IconButton(onClick = onStop) { Icon(Icons.Filled.Stop, "Stop", tint = Color.White) }
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(220.dp).clip(RoundedCornerShape(36.dp)).background(
            Brush.linearGradient(listOf(Color(0xFF365579), Color(0xFF8B7045), Color(0xFF182B43)))
        ), contentAlignment = Alignment.Center) {
            Icon(Icons.Filled.MusicNote, null, tint = GoldLight, modifier = Modifier.size(90.dp))
        }
        Spacer(Modifier.height(30.dp))
        Text(hymn?.title ?: "No hymn selected", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(hymn?.language ?: "Select a hymn to begin", color = GoldLight)
        Spacer(Modifier.height(38.dp))
        Text("Reading speed · ${String.format(Locale.US, "%.1f", speechRate)}×", color = GoldLight, fontSize = 12.sp)
        Slider(value = speechRate, onValueChange = { speechRate = it }, valueRange = .65f..1.5f, modifier = Modifier.fillMaxWidth(), colors = SliderDefaults.colors(thumbColor = Gold, activeTrackColor = Gold))
        Text("Sleep timer", color = GoldLight, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            listOf(5, 10, 15, 30).forEach { value ->
                FilterChip(
                    selected = sleepMinutes == value,
                    onClick = { sleepMinutes = value; sleepRemaining = value * 60; sleepTimerRunning = false },
                    enabled = !sleepTimerRunning,
                    label = { Text("${value}m", fontSize = 10.sp) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Gold, selectedLabelColor = Navy)
                )
            }
            TextButton(onClick = {
                if (sleepTimerRunning) sleepTimerRunning = false
                else { if (sleepRemaining <= 0) sleepRemaining = sleepMinutes * 60; sleepTimerRunning = true }
            }) { Text(if (sleepTimerRunning) "Pause" else "Start", color = GoldLight) }
            TextButton(onClick = { sleepTimerRunning = false; sleepRemaining = 0 }) { Text("Clear", color = GoldLight) }
        }
        if (sleepRemaining > 0) Text(
            "Stops read-aloud in ${String.format(Locale.US, "%02d:%02d", sleepRemaining / 60, sleepRemaining % 60)}",
            color = Color.White.copy(alpha = .7f), fontSize = 10.sp
        )
        Text(if (hymn?.lyrics.isNullOrBlank()) "No approved lyrics are available to read aloud yet." else if (!speechReady) "Preparing your device's speech engine…" else if (playing) "Reading hymn lyrics aloud" else "Speech paused", color = Color.White.copy(alpha = .75f), textAlign = TextAlign.Center, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(34.dp)) {
            IconButton(onClick = onStop) { Icon(Icons.Filled.StopCircle, "Stop", tint = Color.White, modifier = Modifier.size(34.dp)) }
            FilledIconButton(onClick = onToggle, modifier = Modifier.size(72.dp), colors = IconButtonDefaults.filledIconButtonColors(containerColor = Gold, contentColor = Navy)) {
                Icon(if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow, if (playing) "Pause" else "Play", modifier = Modifier.size(38.dp))
            }
            IconButton(onClick = onClose) { Icon(Icons.Filled.Close, "Close", tint = Color.White, modifier = Modifier.size(30.dp)) }
        }
        Spacer(Modifier.weight(1f))
        Text("Read-aloud uses your phone's installed speech engine. Music recordings will be added separately when licensed recordings are available.", color = Color.White.copy(alpha = .7f), textAlign = TextAlign.Center, fontSize = 11.sp)
    }
}

private data class GideonChatMessage(val role: String, val text: String)
private data class GideonArchivedChat(val id: String, val title: String, val messages: List<GideonChatMessage>)

private fun readGideonMessages(raw: String?): List<GideonChatMessage> = runCatching {
    val array = org.json.JSONArray(raw ?: "[]")
    (0 until array.length()).mapNotNull { i ->
        val item = array.optJSONObject(i) ?: return@mapNotNull null
        val text = item.optString("text")
        if (text.isBlank()) null else GideonChatMessage(item.optString("role", "assistant"), text)
    }
}.getOrDefault(emptyList())

private fun writeGideonMessages(messages: List<GideonChatMessage>): String =
    org.json.JSONArray().apply {
        messages.forEach { put(org.json.JSONObject().put("role", it.role).put("text", it.text)) }
    }.toString()

private fun readGideonArchive(raw: String?): List<GideonArchivedChat> = runCatching {
    val array = org.json.JSONArray(raw ?: "[]")
    (0 until array.length()).mapNotNull { i ->
        val item = array.optJSONObject(i) ?: return@mapNotNull null
        val messages = readGideonMessages(item.optJSONArray("messages")?.toString())
        if (messages.isEmpty()) null else GideonArchivedChat(
            item.optString("id", i.toString()),
            item.optString("title", "Worship conversation"),
            messages
        )
    }
}.getOrDefault(emptyList())

private fun writeGideonArchive(chats: List<GideonArchivedChat>): String =
    org.json.JSONArray().apply {
        chats.forEach { chat ->
            put(org.json.JSONObject().put("id", chat.id).put("title", chat.title)
                .put("messages", org.json.JSONArray(writeGideonMessages(chat.messages))))
        }
    }.toString()

@Composable
private fun GideonAvatar() {
    val transition = rememberInfiniteTransition(label = "gideon_presence")
    val pulse by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500), repeatMode = RepeatMode.Reverse),
        label = "gideon_pulse"
    )
    Box(Modifier.size(58.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size((48f + pulse * 8f).dp).clip(CircleShape)
                .background(Brush.radialGradient(listOf(GoldLight.copy(alpha = .45f), Gold.copy(alpha = .08f), Color.Transparent)))
        )
        Box(
            Modifier.size(39.dp).clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF294B70), Navy, Color(0xFF6B542F))))
                .border(1.dp, Gold.copy(alpha = .8f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.AutoAwesome, contentDescription = "GIDEON AI", tint = GoldLight,
                modifier = Modifier.size((20f + pulse * 4f).dp).rotate(pulse * 18f))
        }
    }
}

private fun findGideonHymnMatches(question: String, hymns: List<Hymn>): List<Hymn> {
    val ignored = setOf("find", "show", "give", "read", "open", "hymn", "hymns", "lyrics", "please", "tell", "about", "what", "the", "for", "me", "you", "of")
    val words = question.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").split(Regex("\\s+")).filter { it.length >= 2 && it !in ignored }.toSet()
    if (words.isEmpty()) return emptyList()
    return hymns.mapNotNull { hymn ->
        val titleWords = hymn.title.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").split(Regex("\\s+")).filter { it.isNotBlank() }.toSet()
        val tagWords = hymn.tags.joinToString(" ").lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").split(Regex("\\s+")).filter { it.isNotBlank() }.toSet()
        val firstLineWords = hymn.firstLine.lowercase().replace(Regex("[^\\p{L}\\p{N} ]"), " ").split(Regex("\\s+")).filter { it.isNotBlank() }.toSet()
        val score = words.count { it in titleWords } * 4 + words.count { it in tagWords } * 2 + words.count { it in firstLineWords }
        if (score == 0) null else hymn to score
    }.sortedByDescending { it.second }.take(3).map { it.first }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GideonAiScreen(hymns: List<Hymn>, onOpenHymn: (Hymn) -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("lrpm_hymnal_gideon", android.content.Context.MODE_PRIVATE) }
    val messages = remember {
        mutableStateListOf<GideonChatMessage>().apply {
            addAll(readGideonMessages(prefs.getString("active_messages", "[]")))
        }
    }
    var archive by remember { mutableStateOf(readGideonArchive(prefs.getString("chat_archive", "[]"))) }
    var sessionTitle by remember { mutableStateOf(prefs.getString("active_title", "New conversation") ?: "New conversation") }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var historyOpen by remember { mutableStateOf(false) }
    var editingIndex by remember { mutableStateOf<Int?>(null) }
    var editDraft by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<Map<Int, Int>>(emptyMap()) }
    val scope = rememberCoroutineScope()
    var speechReady by remember { mutableStateOf(false) }
    val speechEngine = remember {
        TextToSpeech(context) { status -> speechReady = status == TextToSpeech.SUCCESS }
    }
    DisposableEffect(speechEngine) { onDispose { speechEngine.stop(); speechEngine.shutdown() } }

    LaunchedEffect(messages.toList()) {
        prefs.edit().putString("active_messages", writeGideonMessages(messages.toList()))
            .putString("active_title", sessionTitle).apply()
    }
    fun archiveCurrent() {
        if (messages.isNotEmpty()) {
            val title = messages.firstOrNull { it.role == "user" }?.text?.take(54) ?: sessionTitle
            archive = listOf(GideonArchivedChat(java.util.UUID.randomUUID().toString(), title, messages.toList())) + archive
            prefs.edit().putString("chat_archive", writeGideonArchive(archive)).apply()
        }
    }
    fun startNewChat() {
        archiveCurrent()
        messages.clear()
        feedback = emptyMap()
        sessionTitle = "New conversation"
        prefs.edit().putString("active_messages", "[]").putString("active_title", sessionTitle).apply()
    }
    fun requestAnswer(question: String, userIndex: Int) {
        if (busy || question.isBlank()) return
        while (messages.size > userIndex + 1) messages.removeAt(messages.lastIndex)
        scope.launch {
            busy = true
            try {
                val matches = findGideonHymnMatches(question, hymns)
                val catalogue = hymns.joinToString("\n") { h -> h.title + " — " + h.language + ", " + h.category + (h.number?.let { ", No. " + it } ?: "") + (h.author?.let { ", by " + it } ?: "") + (if (h.tags.isNotEmpty()) ", tags: " + h.tags.joinToString(", ") else "") }
                val details = matches.joinToString("\n\n") { h -> "LOCAL MATCH: " + h.title + " (ID " + h.id + ")\nLanguage: " + h.language + "\nNumber: " + (h.number ?: "not assigned") + "\nAuthor: " + (h.author ?: "not recorded") + "\nComposer: " + (h.composer ?: "not recorded") + "\nYear: " + (h.year ?: "not recorded") + "\nScripture: " + (h.scriptureReference ?: "not recorded") + "\nLyrics:\n" + h.lyrics.take(3000) }
                val facts = "LRPM HYMNAL is the native hymnal app of LIFE RESTORATION POWER MINISTRY, Okominibre, off Tebu Road, Kasoa, Ghana. Website: https://lrpm.floot.app. Author and IT developer: Gideon Galley-Fiadonu. GIDEON AI is named after Gideon in Judges 6–7. It is a hymn and worship study companion.\n\nOFFLINE HYMNS ON THIS DEVICE:\n" + catalogue + "\n\n" + details
                val answer = GideonAiService.ask(question, facts)
                val actions = matches.joinToString("") { "\n\n[LRPM_OPEN_HYMN:" + it.id + "]" }
                messages.add(GideonChatMessage("assistant", answer + actions))
            } catch (_: Exception) {
                messages.add(GideonChatMessage("assistant", "I’m unable to respond right now. Please check your connection and try again."))
            } finally {
                busy = false
            }
        }
    }
    fun sendMessage() {
        val question = input.trim()
        if (question.isBlank() || busy) return
        if (messages.isEmpty()) sessionTitle = question.take(54)
        messages.add(GideonChatMessage("user", question))
        input = ""
        requestAnswer(question, messages.lastIndex)
    }
    fun copyMessage(text: String) {
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("GIDEON AI response", text))
        android.widget.Toast.makeText(context, "Copied", android.widget.Toast.LENGTH_SHORT).show()
    }
    fun readAloud(text: String) {
        if (!speechReady) {
            android.widget.Toast.makeText(context, "Preparing your phone's speech engine. Try again shortly.", android.widget.Toast.LENGTH_SHORT).show()
            return
        }
        speechEngine.language = Locale.getDefault()
        speechEngine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "gideon-reply-${System.currentTimeMillis()}")
    }

    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            GideonAvatar()
            Column(Modifier.weight(1f)) {
                Text("GIDEON AI", color = Navy, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                Text("Your LRPM hymn and worship study companion", color = Muted, fontSize = 11.sp)
            }
            TextButton(onClick = { historyOpen = true }) {
                Icon(Icons.Filled.History, null); Spacer(Modifier.width(4.dp)); Text("History")
            }
            IconButton(onClick = { if (!busy) startNewChat() }, enabled = !busy) {
                Icon(Icons.Filled.Add, "New conversation", tint = Navy)
            }
        }
        Surface(color = Color(0xFFF4EBD8), shape = RoundedCornerShape(14.dp)) {
            Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, null, tint = Color(0xFF9A7437))
                Spacer(Modifier.width(8.dp))
                Text(sessionTitle, color = Navy, fontSize = 11.sp, maxLines = 1, modifier = Modifier.weight(1f))
                Text("Your private chat", color = Muted, fontSize = 9.sp)
            }
        }
        if (messages.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                GideonAvatar()
                Text("Peace be with you.", color = Navy, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Ask Gideon about a hymn, its meaning, Scripture, worship or devotional preparation.", color = Muted, textAlign = TextAlign.Center, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp))
                listOf("Explain the meaning of a hymn", "Find Scriptures about thanksgiving", "Help me prepare a worship service").forEach { suggestion ->
                    OutlinedButton(onClick = { input = suggestion }, modifier = Modifier.fillMaxWidth()) { Text(suggestion, fontSize = 11.sp) }
                }
            }
        } else {
            LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(11.dp), contentPadding = PaddingValues(vertical = 6.dp)) {
                items(messages.size) { index ->
                    val message = messages[index]
                    if (message.role == "user") {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            Surface(
                                color = Navy, shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.widthIn(max = 330.dp).combinedClickable(
                                    onClick = {},
                                    onLongClick = { if (!busy) { editingIndex = index; editDraft = message.text } }
                                )
                            ) {
                                Column(Modifier.padding(13.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Text(message.text, color = Color.White, fontSize = 13.sp, lineHeight = 20.sp)
                                    Text("Long-press to edit", color = GoldLight.copy(alpha = .75f), fontSize = 9.sp)
                                }
                            }
                        }
                    } else {
                        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                                GideonAvatar()
                                Text("GIDEON", color = Color(0xFF9A7437), fontWeight = FontWeight.Bold, fontSize = 10.sp, letterSpacing = 1.sp)
                            }
                            Surface(
                                color = Color.White, shape = RoundedCornerShape(18.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .34f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(15.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    message.text.substringBefore("[LRPM_OPEN_HYMN:").trim().lines().forEach { line ->
                                        when {
                                            line.startsWith("#") -> Text(line.trimStart('#', ' '), color = Navy, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                            line.startsWith("- ") || line.startsWith("• ") -> Text("•  " + line.drop(2), color = Ink, fontSize = 13.sp, lineHeight = 20.sp)
                                            line.matches(Regex("^\\d+[.)]\\s+.*")) -> Text(line, color = Ink, fontSize = 13.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium)
                                            line.isBlank() -> Spacer(Modifier.height(2.dp))
                                            else -> Text(line, color = Ink, fontSize = 13.sp, lineHeight = 21.sp)
                                        }
                                    }
                                }
                            }
                            Regex("\\[LRPM_OPEN_HYMN:([^\\]]+)\\]").findAll(message.text).mapNotNull { match ->
                                hymns.firstOrNull { it.id == match.groupValues[1] }
                            }.distinctBy { it.id }.forEach { linkedHymn ->
                                val pulse = rememberInfiniteTransition(label = "hymn-link-glow")
                                    .animateFloat(0.45f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "hymn-link-alpha")
                                Surface(
                                    modifier = Modifier.fillMaxWidth().clickable { onOpenHymn(linkedHymn) },
                                    color = Navy, shape = RoundedCornerShape(18.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.5.dp, Gold.copy(alpha = pulse.value)),
                                    shadowElevation = 10.dp
                                ) {
                                    Row(Modifier.padding(horizontal = 15.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.MenuBook, null, tint = GoldLight)
                                        Spacer(Modifier.width(9.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text("READ THIS HYMN", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.sp)
                                            Text(linkedHymn.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                        Icon(Icons.Filled.ArrowForward, "Open hymn", tint = GoldLight)
                                    }
                                }
                            }
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { feedback = feedback + (index to 1) }) {
                                    Icon(Icons.Filled.ThumbUp, "Like response", tint = if (feedback[index] == 1) Gold else Muted, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = { feedback = feedback + (index to -1) }) {
                                    Icon(Icons.Filled.ThumbDown, "Dislike response", tint = if (feedback[index] == -1) Gold else Muted, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = {
                                    val lastUser = messages.subList(0, index).indexOfLast { it.role == "user" }
                                    if (lastUser >= 0) requestAnswer(messages[lastUser].text, lastUser)
                                }, enabled = !busy) {
                                    Icon(Icons.Filled.Refresh, "Retry response", tint = Muted, modifier = Modifier.size(19.dp))
                                }
                                IconButton(onClick = { copyMessage(message.text) }) {
                                    Icon(Icons.Filled.ContentCopy, "Copy response", tint = Muted, modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { readAloud(message.text) }) {
                                    Icon(Icons.Filled.VolumeUp, "Read response aloud", tint = Muted, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
                if (busy) item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        GideonAvatar()
                        Text("Gideon is preparing a response…", color = Muted, fontSize = 11.sp)
                    }
                }
            }
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = input, onValueChange = { input = it }, modifier = Modifier.weight(1f),
                placeholder = { Text("Ask Gideon…") }, minLines = 1, maxLines = 4,
                shape = RoundedCornerShape(18.dp), enabled = !busy
            )
            FilledIconButton(onClick = { sendMessage() }, enabled = input.isNotBlank() && !busy,
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = Navy, contentColor = GoldLight)) {
                Icon(Icons.Filled.Send, "Send question")
            }
        }
        if (editingIndex != null) {
            AlertDialog(
                onDismissRequest = { editingIndex = null },
                title = { Text("Edit your message", color = Navy) },
                text = {
                    OutlinedTextField(value = editDraft, onValueChange = { editDraft = it },
                        modifier = Modifier.fillMaxWidth(), minLines = 2, maxLines = 6)
                },
                confirmButton = {
                    TextButton(onClick = {
                        val index = editingIndex
                        val revised = editDraft.trim()
                        if (index != null && revised.isNotBlank() && !busy) {
                            messages[index] = GideonChatMessage("user", revised)
                            requestAnswer(revised, index)
                        }
                        editingIndex = null
                    }) { Text("Save & resend") }
                },
                dismissButton = { TextButton(onClick = { editingIndex = null }) { Text("Cancel") } }
            )
        }
        if (historyOpen) {
            AlertDialog(
                onDismissRequest = { historyOpen = false },
                title = { Text("Previous conversations") },
                text = {
                    if (archive.isEmpty()) Text("Your previous conversations will appear here when you start a new chat.", color = Muted)
                    else LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.heightIn(max = 360.dp)) {
                        items(archive) { chat ->
                            TextButton(onClick = {
                                if (messages.isNotEmpty()) archiveCurrent()
                                messages.clear()
                                messages.addAll(chat.messages)
                                sessionTitle = chat.title
                                archive = archive.filterNot { it.id == chat.id }
                                prefs.edit().putString("chat_archive", writeGideonArchive(archive)).apply()
                                historyOpen = false
                            }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.fillMaxWidth()) {
                                    Text(chat.title, color = Navy, maxLines = 1)
                                    Text("${chat.messages.size} messages", color = Muted, fontSize = 10.sp)
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { historyOpen = false }) { Text("Close") } }
            )
        }
    }
}

@Composable
private fun ProfileScreen(
    onSettings: () -> Unit, onFavorites: () -> Unit, favoritesCount: Int, onAccount: () -> Unit,
    isSignedIn: Boolean, memberId: String?, accountName: String?, accountEmail: String?,
    guestId: String?, onLogout: () -> Unit
) {
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Your profile", color = Navy, fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Surface(color = Navy, shape = RoundedCornerShape(24.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .55f))) {
            Row(Modifier.fillMaxWidth().padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(54.dp).clip(CircleShape).background(Gold), contentAlignment = Alignment.Center) {
                    Icon(Icons.Filled.Person, null, tint = Navy, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(accountName ?: if (isSignedIn) "LRPM member" else "Guest worshipper", color = Color.White, fontWeight = FontWeight.Bold)
                    Text(if (isSignedIn) (memberId ?: "Member ID loading…") else (guestId ?: "Guest profile"), color = GoldLight, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    if (isSignedIn && !accountEmail.isNullOrBlank()) Text(accountEmail, color = Color.White.copy(alpha = .75f), fontSize = 11.sp)
                    Text(if (isSignedIn) "Permanent LRPM account" else "Temporary guest identity · saved on this phone", color = Color.White.copy(alpha = .78f), fontSize = 11.sp)
                }
            }
        }
        if (isSignedIn) {
            ProfileAction("Sign out", "Return to the account registration screen", Icons.Filled.Logout, onLogout)
        } else {
            ProfileAction("Create permanent account", "Keep your profile with a permanent LRPM ID", Icons.Filled.AccountCircle, onAccount)
        }
        ProfileAction("My favourites", "$favoritesCount hymns saved on this device", Icons.Filled.Favorite, onFavorites)
        ProfileAction("Settings", "Language and app preferences", Icons.Filled.Settings, onSettings)
        Surface(color = Color(0xFFF5F0E5), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .28f))) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ACCOUNT & PRIVACY", color = Color(0xFF9A7437), fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                Text(if (isSignedIn) "Your permanent member ID identifies your LRPM HYMNAL account. Your email is shown above; no phone number is displayed here." else "Your temporary guest ID is stored on this phone. When you create or sign in to a permanent account, the guest identity is cleared.", color = Navy, fontSize = 12.sp, lineHeight = 17.sp)
            }
        }
        Text("Your bundled hymn collection remains available offline.", color = Muted, fontSize = 12.sp)
        Text("GIDEON GALLEY-FIADONU · IT DEPARTMENT", color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun SettingsScreen(current: String, pending: String, onPending: (String) -> Unit, onConfirm: () -> Unit, onHymnCredits: () -> Unit, onBack: () -> Unit) {
    var confirmLanguageChange by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
            Text("Settings", color = Navy, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        }
        Text("App language", color = Navy, fontWeight = FontWeight.Bold)
        Text("The interface language can only be changed here. Selecting a language does not apply it until you review and confirm the change.", color = Muted, fontSize = 13.sp)
        listOf("English", "Twi", "Ewe", "Ga").forEach { language ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).clickable { onPending(language) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(language, Modifier.weight(1f), color = Navy)
                RadioButton(selected = pending == language, onClick = { onPending(language) })
            }
        }
        Text("Current interface language: $current", color = Muted, fontSize = 12.sp)
        Button(onClick = { confirmLanguageChange = true }, enabled = pending != current, modifier = Modifier.fillMaxWidth()) { Text("Review language change") }
        Text("Hymn collection language is selected separately while browsing hymns.", color = Muted, fontSize = 12.sp)
        OutlinedButton(onClick = onHymnCredits, modifier = Modifier.fillMaxWidth()) { Text("Hymn Credits & Rights") }
    }
    if (confirmLanguageChange) {
        AlertDialog(
            onDismissRequest = { confirmLanguageChange = false },
            title = { Text("Change app language?") },
            text = { Text("Change the LRPM HYMNAL interface language from $current to $pending? You can change it again later in Settings.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmLanguageChange = false
                    onConfirm()
                }) { Text("Confirm change") }
            },
            dismissButton = {
                TextButton(onClick = { confirmLanguageChange = false }) { Text("Keep current language") }
            }
        )
    }
}


@Composable
private fun HymnCreditsScreen(onBack: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState()).padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, "Back") }
            Text("Hymn Credits & Rights", color = Navy, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        }
        Text(
            "Hymns remain their creators’ work; LRPM claims no ownership. Available writer, translator and licence credits are retained.",
            color = Navy, fontSize = 14.sp, lineHeight = 21.sp
        )
        Text("Sources include Project Gutenberg and ChurchApps WorshipCommonsContent.", color = Muted, fontSize = 11.sp)
    }
}

@Composable
private fun MinistryScreen() {
    val context = LocalContext.current
    val ministrySite = "https://lrpm.floot.app"
    val ministrySitePrevious = "https://life-restoration-power-ministry-int.netlify.app"
    val phone = "+233551656753"
    val whatsapp = "https://wa.me/233551656753"
    val facebook = "https://www.facebook.com/share/1EZrGpAJ3S/"
    val instagram = "https://www.instagram.com/Life_Restoration_PM/"
    val tiktok = "https://www.tiktok.com/@liferestorationpo"
    val map = "https://maps.app.goo.gl/h15Y71bJjVgDuumx9"
    val momoNumber = "0546888663"
    val momoRecipient = "Mama Mary Sosoo"
    fun openLink(url: String) {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(url))) }
    }
    fun copyText(label: String, value: String) {
        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, value))
        android.widget.Toast.makeText(context, "$label copied", android.widget.Toast.LENGTH_SHORT).show()
    }
    fun shareMinistry() {
        val details = "LIFE RESTORATION POWER MINISTRY\nRestoring Lives. Raising Destinies. Releasing Power.\nFounder & Prophetess in Charge: Prophetess Mama Rosalina Agbekpornu\nOkominibre, Off Tebu Road, Kasoa, Ghana\nServices: Wed 7–9 PM, Thu 9 AM–1 PM, Fri 7–9 PM, Sun 9 AM–12:30 PM\nPhone/WhatsApp: 055 165 6753\nWebsite: $ministrySite\nPrevious ministry website: $ministrySitePrevious\nFacebook: $facebook\nInstagram: $instagram\nTikTok: $tiktok\nMTN MoMo: $momoNumber\nAccount name: $momoRecipient"
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, details) }
        context.startActivity(Intent.createChooser(send, "Share LRPM"))
    }
    fun shareServiceSchedule() {
        val schedule = "LRPM SERVICE SCHEDULE\nWednesday: 7:00 PM – 9:00 PM\nThursday: 9:00 AM – 1:00 PM\nFriday: 7:00 PM – 9:00 PM\nSunday: 9:00 AM – 12:30 PM\n\nLIFE RESTORATION POWER MINISTRY\nOkominibre, Off Tebu Road, Kasoa, Ghana"
        val send = Intent(Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(Intent.EXTRA_TEXT, schedule) }
        context.startActivity(Intent.createChooser(send, "Share service schedule"))
    }
    LazyColumn(contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text("LIFE RESTORATION POWER MINISTRY", color = Muted, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                Text("Our Ministry", color = Navy, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold)
                Text("Restoring Lives. Raising Destinies. Releasing Power.", color = Muted, fontSize = 12.sp)
            }
        }
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF061326), Color(0xFF102C4A), Color(0xFF6D542E))))
                    .border(1.dp, Gold.copy(alpha = .88f), RoundedCornerShape(26.dp))
                    .padding(20.dp)
            ) {
                // Subtle faceted glass geometry gives the ministry banner its crystalline finish.
                androidx.compose.foundation.Canvas(Modifier.matchParentSize()) {
                    val w = size.width
                    val h = size.height
                    val facetOne = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * .62f, 0f); lineTo(w, 0f); lineTo(w, h * .62f); close()
                    }
                    val facetTwo = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * .78f, h * .38f); lineTo(w, h * .62f); lineTo(w, h); lineTo(w * .48f, h); close()
                    }
                    drawPath(facetOne, Color.White.copy(alpha = .055f))
                    drawPath(facetTwo, Gold.copy(alpha = .075f))
                    drawLine(Color.White.copy(alpha = .12f), androidx.compose.ui.geometry.Offset(w * .62f, 0f), androidx.compose.ui.geometry.Offset(w, h * .62f), 1.dp.toPx())
                    drawLine(Gold.copy(alpha = .18f), androidx.compose.ui.geometry.Offset(w * .48f, h), androidx.compose.ui.geometry.Offset(w, h * .62f), 1.dp.toPx())
                }
                Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Text("A MINISTRY OF RESTORATION & PURPOSE", color = GoldLight, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
                    Text("Restoring lives.\nRaising destinies.\nReleasing power.", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 31.sp)
                    Text("Established 28 November 2019", color = GoldLight, fontSize = 11.sp)
                    Text("A Christ-centred family of faith, prayer, worship and the Word of God.", color = Color.White.copy(alpha = .82f), fontSize = 12.sp, lineHeight = 18.sp)
                    OutlinedButton(onClick = { shareMinistry() }, colors = ButtonDefaults.outlinedButtonColors(contentColor = GoldLight)) {
                        Icon(Icons.Filled.Share, null); Spacer(Modifier.width(7.dp)); Text("Share our ministry")
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("OUR FOUNDER & PROPHETESS IN CHARGE", color = Color(0xFF9A7437), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Surface(
                    Modifier.fillMaxWidth(), color = Color(0xFF0A1B31), shape = RoundedCornerShape(24.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .72f)), shadowElevation = 9.dp
                ) {
                    Column {
                        Image(
                            painter = painterResource(id = R.drawable.prophetess_mama_rosalina),
                            contentDescription = "Prophetess Mama Rosalina Agbekpornu, Founder and Prophetess in Charge of LRPM",
                            modifier = Modifier.fillMaxWidth().height(285.dp).clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)),
                            contentScale = ContentScale.Crop
                        )
                        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Text("FOUNDER & PROPHETESS IN CHARGE", color = GoldLight, fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Text("Prophetess Mama Rosalina Agbekpornu", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("LIFE RESTORATION POWER MINISTRY", color = GoldLight.copy(alpha = .9f), fontSize = 10.sp)
                            Text("Since establishing LRPM in November 2019, Prophetess Mama Rosalina Agbekpornu has served as its Founder and Prophetess in Charge. The ministry describes her leadership as rooted in faith in God, prayer and the teaching of Scripture, with a deep concern for seeing people restored and growing spiritually. This calling is reflected in LRPM's vision: Restoring Lives. Raising Destinies. Releasing Power.", color = Color.White.copy(alpha = .82f), fontSize = 12.sp, lineHeight = 18.sp)
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("WORSHIP WITH US", color = Color(0xFF9A7437), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("You are warmly invited to join our services.", color = Muted, fontSize = 11.sp)
                val services = listOf("Wednesday" to "7:00 PM – 9:00 PM", "Thursday" to "9:00 AM – 1:00 PM", "Friday" to "7:00 PM – 9:00 PM", "Sunday" to "9:00 AM – 12:30 PM")
                services.forEach { (day, time) ->
                    Surface(color = Color.White, shape = RoundedCornerShape(15.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .25f))) {
                        Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, null, tint = Gold)
                            Spacer(Modifier.width(11.dp))
                            Text(day, Modifier.weight(1f), color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            Text(time, color = Muted, fontSize = 11.sp)
                        }
                    }
                }
                OutlinedButton(onClick = { shareServiceSchedule() }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.Share, null); Spacer(Modifier.width(7.dp)); Text("Share weekly service schedule")
                }
            }
        }
        item {
            Surface(color = Color(0xFFF3EBD9), shape = RoundedCornerShape(19.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .35f))) {
                Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("VISIT LIFE RESTORATION POWER MINISTRY", color = Color(0xFF8D6B36), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = .8.sp)
                    Text("Okominibre, Off Tebu Road, Kasoa, Ghana", color = Navy, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    Text("Kasoa · Ghana", color = Muted, fontSize = 11.sp)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Place, tint = Gold, contentDescription = "Ministry location")
                        Text("Use the map pin for turn-by-turn directions to the ministry.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                    }
                    OutlinedButton(onClick = { openLink(map) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Directions, null); Spacer(Modifier.width(7.dp)); Text("Open ministry location in Maps")
                    }
                    OutlinedButton(onClick = { openLink("tel:$phone") }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Call, null); Spacer(Modifier.width(7.dp)); Text("Call 055 165 6753")
                    }
                    OutlinedButton(onClick = { openLink(whatsapp) }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Chat, null); Spacer(Modifier.width(7.dp)); Text("Chat on WhatsApp")
                    }
                    OutlinedButton(onClick = { shareMinistry() }, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.Share, null); Spacer(Modifier.width(7.dp)); Text("Share ministry contact card")
                    }
                    Surface(color = Color.White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .3f))) {
                        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Current ministry website", color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text("Open the current LRPM website", color = Muted, fontSize = 10.sp)
                            }
                            IconButton(onClick = { openLink(ministrySite) }) { Icon(Icons.Filled.OpenInNew, "Open current ministry website", tint = Gold) }
                            IconButton(onClick = { copyText("Website link", ministrySite) }) { Icon(Icons.Filled.ContentCopy, "Copy current ministry website link", tint = Muted) }
                        }
                    }
                    Surface(color = Color.White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .3f))) {
                        Row(Modifier.fillMaxWidth().padding(start = 14.dp, end = 6.dp, top = 5.dp, bottom = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("Previous ministry website", color = Navy, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                Text("Open the earlier LRPM website", color = Muted, fontSize = 10.sp)
                            }
                            IconButton(onClick = { openLink(ministrySitePrevious) }) { Icon(Icons.Filled.OpenInNew, "Open previous ministry website", tint = Gold) }
                            IconButton(onClick = { copyText("Previous website link", ministrySitePrevious) }) { Icon(Icons.Filled.ContentCopy, "Copy previous ministry website link", tint = Muted) }
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("CONNECT WITH THE MINISTRY", color = Color(0xFF9A7437), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Text("Follow our official social channels.", color = Muted, fontSize = 11.sp)
                listOf(
                    Triple("Facebook", facebook, Icons.Filled.Public),
                    Triple("Instagram", instagram, Icons.Filled.CameraAlt),
                    Triple("TikTok", tiktok, Icons.Filled.PlayCircle)
                ).forEach { (label, url, icon) ->
                    Surface(Modifier.fillMaxWidth().clickable { openLink(url) }, color = Color.White, shape = RoundedCornerShape(14.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .25f))) {
                        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(icon, null, tint = Gold)
                            Spacer(Modifier.width(11.dp))
                            Text(label, Modifier.weight(1f), color = Navy, fontWeight = FontWeight.SemiBold)
                            IconButton(onClick = { copyText("$label link", url) }, modifier = Modifier.size(38.dp)) {
                                Icon(Icons.Filled.ContentCopy, "Copy $label link", tint = Muted, modifier = Modifier.size(17.dp))
                            }
                            Icon(Icons.Filled.OpenInNew, null, tint = Muted)
                        }
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("PRAYER & CONNECTION", color = Color(0xFF9A7437), fontSize = 9.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                Surface(
                    Modifier.fillMaxWidth(),
                    color = Color.White,
                    shape = RoundedCornerShape(20.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .42f)),
                    shadowElevation = 3.dp
                ) {
                    Column(Modifier.padding(17.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("You are welcome here.", color = Navy, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("Connect with the ministry, ask for prayer, or invite someone to worship with you.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
                        OutlinedButton(
                            onClick = {
                                val message = android.net.Uri.encode("Hello LRPM. I would like to share a prayer request.")
                                openLink("https://wa.me/233551656753?text=$message")
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.Chat, null); Spacer(Modifier.width(7.dp)); Text("Send a prayer request")
                        }
                        OutlinedButton(onClick = { shareMinistry() }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.PersonAdd, null); Spacer(Modifier.width(7.dp)); Text("Invite someone to LRPM")
                        }
                        Text("For your safety, share only information you are comfortable sending through WhatsApp.", color = Muted, fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(Brush.linearGradient(listOf(Color(0xFF071426), Color(0xFF173657), Color(0xFF6D542E)))).border(1.dp, Gold.copy(alpha = .72f), RoundedCornerShape(22.dp)).padding(18.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Text("SUPPORT THE WORK OF THE MINISTRY", color = GoldLight, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("MTN Mobile Money", color = Color.White.copy(alpha = .82f), fontSize = 11.sp)
                    Text("054 688 8663", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text("Account name: $momoRecipient", color = GoldLight, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
        item {
            Text("GIDEON GALLEY-FIADONU · IT Department", color = Muted, fontSize = 10.sp, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SectionHeading(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, color = Navy, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text(subtitle, color = Muted, fontSize = 12.sp)
    }
}

@Composable
private fun FeatureTile(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(modifier.clickable(onClick = onClick), color = Color.White, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = .3f))) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(icon, null, tint = Gold, modifier = Modifier.size(26.dp))
            Text(title, color = Navy, fontWeight = FontWeight.Bold)
            Text(subtitle, color = Muted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun ProfileAction(title: String, subtitle: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Surface(Modifier.fillMaxWidth().clickable(onClick = onClick), color = Color.White, shape = RoundedCornerShape(16.dp)) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, null, tint = Gold); Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Navy, fontWeight = FontWeight.SemiBold)
                Text(subtitle, color = Muted, fontSize = 11.sp)
            }
            Icon(Icons.Filled.ChevronRight, null, tint = Muted)
        }
    }
}
