package com.hoeteam.locinfo.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import com.hoeteam.locinfo.ui.AppState
import com.hoeteam.locinfo.ui.MainViewModel
import com.hoeteam.locinfo.ui.components.*
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val appState = viewModel.appState
    var showManualDialog by remember { mutableStateOf(false) }

    val checkActualPermissions = {
        val hasFine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val hasCoarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        hasFine || hasCoarse
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions.values.any { it } || checkActualPermissions()) {
            viewModel.onPermissionGranted(context)
        } else {
            viewModel.onPermissionDenied()
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (checkActualPermissions()) {
                    viewModel.onPermissionGranted(context)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        if (checkActualPermissions()) {
            viewModel.onPermissionGranted(context)
        } else if (appState is AppState.RequestingPermission) {
            permissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    Scaffold(
        topBar = { LocInfoTopBar(title = "地理信息聚合系统") }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
            when (appState) {
                is AppState.RequestingPermission -> { /* 初始状态 */ }
                is AppState.PermissionDenied -> PermissionDeniedScreen(
                    onGrantClick = {
                        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                            data = Uri.fromParts("package", context.packageName, null)
                        }
                        context.startActivity(intent)
                    },
                    onManualClick = { showManualDialog = true },
                    onRetryClick = { 
                        if (checkActualPermissions()) viewModel.onPermissionGranted(context)
                        else permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                    }
                )
                is AppState.LocationError -> LocationErrorScreen(
                    onRetry = { viewModel.loadLocation(context) },
                    onManualClick = { showManualDialog = true }
                )
                is AppState.LoadingLocation -> LoadingScreen("正在启动实时监测通道...")
                is AppState.Running -> RunningContent(viewModel)
            }
        }
    }

    if (showManualDialog) {
        ManualLocationDialog(
            onDismiss = { showManualDialog = false },
            onSave = { lat, lon ->
                viewModel.setManualLocation(lat, lon)
                showManualDialog = false
            }
        )
    }
}

@Composable
fun RunningContent(viewModel: MainViewModel) {
    val astroResult by viewModel.currentAstronomyResult.collectAsState()
    val timeStrings by viewModel.currentTimeStrings.collectAsState()
    val loc = viewModel.locationData

    LocInfoColumn(modifier = Modifier.verticalScroll(rememberScrollState())) {
        // 组0：时间
        LocInfoCard {
            Text("时间", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            
            LocInfoItem("UTC时间：", timeStrings.first)
            Spacer(modifier = Modifier.height(8.dp))
            LocInfoItem("当地时区时间：", timeStrings.second)
        }

        // 组1：地理位置
        loc?.let {
            LocInfoCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("地理位置", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                }
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                
                val lonSuffix = if (it.longitude >= 0) "E" else "W"
                val latSuffix = if (it.latitude >= 0) "N" else "S"
                
                LocInfoItem("实时经度：", "${it.lonDMS} $lonSuffix")
                Spacer(modifier = Modifier.height(8.dp))
                LocInfoItem("实时纬度：", "${it.latDMS} $latSuffix")
                
                Spacer(modifier = Modifier.height(8.dp))
                val offset = ZoneId.systemDefault().rules.getOffset(Instant.now())
                LocInfoItem("当前时区：", "UTC$offset")
                
                Spacer(modifier = Modifier.height(8.dp))
                val updateDate = Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd"))
                val updateTime = Instant.ofEpochMilli(it.time).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("HH:mm:ss"))
                LocInfoItem("信号最后更新：", "$updateDate\n$updateTime")
                
                Spacer(modifier = Modifier.height(8.dp))
                val accText = if (it.accuracy < 0.0f) "N/A" else String.format(Locale.getDefault(), "%.1f m", it.accuracy)
                LocInfoItem("定位精度：", accText)
            }
        }

        astroResult?.let { result ->
            // 组2：太阳 (实时联动)
            LocInfoCard {
                Text("太阳", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                
                val azDesc = getAzimuthDescription(result.solar.rawAzimuth)
                LocInfoItem("当前太阳方位：", "$azDesc ${result.solar.azimuth}")
                Spacer(modifier = Modifier.height(8.dp))
                LocInfoItem("当前太阳高度角：", result.solar.altitude.toString())
            }

            // 组3：月球与月相
            LocInfoCard {
                Text("月球与月相", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                
                LocInfoItem("当前月相：", result.moon.phaseName)
                Spacer(modifier = Modifier.height(8.dp))
                LocInfoItem("月亮照明比例：", String.format(Locale.getDefault(), "%.1f %%", result.moon.illumination))
                Spacer(modifier = Modifier.height(8.dp))
                LocInfoItem("月龄：", String.format(Locale.getDefault(), "%.2f 天", result.moon.phaseAge))
            }

            // 组4：昼夜与晨昏
            LocInfoCard {
                Text("昼夜与晨昏蒙影", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                
                Row(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                        LocInfoItem("日出时间：", result.twilight.sunrise ?: "极昼/极夜")
                        Spacer(modifier = Modifier.height(8.dp))
                        LocInfoItem("民用晨始：", result.twilight.civilStart ?: "--:--")
                        Spacer(modifier = Modifier.height(8.dp))
                        LocInfoItem("航海晨始：", result.twilight.nauticalStart ?: "--:--")
                        Spacer(modifier = Modifier.height(8.dp))
                        LocInfoItem("天文晨始：", result.twilight.astronomicalStart ?: "--:--")
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        LocInfoItem("日落时间：", result.twilight.sunset ?: "极昼/极夜")
                        Spacer(modifier = Modifier.height(8.dp))
                        LocInfoItem("民用昏终：", result.twilight.civilEnd ?: "--:--")
                        Spacer(modifier = Modifier.height(8.dp))
                        LocInfoItem("航海昏终：", result.twilight.nauticalEnd ?: "--:--")
                        Spacer(modifier = Modifier.height(8.dp))
                        LocInfoItem("天文昏终：", result.twilight.astronomicalEnd ?: "--:--")
                    }
                }
            }

            // 组5：食相预警
            if (result.eclipse.hasEclipse) {
                LocInfoCard {
                    Text("食相预警", style = MaterialTheme.typography.titleMedium, color = Color.Red)
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                    LocInfoItem(result.eclipse.type, result.eclipse.description, color = Color.Red)
                }
            }

            // 组6：星空导向
            LocInfoCard {
                Text("星空导向", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                LocInfoItem("北极星仰角 (辅助指北)：", String.format(Locale.getDefault(), "%.2f °", result.polarisAltitude))
            }
        }
    }
}

/**
 * 统一的信息条目组件，使所有组的视觉风格一致
 */
@Composable
private fun LocInfoItem(label: String, value: String, color: Color = MaterialTheme.colorScheme.onSurface) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.Gray)
        Text(value, style = MaterialTheme.typography.bodyLarge, color = color, lineHeight = 22.sp)
    }
}

