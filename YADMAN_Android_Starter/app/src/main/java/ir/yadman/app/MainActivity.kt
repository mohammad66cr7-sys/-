package ir.yadman.app

import android.os.Bundle
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.media.MediaRecorder
import android.media.MediaPlayer
import android.speech.SpeechRecognizer
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.os.Handler
import android.os.Looper
import java.io.File
import android.icu.util.Calendar as IcuCalendar
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.content.ContentValues
import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import android.webkit.MimeTypeMap
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.text.TextStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val Gold = Color(0xFFD7AF62)
private val GoldSoft = Color(0xFF9E7B3D)
private val Background = Color(0xFF090909)
private val Surface = Color(0xFF171717)
private val Muted = Color(0xFFAAA6A0)
private val YadmanFont = FontFamily(Font(R.font.vazirmatn_regular))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { YadmanApp(startAtMemory = intent.getBooleanExtra("open_memory", false)) }
    }
}

private enum class Page(val title: String) {
    Home("خانه"), Memory("حافظه من"), Items("وسایل من"),
    Reminders("یادآورها"), Calendar("تقویم"), Search("جست‌وجو"), Settings("تنظیمات")
}

@Composable
private fun YadmanApp(startAtMemory: Boolean = false) {
    var page by remember(startAtMemory) { mutableStateOf(if (startAtMemory) Page.Memory else Page.Home) }
    val context = LocalContext.current
    val database = remember { YadmanDatabase(context.applicationContext) }
    val lockPrefs = remember { context.getSharedPreferences("yadman_lock", Context.MODE_PRIVATE) }
    var isUnlocked by remember { mutableStateOf(lockPrefs.getString("pin_hash", null) == null) }
    val lifecycleOwner = LocalLifecycleOwner.current
    val hidePreview = lockPrefs.getBoolean("hide_preview", true)
    SideEffect {
        val activity = context as? ComponentActivity
        if (activity != null) {
            if (hidePreview) activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            else activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
    DisposableEffect(lifecycleOwner, lockPrefs) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> lockPrefs.edit().putLong("background_at", System.currentTimeMillis()).apply()
                Lifecycle.Event.ON_START -> {
                    val pinEnabled = lockPrefs.getString("pin_hash", null) != null
                    val backgroundAt = lockPrefs.getLong("background_at", 0L)
                    val timeoutSeconds = lockPrefs.getInt("auto_lock_seconds", 60)
                    val elapsed = if (backgroundAt > 0L) (System.currentTimeMillis() - backgroundAt) / 1000L else Long.MAX_VALUE
                    if (pinEnabled && backgroundAt > 0L && elapsed >= timeoutSeconds) isUnlocked = false
                    lockPrefs.edit().remove("background_at").apply()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        MaterialTheme(
            colorScheme = darkColorScheme(
                primary = Gold,
                secondary = GoldSoft,
                background = Background,
                surface = Surface,
                onPrimary = Color.Black,
                onBackground = Color(0xFFF4F0E8),
                onSurface = Color(0xFFF4F0E8),
                onSurfaceVariant = Color(0xFFB8AD9A),
                outline = Color(0xFF80663B),
                outlineVariant = Color(0xFF493A25)
            ),
            typography = Typography()
        ) {
            if (!isUnlocked) {
                PinUnlockScreen(
                    onUnlock = { entered ->
                        if (verifyPin(entered, lockPrefs)) isUnlocked = true
                    }
                )
            } else Scaffold(
                containerColor = Background,
                bottomBar = {
                    NavigationBar(
                        containerColor = Color(0xFF17130D),
                        contentColor = Gold
                    ) {
                        val items = listOf(
                            Page.Home to Icons.Rounded.Home,
                            Page.Memory to Icons.Rounded.Bookmarks,
                            Page.Items to Icons.Rounded.Inventory2,
                            Page.Reminders to Icons.Rounded.Notifications,
                            Page.Settings to Icons.Rounded.Settings
                        )
                        items.forEach { (target, icon) ->
                            NavigationBarItem(
                                selected = page == target,
                                onClick = { page = target },
                                icon = { Icon(icon, contentDescription = target.title) },
                                label = { Text(target.title, fontSize = 10.sp) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Gold,
                                    selectedTextColor = Gold,
                                    indicatorColor = Color(0xFF332817),
                                    unselectedIconColor = Muted,
                                    unselectedTextColor = Muted
                                )
                            )
                        }
                    }
                }
            ) { padding ->
                Column(
                    Modifier.fillMaxSize()
                        .background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                colors = listOf(Color(0xFF19140E), Color(0xFF090909), Color(0xFF030303))
                            )
                        )
                        .padding(padding)
                ) {
                    Header(page, onSearch = { page = Page.Search })
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp)
                            .height(1.dp)
                            .background(
                                androidx.compose.ui.graphics.Brush.horizontalGradient(
                                    listOf(Color.Transparent, Gold.copy(alpha = .42f), Color.Transparent)
                                )
                            )
                    )
                    when (page) {
                        Page.Home -> HomeScreen(
                            db = database,
                            onAdd = { page = Page.Memory },
                            onOpen = { page = it }
                        )
                        Page.Memory -> MemoryScreen(database)
                        Page.Items -> ItemsScreen(database)
                        Page.Reminders -> RemindersScreen(database)
                        Page.Calendar -> CalendarScreen(database)
                        Page.Search -> SearchScreen(database, onOpen = { page = it })
                        Page.Settings -> SettingsScreen(lockPrefs, database)
                    }
                }
            }
        }
    }
}


@Composable
private fun PinUnlockScreen(onUnlock: (String) -> Unit) {
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().background(Background).padding(28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(Icons.Rounded.Lock, contentDescription = null, tint = Gold, modifier = Modifier.size(54.dp))
        Spacer(Modifier.height(18.dp))
        Text("نکسورا قفل است", color = Gold, fontSize = 23.sp, fontWeight = FontWeight.Bold)
        Text("برای ورود، رمز چهار تا هشت رقمی را وارد کن.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(22.dp))
        OutlinedTextField(value = pin, onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { pin = it; error = false } }, label = { Text("رمز عبور") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
        if (error) Text("رمز واردشده صحیح نیست.", color = Color(0xFFFF7777), fontSize = 12.sp)
        Spacer(Modifier.height(14.dp))
        Button(onClick = { if (pin.length in 4..8) { onUnlock(pin); error = true } }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) { Text("ورود") }
    }
}

@Composable
private fun SettingsScreen(prefs: android.content.SharedPreferences, db: YadmanDatabase) {
    var selected by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize().verticalScroll(androidx.compose.foundation.rememberScrollState())) {
        SecuritySettingsScreen(prefs)
        Spacer(Modifier.height(12.dp))
        TrashSettingsScreen(db)
        Spacer(Modifier.height(12.dp))
        BackupSettingsScreen(db)
    }
}

@Composable
private fun TrashSettingsScreen(db: YadmanDatabase) {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(db.trashEntries()) }
    var confirmEmpty by remember { mutableStateOf(false) }
    fun refresh() { entries = db.trashEntries() }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = Gold)
                Spacer(Modifier.width(8.dp))
                Text("سطل بازیابی", color = Gold, fontWeight = FontWeight.Bold)
                Spacer(Modifier.weight(1f))
                Text("${entries.size} مورد", color = Muted, fontSize = 11.sp)
            }
            Text("موارد حذف‌شده اینجا نگهداری می‌شوند و می‌توانی آن‌ها را برگردانی یا برای همیشه حذف کنی.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            if (entries.isNotEmpty()) {
                TextButton(onClick = { confirmEmpty = true }) { Text("خالی‌کردن سطل", color = Color(0xFFE18B80)) }
                entries.forEach { entry ->
                    Divider(color = Color.White.copy(alpha = .08f))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(entry.title, color = Color.White, fontSize = 13.sp)
                            Text(when(entry.table) { "notes" -> "یادداشت"; "items" -> "وسیله"; "reminders" -> "یادآور"; else -> "رویداد" }, color = Muted, fontSize = 10.sp)
                        }
                        TextButton(onClick = { db.restoreTrash(entry); if (entry.table == "reminders") db.allReminders().firstOrNull { it.id == entry.id }?.takeIf { it.enabled }?.let { scheduleReminder(context, it) }; refresh() }) { Text("بازیابی", color = Gold) }
                        TextButton(onClick = { db.permanentlyDelete(entry); refresh() }) { Text("حذف دائمی", color = Color(0xFFE18B80)) }
                    }
                }
            } else Text("سطل بازیابی خالی است.", color = Muted, fontSize = 12.sp)
        }
    }
    if (confirmEmpty) AlertDialog(onDismissRequest = { confirmEmpty = false }, title = { Text("خالی‌کردن سطل بازیابی") }, text = { Text("همه موارد داخل سطل برای همیشه حذف می‌شوند. ادامه می‌دهی؟") }, confirmButton = { TextButton(onClick = { db.emptyTrash(); refresh(); confirmEmpty = false }) { Text("حذف دائمی همه", color = Color(0xFFE18B80)) } }, dismissButton = { TextButton(onClick = { confirmEmpty = false }) { Text("انصراف") } })
}

@Composable
private fun BackupSettingsScreen(db: YadmanDatabase) {
    val context = LocalContext.current
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("") }
    var pendingRestore by remember { mutableStateOf<ByteArray?>(null) }
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri ->
        if (uri != null) {
            try {
                val bytes = createEncryptedBackup(db, context, password)
                context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                status = "پشتیبان رمزگذاری‌شده ذخیره شد. رمز آن را نگه دار."
            } catch (e: Exception) { status = "ساخت پشتیبان ناموفق بود: ${e.message ?: "خطای نامشخص"}" }
        }
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: throw IllegalStateException("خواندن فایل ممکن نشد")
                pendingRestore = bytes
            } catch (e: Exception) { status = "خواندن فایل ناموفق بود." }
        }
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Backup, contentDescription = null, tint = Gold)
                Spacer(Modifier.width(9.dp))
                Text("پشتیبان‌گیری و بازیابی", color = Gold, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(7.dp))
            Text("از یادداشت‌ها، وسایل، یادآورها و رویدادها یک فایل رمزگذاری‌شده بساز یا آن را بازیابی کن.", color = Muted, fontSize = 12.sp, lineHeight = 19.sp)
            Spacer(Modifier.height(9.dp))
            OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("رمز پشتیبان (حداقل ۸ نویسه)") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = password.length >= 8, onClick = { createFile.launch("NEXORA_Backup.nxb") }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) { Text("ساخت پشتیبان") }
                OutlinedButton(enabled = password.length >= 8, onClick = { openFile.launch(arrayOf("*/*")) }) { Text("بازیابی فایل") }
            }
            if (status.isNotBlank()) Text(status, color = Gold, fontSize = 12.sp)
        }
        Text("هشدار: بازیابی، اطلاعات فعلی چهار بخش را با اطلاعات داخل فایل جایگزین می‌کند. قبل از بازیابی، از اطلاعات فعلی پشتیبان بگیر.", color = Muted, fontSize = 11.sp, lineHeight = 17.sp)
    }
    if (pendingRestore != null) AlertDialog(
        onDismissRequest = { pendingRestore = null },
        title = { Text("تأیید بازیابی") },
        text = { Text("اطلاعات فعلی نکسورا جایگزین می‌شوند. برای ادامه، رمز فایل پشتیبان را وارد کرده‌ای؟") },
        confirmButton = { TextButton(onClick = {
            try {
                restoreEncryptedBackup(db, context, pendingRestore!!, password)
                db.allReminders().filter { it.enabled }.forEach { scheduleReminder(context, it) }
                status = "بازیابی با موفقیت انجام شد. برنامه را یک‌بار ببند و باز کن."
            } catch (_: Exception) { status = "بازیابی انجام نشد؛ رمز یا فایل پشتیبان معتبر نیست." }
            pendingRestore = null
        }) { Text("تأیید بازیابی", color = Gold) } },
        dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("انصراف") } }
    )
}

