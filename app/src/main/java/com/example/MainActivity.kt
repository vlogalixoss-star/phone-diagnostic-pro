package com.example

import android.content.Context
import android.content.Intent
import android.hardware.Sensor
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.app.ActivityManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat
import androidx.core.app.ActivityCompat
import android.content.pm.PackageManager
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale
import kotlin.math.roundToInt

private val Navy = Color(0xFF07111F)
private val Panel = Color(0xFF111D2D)
private val Panel2 = Color(0xFF182638)
private val Blue = Color(0xFF67C9F2)
private val Green = Color(0xFF91D9A5)
private val Muted = Color(0xFF9BAABD)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(7,17,31)
        window.navigationBarColor = android.graphics.Color.rgb(7,17,31)
        setContent { DiagnosticApp(this) }
    }
}

private enum class Page { HOME, TROUBLESHOOT, HARDWARE, BATTERY, DISPLAY, SENSORS, CPU, CAMERA }
private data class TestItem(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val page: Page)

@Composable
private fun DiagnosticApp(context: Context) {
    val arabic = remember { Locale.getDefault().language == "ar" }
    fun t(ar: String, en: String) = if (arabic) ar else en
    var page by remember { mutableStateOf(Page.HOME) }
    val battery = remember {
        runCatching {
            context.registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
    }
    val batteryLevel = battery?.let {
        val level = it.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = it.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        if (level >= 0 && scale > 0) (level * 100f / scale).roundToInt() else -1
    } ?: -1
    val batteryTemp = battery?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, -1)?.takeIf { it >= 0 }?.div(10f)
    val batteryStatus = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val charging = batteryStatus == BatteryManager.BATTERY_STATUS_CHARGING || batteryStatus == BatteryManager.BATTERY_STATUS_FULL
    val sensorManager = remember { context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager }
    val sensors = remember {
        runCatching { sensorManager?.getSensorList(Sensor.TYPE_ALL).orEmpty() }.getOrDefault(emptyList())
    }
    val tests = listOf(
        TestItem(t("الشاشة","Display"), Icons.Filled.Smartphone, Page.DISPLAY),
        TestItem(t("الإضاءة الخلفية","Backlight"), Icons.Filled.BrightnessHigh, Page.DISPLAY),
        TestItem(t("اللمس","Touchscreen"), Icons.Filled.TouchApp, Page.DISPLAY),
        TestItem(t("تعدد اللمس","Multi-touch"), Icons.Filled.PanTool, Page.DISPLAY),
        TestItem(t("الفلاش","Flash"), Icons.Filled.FlashOn, Page.CAMERA),
        TestItem(t("الكاميرا الأمامية","Front camera"), Icons.Filled.CameraFront, Page.CAMERA),
        TestItem(t("الكاميرا الخلفية","Rear camera"), Icons.Filled.CameraRear, Page.CAMERA),
        TestItem(t("مستشعر القرب","Proximity sensor"), Icons.Filled.Sensors, Page.SENSORS),
        TestItem(t("مستشعر الحركة","Motion sensors"), Icons.Filled.ScreenRotation, Page.SENSORS),
        TestItem(t("البطارية","Battery"), Icons.Filled.BatteryFull, Page.BATTERY),
        TestItem(t("المعالج والذاكرة","CPU & memory"), Icons.Filled.Memory, Page.CPU)
    )
    MaterialTheme(colorScheme = darkColorScheme(
        primary = Blue, secondary = Green, background = Navy, surface = Panel,
        onPrimary = Navy, onBackground = Color.White, onSurface = Color.White
    )) {
        Column(Modifier.fillMaxSize().background(Navy).statusBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                if (page != Page.HOME) {
                    IconButton(onClick = { page = Page.HOME }) { Icon(Icons.Filled.ArrowBack, null) }
                }
                Column(Modifier.weight(1f)) {
                    Text("Phone Diagnostic Pro", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(t("فحص وتشخيص مكونات الهاتف","Hardware diagnostics"), color = Muted, fontSize = 12.sp)
                }
                Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = Green, modifier = Modifier.size(26.dp))
            }
            when (page) {
                Page.HOME, Page.TROUBLESHOOT -> {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        item {
                            Text(t("استكشاف الأخطاء","Troubleshooting"), fontSize = 25.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(14.dp))
                            listOf(
                                Triple(t("استكشاف الأخطاء","Troubleshooting"), Icons.Filled.Build, Page.TROUBLESHOOT),
                                Triple(t("اختبار الأجهزة","Hardware test"), Icons.Filled.GridView, Page.HARDWARE),
                                Triple(t("استخدام المعالج","CPU usage"), Icons.Filled.Memory, Page.CPU),
                                Triple(t("معلومات الهاتف","Device information"), Icons.Filled.Info, Page.CPU)
                            ).forEach { (label, icon, target) ->
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).clickable { page = target }.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Icon(icon, null, tint = Blue); Spacer(Modifier.width(14.dp)); Text(label, fontWeight = FontWeight.SemiBold)
                                    Spacer(Modifier.weight(1f)); Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                                }
                                Spacer(Modifier.height(8.dp))
                            }
                        }
                        item { Text(t("حالة سريعة","Quick status"), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                MetricCard(t("البطارية","Battery"), if (batteryLevel >= 0) "$batteryLevel%" else "—", Modifier.weight(1f)) { page = Page.BATTERY }
                                MetricCard(t("المستشعرات","Sensors"), "${sensors.size}", Modifier.weight(1f)) { page = Page.SENSORS }
                            }
                        }
                        item { Button(onClick = { page = Page.HARDWARE }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(16.dp)) { Text(t("ابدأ الفحص الشامل","Start full test")) } }
                    }
                }
                Page.HARDWARE -> {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        item {
                            Text(t("اختبار الأجهزة","Hardware test"), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                                Box(Modifier.size(174.dp).clip(CircleShape).background(Panel2).clickable { page = Page.DISPLAY }, contentAlignment = Alignment.Center) {
                                    Box(Modifier.size(154.dp).clip(CircleShape).background(Navy), contentAlignment = Alignment.Center) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            Text(t("فحص شامل","Full Test"), color = Blue, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                            Text(t("ابدأ","Start"), color = Muted, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            Text(t("اضغط لاختبار مكوّن محدد","Tap below to run a specific test"), color = Muted, fontSize = 12.sp)
                        }
                        items(tests) { item ->
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Panel).clickable { page = item.page }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(48.dp).clip(RoundedCornerShape(13.dp)).background(Panel2), contentAlignment = Alignment.Center) { Icon(item.icon, null, tint = Blue) }
                                Spacer(Modifier.width(12.dp)); Text(item.title, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                                Icon(Icons.Filled.ChevronRight, null, tint = Muted)
                            }
                        }
                    }
                }
                Page.BATTERY -> {
                    Column(Modifier.fillMaxSize().padding(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(t("البطارية","Battery"), Modifier.fillMaxWidth(), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(48.dp))
                        Box(Modifier.size(178.dp).clip(CircleShape).background(Panel), contentAlignment = Alignment.Center) {
                            Box(Modifier.size(150.dp).clip(CircleShape).background(Navy), contentAlignment = Alignment.Center) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(Icons.Filled.BatteryFull, null, tint = Green, modifier = Modifier.size(48.dp))
                                    Text(if (batteryLevel >= 0) "$batteryLevel%" else "N/A", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        Spacer(Modifier.height(28.dp))
                        InfoRow(t("حالة الشحن","Charging status"), if (charging) t("قيد الشحن","Charging") else t("غير موصول بالشاحن","Not charging"))
                        InfoRow(t("درجة الحرارة","Temperature"), batteryTemp?.let { "%.1f °C".format(Locale.US,it) } ?: "N/A")
                        InfoRow(t("حالة البطارية","Battery state"), when (batteryStatus) {
                            BatteryManager.BATTERY_STATUS_FULL -> t("ممتلئة","Full")
                            BatteryManager.BATTERY_STATUS_CHARGING -> t("قيد الشحن","Charging")
                            BatteryManager.BATTERY_STATUS_DISCHARGING -> t("تفرغ الطاقة","Discharging")
                            else -> t("غير متاحة من النظام","Not reported by Android")
                        })
                        Spacer(Modifier.height(18.dp))
                        Text(t("هذه معلومات يوفّرها نظام Android، وليست قياساً مخبرياً لصحة البطارية أو سعتها الفعلية.","Values are reported by Android; they are not a laboratory battery-health or capacity measurement."), color = Muted, fontSize = 12.sp)
                    }
                }
                Page.DISPLAY -> {
                    var colorMode by remember { mutableIntStateOf(0) }
                    var taps by remember { mutableIntStateOf(0) }
                    val colors = listOf(Color.White, Color.Black, Color.Red, Color.Green, Color.Blue)
                    Column(Modifier.fillMaxSize().padding(16.dp)) {
                        Text(t("اختبار الشاشة واللمس","Display & touch test"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        Box(Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(16.dp)).background(colors[colorMode]).clickable { taps++ }, contentAlignment = Alignment.Center) {
                            Text(t("المس الشاشة عدة مرات","Tap the screen repeatedly"), color = if (colorMode == 1 || colorMode == 4) Color.White else Color.Black, textAlign = TextAlign.Center, fontSize = 20.sp)
                        }
                        Spacer(Modifier.height(12.dp))
                        Text(t("عدد اللمسات المسجلة: $taps","Touch taps detected: $taps"), color = Muted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { colorMode = (colorMode + 1) % colors.size }, modifier = Modifier.weight(1f)) { Text(t("تغيير اللون","Next color")) }
                            Button(onClick = { taps = 0; colorMode = 0 }, modifier = Modifier.weight(1f)) { Text(t("إعادة","Reset")) }
                        }
                    }
                }
                Page.SENSORS -> {
                    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        item { Text(t("المستشعرات المتاحة","Available sensors"), fontSize = 24.sp, fontWeight = FontWeight.Bold); Text(t("قائمة المستشعرات التي يعلن عنها النظام؛ يلزم اختبار حي لكل مستشعر للتحقق من استجابته.","Sensors exposed by Android. Presence alone does not prove live functionality."), color = Muted, fontSize = 12.sp) }
                        items(sensors) { sensor ->
                            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Panel).padding(14.dp)) {
                                Text(sensor.name, fontWeight = FontWeight.SemiBold)
                                Text("${sensor.stringType} • ${sensor.vendor}", color = Muted, fontSize = 11.sp)
                                Text(t("المدى: ","Range: ") + "%.2f".format(Locale.US,sensor.maximumRange), color = Muted, fontSize = 11.sp)
                            }
                        }
                        if (sensors.isEmpty()) item { Text(t("لم يعثر النظام على مستشعرات.","No sensors reported by Android.")) }
                    }
                }
                Page.CPU -> {
                    val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                    val mem = ActivityManager.MemoryInfo().also { info ->
                        runCatching { am?.getMemoryInfo(info) }
                    }
                    val runtime = Runtime.getRuntime()
                    Column(Modifier.fillMaxSize().padding(20.dp)) {
                        Text(t("المعالج ومعلومات الجهاز","CPU & device info"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(16.dp))
                        InfoRow(t("طراز الجهاز","Device"), "${Build.MANUFACTURER} ${Build.MODEL}")
                        InfoRow(t("إصدار Android","Android version"), "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
                        InfoRow(t("عدد أنوية المعالج","CPU cores"), runtime.availableProcessors().toString())
                        InfoRow(t("ذاكرة النظام الإجمالية","Total RAM"), formatBytes(mem.totalMem))
                        InfoRow(t("ذاكرة النظام المتاحة","Available RAM"), formatBytes(mem.availMem))
                        InfoRow(t("ذاكرة Java القصوى للتطبيق","App max heap"), formatBytes(runtime.maxMemory()))
                        InfoRow(t("وقت CPU الخاص بالتطبيق","App CPU time"), "${Process.getElapsedCpuTime()} ms")
                        Spacer(Modifier.height(14.dp))
                        Text(t("Android لا يسمح للتطبيقات العادية بعرض نسبة استخدام CPU العامة بدقة على جميع الأجهزة. وقت CPU أعلاه يخص عملية هذا التطبيق فقط.","Android does not expose reliable global CPU usage to ordinary apps on all devices. The CPU time above belongs to this app process only."), color = Muted, fontSize = 12.sp)
                        OutlinedButton(onClick = { runCatching { context.startActivity(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }) { Text(t("فتح معلومات النظام","Open system information")) }
                    }
                }
                Page.CAMERA -> {
                    var torchOn by remember { mutableStateOf(false) }
                    val cameraManager = remember { context.getSystemService(Context.CAMERA_SERVICE) as? android.hardware.camera2.CameraManager }
                    val torchId = remember(cameraManager) {
                        runCatching {
                            cameraManager?.let { manager ->
                                manager.cameraIdList.firstOrNull { id ->
                                    manager.getCameraCharacteristics(id).get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                                }
                            }
                        }.getOrNull()
                    }
                    Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        Text(t("اختبار الكاميرا والفلاش","Camera & flash"), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text(t("اختبر الفلاش فعلياً، وافتح تطبيق الكاميرا لاختبار العدسات يدوياً. لا يستطيع التطبيق قياس جودة الصورة أو التركيز تلقائياً.","Toggle the physical flash and open the camera app to inspect lenses manually. Image quality and focus are not certified automatically."), color = Muted)
                        Button(onClick = {
                            if (torchId != null) {
                                if (ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                                    (context as? ComponentActivity)?.let { ActivityCompat.requestPermissions(it, arrayOf(android.Manifest.permission.CAMERA), 700) }
                                } else {
                                    runCatching { cameraManager?.setTorchMode(torchId, !torchOn); torchOn = !torchOn }
                                }
                            }
                        }, enabled = torchId != null, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Filled.FlashOn, null); Spacer(Modifier.width(8.dp))
                            Text(if (torchOn) t("إيقاف الفلاش","Turn flash off") else t("تشغيل الفلاش","Turn flash on"))
                        }
                        if (torchId == null) Text(t("لا يوجد فلاش متاح حسب النظام.","No flash unit reported by Android."), color = Muted)
                        Button(onClick = {
                            val intent = Intent("android.media.action.IMAGE_CAPTURE")
                            runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                        }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Filled.CameraAlt, null); Spacer(Modifier.width(8.dp)); Text(t("فتح الكاميرا","Open camera")) }
                        OutlinedButton(onClick = { page = Page.HARDWARE }, modifier = Modifier.fillMaxWidth()) { Text(t("العودة للاختبارات","Back to tests")) }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricCard(title: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(14.dp)).background(Panel).clickable(onClick = onClick).padding(15.dp)) {
        Text(title, color = Muted, fontSize = 12.sp); Spacer(Modifier.height(8.dp)); Text(value, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Blue)
    }
}
@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Muted, modifier = Modifier.weight(1f), fontSize = 13.sp)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, textAlign = TextAlign.End)
    }
    Divider(color = Panel2)
}
private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "%.1f KB".format(Locale.US, kb)
    val mb = kb / 1024.0
    if (mb < 1024) return "%.1f MB".format(Locale.US, mb)
    return "%.2f GB".format(Locale.US, mb / 1024.0)
}
