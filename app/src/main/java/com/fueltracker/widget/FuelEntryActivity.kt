package com.fueltracker.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.matchParentSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.shape.RoundedCornerShape
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.layerBackdrop
import top.yukonga.miuix.kmp.blur.rememberLayerBackdrop
import top.yukonga.miuix.kmp.blur.textureBlurEffect
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.glance.appwidget.GlanceAppWidgetManager
import com.fueltracker.data.AppDatabase
import com.fueltracker.data.FuelRecord
import com.fueltracker.data.Vehicle
import com.fueltracker.ui.miuix.rememberSyncedTextFieldState
import com.fueltracker.ui.theme.FuelTrackerTheme
import com.fueltracker.ui.theme.ThemePreferences
import top.yukonga.miuix.kmp.theme.MiuixTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class FuelEntryActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ThemePreferences.init(applicationContext)
        setContent {
            FuelTrackerTheme(themeMode = ThemePreferences.mode) {
            FuelEntryScreen(
                onLoadVehicle = {
                    withContext(Dispatchers.IO) {
                        val db = AppDatabase.getInstance(applicationContext)
                        val vehicles = db.vehicleDao().getAllVehicles()
                        vehicles.firstOrNull { it.isCurrent } ?: vehicles.firstOrNull()
                    }
                },
                onSave = { vehicle, paid, price, originalAmount, remaining, odometer, isFull ->
                    withContext(Dispatchers.IO) {
                        require(vehicle.fuelType != "纯电动") { "当前版本不支持纯电动车辆" }
                        require(vehicle.tankCapacity.isFinite() && vehicle.tankCapacity > 0.0) { "该车辆的油箱容量数据异常，请先前往设置编辑车辆修正" }
                        require(paid.isFinite() && paid >= 0.0) { "实付金额必须是有效的非负数" }
                        require(price.isFinite() && price > 0.0) { "加油单价必须大于 0" }
                        require(originalAmount == null || (originalAmount.isFinite() && originalAmount > 0.0)) { "原价必须大于 0" }

                        // 与 FuelScreen 一致：原价未填时以实付金额作为有效原价。
                        val total = originalAmount ?: paid
                        require(total.isFinite() && total > 0.0) { "原价必须大于 0" }
                        val discount = if (originalAmount != null) total - paid else null
                        require(discount == null || discount >= 0.0) { "优惠金额不能超过原价" }
                        require(discount == null || kotlin.math.abs((total - discount) - paid) <= 0.02) {
                            "原价减去优惠金额应等于实付金额"
                        }

                        // FuelScreen 的加油量由原价 ÷ 单价确定，而不是实付金额 ÷ 单价。
                        val volume = total / price
                        require(volume.isFinite() && volume > 0.0) { "计算出的加油量无效" }
                        require(volume <= vehicle.tankCapacity) { "加油量超出油箱容量(${vehicle.tankCapacity}L)" }
                        require(kotlin.math.abs(volume * price - total) <= 0.05) { "加油量乘以单价应等于原价" }

                        require(remaining == null || (remaining.isFinite() && remaining >= 0.0 && remaining <= vehicle.tankCapacity + 1e-6)) {
                            "剩余油量无效或超出容量"
                        }
                        require(odometer == null || (odometer.isFinite() && odometer >= 0.0)) { "里程必须是有效的非负数" }
                        require(!isFull || remaining == null || kotlin.math.abs(remaining - vehicle.tankCapacity) < 0.01) {
                            "已勾选加满，但剩余油量与油箱容量不一致"
                        }

                        val db = AppDatabase.getInstance(applicationContext)
                        db.fuelDao().insert(
                            FuelRecord(
                                vehicleId = vehicle.id,
                                timestamp = System.currentTimeMillis(),
                                fuelGrade = vehicle.fuelGrade.ifBlank { "92#" },
                                odometer = odometer,
                                volume = volume,
                                totalAmount = total,
                                discount = discount,
                                actualPaidAmount = paid,
                                unitPrice = price,
                                remainingFuel = remaining,
                                isFull = isFull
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
    onSave: suspend (Vehicle, Double, Double, Double?, Double?, Double?, Boolean) -> Unit,
    onClose: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val glassBackdrop = rememberLayerBackdrop()
    // Resolve theme colors during composition; draw callbacks are not composable.
    val glassSurface = MiuixTheme.colorScheme.surface.copy(alpha = 0.58f)
    val glassOutline = MiuixTheme.colorScheme.outline.copy(alpha = 0.42f)
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    var vehicle by remember { mutableStateOf<Vehicle?>(null) }
    var paid by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var originalAmount by remember { mutableStateOf("") }
    var remaining by remember { mutableStateOf("") }
    var remainingUnitPercent by remember { mutableStateOf(false) }
    var isFullSelected by remember { mutableStateOf(false) }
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

    Box(modifier = Modifier.fillMaxWidth().imePadding().padding(8.dp)) {
        Box(
            modifier = Modifier.matchParentSize()
                .layerBackdrop(glassBackdrop)
                .background(MiuixTheme.colorScheme.background.copy(alpha = 0.18f))
        )
        Column(
            modifier = Modifier.fillMaxWidth()
                .drawBackdrop(
                    backdrop = glassBackdrop,
                    shape = { RoundedCornerShape(20.dp) },
                    effects = { textureBlurEffect(blurRadiusX = 24f, blurRadiusY = 24f) },
                    onDrawSurface = { drawRect(glassSurface) }
                )
                .border(1.dp, glassOutline, RoundedCornerShape(20.dp))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    BasicText("记油耗", style = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface))
                    BasicText(
                        vehicle?.let { listOf(it.brand, it.series).filter(String::isNotBlank).joinToString(" ") }
                            ?: if (loading) "正在读取车辆…" else "尚未添加车辆",
                        style = TextStyle(fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                    )
                }
                BasicText("关闭", modifier = Modifier.clickable(onClick = onClose).padding(6.dp), style = TextStyle(color = MiuixTheme.colorScheme.primary, fontSize = 13.sp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    FuelEntryField("原价金额（元，可不填）", originalAmount, { originalAmount = it; error = "" })
                    FuelEntryField("实付金额（元）", paid, { paid = it; error = "" }, focusRequester)
                    FuelEntryField("加油单价（元/L）", price, { price = it; error = "" })
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    FuelEntryField("当前公里数（km）", odometer, { odometer = it; error = "" })
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        BasicText(
                            if (remainingUnitPercent) "剩余油量（%）" else "剩余油量（L）",
                            style = TextStyle(fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().height(40.dp)
                                .background(MiuixTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                                .border(1.dp, MiuixTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                                .padding(horizontal = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val remainingState = rememberSyncedTextFieldState(remaining) {
                                remaining = it
                                isFullSelected = false
                                error = ""
                            }
                            BasicTextField(
                                state = remainingState,
                                modifier = Modifier.weight(1f),
                                lineLimits = TextFieldLineLimits.SingleLine,
                                inputTransformation = InputTransformation {
                                    if (!asCharSequence().matches(Regex("^\\d*\\.?\\d{0,3}$"))) {
                                        revertAllChanges()
                                    }
                                },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                textStyle = TextStyle(fontSize = 14.sp, color = MiuixTheme.colorScheme.onSurface),
                                decorator = TextFieldDecorator { inner ->
                                    if (remainingState.text.isEmpty()) {
                                        BasicText("请输入数字", style = TextStyle(color = MiuixTheme.colorScheme.onSurfaceSecondary, fontSize = 13.sp))
                                    }
                                    inner()
                                }
                            )
                            BasicText(
                                "加满",
                                modifier = Modifier.background(if (isFullSelected) MiuixTheme.colorScheme.primaryContainer else MiuixTheme.colorScheme.surface, RoundedCornerShape(6.dp)).clickable {
                                    val capacity = vehicle?.tankCapacity ?: 0.0
                                    if (capacity > 0.0) { remaining = if (remainingUnitPercent) "100" else capacity.toString(); isFullSelected = true; error = "" }
                                    else error = "当前车辆未设置有效油箱容量"
                                }.padding(horizontal = 7.dp, vertical = 4.dp),
                                maxLines = 1, softWrap = false,
                                style = TextStyle(fontSize = 10.sp, color = if (isFullSelected) MiuixTheme.colorScheme.onPrimaryContainer else MiuixTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                            )
                            BasicText(
                                if (remainingUnitPercent) "L" else "%",
                                modifier = Modifier.background(MiuixTheme.colorScheme.surfaceVariant, RoundedCornerShape(6.dp)).clickable {
                                    val capacity = vehicle?.tankCapacity ?: 0.0
                                    if (capacity > 0.0) {
                                        val current = remaining.toDoubleOrNull()
                                        remaining = if (current == null) "" else if (remainingUnitPercent) "%.2f".format(current * capacity / 100.0) else "%.1f".format(current / capacity * 100.0)
                                        remainingUnitPercent = !remainingUnitPercent
                                        error = ""
                                    } else error = "当前车辆未设置有效油箱容量"
                                }.padding(horizontal = 7.dp, vertical = 4.dp),
                                maxLines = 1, softWrap = false,
                                style = TextStyle(fontSize = 10.sp, color = MiuixTheme.colorScheme.primary, fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        BasicText(" ", style = TextStyle(fontSize = 12.sp))
                        Box(
                            modifier = Modifier.fillMaxWidth().height(40.dp)
                                .background(MiuixTheme.colorScheme.primary, RoundedCornerShape(12.dp))
                                .clickable(enabled = !saving && !loading) {
                                    val current = vehicle
                                    val p = paid.toDoubleOrNull()
                                    val u = price.toDoubleOrNull()
                                    val original = originalAmount.toDoubleOrNull()
                                    val remInput = remaining.toDoubleOrNull()
                                    val rem = remInput?.let { if (remainingUnitPercent) it * (current?.tankCapacity ?: 0.0) / 100.0 else it }
                                    val odo = odometer.toDoubleOrNull()
                                    if (current == null || p == null || u == null ||
                                        (originalAmount.isNotBlank() && original == null) ||
                                        (remaining.isNotBlank() && rem == null) ||
                                        (odometer.isNotBlank() && odo == null)
                                    ) {
                                        error = "请检查已填写的数字"
                                    } else {
                                        saving = true
                                        scope.launch {
                                            try {
                                                onSave(current, p, u, original, rem, odo, isFullSelected)
                                                onClose()
                                            } catch (e: Exception) {
                                                error = e.message ?: "保存失败"
                                            } finally {
                                                saving = false
                                            }
                                        }
                                    }
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            BasicText(
                                if (saving) "正在保存…" else "保存记录",
                                style = TextStyle(color = MiuixTheme.colorScheme.onPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            )
                        }
                    }
                }
            }
            val effectiveTotal = originalAmount.toDoubleOrNull() ?: paid.toDoubleOrNull()
            val unitPrice = price.toDoubleOrNull()
            BasicText(
                if (effectiveTotal != null && unitPrice != null && unitPrice > 0.0) "预计加油量：${"%.2f".format(effectiveTotal / unitPrice)} L"
                else "加油量将按原价 ÷ 单价自动计算",
                style = TextStyle(fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
            )
            if (error.isNotBlank()) BasicText(error, style = TextStyle(color = MiuixTheme.colorScheme.error, fontSize = 12.sp))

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
        if (label.isNotBlank()) BasicText(label, style = TextStyle(fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary))
        val textFieldState = rememberSyncedTextFieldState(value, onValueChange)
        BasicTextField(
            state = textFieldState,
            modifier = Modifier.fillMaxWidth().height(40.dp)
                .background(MiuixTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                .border(1.dp, MiuixTheme.colorScheme.outline, RoundedCornerShape(12.dp))
                .padding(horizontal = 10.dp)
                .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier),
            lineLimits = TextFieldLineLimits.SingleLine,
            inputTransformation = InputTransformation {
                if (!asCharSequence().matches(Regex("^\\d*\\.?\\d{0,3}$"))) {
                    revertAllChanges()
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            decorator = TextFieldDecorator { inner ->
                if (textFieldState.text.isEmpty()) {
                    BasicText("请输入数字", style = TextStyle(color = MiuixTheme.colorScheme.onSurfaceSecondary, fontSize = 14.sp))
                }
                inner()
            }
        )
    }
}