@Composable
private fun SecuritySettingsScreen(prefs: android.content.SharedPreferences) {
    var hasPin by remember { mutableStateOf(prefs.getString("pin_hash", null) != null) }
    var showDialog by remember { mutableStateOf(false) }
    var first by remember { mutableStateOf("") }
    var second by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Security, contentDescription = null, tint = Gold)
                Spacer(Modifier.width(10.dp))
                Text("امنیت و قفل برنامه", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text("قفل PIN به‌صورت محلی روی گوشی نگهداری می‌شود. رمز خام ذخیره نمی‌شود.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(14.dp))
            Text(if (hasPin) "قفل PIN فعال است" else "قفل PIN غیرفعال است", color = Gold)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { first = ""; second = ""; showDialog = true }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) { Text(if (hasPin) "تغییر رمز" else "فعال‌سازی قفل") }
                if (hasPin) OutlinedButton(onClick = { prefs.edit().remove("pin_hash").remove("pin_salt").apply(); hasPin = false; message = "قفل غیرفعال شد." }) { Text("غیرفعال‌کردن") }
            }
            if (message.isNotBlank()) Text(message, color = Gold, fontSize = 12.sp)
        }
        var autoLockSeconds by remember { mutableIntStateOf(prefs.getInt("auto_lock_seconds", 60)) }
        var hidePreview by remember { mutableStateOf(prefs.getBoolean("hide_preview", true)) }
        GlassCard {
            Text("قفل خودکار", color = Gold, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text("پس از خارج‌شدن از برنامه، در صورت فعال‌بودن PIN، برنامه بعد از مدت انتخابی دوباره قفل می‌شود.", color = Muted, fontSize = 12.sp, lineHeight = 18.sp)
            Spacer(Modifier.height(8.dp))
            listOf(0 to "فوری", 60 to "۱ دقیقه", 300 to "۵ دقیقه", 900 to "۱۵ دقیقه").forEach { (seconds, label) ->
                Row(Modifier.fillMaxWidth().clickable { autoLockSeconds = seconds; prefs.edit().putInt("auto_lock_seconds", seconds).apply() }.padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(selected = autoLockSeconds == seconds, onClick = { autoLockSeconds = seconds; prefs.edit().putInt("auto_lock_seconds", seconds).apply() }, colors = RadioButtonDefaults.colors(selectedColor = Gold))
                    Text(label, color = Color.White, fontSize = 13.sp)
                }
            }
            Divider(color = Color(0xFF39332A))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Column(Modifier.weight(1f)) {
                    Text("پنهان‌کردن پیش‌نمایش برنامه", color = Color.White, fontSize = 13.sp)
                    Text("جلوگیری از نمایش محتوای نکسورا در تصویر برنامه‌های اخیر و اسکرین‌شات.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                }
                Switch(checked = hidePreview, onCheckedChange = { hidePreview = it; prefs.edit().putBoolean("hide_preview", it).apply() }, colors = SwitchDefaults.colors(checkedThumbColor = Gold, checkedTrackColor = GoldSoft))
            }
        }
        GlassCard { Text("نکته امنیتی", color = Gold, fontWeight = FontWeight.Bold); Spacer(Modifier.height(6.dp)); Text("نکسورا از قفل PIN و قفل خودکار استفاده می‌کند. پیش‌نمایش برنامه نیز می‌تواند پنهان شود. برای محافظت بیشتر، قفل صفحه خود گوشی را فعال نگه دار.", color = Muted, fontSize = 12.sp, lineHeight = 20.sp) }
    }
    if (showDialog) AlertDialog(onDismissRequest = { showDialog = false }, title = { Text("تنظیم رمز PIN") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(value = first, onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) first = it }, label = { Text("رمز جدید (۴ تا ۸ رقم)") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
        OutlinedTextField(value = second, onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) second = it }, label = { Text("تکرار رمز") }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword))
        if (message.isNotBlank()) Text(message, color = Color(0xFFFF7777), fontSize = 12.sp)
    } }, confirmButton = { TextButton(onClick = { if (first.length !in 4..8) message = "رمز باید ۴ تا ۸ رقم باشد." else if (first != second) message = "دو رمز یکسان نیستند." else { savePin(first, prefs); hasPin = true; showDialog = false; message = "قفل PIN فعال شد." } }) { Text("ذخیره", color = Gold) } }, dismissButton = { TextButton(onClick = { showDialog = false }) { Text("انصراف") } })
}

private val BackupMagic = "YADMAN01".toByteArray(Charsets.US_ASCII)

private fun backupKey(password: String, salt: ByteArray): SecretKeySpec {
    require(password.length >= 8) { "رمز باید حداقل ۸ نویسه باشد" }
    val spec = PBEKeySpec(password.toCharArray(), salt, 210_000, 256)
    return try {
        SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
    } finally { spec.clearPassword() }
}

private fun createEncryptedBackup(db: YadmanDatabase, context: Context, password: String): ByteArray {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.ENCRYPT_MODE, backupKey(password, salt), GCMParameterSpec(128, iv))
    val encrypted = cipher.doFinal(db.exportJson(context))
    return ByteArrayOutputStream().apply {
        write(BackupMagic); write(salt); write(iv); write(encrypted)
    }.toByteArray()
}

private fun restoreEncryptedBackup(db: YadmanDatabase, context: Context, bytes: ByteArray, password: String) {
    val headerSize = BackupMagic.size + 16 + 12
    require(bytes.size > headerSize + 16)
    require(bytes.copyOfRange(0, BackupMagic.size).contentEquals(BackupMagic))
    val salt = bytes.copyOfRange(BackupMagic.size, BackupMagic.size + 16)
    val iv = bytes.copyOfRange(BackupMagic.size + 16, headerSize)
    val encrypted = bytes.copyOfRange(headerSize, bytes.size)
    val cipher = Cipher.getInstance("AES/GCM/NoPadding")
    cipher.init(Cipher.DECRYPT_MODE, backupKey(password, salt), GCMParameterSpec(128, iv))
    db.importJson(context, cipher.doFinal(encrypted))
}

private fun savePin(pin: String, prefs: android.content.SharedPreferences) {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val hash = MessageDigest.getInstance("SHA-256").digest(salt + pin.toByteArray(Charsets.UTF_8))
    prefs.edit().putString("pin_salt", Base64.encodeToString(salt, Base64.NO_WRAP)).putString("pin_hash", Base64.encodeToString(hash, Base64.NO_WRAP)).apply()
}

private fun verifyPin(pin: String, prefs: android.content.SharedPreferences): Boolean {
    val saltText = prefs.getString("pin_salt", null) ?: return false
    val hashText = prefs.getString("pin_hash", null) ?: return false
    return try {
        val salt = Base64.decode(saltText, Base64.NO_WRAP)
        val expected = Base64.decode(hashText, Base64.NO_WRAP)
        val actual = MessageDigest.getInstance("SHA-256").digest(salt + pin.toByteArray(Charsets.UTF_8))
        MessageDigest.isEqual(expected, actual)
    } catch (_: Exception) { false }
}

@Composable
private fun Header(page: Page, onSearch: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth()
            .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(Color(0xFF211A10).copy(alpha = .96f), Color(0xFF0B0B0B).copy(alpha = .94f))))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                androidx.compose.foundation.Image(
                    painter = painterResource(R.drawable.nexora_logo),
                    contentDescription = "NEXORA",
                    modifier = Modifier.size(34.dp)
                )
                Text("NEXORA", color = GoldSoft, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
            }
            Text("نکسورا", color = Color(0xFFFFE8B8), fontSize = 25.sp, fontWeight = FontWeight.Bold)
            Text(page.title, color = Muted, fontSize = 11.sp)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            IconButton(onClick = onSearch, modifier = Modifier.size(42.dp)
                .background(Color(0xFF211B12), CircleShape)
                .border(1.dp, Gold.copy(alpha = .45f), CircleShape)) {
                Icon(Icons.Rounded.Search, contentDescription = "جست‌وجوی همه اطلاعات", tint = Gold)
            }
            Box(
                modifier = Modifier.size(44.dp)
                    .background(Color(0xFF211B12), CircleShape)
                    .border(1.dp, Gold.copy(alpha = .45f), CircleShape),
                contentAlignment = Alignment.Center
            ) { Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Gold) }
        }
    }
}