@Composable
fun PermissionDeniedScreen(onGrantClick: () -> Unit, onManualClick: () -> Unit, onRetryClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.Warning, null, tint = Color.Red, modifier = Modifier.size(64.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text("未能获取到权限，无法开始实时检测", style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onGrantClick, modifier = Modifier.fillMaxWidth()) { Text("跳转至系统设置") }
        OutlinedButton(onClick = onRetryClick, modifier = Modifier.fillMaxWidth()) { Text("再次请求权限") }
        TextButton(onClick = onManualClick, modifier = Modifier.fillMaxWidth()) { Text("手动模式") }
    }
}

@Composable
fun LocationErrorScreen(onRetry: () -> Unit, onManualClick: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(Icons.Default.GpsOff, null, tint = Color.Red, modifier = Modifier.size(64.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text("实时检测管道建立失败", style = MaterialTheme.typography.bodyLarge)
        Spacer(modifier = Modifier.height(24.dp))
        Button(onClick = onRetry, modifier = Modifier.fillMaxWidth()) { Text("重试建立通道") }
        TextButton(onClick = onManualClick, modifier = Modifier.fillMaxWidth()) { Text("手动输入坐标") }
    }
}

@Composable
fun LoadingScreen(text: String) {
    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator()
        Spacer(modifier = Modifier.height(16.dp))
        Text(text)
    }
}

fun getAzimuthDescription(az: Double): String = when {
    az < 45 || az >= 315 -> "正北"
    az in 45.0..135.0 -> "偏东"
    az in 135.0..225.0 -> "正南"
    else -> "偏西"
}

@Composable
fun ManualLocationDialog(onDismiss: () -> Unit, onSave: (Double, Double) -> Unit) {
    var lonDeg by remember { mutableStateOf("") }
    var lonMin by remember { mutableStateOf("") }
    var lonSec by remember { mutableStateOf("") }
    var lonHemi by remember { mutableStateOf("E") }
    var latDeg by remember { mutableStateOf("") }
    var latMin by remember { mutableStateOf("") }
    var latSec by remember { mutableStateOf("") }
    var latHemi by remember { mutableStateOf("N") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("手动设置坐标") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text("经度 (DMS)", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DmsInput(value = lonDeg, label = "度", modifier = Modifier.weight(1f)) { lonDeg = it }
                    DmsInput(value = lonMin, label = "分", modifier = Modifier.weight(1f)) { lonMin = it }
                    DmsInput(value = lonSec, label = "秒", modifier = Modifier.weight(1f)) { lonSec = it }
                }
                HemiSelector(selected = lonHemi, options = listOf("E", "W"), label = "方向") { lonHemi = it }
                Spacer(Modifier.height(16.dp))
                Text("纬度 (DMS)", fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    DmsInput(value = latDeg, label = "度", modifier = Modifier.weight(1f)) { latDeg = it }
                    DmsInput(value = latMin, label = "分", modifier = Modifier.weight(1f)) { latMin = it }
                    DmsInput(value = latSec, label = "秒", modifier = Modifier.weight(1f)) { latSec = it }
                }
                HemiSelector(selected = latHemi, options = listOf("N", "S"), label = "方向") { latHemi = it }
            }
        },
        confirmButton = { TextButton(onClick = {
            val lon = dmsToDecimal(lonDeg.toDoubleOrNull() ?: 0.0, lonMin.toDoubleOrNull() ?: 0.0, lonSec.toDoubleOrNull() ?: 0.0, lonHemi == "E")
            val lat = dmsToDecimal(latDeg.toDoubleOrNull() ?: 0.0, latMin.toDoubleOrNull() ?: 0.0, latSec.toDoubleOrNull() ?: 0.0, latHemi == "N")
            onSave(lat, lon)
        }) { Text("确认保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
fun DmsInput(value: String, label: String, modifier: Modifier, onValueChange: (String) -> Unit) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = modifier)
}

@Composable
fun HemiSelector(selected: String, options: List<String>, label: String, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = Modifier.padding(vertical = 4.dp)) {
        OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text("$label: $selected") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { opt -> DropdownMenuItem(text = { Text(opt) }, onClick = { onSelect(opt); expanded = false }) }
        }
    }
}

fun dmsToDecimal(d: Double, m: Double, s: Double, positive: Boolean): Double = (d + m / 60.0 + s / 3600.0).let { if (positive) it else -it }
