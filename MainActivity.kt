package com.optomaster.myra

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Bundle
import android.provider.AlarmClock
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch
import java.util.Locale

private val Bg = Color(0xFF090713)
private val Panel = Color(0xFF1B1530)
private val Purple = Color(0xFF9B65FF)
private val Aqua = Color(0xFF65DDE8)

class MainActivity : ComponentActivity() {
    private lateinit var prefs: SecurePrefs
    private lateinit var ai: AiClients
    private var torchOn = false
    private val speechLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) handleVoiceCommand(spoken)
    }
    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = SecurePrefs(this)
        ai = AiClients(this)
        val batteryWork = androidx.work.PeriodicWorkRequestBuilder<BatteryMonitorWorker>(15, java.util.concurrent.TimeUnit.MINUTES).build()
        androidx.work.WorkManager.getInstance(this).enqueueUniquePeriodicWork(
            "myra_battery_monitor",
            androidx.work.ExistingPeriodicWorkPolicy.KEEP,
            batteryWork
        )
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Purple, secondary = Aqua, background = Bg, surface = Panel)) {
                MyraScreen(
                    prefs = prefs,
                    onAsk = { q, reply -> lifecycleScope.launch {
                        val answer = runCatching { ai.askGemini("You are MYRA, a helpful, warm, concise Hindi-English phone assistant. User said: $q") }
                            .getOrElse { "Connection error: ${it.message}" }
                        reply(answer)
                    } },
                    onSpeak = { text -> lifecycleScope.launch {
                        runCatching { ai.speakElevenLabs(text) }.onFailure {
                            android.speech.tts.TextToSpeech(this@MainActivity) { status ->
                                if (status == android.speech.tts.TextToSpeech.SUCCESS) {
                                    // Fallback is intentionally not auto-started; show ElevenLabs setup error in UI.
                                }
                            }
                        }
                    } },
                    onMic = { startSpeechInput() },
                    onPermission = { requestPermissionsForFeatures() },
                    onNotificationSettings = { startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")) },
                    onTorch = { toggleTorch() },
                    onAlarm = { openAlarm() },
                    onBattery = { batteryLevel() },
                    onCamera = { startActivity(Intent(this, CameraPreviewActivity::class.java)) },
                    onWakeWord = { startWakeWord(prefs.get("picovoice_key")) },
                    onStopWakeWord = { stopService(Intent(this, WakeWordService::class.java)) },
                    onOwnerVerify = { verifyOwner() }
                )
            }
        }
    }

    private fun verifyOwner() {
        val prompt = androidx.biometric.BiometricPrompt(
            this,
            ContextCompat.getMainExecutor(this),
            object : androidx.biometric.BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: androidx.biometric.BiometricPrompt.AuthenticationResult) {
                    android.widget.Toast.makeText(this@MainActivity, "Owner verified on this device", android.widget.Toast.LENGTH_SHORT).show()
                }
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    android.widget.Toast.makeText(this@MainActivity, "Verification cancelled or unavailable", android.widget.Toast.LENGTH_SHORT).show()
                }
            }
        )
        val info = androidx.biometric.BiometricPrompt.PromptInfo.Builder()
            .setTitle("Verify MYRA owner")
            .setSubtitle("Use your device's enrolled biometric or screen lock")
            .setAllowedAuthenticators(
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            ).build()
        prompt.authenticate(info)
    }

    private fun startWakeWord(key: String) {
        if (key.isBlank()) return
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissionsForFeatures(); return
        }
        val intent = Intent(this, WakeWordService::class.java).putExtra("access_key", key)
        ContextCompat.startForegroundService(this, intent)
    }

    private fun startSpeechInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
            putExtra(RecognizerIntent.EXTRA_PROMPT, "MYRA ko boliye...")
        }
        runCatching { speechLauncher.launch(intent) }
    }

    private fun handleVoiceCommand(text: String) {
        val s = text.lowercase(Locale.ROOT)
        when {
            "torch on" in s || "flashlight on" in s || "टॉर्च चालू" in s -> toggleTorch(true)
            "torch off" in s || "flashlight off" in s || "टॉर्च बंद" in s -> toggleTorch(false)
            "alarm" in s || "अलार्म" in s -> openAlarm()
            "camera" in s || "कैमरा" in s -> openCamera()
            else -> { /* Spoken prompt can be entered in the chat UI; no hidden action execution. */ }
        }
    }

    private fun requestPermissionsForFeatures() {
        val p = mutableListOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.CAMERA)
        if (android.os.Build.VERSION.SDK_INT >= 33) p += Manifest.permission.POST_NOTIFICATIONS
        permissionLauncher.launch(p.toTypedArray())
    }

    private fun toggleTorch(force: Boolean? = null) {
        val manager = getSystemService(CameraManager::class.java)
        val id = manager.cameraIdList.firstOrNull { manager.getCameraCharacteristics(it).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
        if (id != null) runCatching { torchOn = force ?: !torchOn; manager.setTorchMode(id, torchOn) }
    }

    private fun openAlarm() {
        runCatching { startActivity(Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_SKIP_UI, false)) }
    }

    private fun openCamera() {
        runCatching { startActivity(Intent("android.media.action.IMAGE_CAPTURE")) }
    }

    private fun batteryLevel(): Int {
        val bm = getSystemService(BATTERY_SERVICE) as BatteryManager
        return bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY).coerceIn(0, 100)
    }
}