@Composable
private fun HomeScreen(db: YadmanDatabase, onAdd: () -> Unit, onOpen: (Page) -> Unit) {
    val todayStart = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
    val tomorrowStart = todayStart + 24L * 60L * 60L * 1000L
    val todayEvents = db.allEvents().filter { it.at >= todayStart && it.at < tomorrowStart }
    val nextEvent = db.allEvents()
        .filter { it.at >= System.currentTimeMillis() }
        .minByOrNull { it.at }
    val noteCount = db.all().size
    val itemCount = db.allItems().size
    val activeReminderCount = db.allReminders().count { it.enabled }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier.fillMaxWidth()
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(Color(0xFF44331B), Color(0xFF21190F), Color(0xFF111111))
                        ),
                        RoundedCornerShape(24.dp)
                    )
                    .border(1.dp, Gold.copy(alpha = .38f), RoundedCornerShape(24.dp))
                    .padding(20.dp)
            ) {
                Icon(
                    Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = Gold.copy(alpha = .10f),
                    modifier = Modifier.align(Alignment.TopEnd).size(116.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .background(Color(0xFF0D0D0D).copy(alpha = .55f), RoundedCornerShape(50))
                            .border(1.dp, Gold.copy(alpha = .32f), RoundedCornerShape(50))
                            .padding(horizontal = 11.dp, vertical = 6.dp)
                    ) {
                        Text("فضای شخصی  •  آفلاین", color = GoldSoft, fontSize = 10.sp, fontWeight = FontWeight.Medium)
                    }
                    Text("حافظه دوم تو", color = Gold, fontSize = 13.sp)
                    Text(
                        "چیزهای مهم،\nهمیشه در دسترس‌اند.",
                        color = Color(0xFFFFF8EA),
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 35.sp
                    )
                    Text(
                        "یادداشت کن، نگه دار و هر وقت خواستی پیدا کن.",
                        color = Color(0xFFC9C0B2),
                        fontSize = 12.sp
                    )
                    Button(
                        onClick = onAdd,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Gold,
                            contentColor = Color.Black
                        ),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("ثبت یادداشت", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
        item {
            Text("دسترسی سریع", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile("حافظه من", Icons.Rounded.Bookmarks, Modifier.weight(1f)) { onOpen(Page.Memory) }
                QuickTile("وسایل من", Icons.Rounded.Inventory2, Modifier.weight(1f)) { onOpen(Page.Items) }
                QuickTile("یادآورها", Icons.Rounded.Notifications, Modifier.weight(1f)) { onOpen(Page.Reminders) }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    Triple("یادداشت", noteCount, Icons.Rounded.Bookmarks),
                    Triple("وسیله", itemCount, Icons.Rounded.Inventory2),
                    Triple("یادآور فعال", activeReminderCount, Icons.Rounded.Notifications)
                ).forEach { (label, count, icon) ->
                    Column(
                        modifier = Modifier.weight(1f)
                            .shadow(8.dp, RoundedCornerShape(16.dp))
                            .background(Color(0xFF1B1711), RoundedCornerShape(16.dp))
                            .border(1.dp, Gold.copy(alpha = .24f), RoundedCornerShape(16.dp))
                            .clickable {
                                onOpen(when (label) {
                                    "یادداشت" -> Page.Memory
                                    "وسیله" -> Page.Items
                                    else -> Page.Reminders
                                })
                            }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(icon, contentDescription = null, tint = Gold, modifier = Modifier.size(19.dp))
                        Text(count.toString(), color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text(label, color = Muted, fontSize = 10.sp)
                    }
                }
            }
        }
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Today, contentDescription = null, tint = Gold)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text("امروز", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (todayEvents.isEmpty()) "برای امروز رویدادی ثبت نشده است."
                            else "${todayEvents.size} رویداد برای امروز ثبت شده است.",
                            color = Muted, fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Text("تقویم", color = Gold, fontSize = 12.sp,
                        modifier = Modifier.clickable { onOpen(Page.Calendar) })
                }
            }
        }
        item {
            GlassCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Event, contentDescription = null, tint = Gold)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("رویداد بعدی", color = Gold, fontWeight = FontWeight.SemiBold)
                        if (nextEvent == null) {
                            Text("هنوز رویداد آینده‌ای ثبت نشده است.", color = Muted, fontSize = 12.sp)
                        } else {
                            Text(nextEvent.title, color = Color.White, fontWeight = FontWeight.Medium)
                            val nextEventCalendar = remember(nextEvent.at) {
                                IcuCalendar.getInstance(Locale.forLanguageTag("fa-IR-u-ca-persian"))
                                    .apply { timeInMillis = nextEvent.at }
                            }
                            val nextEventDate = String.format(
                                Locale("fa"),
                                "%04d/%02d/%02d",
                                nextEventCalendar.get(IcuCalendar.YEAR),
                                nextEventCalendar.get(IcuCalendar.MONTH) + 1,
                                nextEventCalendar.get(IcuCalendar.DAY_OF_MONTH)
                            )
                            val nextEventTime = SimpleDateFormat("HH:mm", Locale("fa"))
                                .format(Date(nextEvent.at))
                            Text(
                                "شمسی: $nextEventDate  •  ساعت $nextEventTime",
                                color = Muted, fontSize = 11.sp
                            )
                        }
                    }
                    Text("تقویم", color = Gold, fontSize = 12.sp,
                        modifier = Modifier.clickable { onOpen(Page.Calendar) })
                }
            }
        }
        item {
            GlassCard {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Text("فضای شخصی تو", color = Gold, fontWeight = FontWeight.SemiBold)
                    Text(
                        "یادداشت‌ها، وسایل، رویدادها و یادآورهایت را در یک فضای شخصی و آفلاین مدیریت کن.",
                        color = Muted, fontSize = 12.sp, lineHeight = 19.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickTile(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier.height(108.dp)
            .shadow(10.dp, RoundedCornerShape(18.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(Color(0xFF352817), Color(0xFF1C1812), Color(0xFF111111))
                ), RoundedCornerShape(18.dp)
            )
            .border(
                1.dp,
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(Gold.copy(alpha = .48f), Color.White.copy(alpha = .10f), GoldSoft.copy(alpha = .30f))
                ),
                RoundedCornerShape(18.dp)
            )
            .clickable(onClick = onClick).padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Icon(icon, contentDescription = null, tint = Gold)
        Text(title, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun GlassCard(content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth()
            .shadow(14.dp, RoundedCornerShape(22.dp))
            .background(
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(Color(0xFF302619).copy(alpha = .96f), Color(0xFF1B1813).copy(alpha = .98f), Color(0xFF101010))
                ), RoundedCornerShape(22.dp)
            )
            .border(
                1.dp,
                androidx.compose.ui.graphics.Brush.linearGradient(
                    listOf(Gold.copy(alpha = .52f), Color.White.copy(alpha = .10f), GoldSoft.copy(alpha = .30f))
                ),
                RoundedCornerShape(22.dp)
            )
            .padding(18.dp),
        content = content
    )
}

@Composable
private fun SimplePage(
    title: String,
    description: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    emptyText: String
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        GlassCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = Gold)
                Spacer(Modifier.width(10.dp))
                Text(title, color = Color.White, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(10.dp))
            Text(description, color = Muted, fontSize = 13.sp, lineHeight = 21.sp)
        }
        Spacer(Modifier.height(36.dp))
        Icon(icon, contentDescription = null, tint = Gold.copy(alpha = .65f), modifier = Modifier.size(48.dp))
        Spacer(Modifier.height(12.dp))
        Text(emptyText, color = Muted, fontSize = 13.sp)
    }
}


private data class NoteAttachment(val id: Long, val noteId: Long, val uri: String, val name: String)
private data class NoteAudio(val id: Long, val noteId: Long, val path: String, val name: String)
private data class RelatedRecord(val type: String, val id: Long, val title: String)

private data class MemoryNote(
    val id: Long,
    val title: String,
    val body: String,
    val category: String,
    val location: String,
    val archived: Boolean,
    val updatedAt: Long
)

/** Local-only SQLite store. No network permission or remote service is used. */
private data class StoredItem(
    val id: Long,
    val name: String,
    val location: String,
    val category: String,
    val details: String,
    val updatedAt: Long
)

