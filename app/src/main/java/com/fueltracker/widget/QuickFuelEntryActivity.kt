package com.fueltracker.widget

import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.glance.appwidget.updateAll
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.fueltracker.data.AppDatabase
import com.fueltracker.data.FuelRecord
import com.fueltracker.data.Vehicle
import com.fueltracker.ui.miuix.MiuixTextField
import com.fueltracker.ui.theme.FuelTrackerTheme
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class QuickFuelEntryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, true)
        window.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        window.setBackgroundDrawableResource(android.R.color.transparent)
        window.attributes = window.attributes.apply {
            dimAmount = 0.30f
            width = WindowManager.LayoutParams.MATCH_PARENT
            height = WindowManager.LayoutParams.MATCH_PARENT
        }

        setContent {
            FuelTrackerTheme {
                QuickFuelEntryContent(onDismiss = { finish() })
            }
        }
    }
}

@Composable
private fun QuickFuelEntryContent(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val database = remember { AppDatabase.getInstance(context) }

    var vehicle by remember { mutableStateOf<Vehicle?>(null) }
    var paidText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var remainingText by remember { mutableStateOf("") }
    var odometerText by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vehicle = withContext(Dispatchers.IO) {
            val vehicles = database.vehicleDao().getAllVehicles()
            vehicles.firstOrNull { it.isCurrent } ?: vehicles.firstOrNull()
        }
    }

    fun save() {
        if (isSaving) return
        scope.launch {
            isSaving = true
            errorText = null
            try {
                withContext(Dispatchers.IO) {
                    val vehicles = database.vehicleDao().getAllVehicles()
                    val currentVehicle = vehicles.firstOrNull { it.isCurrent } ?: vehicles.firstOrNull()
                        ?: throw IllegalStateException("请先在应用中添加车辆")

                    require(currentVehicle.fuelType != "纯电动") { "当前版本不支持纯电动车辆" }
                    val paid = paidText.toDoubleOrNull()
                        ?: throw IllegalArgumentException("请输入有效的实付金额")
                    val unitPrice = priceText.toDoubleOrNull()
                        ?: throw IllegalArgumentException("请输入有效的加油单价")
                    val remainingFuel = remainingText.toDoubleOrNull()
                        ?: throw IllegalArgumentException("请输入加油后的剩余油量")
                    val odometer = odometerText.toDoubleOrNull()
                        ?: throw IllegalArgumentException("请输入当前公里数")

                    require(paid.isFinite() && paid > 0.0) { "实付金额必须大于 0" }
                    require(unitPrice.isFinite() && unitPrice > 0.0) { "加油单价必须大于 0" }
                    require(remainingFuel.isFinite() && remainingFuel >= 0.0) { "剩余油量不能小于 0" }
                    require(odometer.isFinite() && odometer > 0.0) { "公里数必须大于 0" }
                    require(currentVehicle.tankCapacity.isFinite() && currentVehicle.tankCapacity > 0.0) { "车辆油箱容量异常" }
                    require(remainingFuel <= currentVehicle.tankCapacity + 1e-6) { "剩余油量不能超过油箱容量" }

                    val volume = paid / unitPrice
                    require(volume.isFinite() && volume > 0.0) { "根据实付金额和单价计算出的加油量无效" }

                    val record = FuelRecord(
                        vehicleId = currentVehicle.id,
                        timestamp = System.currentTimeMillis(),
                        fuelGrade = currentVehicle.fuelGrade.ifBlank { "92#" },
                        odometer = odometer,
                        volume = volume,
                        totalAmount = paid,
                        actualPaidAmount = paid,
                        unitPrice = unitPrice,
                        remainingFuel = remainingFuel
                    )
                    database.fuelDao().insert(record)
                }

                runCatching { FuelTrackerWidget().updateAll(context) }
                Toast.makeText(context, "加油记录已保存", Toast.LENGTH_SHORT).show()
                onDismiss()
            } catch (e: Exception) {
                errorText = e.message ?: "保存失败，请重试"
            } finally {
                isSaving = false
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.12f))
            .clickable(enabled = true, onClick = onDismiss),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.96f)
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(MiuixTheme.colorScheme.surface)
                .clickable { }
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("添加加油记录", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                Spacer(Modifier.weight(1f))
                Text("✕", modifier = Modifier.clickable { onDismiss() }.padding(6.dp), color = MiuixTheme.colorScheme.onSurfaceSecondary)
            }

            Text(
                text = vehicle?.let { "${it.brand} ${it.series} · ${it.fuelGrade}" } ?: "正在读取当前车辆…",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceSecondary
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiuixTextField(
                            value = paidText,
                            onValueChange = { paidText = it; errorText = null },
                            modifier = Modifier.weight(1f),
                            label = "实付金额",
                            placeholder = "0.00",
                            isRequired = true,
                            suffix = "元",
                            keyboardType = KeyboardType.Decimal
                        )
                        MiuixTextField(
                            value = priceText,
                            onValueChange = { priceText = it; errorText = null },
                            modifier = Modifier.weight(1f),
                            label = "加油单价",
                            placeholder = "0.00",
                            isRequired = true,
                            suffix = "元/L",
                            keyboardType = KeyboardType.Decimal
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MiuixTextField(
                            value = remainingText,
                            onValueChange = { remainingText = it; errorText = null },
                            modifier = Modifier.weight(1f),
                            label = "剩余油量",
                            placeholder = "0.0",
                            isRequired = true,
                            suffix = "L",
                            keyboardType = KeyboardType.Decimal
                        )
                        MiuixTextField(
                            value = odometerText,
                            onValueChange = { odometerText = it; errorText = null },
                            modifier = Modifier.weight(1f),
                            label = "当前公里数",
                            placeholder = "0",
                            isRequired = true,
                            suffix = "km",
                            keyboardType = KeyboardType.Decimal
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .width(58.dp)
                        .height(188.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MiuixTheme.colorScheme.primary)
                        .clickable(enabled = !isSaving && vehicle != null, onClick = { save() }),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("✓", fontSize = 22.sp, color = MiuixTheme.colorScheme.onPrimary)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (isSaving) "保存中" else "保存",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onPrimary
                    )
                }
            }

            errorText?.let {
                Text(it, fontSize = 12.sp, color = MiuixTheme.colorScheme.error)
            }
        }
    }
}