@Composable
private fun MyraScreen(
    prefs: SecurePrefs,
    onAsk: (String, (String) -> Unit) -> Unit,
    onSpeak: (String) -> Unit,
    onMic: () -> Unit,
    onPermission: () -> Unit,
    onNotificationSettings: () -> Unit,
    onTorch: () -> Unit,
    onAlarm: () -> Unit,
    onBattery: () -> Int,
    onCamera: () -> Unit,
    onWakeWord: () -> Unit,
    onStopWakeWord: () -> Unit,
    onOwnerVerify: () -> Unit
) {
    var setup by remember { mutableStateOf(prefs.get("setup_done") != "yes") }
    var owner by remember { mutableStateOf(prefs.get("owner_name")) }
    var callName by remember { mutableStateOf(prefs.get("call_name")) }
    var gemini by remember { mutableStateOf(prefs.get("gemini_key")) }
    var eleven by remember { mutableStateOf(prefs.get("eleven_key")) }
    var voiceId by remember { mutableStateOf(prefs.get("voice_id")) }
    var picoKey by remember { mutableStateOf(prefs.get("picovoice_key")) }
    var readAloud by remember { mutableStateOf(prefs.getBoolean("read_notifications_aloud", false)) }
    var prompt by remember { mutableStateOf("") }
    var answer by remember { mutableStateOf("Namaste! Main MYRA hoon. Aap mujhse Hindi ya English mein baat kar sakte hain.") }
    var busy by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var noticeVersion by remember { mutableIntStateOf(0) }
    var notificationsEnabled by remember { mutableStateOf(false) }
    val battery = remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        NoticeStore.onChanged = { noticeVersion++ }
        onDispose { NoticeStore.onChanged = null }
    }

    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Bg, Color(0xFF21113A), Bg)))) {
        Column(Modifier.fillMaxSize().padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("MYRA", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Black, color = Color.White)
                    Text("YOUR PERSONAL AI", color = Aqua, style = MaterialTheme.typography.labelMedium)
                }
                IconButton(onClick = { showSettings = true }) { Icon(Icons.Default.Settings, "Settings", tint = Color.White) }
            }
            Spacer(Modifier.height(14.dp))
            if (setup) {
                Text("MYRA Setup", color = Color.White, style = MaterialTheme.typography.headlineSmall)
                Text("Owner details aur API credentials set karein. Keys encrypted local preferences mein store hoti hain.", color = Color.LightGray)
                Spacer(Modifier.height(10.dp))
                Field("Aapka naam", owner) { owner = it }
                Field("MYRA aapko kis naam se bulaye?", callName) { callName = it }
                Field("Gemini API Key", gemini, true) { gemini = it }
                Field("ElevenLabs API Key", eleven, true) { eleven = it }
                Field("ElevenLabs Voice ID", voiceId) { voiceId = it }
                Field("Picovoice AccessKey (Hey Myra)", picoKey, true) { picoKey = it }
                Text("Hey Myra ke liye Picovoice Console se custom hey_myra.ppn model bhi app/src/main/assets mein add karna hoga.", color = Color(0xFFFFD28A), style = MaterialTheme.typography.bodySmall)
                Button(onClick = {
                    prefs.put("owner_name", owner); prefs.put("call_name", callName)
                    prefs.put("gemini_key", gemini); prefs.put("eleven_key", eleven); prefs.put("voice_id", voiceId)
                    prefs.put("picovoice_key", picoKey)
                    prefs.put("setup_done", "yes"); setup = false
                }, enabled = owner.isNotBlank() && callName.isNotBlank(), modifier = Modifier.fillMaxWidth()) {
                    Text("Save setup")
                }
                Text("API usage may incur charges. Never share your keys or install APKs from unknown sources.", color = Color(0xFFFFD28A), style = MaterialTheme.typography.bodySmall)
            } else {
                Text("Hello, ${callName.ifBlank { owner }}", color = Color.White, style = MaterialTheme.typography.titleLarge)
                Text("Aaj main aapki kya madad karun?", color = Color.LightGray)
                Spacer(Modifier.height(14.dp))
                Box(Modifier.fillMaxWidth().background(Panel, RoundedCornerShape(22.dp)).padding(18.dp)) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Box(Modifier.size(104.dp).background(Brush.radialGradient(listOf(Purple, Color(0xFF38205E), Color.Transparent)), CircleShape), contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.GraphicEq, null, tint = Color.White, modifier = Modifier.size(48.dp))
                        }
                        Text("MYRA AI", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Voice input is user-initiated", color = Aqua, style = MaterialTheme.typography.labelSmall)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickButton("Mic", Icons.Default.Mic, Modifier.weight(1f), onMic)
                    QuickButton("Torch", Icons.Default.FlashlightOn, Modifier.weight(1f), onTorch)
                    QuickButton("Alarm", Icons.Default.Alarm, Modifier.weight(1f), onAlarm)
                    QuickButton("Camera", Icons.Default.CameraAlt, Modifier.weight(1f), onCamera)
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onPermission, modifier = Modifier.weight(1f)) { Text("Permissions") }
                    OutlinedButton(onClick = onNotificationSettings, modifier = Modifier.weight(1f)) { Text("Notification access") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = onWakeWord, modifier = Modifier.weight(1f)) { Text("Start Hey Myra") }
                    OutlinedButton(onClick = onStopWakeWord, modifier = Modifier.weight(1f)) { Text("Stop listening") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onOwnerVerify, modifier = Modifier.weight(1f)) { Text("Verify owner") }
                    OutlinedButton(onClick = onCamera, modifier = Modifier.weight(1f)) { Text("Open live camera") }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Read new notifications aloud", color = Color.White, modifier = Modifier.weight(1f))
                    Switch(checked = readAloud, onCheckedChange = {
                        readAloud = it
                        prefs.putBoolean("read_notifications_aloud", it)
                    })
                }
                Card(colors = CardDefaults.cardColors(containerColor = Panel), modifier = Modifier.fillMaxWidth().weight(1f)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Conversation", color = Aqua, fontWeight = FontWeight.Bold)
                        Text(answer, color = Color.White, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
                        OutlinedTextField(
                            value = prompt, onValueChange = { prompt = it }, modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Myra se kuch poochiye...") }
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Button(onClick = {
                                val q = prompt.trim()
                                if (q.isNotEmpty()) { busy = true; answer = "MYRA soch rahi hai..."; onAsk(q) { answer = it; busy = false } }
                            }, enabled = !busy && prompt.isNotBlank(), modifier = Modifier.weight(1f)) {
                                Text(if (busy) "Please wait..." else "Ask MYRA")
                            }
                            IconButton(onClick = { onSpeak(answer) }) { Icon(Icons.Default.VolumeUp, "Speak answer", tint = Aqua) }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { battery.intValue = onBattery() }) { Text("Check battery: ${battery.intValue}%") }
                if (battery.intValue in 1..20) Text("Boss, phone ko charge par lagayein.", color = Color(0xFFFFD28A))
                Text("Recent notifications: ${NoticeStore.items.size} (tap access settings to enable)", color = Color.LightGray, style = MaterialTheme.typography.labelSmall)
                if (noticeVersion >= 0) { /* Compose observes updates */ }
                LazyColumn(Modifier.heightIn(max = 120.dp)) {
                    items(NoticeStore.items.take(5)) { item ->
                        Text("${item.title}: ${item.body}", color = Color.White, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            if (showSettings) {
                AlertDialog(onDismissRequest = { showSettings = false }, title = { Text("MYRA Settings") },
                    text = { Text("API keys can be edited from Setup. Notification access and Android permissions can be changed in system settings. Camera opens only when you tap Camera.") },
                    confirmButton = { TextButton(onClick = { showSettings = false; setup = true }) { Text("Edit setup") } },
                    dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Close") } })
            }
        }
    }
}

@Composable
private fun Field(label: String, value: String, secret: Boolean = false, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) },
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None
    )
}

@Composable
private fun QuickButton(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, action: () -> Unit) {
    OutlinedButton(onClick = action, modifier = modifier.height(58.dp), contentPadding = PaddingValues(4.dp)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null, modifier = Modifier.size(20.dp))
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}