private class YadmanDatabase(context: Context) : SQLiteOpenHelper(context, "yadman.db", null, 9) {
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE notes (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            body TEXT NOT NULL,
            category TEXT NOT NULL DEFAULT 'عمومی',
            location TEXT NOT NULL DEFAULT '',
            archived INTEGER NOT NULL DEFAULT 0,
            updated_at INTEGER NOT NULL
        )""")
        createItemsTable(db)
        createRemindersTable(db)
        createEventsTable(db)
        addTrashColumns(db)
        createAttachmentsTable(db)
        createAudioTable(db)
        addNoteLocationColumn(db)
        createNoteLinksTable(db)
    }
    private fun createNoteLinksTable(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS note_links (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            note_id INTEGER NOT NULL,
            target_type TEXT NOT NULL,
            target_id INTEGER NOT NULL,
            UNIQUE(note_id, target_type, target_id)
        )""")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_note_links_note_id ON note_links(note_id)")
    }
    private fun createAudioTable(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS note_audio (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            note_id INTEGER NOT NULL,
            path TEXT NOT NULL,
            name TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            FOREIGN KEY(note_id) REFERENCES notes(id) ON DELETE CASCADE
        )""")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_note_audio_note_id ON note_audio(note_id)")
    }
    private fun createAttachmentsTable(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS note_attachments (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            note_id INTEGER NOT NULL,
            uri TEXT NOT NULL,
            name TEXT NOT NULL,
            created_at INTEGER NOT NULL,
            FOREIGN KEY(note_id) REFERENCES notes(id) ON DELETE CASCADE
        )""")
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_note_attachments_note_id ON note_attachments(note_id)")
    }
    private fun createItemsTable(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS items (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            name TEXT NOT NULL,
            location TEXT NOT NULL DEFAULT '',
            category TEXT NOT NULL DEFAULT 'عمومی',
            details TEXT NOT NULL DEFAULT '',
            updated_at INTEGER NOT NULL
        )""")
    }
    private fun createRemindersTable(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS reminders (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            note TEXT NOT NULL DEFAULT '',
            trigger_at INTEGER NOT NULL,
            repeat_daily INTEGER NOT NULL DEFAULT 0,
            enabled INTEGER NOT NULL DEFAULT 1
        )""")
    }
    private fun createEventsTable(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE IF NOT EXISTS events (
            id INTEGER PRIMARY KEY AUTOINCREMENT,
            title TEXT NOT NULL,
            note TEXT NOT NULL DEFAULT '',
            event_at INTEGER NOT NULL,
            reminder_id INTEGER
        )""")
    }
    private fun addTrashColumns(db: SQLiteDatabase) {
        listOf("notes", "items", "reminders", "events").forEach { table ->
            val exists = db.rawQuery("PRAGMA table_info($table)", null).use { c ->
                var found = false
                while (c.moveToNext()) if (c.getString(1) == "deleted_at") found = true
                found
            }
            if (!exists) db.execSQL("ALTER TABLE $table ADD COLUMN deleted_at INTEGER")
        }
    }
    private fun addNoteLocationColumn(db: SQLiteDatabase) {
        val exists = db.rawQuery("PRAGMA table_info(notes)", null).use { c ->
            var found = false
            while (c.moveToNext()) if (c.getString(1) == "location") found = true
            found
        }
        if (!exists) db.execSQL("ALTER TABLE notes ADD COLUMN location TEXT NOT NULL DEFAULT ''")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) createItemsTable(db)
        if (oldVersion < 3) createRemindersTable(db)
        if (oldVersion < 4) createEventsTable(db)
        if (oldVersion < 5) addTrashColumns(db)
        if (oldVersion < 6) createAttachmentsTable(db)
        if (oldVersion < 7) createAudioTable(db)
        if (oldVersion < 8) addNoteLocationColumn(db)
        if (oldVersion < 9) createNoteLinksTable(db)
    }

    fun all(includeArchived: Boolean = false): List<MemoryNote> {
        val result = mutableListOf<MemoryNote>()
        val where = if (includeArchived) "archived=1 AND deleted_at IS NULL" else "archived=0 AND deleted_at IS NULL"
        readableDatabase.query("notes", null, where, null, null, null, "updated_at DESC").use { c ->
            while (c.moveToNext()) result += MemoryNote(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("body")),
                c.getString(c.getColumnIndexOrThrow("category")),
                c.getString(c.getColumnIndexOrThrow("location")),
                c.getInt(c.getColumnIndexOrThrow("archived")) == 1,
                c.getLong(c.getColumnIndexOrThrow("updated_at"))
            )
        }
        return result
    }

    fun save(id: Long?, title: String, body: String, category: String, location: String): Long {
        val values = ContentValues().apply {
            put("title", title.trim()); put("body", body.trim())
            put("category", category.trim().ifBlank { "عمومی" }); put("location", location.trim())
            put("updated_at", System.currentTimeMillis())
        }
        val savedId = if (id == null) writableDatabase.insert("notes", null, values) else {
            writableDatabase.update("notes", values, "id=?", arrayOf(id.toString()))
            id
        }
        return savedId
    }
    fun attachments(noteId: Long): List<NoteAttachment> {
        val result = mutableListOf<NoteAttachment>()
        readableDatabase.query("note_attachments", null, "note_id=?", arrayOf(noteId.toString()), null, null, "id ASC").use { c ->
            while (c.moveToNext()) result += NoteAttachment(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getLong(c.getColumnIndexOrThrow("note_id")),
                c.getString(c.getColumnIndexOrThrow("uri")),
                c.getString(c.getColumnIndexOrThrow("name"))
            )
        }
        return result
    }
    fun replaceAttachments(noteId: Long, uris: List<Pair<String, String>>) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("note_attachments", "note_id=?", arrayOf(noteId.toString()))
            uris.distinctBy { it.first }.forEach { (uri, name) ->
                writableDatabase.insert("note_attachments", null, ContentValues().apply {
                    put("note_id", noteId); put("uri", uri); put("name", name); put("created_at", System.currentTimeMillis())
                })
            }
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }
    fun audios(noteId: Long): List<NoteAudio> {
        val result = mutableListOf<NoteAudio>()
        readableDatabase.query("note_audio", null, "note_id=?", arrayOf(noteId.toString()), null, null, "id ASC").use { c ->
            while (c.moveToNext()) result += NoteAudio(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getLong(c.getColumnIndexOrThrow("note_id")),
                c.getString(c.getColumnIndexOrThrow("path")),
                c.getString(c.getColumnIndexOrThrow("name"))
            )
        }
        return result
    }
    fun replaceAudios(noteId: Long, files: List<Pair<String, String>>) {
        writableDatabase.beginTransaction()
        try {
            val oldPaths = audios(noteId).map { it.path }
            writableDatabase.delete("note_audio", "note_id=?", arrayOf(noteId.toString()))
            files.distinctBy { it.first }.forEach { (path, name) ->
                writableDatabase.insert("note_audio", null, ContentValues().apply {
                    put("note_id", noteId); put("path", path); put("name", name); put("created_at", System.currentTimeMillis())
                })
            }
            writableDatabase.setTransactionSuccessful()
            // Old files are removed only after the replacement transaction succeeds.
            oldPaths.filterNot { old -> files.any { it.first == old } }.forEach { runCatching { File(it).delete() } }
        } finally { writableDatabase.endTransaction() }
    }

    fun archive(id: Long, value: Boolean) {
        writableDatabase.update("notes", ContentValues().apply { put("archived", if (value) 1 else 0) }, "id=?", arrayOf(id.toString()))
    }
    fun delete(id: Long) { softDelete("notes", id) }

    fun allItems(): List<StoredItem> {
        val result = mutableListOf<StoredItem>()
        readableDatabase.query("items", null, "deleted_at IS NULL", null, null, null, "updated_at DESC").use { c ->
            while (c.moveToNext()) result += StoredItem(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("name")),
                c.getString(c.getColumnIndexOrThrow("location")),
                c.getString(c.getColumnIndexOrThrow("category")),
                c.getString(c.getColumnIndexOrThrow("details")),
                c.getLong(c.getColumnIndexOrThrow("updated_at"))
            )
        }
        return result
    }
    fun saveItem(id: Long?, name: String, location: String, category: String, details: String) {
        val values = ContentValues().apply {
            put("name", name.trim()); put("location", location.trim())
            put("category", category.trim().ifBlank { "عمومی" })
            put("details", details.trim()); put("updated_at", System.currentTimeMillis())
        }
        if (id == null) writableDatabase.insert("items", null, values)
        else writableDatabase.update("items", values, "id=?", arrayOf(id.toString()))
    }
    fun deleteItem(id: Long) { softDelete("items", id) }
    fun allReminders(): List<StoredReminder> {
        val result = mutableListOf<StoredReminder>()
        readableDatabase.query("reminders", null, "deleted_at IS NULL", null, null, null, "trigger_at ASC").use { c ->
            while (c.moveToNext()) result += StoredReminder(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("note")),
                c.getLong(c.getColumnIndexOrThrow("trigger_at")),
                c.getInt(c.getColumnIndexOrThrow("repeat_daily")) == 1,
                c.getInt(c.getColumnIndexOrThrow("enabled")) == 1
            )
        }
        return result
    }
    fun saveReminder(title: String, note: String, at: Long, daily: Boolean): Long {
        val values = ContentValues().apply {
            put("title", title.trim()); put("note", note.trim()); put("trigger_at", at)
            put("repeat_daily", if (daily) 1 else 0); put("enabled", 1)
        }
        return writableDatabase.insert("reminders", null, values)
    }
    fun deleteReminder(id: Long) { softDelete("reminders", id) }
    fun disableReminder(id: Long) {
        writableDatabase.update("reminders", ContentValues().apply { put("enabled", 0) }, "id=?", arrayOf(id.toString()))
    }
    fun allEvents(): List<StoredEvent> {
        val result = mutableListOf<StoredEvent>()
        readableDatabase.query("events", null, "deleted_at IS NULL", null, null, null, "event_at ASC").use { c ->
            while (c.moveToNext()) result += StoredEvent(
                c.getLong(c.getColumnIndexOrThrow("id")),
                c.getString(c.getColumnIndexOrThrow("title")),
                c.getString(c.getColumnIndexOrThrow("note")),
                c.getLong(c.getColumnIndexOrThrow("event_at")),
                if (c.isNull(c.getColumnIndexOrThrow("reminder_id"))) null else c.getLong(c.getColumnIndexOrThrow("reminder_id"))
            )
        }
        return result
    }
    fun saveEvent(title: String, note: String, at: Long, reminderId: Long?): Long {
        val values = ContentValues().apply {
            put("title", title.trim()); put("note", note.trim()); put("event_at", at)
            if (reminderId == null) putNull("reminder_id") else put("reminder_id", reminderId)
        }
        return writableDatabase.insert("events", null, values)
    }
    fun deleteEvent(id: Long) { softDelete("events", id) }

    private fun softDelete(table: String, id: Long) {
        writableDatabase.update(table, ContentValues().apply { put("deleted_at", System.currentTimeMillis()) }, "id=?", arrayOf(id.toString()))
    }
    data class TrashEntry(val table: String, val id: Long, val title: String, val deletedAt: Long)
    fun trashEntries(): List<TrashEntry> {
        val result = mutableListOf<TrashEntry>()
        listOf("notes", "items", "reminders", "events").forEach { table ->
            val titleColumn = if (table == "items") "name" else "title"
            readableDatabase.query(table, arrayOf("id", titleColumn, "deleted_at"), "deleted_at IS NOT NULL", null, null, null, "deleted_at DESC").use { c ->
                while (c.moveToNext()) result += TrashEntry(table, c.getLong(0), c.getString(1) ?: "بدون عنوان", c.getLong(2))
            }
        }
        return result.sortedByDescending { it.deletedAt }
    }
    fun restoreTrash(entry: TrashEntry) {
        writableDatabase.update(entry.table, ContentValues().apply { putNull("deleted_at") }, "id=?", arrayOf(entry.id.toString()))
    }
    fun permanentlyDelete(entry: TrashEntry) {
        writableDatabase.delete(entry.table, "id=?", arrayOf(entry.id.toString()))
    }
    fun emptyTrash() {
        listOf("notes", "items", "reminders", "events").forEach { writableDatabase.delete(it, "deleted_at IS NOT NULL", null) }
    }

    fun setNoteLinks(noteId: Long, links: List<Pair<String, Long>>) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("note_links", "note_id=?", arrayOf(noteId.toString()))
            links.distinct().forEach { (type, targetId) ->
                if (type in listOf("item", "reminder", "event")) {
                    writableDatabase.insert("note_links", null, ContentValues().apply {
                        put("note_id", noteId); put("target_type", type); put("target_id", targetId)
                    })
                }
            }
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
    }
    fun noteLinks(noteId: Long): List<Pair<String, Long>> {
        val result = mutableListOf<Pair<String, Long>>()
        readableDatabase.query("note_links", arrayOf("target_type", "target_id"), "note_id=?", arrayOf(noteId.toString()), null, null, "target_type, target_id").use { c ->
            while (c.moveToNext()) result += c.getString(0) to c.getLong(1)
        }
        return result
    }
    fun relatedRecords(noteId: Long): List<RelatedRecord> {
        val result = mutableListOf<RelatedRecord>()
        noteLinks(noteId).forEach { (type, id) ->
            val table = when (type) { "item" -> "items"; "reminder" -> "reminders"; "event" -> "events"; else -> return@forEach }
            val column = if (type == "item") "name" else "title"
            readableDatabase.query(table, arrayOf(column), "id=? AND deleted_at IS NULL", arrayOf(id.toString()), null, null, null).use { c ->
                if (c.moveToFirst()) result += RelatedRecord(type, id, c.getString(0))
            }
        }
        return result
    }

    fun exportJson(context: Context): ByteArray {
        val root = JSONObject().put("format", "YADMAN_BACKUP").put("version", 3)
        val tables = listOf("notes", "items", "reminders", "events", "note_links")
        for (table in tables) {
            val rows = JSONArray()
            readableDatabase.query(table, null, null, null, null, null, null).use { c ->
                while (c.moveToNext()) {
                    val row = JSONObject()
                    for (i in 0 until c.columnCount) {
                        val value: Any = when (c.getType(i)) {
                            android.database.Cursor.FIELD_TYPE_INTEGER -> c.getLong(i)
                            android.database.Cursor.FIELD_TYPE_FLOAT -> c.getDouble(i)
                            android.database.Cursor.FIELD_TYPE_STRING -> c.getString(i)
                            android.database.Cursor.FIELD_TYPE_BLOB -> Base64.encodeToString(c.getBlob(i), Base64.NO_WRAP)
                            else -> JSONObject.NULL
                        }
                        row.put(c.getColumnName(i), value)
                    }
                    rows.put(row)
                }
            }
            root.put(table, rows)
        }
        val attachmentFiles = JSONArray()
        readableDatabase.query("note_attachments", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val uriText = c.getString(c.getColumnIndexOrThrow("uri"))
                val payload = runCatching {
                    val uri = Uri.parse(uriText)
                    if (uri.scheme == "file") File(uri.path!!).inputStream().use { it.readBytes() }
                    else context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                }.getOrNull() ?: continue
                attachmentFiles.put(JSONObject()
                    .put("id", c.getLong(c.getColumnIndexOrThrow("id")))
                    .put("note_id", c.getLong(c.getColumnIndexOrThrow("note_id")))
                    .put("name", c.getString(c.getColumnIndexOrThrow("name")))
                    .put("data", Base64.encodeToString(payload, Base64.NO_WRAP)))
            }
        }
        val audioFiles = JSONArray()
        readableDatabase.query("note_audio", null, null, null, null, null, null).use { c ->
            while (c.moveToNext()) {
                val path = c.getString(c.getColumnIndexOrThrow("path"))
                val payload = runCatching { File(path).readBytes() }.getOrNull() ?: continue
                audioFiles.put(JSONObject()
                    .put("id", c.getLong(c.getColumnIndexOrThrow("id")))
                    .put("note_id", c.getLong(c.getColumnIndexOrThrow("note_id")))
                    .put("name", c.getString(c.getColumnIndexOrThrow("name")))
                    .put("data", Base64.encodeToString(payload, Base64.NO_WRAP)))
            }
        }
        root.put("attachments", attachmentFiles).put("audio", audioFiles)
        return root.toString().toByteArray(Charsets.UTF_8)
    }

    fun importJson(context: Context, jsonBytes: ByteArray) {
        val root = JSONObject(String(jsonBytes, Charsets.UTF_8))
        require(root.optString("format") == "YADMAN_BACKUP" && root.optInt("version") in 1..3)
        val tables = listOf("notes", "items", "reminders", "events") + if (root.has("note_links")) listOf("note_links") else emptyList()
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete("note_attachments", null, null)
            writableDatabase.delete("note_audio", null, null)
            writableDatabase.delete("note_links", null, null)
            tables.forEach { table ->
                val rows = root.getJSONArray(table)
                writableDatabase.delete(table, null, null)
                for (i in 0 until rows.length()) {
                    val row = rows.getJSONObject(i)
                    val values = ContentValues()
                    val keys = row.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val value = row.get(key)
                        when {
                            value == JSONObject.NULL -> values.putNull(key)
                            value is String -> values.put(key, value)
                            value is Boolean -> values.put(key, if (value) 1 else 0)
                            value is Number -> values.put(key, value.toLong())
                        }
                    }
                    writableDatabase.insertOrThrow(table, null, values)
                }
            }
            writableDatabase.setTransactionSuccessful()
        } finally { writableDatabase.endTransaction() }
        // Restore attachment/audio bytes into app-private storage and reconnect their DB records.
        val attachmentDir = File(context.filesDir, "attachments").apply { mkdirs() }
        val audioDir = File(context.filesDir, "voice_notes").apply { mkdirs() }
        if (root.has("attachments")) {
            val rows = root.getJSONArray("attachments")
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val file = File(attachmentDir, "restored_${row.getLong("id")}_${System.currentTimeMillis()}_${safeBackupName(row.getString("name"))}")
                file.writeBytes(Base64.decode(row.getString("data"), Base64.DEFAULT))
                writableDatabase.insertOrThrow("note_attachments", null, ContentValues().apply {
                    put("id", row.getLong("id")); put("note_id", row.getLong("note_id")); put("uri", Uri.fromFile(file).toString())
                    put("name", row.getString("name")); put("created_at", System.currentTimeMillis())
                })
            }
        }
        if (root.has("audio")) {
            val rows = root.getJSONArray("audio")
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val file = File(audioDir, "restored_${row.getLong("id")}_${System.currentTimeMillis()}_${safeBackupName(row.getString("name"))}")
                file.writeBytes(Base64.decode(row.getString("data"), Base64.DEFAULT))
                writableDatabase.insertOrThrow("note_audio", null, ContentValues().apply {
                    put("id", row.getLong("id")); put("note_id", row.getLong("note_id")); put("path", file.absolutePath)
                    put("name", row.getString("name")); put("created_at", System.currentTimeMillis())
                })
            }
        }
    }

    fun itemCount(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM items", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
    fun count(): Int = readableDatabase.rawQuery("SELECT COUNT(*) FROM notes WHERE archived=0", null).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
}

private fun safeBackupName(name: String): String = name.replace(Regex("[^A-Za-z0-9._-]"), "_").take(80).ifBlank { "file" }

private data class StoredEvent(val id: Long, val title: String, val note: String, val at: Long, val reminderId: Long?)

private data class StoredReminder(
    val id: Long, val title: String, val note: String, val triggerAt: Long,
    val repeatDaily: Boolean, val enabled: Boolean
)

private fun reminderPendingIntent(context: Context, id: Long, title: String = "", note: String = ""): PendingIntent {
    val intent = Intent(context, ReminderReceiver::class.java).apply {
        putExtra("id", id); putExtra("title", title); putExtra("note", note)
    }
    return PendingIntent.getBroadcast(context, id.toInt(), intent,
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

private fun scheduleReminder(context: Context, reminder: StoredReminder) {
    if (!reminder.enabled) return
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val pending = reminderPendingIntent(context, reminder.id, reminder.title, reminder.note)
    val now = System.currentTimeMillis()
    var at = reminder.triggerAt
    if (reminder.repeatDaily) while (at <= now) at += AlarmManager.INTERVAL_DAY
    if (at <= now) return
    if (reminder.repeatDaily) alarm.setInexactRepeating(AlarmManager.RTC_WAKEUP, at, AlarmManager.INTERVAL_DAY, pending)
    else alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending)
}

private fun cancelReminder(context: Context, id: Long) {
    val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    alarm.cancel(reminderPendingIntent(context, id))
}

private fun createReminderChannel(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(NotificationChannel(
            "yadman_reminders", "یادآورهای نکسورا", NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "اعلان یادآورهای ذخیره‌شده در نکسورا" })
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        createReminderChannel(context)
        val id = intent.getLongExtra("id", 0L)
        val title = intent.getStringExtra("title") ?: "یادآوری نکسورا"
        val note = intent.getStringExtra("note") ?: ""
        val permitted = Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(
            context, android.Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
        if (permitted) {
            val notification = NotificationCompat.Builder(context, "yadman_reminders")
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(note.ifBlank { "زمان یادآوری فرا رسیده است." })
                .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
            (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).notify(id.toInt(), notification)
        }
        val db = YadmanDatabase(context.applicationContext)
        val item = db.allReminders().firstOrNull { it.id == id }
        if (item != null && !item.repeatDaily) db.disableReminder(id)
    }
}

class ReminderBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            val db = YadmanDatabase(context.applicationContext)
            db.allReminders().filter { it.enabled }.forEach { scheduleReminder(context, it) }
        }
    }
}

@Composable
private fun MemoryScreen(db: YadmanDatabase) {
    val context = LocalContext.current
    var notes by remember { mutableStateOf(db.all()) }
    var showArchived by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<MemoryNote?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    fun refresh() { notes = db.all(showArchived) }
    val visible = notes.filter { note -> query.isBlank() || normalizePersian(note.title + " " + note.body + " " + note.category + " " + note.location + " " + db.relatedRecords(note.id).joinToString(" ") { it.title }).contains(normalizePersian(query)) }

    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("حافظه من", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("${db.count()} یادداشت ذخیره‌شده", color = Muted, fontSize = 11.sp)
            }
            Button(onClick = { editing = null; editorOpen = true }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black), shape = RoundedCornerShape(13.dp)) {
                Icon(Icons.Rounded.Add, null); Text("یادداشت جدید")
            }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("جست‌وجو در عنوان و متن...") }, leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Gold) }, shape = RoundedCornerShape(14.dp), colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Gold, unfocusedBorderColor = GoldSoft.copy(alpha = .72f), focusedTextColor = Color.White, unfocusedTextColor = Color.White))
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = !showArchived, onClick = { showArchived = false; notes = db.all(false) }, label = { Text("یادداشت‌ها") })
            FilterChip(selected = showArchived, onClick = { showArchived = true; notes = db.all(true) }, label = { Text("بایگانی") })
        }
        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Bookmarks, null, tint = Gold.copy(alpha = .7f), modifier = Modifier.size(46.dp))
                    Spacer(Modifier.height(10.dp)); Text(if (query.isNotBlank()) "نتیجه‌ای پیدا نشد." else "هنوز یادداشتی ثبت نکرده‌ای.", color = Muted)
                    if (query.isBlank()) Text("اولین یادداشتت را بساز.", color = Gold, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visible.size) { index ->
                    val note = visible[index]
                    GlassCard {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f).clickable { editing = note; editorOpen = true }) {
                                Text(note.title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                Spacer(Modifier.height(5.dp))
                                Text(note.body.ifBlank { "بدون متن" }, color = Muted, fontSize = 12.sp, maxLines = 3)
                                Spacer(Modifier.height(8.dp)); Text(note.category + if (note.location.isNotBlank()) "  •  📍 ${note.location}" else "", color = Gold, fontSize = 10.sp)
                                val related = db.relatedRecords(note.id)
                                if (related.isNotEmpty()) {
                                    Spacer(Modifier.height(5.dp))
                                    Text("مرتبط: " + related.joinToString("، ") { it.title }, color = Muted, fontSize = 10.sp, maxLines = 2)
                                }
                                val attached = db.attachments(note.id)
                                if (attached.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = Gold, modifier = Modifier.size(14.dp))
                                        Text("${attached.size} پیوست", color = Muted, fontSize = 10.sp)
                                        attached.take(2).forEach { file ->
                                            TextButton(onClick = {
                                                runCatching {
                                                    val originalUri = Uri.parse(file.uri)
                                                    val openUri = if (originalUri.scheme == "file") {
                                                        FileProvider.getUriForFile(context, context.packageName + ".files", File(originalUri.path!!))
                                                    } else originalUri
                                                    val extension = file.name.substringAfterLast('.', "").lowercase(Locale.ROOT)
                                                    val guessedType = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension)
                                                    val view = Intent(Intent.ACTION_VIEW).apply {
                                                        setDataAndType(openUri, context.contentResolver.getType(originalUri) ?: guessedType ?: "*/*")
                                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                    }
                                                    context.startActivity(view)
                                                }
                                            }, contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp)) { Text(file.name, color = Gold, fontSize = 9.sp, maxLines = 1) }
                                        }
                                    }
                                }
                            }
                            IconButton(onClick = { db.archive(note.id, !showArchived); refresh() }) { Icon(if (showArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, contentDescription = "بایگانی", tint = Gold) }
                            IconButton(onClick = { db.delete(note.id); refresh() }) { Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف", tint = Color(0xFFE18B80)) }
                        }
                    }
                }
            }
        }
    }
    if (editorOpen) {
        NoteEditor(initial = editing, db = db, onDismiss = { editorOpen = false }, onSave = { title, body, category, location, attachments, audios, related ->
            val savedId = db.save(editing?.id, title, body, category, location)
            db.replaceAttachments(savedId, attachments)
            db.replaceAudios(savedId, audios)
            db.setNoteLinks(savedId, related)
            showArchived = false; notes = db.all(false); query = ""; editorOpen = false
        })
    }
}

@Composable
private fun NoteEditor(initial: MemoryNote?, db: YadmanDatabase, onDismiss: () -> Unit, onSave: (String, String, String, String, List<Pair<String, String>>, List<Pair<String, String>>, List<Pair<String, Long>>) -> Unit) {
    var title by remember(initial?.id) { mutableStateOf(initial?.title ?: "") }
    var body by remember(initial?.id) { mutableStateOf(initial?.body ?: "") }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "عمومی") }
    var location by remember(initial?.id) { mutableStateOf(initial?.location ?: "") }
    val context = LocalContext.current
    val attachments = remember(initial?.id) { mutableStateListOf<Pair<String, String>>().apply {
        initial?.let { db.attachments(it.id).forEach { item -> add(item.uri to item.name) } }
    } }
    val audioFiles = remember(initial?.id) { mutableStateListOf<Pair<String, String>>().apply {
        initial?.let { db.audios(it.id).forEach { item -> add(item.path to item.name) } }
    } }
    val relatedItems = remember { db.allItems() }
    val relatedReminders = remember { db.allReminders() }
    val relatedEvents = remember { db.allEvents() }
    val selectedLinks = remember(initial?.id) { mutableStateListOf<Pair<String, Long>>().apply {
        initial?.let { db.noteLinks(it.id).forEach { link -> add(link) } }
    } }
    var recorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var recording by remember { mutableStateOf(false) }
    var audioError by remember { mutableStateOf<String?>(null) }
    var speechStatus by remember { mutableStateOf<String?>(null) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    var startSpeechAfterPermission by remember { mutableStateOf(false) }
    var speechPermissionGranted by remember { mutableStateOf(false) }
    val speechPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        speechPermissionGranted = granted
        if (granted && startSpeechAfterPermission) {
            if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                runCatching {
                    val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                    speechRecognizer = recognizer
                    recognizer.setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) { speechStatus = "در حال گوش‌دادن…" }
                        override fun onBeginningOfSpeech() { speechStatus = "صحبت کن…" }
                        override fun onRmsChanged(rmsdB: Float) {}
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() { speechStatus = "در حال تبدیل گفتار به متن…" }
                        override fun onError(error: Int) {
                            speechStatus = when (error) {
                                SpeechRecognizer.ERROR_NO_MATCH -> "گفتاری تشخیص داده نشد. دوباره امتحان کن."
                                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "مجوز میکروفون داده نشده است."
                                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "تشخیص گفتار مشغول است؛ کمی بعد تلاش کن."
                                else -> "تشخیص گفتار انجام نشد (کد $error)."
                            }
                            runCatching { recognizer.destroy() }; speechRecognizer = null
                        }
                        override fun onResults(results: Bundle?) {
                            val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                            if (spoken.isNotBlank()) {
                                body = (body.trimEnd() + if (body.isBlank()) "" else "\n" + spoken).trim()
                                speechStatus = "متن به یادداشت اضافه شد."
                            } else speechStatus = "متنی دریافت نشد."
                            runCatching { recognizer.destroy() }; speechRecognizer = null
                        }
                        override fun onPartialResults(partialResults: Bundle?) {}
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
                        putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                    }
                    recognizer.startListening(intent)
                    speechStatus = "در حال آماده‌سازی تشخیص گفتار فارسی آفلاین…"
                }.onFailure { speechStatus = "تشخیص گفتار آفلاین روی این دستگاه در دسترس نیست." }
            } else {
                speechStatus = "تشخیص گفتار آفلاین فارسی در این نسخه اندروید یا دستگاه پشتیبانی نمی‌شود. می‌توانی از ضبط صدا استفاده کنی."
            }
        } else if (!granted) speechStatus = "برای تبدیل گفتار به متن، مجوز میکروفون لازم است."
        startSpeechAfterPermission = false
    }
    var startAfterPermission by remember { mutableStateOf(false) }
    val audioPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && startAfterPermission) {
            val dir = File(context.filesDir, "voice_notes").apply { mkdirs() }
            val output = File(dir, "voice_${System.currentTimeMillis()}.m4a")
            runCatching {
                val r = MediaRecorder()
                r.setAudioSource(MediaRecorder.AudioSource.MIC)
                r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                r.setAudioEncodingBitRate(96000)
                r.setAudioSamplingRate(44100)
                r.setOutputFile(output.absolutePath)
                r.prepare(); r.start()
                recorder = r; recording = true; audioError = null
                audioFiles.add(output.absolutePath to output.name)
            }.onFailure { audioError = "ضبط صدا شروع نشد: ${it.localizedMessage ?: "خطای نامشخص"}"; output.delete() }
        } else if (!granted) audioError = "برای ضبط صدا، مجوز میکروفون لازم است."
        startAfterPermission = false
    }
    fun stopRecording() {
        val active = recorder ?: return
        runCatching { active.stop() }.onFailure { audioError = "فایل ضبط‌شده قابل ذخیره نبود." }
        runCatching { active.reset(); active.release() }
        recorder = null; recording = false
        if (audioFiles.isNotEmpty() && !File(audioFiles.last().first).exists()) audioFiles.removeAt(audioFiles.lastIndex)
    }
    DisposableEffect(Unit) { onDispose {
        if (recording) { runCatching { recorder?.stop() }; runCatching { recorder?.release() }; recorder = null }
        runCatching { speechRecognizer?.cancel(); speechRecognizer?.destroy() }; speechRecognizer = null
    } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) { }
            val name = runCatching {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                }
            }.getOrNull() ?: "پیوست ${attachments.size + 1}"
            if (attachments.none { it.first == uri.toString() }) attachments.add(uri.toString() to name)
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B1B1B),
        title = { Text(if (initial == null) "یادداشت جدید" else "ویرایش یادداشت", color = Gold) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("عنوان") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(body, { body = it }, label = { Text("متن یادداشت") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = {
                        if (Build.VERSION.SDK_INT < 31 || !SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                            speechStatus = "این دستگاه، تشخیص گفتار فارسی کاملاً آفلاین را ارائه نمی‌کند. از ضبط صدا استفاده کن."
                        } else if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                            startSpeechAfterPermission = false
                            // Reuse the permission callback path without showing a permission dialog.
                            if (Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)) {
                                val recognizer = SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
                                speechRecognizer = recognizer
                                recognizer.setRecognitionListener(object : RecognitionListener {
                                    override fun onReadyForSpeech(params: Bundle?) { speechStatus = "در حال گوش‌دادن…" }
                                    override fun onBeginningOfSpeech() { speechStatus = "صحبت کن…" }
                                    override fun onRmsChanged(rmsdB: Float) {}
                                    override fun onBufferReceived(buffer: ByteArray?) {}
                                    override fun onEndOfSpeech() { speechStatus = "در حال تبدیل گفتار به متن…" }
                                    override fun onError(error: Int) { speechStatus = "تشخیص گفتار انجام نشد (کد $error)."; runCatching { recognizer.destroy() }; speechRecognizer = null }
                                    override fun onResults(results: Bundle?) {
                                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                                        if (spoken.isNotBlank()) { body = (body.trimEnd() + if (body.isBlank()) "" else "\n" + spoken).trim(); speechStatus = "متن به یادداشت اضافه شد." } else speechStatus = "متنی دریافت نشد."
                                        runCatching { recognizer.destroy() }; speechRecognizer = null
                                    }
                                    override fun onPartialResults(partialResults: Bundle?) {}
                                    override fun onEvent(eventType: Int, params: Bundle?) {}
                                })
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "fa-IR")
                                }
                                runCatching { recognizer.startListening(intent); speechStatus = "در حال گوش‌دادن…" }.onFailure { speechStatus = "شروع تشخیص گفتار ممکن نشد."; runCatching { recognizer.destroy() }; speechRecognizer = null }
                            }
                        } else {
                            startSpeechAfterPermission = true
                            speechPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                        }
                    }, border = androidx.compose.foundation.BorderStroke(1.dp, Gold)) {
                        Icon(Icons.Rounded.Mic, contentDescription = null, tint = Gold)
                        Spacer(Modifier.width(6.dp))
                        Text("تبدیل گفتار به متن", color = Gold)
                    }
                    Spacer(Modifier.width(8.dp))
                    if (speechRecognizer != null) TextButton(onClick = { runCatching { speechRecognizer?.stopListening() }; speechStatus = "در حال پایان…" }) { Text("پایان", color = Gold) }
                }
                speechStatus?.let { Text(it, color = Muted, fontSize = 11.sp) }
                OutlinedTextField(category, { category = it }, label = { Text("دسته‌بندی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(location, { location = it }, label = { Text("مکان مرتبط (مثلاً اتاق، کمد یا آدرس)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AttachFile, contentDescription = null, tint = Gold)
                    Spacer(Modifier.width(6.dp))
                    Text("پیوست‌ها", color = Gold, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = { picker.launch(arrayOf("image/*", "application/pdf", "text/*", "application/*")) }) { Text("افزودن فایل", color = Gold) }
                }
                if (attachments.isEmpty()) Text("هنوز فایلی اضافه نشده است.", color = Muted, fontSize = 11.sp)
                attachments.forEachIndexed { index, item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.InsertDriveFile, contentDescription = null, tint = Muted, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(item.second, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        IconButton(onClick = { attachments.removeAt(index) }) { Icon(Icons.Rounded.Close, contentDescription = "حذف پیوست", tint = Color(0xFFE18B80)) }
                    }
                }
                Divider(color = Color.DarkGray)
                Text("ارتباط با اطلاعات دیگر", color = Gold, fontWeight = FontWeight.SemiBold)
                Text("یادداشت را به وسیله، یادآور یا رویداد مرتبط کن.", color = Muted, fontSize = 11.sp)
                if (relatedItems.isNotEmpty()) {
                    Text("وسایل", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    relatedItems.forEach { item ->
                        Row(Modifier.fillMaxWidth().clickable {
                            val link = "item" to item.id
                            if (selectedLinks.contains(link)) selectedLinks.remove(link) else selectedLinks.add(link)
                        }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = selectedLinks.contains("item" to item.id), onCheckedChange = { checked ->
                                val link = "item" to item.id
                                if (checked && !selectedLinks.contains(link)) selectedLinks.add(link) else if (!checked) selectedLinks.remove(link)
                            }, colors = CheckboxDefaults.colors(checkedColor = Gold))
                            Text(item.name + if (item.location.isNotBlank()) " • ${item.location}" else "", color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
                if (relatedReminders.isNotEmpty()) {
                    Text("یادآورها", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    relatedReminders.forEach { reminder ->
                        Row(Modifier.fillMaxWidth().clickable {
                            val link = "reminder" to reminder.id
                            if (selectedLinks.contains(link)) selectedLinks.remove(link) else selectedLinks.add(link)
                        }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = selectedLinks.contains("reminder" to reminder.id), onCheckedChange = { checked ->
                                val link = "reminder" to reminder.id
                                if (checked && !selectedLinks.contains(link)) selectedLinks.add(link) else if (!checked) selectedLinks.remove(link)
                            }, colors = CheckboxDefaults.colors(checkedColor = Gold))
                            Text(reminder.title, color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
                if (relatedEvents.isNotEmpty()) {
                    Text("رویدادها", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    relatedEvents.forEach { event ->
                        Row(Modifier.fillMaxWidth().clickable {
                            val link = "event" to event.id
                            if (selectedLinks.contains(link)) selectedLinks.remove(link) else selectedLinks.add(link)
                        }.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = selectedLinks.contains("event" to event.id), onCheckedChange = { checked ->
                                val link = "event" to event.id
                                if (checked && !selectedLinks.contains(link)) selectedLinks.add(link) else if (!checked) selectedLinks.remove(link)
                            }, colors = CheckboxDefaults.colors(checkedColor = Gold))
                            Text(event.title, color = Color.White, fontSize = 12.sp)
                        }
                    }
                }
                Divider(color = Color.DarkGray)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Mic, contentDescription = null, tint = Gold)
                    Spacer(Modifier.width(6.dp))
                    Text("یادداشت صوتی", color = Gold, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = {
                            if (recording) stopRecording()
                            else {
                                startAfterPermission = true
                                if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                                    audioPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                                } else audioPermission.launch(android.Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = if (recording) Color(0xFF8B3434) else Gold, contentColor = if (recording) Color.White else Color.Black)
                    ) { Text(if (recording) "پایان ضبط" else "شروع ضبط") }
                }
                audioError?.let { Text(it, color = Color(0xFFFF9B91), fontSize = 11.sp) }
                if (audioFiles.isEmpty()) Text("هنوز صدایی ضبط نشده است.", color = Muted, fontSize = 11.sp)
                audioFiles.forEachIndexed { index, item ->
                    var playing by remember(item.first) { mutableStateOf(false) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = Gold, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(item.second, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        IconButton(onClick = {
                            runCatching {
                                val player = MediaPlayer()
                                player.setDataSource(item.first)
                                player.setOnCompletionListener { it.release(); playing = false }
                                player.prepare(); player.start(); playing = true
                            }.onFailure { audioError = "این فایل صوتی قابل پخش نیست." }
                        }) { Icon(if (playing) Icons.Rounded.PlayArrow else Icons.Rounded.PlayCircle, contentDescription = "پخش", tint = Gold) }
                        IconButton(onClick = { audioFiles.removeAt(index); if (File(item.first).parentFile?.name == "voice_notes") File(item.first).delete() }) {
                            Icon(Icons.Rounded.Close, contentDescription = "حذف صدا", tint = Color(0xFFE18B80))
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { if (title.isNotBlank() && !recording) onSave(title, body, category, location, attachments.toList(), audioFiles.toList(), selectedLinks.toList()) }, enabled = title.isNotBlank() && !recording) { Text("ذخیره", color = Gold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف", color = Muted) } }
    )
}


@Composable
private fun toAsciiDigits(value: String): String = value
    .replace('۰', '0').replace('۱', '1').replace('۲', '2').replace('۳', '3').replace('۴', '4')
    .replace('۵', '5').replace('۶', '6').replace('۷', '7').replace('۸', '8').replace('۹', '9')
    .replace('٠', '0').replace('١', '1').replace('٢', '2').replace('٣', '3').replace('٤', '4')
    .replace('٥', '5').replace('٦', '6').replace('٧', '7').replace('٨', '8').replace('٩', '9')

private fun toPersianDigits(value: String): String = value.map { ch ->
    if (ch in '0'..'9') ('۰'.code + (ch.code - '0'.code)).toChar() else ch
}.joinToString("")

private fun formatPersianDateTime(timestamp: Long): String {
    val cal = IcuCalendar.getInstance(Locale.forLanguageTag("fa-IR-u-ca-persian")).apply { timeInMillis = timestamp }
    return toPersianDigits(String.format(Locale.US, "%04d/%02d/%02d - %02d:%02d",
        cal.get(IcuCalendar.YEAR), cal.get(IcuCalendar.MONTH) + 1, cal.get(IcuCalendar.DAY_OF_MONTH),
        cal.get(IcuCalendar.HOUR_OF_DAY), cal.get(IcuCalendar.MINUTE)))
}

@Composable
private fun RemindersScreen(db: YadmanDatabase) {
    val context = LocalContext.current
    var reminders by remember { mutableStateOf(db.allReminders()) }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var daily by remember { mutableStateOf(false) }
    var selectedAt by remember { mutableLongStateOf(System.currentTimeMillis() + 60 * 60 * 1000L) }
    var showPersianDatePicker by remember { mutableStateOf(false) }
    var saveError by remember { mutableStateOf("") }
    var yearText by remember(selectedAt, showPersianDatePicker) {
        val cal = IcuCalendar.getInstance(Locale.forLanguageTag("fa-IR-u-ca-persian")).apply { timeInMillis = selectedAt }
        mutableStateOf(cal.get(IcuCalendar.YEAR).toString())
    }
    var monthText by remember(selectedAt, showPersianDatePicker) {
        val cal = IcuCalendar.getInstance(Locale.forLanguageTag("fa-IR-u-ca-persian")).apply { timeInMillis = selectedAt }
        mutableStateOf((cal.get(IcuCalendar.MONTH) + 1).toString())
    }
    var dayText by remember(selectedAt, showPersianDatePicker) {
        val cal = IcuCalendar.getInstance(Locale.forLanguageTag("fa-IR-u-ca-persian")).apply { timeInMillis = selectedAt }
        mutableStateOf(cal.get(IcuCalendar.DAY_OF_MONTH).toString())
    }
    fun refresh() { reminders = db.allReminders() }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("یادآورهای من", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("یادآوری‌ها روی همین گوشی و بدون اینترنت ذخیره و زمان‌بندی می‌شوند.", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(14.dp))
        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it; saveError = "" }, label = { Text("عنوان یادآوری") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("توضیحات (اختیاری)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                OutlinedButton(onClick = { showPersianDatePicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.CalendarMonth, null, tint = Gold); Spacer(Modifier.width(8.dp))
                    Text("تاریخ و ساعت شمسی: ${formatPersianDateTime(selectedAt)}", color = Gold)
                }
                if (showPersianDatePicker) {
                    AlertDialog(
                        onDismissRequest = { showPersianDatePicker = false },
                        title = { Text("انتخاب تاریخ شمسی", color = Color.White) },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("سال، ماه و روز را به تقویم شمسی وارد کن.", color = Muted, fontSize = 12.sp)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    OutlinedTextField(value = yearText, onValueChange = { yearText = it.filter(Char::isDigit).take(4) }, label = { Text("سال") }, singleLine = true, modifier = Modifier.weight(1.2f))
                                    OutlinedTextField(value = monthText, onValueChange = { monthText = it.filter(Char::isDigit).take(2) }, label = { Text("ماه") }, singleLine = true, modifier = Modifier.weight(0.8f))
                                    OutlinedTextField(value = dayText, onValueChange = { dayText = it.filter(Char::isDigit).take(2) }, label = { Text("روز") }, singleLine = true, modifier = Modifier.weight(0.8f))
                                }
                            }
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                try {
                                    val y = toAsciiDigits(yearText).toInt()
                                    val m = toAsciiDigits(monthText).toInt()
                                    val d = toAsciiDigits(dayText).toInt()
                                    require(m in 1..12 && d in 1..31)
                                    val chosen = IcuCalendar.getInstance(Locale.forLanguageTag("fa-IR-u-ca-persian")).apply {
                                        isLenient = false
                                        timeInMillis = selectedAt
                                        set(IcuCalendar.YEAR, y)
                                        set(IcuCalendar.MONTH, m - 1)
                                        set(IcuCalendar.DAY_OF_MONTH, d)
                                    }
                                    val newAt = chosen.timeInMillis
                                    require(newAt > System.currentTimeMillis()) { "تاریخ باید در آینده باشد." }
                                    val old = Calendar.getInstance().apply { timeInMillis = selectedAt }
                                    val next = Calendar.getInstance().apply { timeInMillis = newAt }
                                    next.set(Calendar.HOUR_OF_DAY, old.get(Calendar.HOUR_OF_DAY))
                                    next.set(Calendar.MINUTE, old.get(Calendar.MINUTE))
                                    next.set(Calendar.SECOND, 0); next.set(Calendar.MILLISECOND, 0)
                                    selectedAt = next.timeInMillis
                                    showPersianDatePicker = false
                                    saveError = ""
                                } catch (_: Exception) {
                                    saveError = "تاریخ شمسی معتبر نیست یا در گذشته است."
                                }
                            }) { Text("تأیید", color = Gold) }
                        },
                        dismissButton = { TextButton(onClick = { showPersianDatePicker = false }) { Text("انصراف") } },
                        containerColor = Surface
                    )
                }
                OutlinedButton(onClick = {
                    val cal = Calendar.getInstance().apply { timeInMillis = selectedAt }
                    TimePickerDialog(context, { _, h, min ->
                        val chosen = Calendar.getInstance().apply {
                            timeInMillis = selectedAt
                            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, min)
                            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        }
                        selectedAt = chosen.timeInMillis
                    }, cal.get(Calendar.HOUR_OF_DAY), cal.get(Calendar.MINUTE), true).show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Schedule, null, tint = Gold); Spacer(Modifier.width(8.dp))
                    Text("انتخاب ساعت", color = Gold)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = daily, onCheckedChange = { daily = it }, colors = CheckboxDefaults.colors(checkedColor = Gold))
                    Text("تکرار روزانه", color = Color.White, fontSize = 13.sp)
                }
                if (saveError.isNotBlank()) Text(saveError, color = Color(0xFFE18B80), fontSize = 12.sp)
                Button(onClick = {
                    saveError = ""
                    try {
                        require(title.isNotBlank()) { "عنوان یادآور را وارد کن." }
                        require(selectedAt > System.currentTimeMillis()) { "زمان یادآور باید در آینده باشد." }
                        createReminderChannel(context)
                        val id = db.saveReminder(title.trim(), note.trim(), selectedAt, daily)
                        check(id > 0L) { "ذخیره‌سازی در پایگاه داده انجام نشد." }
                        scheduleReminder(context, StoredReminder(id, title.trim(), note.trim(), selectedAt, daily, true))
                        refresh()
                        title = ""; note = ""; daily = false
                        saveError = "یادآور با موفقیت ذخیره شد."
                        if (Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
                            context is ComponentActivity) {
                            context.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 501)
                        }
                    } catch (e: Exception) {
                        saveError = e.message ?: "ذخیره یادآور ناموفق بود."
                    }
                }, enabled = title.isNotBlank() && selectedAt > System.currentTimeMillis(), modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) {
                    Icon(Icons.Rounded.AddAlarm, null); Spacer(Modifier.width(6.dp)); Text("ثبت و زمان‌بندی")
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("فهرست یادآورها", color = Gold, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        if (reminders.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text("هنوز یادآوری ثبت نکرده‌ای.", color = Muted) }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp), contentPadding = PaddingValues(bottom = 18.dp)) {
                items(reminders.size) { index ->
                    val item = reminders[index]
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(item.title, color = Color.White, fontWeight = FontWeight.Bold)
                                if (item.note.isNotBlank()) Text(item.note, color = Muted, fontSize = 12.sp)
                                Text(formatPersianDateTime(item.triggerAt) +
                                    if (item.repeatDaily) " • هر روز" else if (item.enabled) "" else " • انجام‌شده", color = Gold, fontSize = 11.sp)
                            }
                            IconButton(onClick = { cancelReminder(context, item.id); db.deleteReminder(item.id); refresh() }) {
                                Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFE18B80))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarScreen(db: YadmanDatabase) {
    val context = LocalContext.current
    var events by remember { mutableStateOf(db.allEvents()) }
    var selectedAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var title by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var attachReminder by remember { mutableStateOf(true) }
    val selectedDate = remember(selectedAt) {
        val pc = IcuCalendar.getInstance(Locale.forLanguageTag("fa-IR-u-ca-persian")).apply { timeInMillis = selectedAt }
        "${pc.get(IcuCalendar.YEAR)}/${(pc.get(IcuCalendar.MONTH) + 1).toString().padStart(2, '0')}/${pc.get(IcuCalendar.DAY_OF_MONTH).toString().padStart(2, '0')}"
    }
    val gregorianDate = remember(selectedAt) {
        SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(selectedAt))
    }
    fun refresh() { events = db.allEvents() }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("تقویم من", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("نمایش هم‌زمان تاریخ شمسی و میلادی؛ رویدادها روی همین گوشی ذخیره می‌شوند.", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        GlassCard {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("تاریخ انتخاب‌شده", color = Gold, fontWeight = FontWeight.Bold)
                Text("شمسی: $selectedDate", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                Text("میلادی: $gregorianDate", color = Muted, fontSize = 12.sp)
                OutlinedButton(onClick = {
                    val c = Calendar.getInstance().apply { timeInMillis = selectedAt }
                    DatePickerDialog(context, { _, y, m, d ->
                        val chosen = Calendar.getInstance().apply { timeInMillis = selectedAt; set(y, m, d) }
                        selectedAt = chosen.timeInMillis
                    }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
                }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.CalendarMonth, null, tint = Gold)
                    Spacer(Modifier.width(8.dp)); Text("انتخاب تاریخ", color = Gold)
                }
                OutlinedTextField(title, { title = it }, label = { Text("عنوان رویداد") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(note, { note = it }, label = { Text("توضیحات (اختیاری)") }, modifier = Modifier.fillMaxWidth(), minLines = 2)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = attachReminder, onCheckedChange = { attachReminder = it }, colors = CheckboxDefaults.colors(checkedColor = Gold))
                    Text("ساخت یادآور هم‌زمان با رویداد", color = Color.White, fontSize = 12.sp)
                }
                Button(onClick = {
                    if (title.isNotBlank() && selectedAt > System.currentTimeMillis()) {
                        var reminderId: Long? = null
                        if (attachReminder && selectedAt > System.currentTimeMillis()) {
                            createReminderChannel(context)
                            val id = db.saveReminder(title, note, selectedAt, false)
                            reminderId = id
                            scheduleReminder(context, StoredReminder(id, title, note, selectedAt, false, true))
                            if (Build.VERSION.SDK_INT >= 33 && context is ComponentActivity &&
                                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                                context.requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 502)
                            }
                        }
                        db.saveEvent(title, note, selectedAt, reminderId)
                        title = ""; note = ""; refresh()
                    }
                }, enabled = title.isNotBlank(), modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black)) {
                    Icon(Icons.Rounded.EventAvailable, null); Spacer(Modifier.width(6.dp)); Text("ثبت رویداد")
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Text("رویدادهای ثبت‌شده", color = Gold, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(7.dp))
        if (events.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) { Text("هنوز رویدادی ثبت نشده است.", color = Muted) }
        } else {
            LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = 16.dp)) {
                items(events.size) { index ->
                    val event = events[index]
                    GlassCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(event.title, color = Color.White, fontWeight = FontWeight.Bold)
                                Text(SimpleDateFormat("yyyy/MM/dd - HH:mm", Locale("fa")).format(Date(event.at)), color = Gold, fontSize = 11.sp)
                                val pc = remember(event.at) { IcuCalendar.getInstance(Locale.forLanguageTag("fa-IR-u-ca-persian")).apply { timeInMillis = event.at } }
                                Text("شمسی: ${pc.get(IcuCalendar.YEAR)}/${pc.get(IcuCalendar.MONTH) + 1}/${pc.get(IcuCalendar.DAY_OF_MONTH)}", color = Muted, fontSize = 10.sp)
                                if (event.note.isNotBlank()) Text(event.note, color = Muted, fontSize = 12.sp)
                                if (event.reminderId != null) Text("یادآور متصل است", color = GoldSoft, fontSize = 10.sp)
                            }
                            IconButton(onClick = {
                                event.reminderId?.let { cancelReminder(context, it); db.deleteReminder(it) }
                                db.deleteEvent(event.id); refresh()
                            }) { Icon(Icons.Rounded.DeleteOutline, null, tint = Color(0xFFE18B80)) }
                        }
                    }
                }
            }
        }
    }
}

private data class SearchHit(
    val kind: String,
    val title: String,
    val detail: String,
    val destination: Page,
    val id: Long
)

@Composable
private fun SearchScreen(db: YadmanDatabase, onOpen: (Page) -> Unit) {
    var query by remember { mutableStateOf("") }
    val normalized = normalizePersian(query.trim())
    val hits = remember(query, db) {
        if (normalized.isBlank()) emptyList() else buildList {
            db.all(includeArchived = true).forEach { n ->
                if (normalizePersian("${n.title} ${n.body} ${n.category} ${n.location}").contains(normalized))
                    add(SearchHit(if (n.archived) "یادداشت بایگانی‌شده" else "یادداشت", n.title,
                        listOf(n.category, n.body).filter { it.isNotBlank() }.joinToString(" • "), Page.Memory, n.id))
            }
            db.allItems().forEach { item ->
                if (normalizePersian("${item.name} ${item.location} ${item.category} ${item.details}").contains(normalized))
                    add(SearchHit("وسیله", item.name,
                        listOf(item.location, item.category, item.details).filter { it.isNotBlank() }.joinToString(" • "), Page.Items, item.id))
            }
            db.allReminders().forEach { reminder ->
                if (normalizePersian("${reminder.title} ${reminder.note}").contains(normalized))
                    add(SearchHit("یادآور", reminder.title, reminder.note, Page.Reminders, reminder.id))
            }
            db.allEvents().forEach { event ->
                if (normalizePersian("${event.title} ${event.note}").contains(normalized))
                    add(SearchHit("رویداد", event.title, event.note, Page.Calendar, event.id))
            }
        }
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Text("جست‌وجوی سراسری", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("در یادداشت‌ها، وسایل، یادآورها و رویدادها بگرد.", color = Muted, fontSize = 11.sp)
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(),
            singleLine = true, placeholder = { Text("چی رو می‌خوای پیدا کنی؟") },
            leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Gold) },
            trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) {
                Icon(Icons.Rounded.Close, "پاک کردن", tint = Muted)
            } }, shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Gold,
                unfocusedBorderColor = GoldSoft.copy(alpha = .72f), focusedTextColor = Color.White,
                unfocusedTextColor = Color.White, cursorColor = Gold)
        )
        Spacer(Modifier.height(12.dp))
        when {
            query.isBlank() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.ManageSearch, null, tint = Gold, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(8.dp)); Text("جست‌وجو را شروع کن", color = Muted)
                }
            }
            hits.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("نتیجه‌ای پیدا نشد.", color = Muted)
            }
            else -> LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp),
                contentPadding = PaddingValues(bottom = 20.dp)) {
                item { Text("${hits.size} نتیجه پیدا شد", color = Gold, fontSize = 12.sp) }
                items(hits.size) { index ->
                    val hit = hits[index]
                    GlassCard {
                        Row(Modifier.fillMaxWidth().clickable { onOpen(hit.destination) },
                            verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(hit.kind, color = GoldSoft, fontSize = 10.sp)
                                Spacer(Modifier.height(3.dp))
                                Text(hit.title, color = Color.White, fontWeight = FontWeight.Bold)
                                if (hit.detail.isNotBlank()) Text(hit.detail, color = Muted,
                                    fontSize = 11.sp, maxLines = 2)
                            }
                            Icon(Icons.Rounded.ChevronLeft, null, tint = Gold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ItemsScreen(db: YadmanDatabase) {
    var items by remember { mutableStateOf(db.allItems()) }
    var query by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf<StoredItem?>(null) }
    var editorOpen by remember { mutableStateOf(false) }
    fun refresh() { items = db.allItems() }
    val visible = items.filter {
        query.isBlank() || normalizePersian(it.name + " " + it.location + " " + it.category + " " + it.details)
            .contains(normalizePersian(query))
    }
    Column(Modifier.fillMaxSize().padding(horizontal = 18.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("وسایل من", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("${db.itemCount()} وسیله ذخیره‌شده", color = Muted, fontSize = 11.sp)
            }
            Button(onClick = { editing = null; editorOpen = true }, colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Color.Black), shape = RoundedCornerShape(13.dp)) {
                Icon(Icons.Rounded.Add, null); Text("ثبت وسیله")
            }
        }
        Spacer(Modifier.height(14.dp))
        OutlinedTextField(
            value = query, onValueChange = { query = it }, modifier = Modifier.fillMaxWidth(), singleLine = true,
            placeholder = { Text("جست‌وجوی وسیله یا محل نگهداری...") }, leadingIcon = { Icon(Icons.Rounded.Search, null, tint = Gold) },
            shape = RoundedCornerShape(14.dp), colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Gold, unfocusedBorderColor = GoldSoft.copy(alpha = .72f),
                focusedTextColor = Color.White, unfocusedTextColor = Color.White
            )
        )
        Spacer(Modifier.height(12.dp))
        if (visible.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Rounded.Inventory2, null, tint = Gold.copy(alpha = .7f), modifier = Modifier.size(46.dp))
                    Spacer(Modifier.height(10.dp))
                    Text(if (query.isNotBlank()) "وسیله‌ای با این مشخصات پیدا نشد." else "هنوز وسیله‌ای ثبت نکرده‌ای.", color = Muted)
                    if (query.isBlank()) Text("وسایلت و محل نگهداری‌شان را ثبت کن.", color = Gold, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(contentPadding = PaddingValues(bottom = 20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visible.size) { index ->
                    val item = visible[index]
                    GlassCard {
                        Row(verticalAlignment = Alignment.Top) {
                            Column(Modifier.weight(1f).clickable { editing = item; editorOpen = true }) {
                                Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                if (item.location.isNotBlank()) {
                                    Spacer(Modifier.height(5.dp))
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Rounded.Place, null, tint = Gold, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(item.location, color = Gold, fontSize = 12.sp)
                                    }
                                }
                                if (item.details.isNotBlank()) {
                                    Spacer(Modifier.height(6.dp))
                                    Text(item.details, color = Muted, fontSize = 12.sp, maxLines = 3)
                                }
                                Spacer(Modifier.height(7.dp)); Text(item.category, color = Muted, fontSize = 10.sp)
                            }
                            IconButton(onClick = { db.deleteItem(item.id); refresh() }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "حذف وسیله", tint = Color(0xFFE18B80))
                            }
                        }
                    }
                }
            }
        }
    }
    if (editorOpen) {
        ItemEditor(initial = editing, onDismiss = { editorOpen = false }, onSave = { name, location, category, details ->
            db.saveItem(editing?.id, name, location, category, details)
            refresh(); query = ""; editorOpen = false
        })
    }
}

@Composable
private fun ItemEditor(
    initial: StoredItem?, onDismiss: () -> Unit,
    onSave: (String, String, String, String) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var location by remember(initial?.id) { mutableStateOf(initial?.location ?: "") }
    var category by remember(initial?.id) { mutableStateOf(initial?.category ?: "عمومی") }
    var details by remember(initial?.id) { mutableStateOf(initial?.details ?: "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1B1B1B),
        title = { Text(if (initial == null) "ثبت وسیله جدید" else "ویرایش وسیله", color = Gold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("نام وسیله") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(location, { location = it }, label = { Text("محل نگهداری") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(category, { category = it }, label = { Text("دسته‌بندی") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(details, { details = it }, label = { Text("توضیحات") }, modifier = Modifier.fillMaxWidth(), minLines = 3)
            }
        },
        confirmButton = { TextButton(onClick = { if (name.isNotBlank()) onSave(name, location, category, details) }, enabled = name.isNotBlank()) { Text("ذخیره", color = Gold) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("انصراف", color = Muted) } }
    )
}