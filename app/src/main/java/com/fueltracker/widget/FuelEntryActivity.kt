package com.fueltracker.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.Surface
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.fueltracker.data.AppDatabase
import com.fueltracker.data.FuelRecord
import com.fueltracker.data.Vehicle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FuelEntryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        setContent {
            MaterialTheme {
                FuelEntryScreen(
                    onLoadVehicle = {
                        withContext(Dispatchers.IO) {
                            val db = AppDatabase.getInstance(applicationContext)
                            val vehicles = db.vehicleDao().getAllVehicles()
                            vehicles.firstOrNull { it.isCurrent } ?: vehicles.firstOrNull()
                        }
                    },
                    onSave = { vehicle, paid, price, remaining, odometer ->
                        withContext(Dispatchers.IO) {
                            require(vehicle.fuelType != "纯电动") { "当前版本不支持纯电动车辆" }
                            require(paid.isFinite() && paid > 0.0) { "实付金额必须大于 0" }
                            require(price.isFinite() && price > 0.0) { "加油单价必须大于 0" }
                            require(remaining.isFinite() && remaining >= 0.0 && remaining <= vehicle.tankCapacity) { "剩余油量超出油箱容量" }
                            require(odometer.isFinite() && odometer > 0.0) { "公里数必须大于 0" }
                            val volume = paid / price
                            require(volume.isFinite() && volume > 0.0) { "计算出的加油量无效" }
                            val db = AppDatabase.getInstance(applicationContext)
                            db.fuelDao().insert(
                                FuelRecord(
                                    vehicleId = vehicle.id,
                                    timestamp = System.currentTimeMillis(),
                                    fuelGrade = vehicle.fuelGrade.ifBlank { "92#" },
                                    odometer = odometer,
                                    volume = volume,
                                    totalAmount = paid,
                                    actualPaidAmount = paid,
                                    unitPrice = price,
                                    remainingFuel = remaining
                                )
                            )
                        }
                        refreshWidgets()
                    },
                    onClose = { finish() }
                )
            }
        }
    }

    private suspend fun refreshWidgets() {
        val manager = GlanceAppWidgetManager(this)
        manager.getGlanceIds(FuelTrackerSmallWidget::class.java).forEach {
            FuelTrackerSmallWidget().update(this, it)
        }
        manager.getGlanceIds(FuelTrackerLargeWidget::class.java).forEach {
            FuelTrackerLargeWidget().update(this, it)
        }
    }
}

@androidx.compose.runtime.Composable
private fun FuelEntryScreen(
    onLoadVehicle: suspend () -> Vehicle?,
    onSave: suspend (Vehicle, Double, Double, Double, Double) -> Unit,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var vehicle by remember { mutableStateOf<Vehicle?>(null) }
    var paid by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var remaining by remember { mutableStateOf("") }
    var odometer by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        vehicle = onLoadVehicle()
        loading = false
        focusRequester.requestFocus()
        keyboard?.show()
    }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 6.dp
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("记油耗", fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(vehicle?.let { "${it.brand} ${it.series} ${it.model} · ${it.fuelGrade}" } ?: if (loading) "正在读取车辆…" else "尚未添加车辆", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("关闭", modifier = Modifier.clickable(onClick = onClose).padding(8.dp), color = MaterialTheme.colorScheme.primary)
            }
            FuelEntryField("实付金额（元）", paid, { paid = it; error = "" }, focusRequester)
            FuelEntryField("加油单价（元/L）", price, { price = it; error = "" })
            FuelEntryField("加油后剩余油量（L）", remaining, { remaining = it; error = "" })
            FuelEntryField("当前公里数（km）", odometer, { odometer = it; error = "" })
            val amount = paid.toDoubleOrNull()
            val unitPrice = price.toDoubleOrNull()
            Text(
                if (amount != null && unitPrice != null && unitPrice > 0.0) "预计加油量：${"%.2f".format(amount / unitPrice)} L" else "加油量将按实付金额 ÷ 单价自动计算",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            Text(
                if (saving) "正在保存…" else "保存记录",
                modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp))
                    .clickable(enabled = !saving && !loading) {
                        val current = vehicle
                        val p = paid.toDoubleOrNull()
                        val u = price.toDoubleOrNull()
                        val r = remaining.toDoubleOrNull()
                        val o = odometer.toDoubleOrNull()
                        if (current == null || p == null || u == null || r == null || o == null) {
                            error = "请完整填写所有数字"
                        } else {
                            saving = true
                            scope.launch {
                                try {
                                    onSave(current, p, u, r, o)
                                    onClose()
                                } catch (e: Exception) {
                                    error = e.message ?: "保存失败"
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    }.padding(vertical = 13.dp),
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@androidx.compose.runtime.Composable
private fun FuelEntryField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    focusRequester: FocusRequester? = null
) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        BasicTextField(
            value = value,
            onValueChange = { input ->
                if (input.matches(Regex("^\\d*\\.?\\d{0,3}$"))) onValueChange(input)
            },
            modifier = Modifier.fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                .padding(horizontal = 14.dp, vertical = 13.dp)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            decorationBox = { inner ->
                if (value.isEmpty()) Text("请输入数字", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                inner()
            }
        )
    }
}
