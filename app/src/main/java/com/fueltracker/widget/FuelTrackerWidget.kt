package com.fueltracker.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.appwidget.cornerRadius
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltracker.data.AppDatabase
import com.fueltracker.data.FuelRecord
import com.fueltracker.data.Vehicle
import com.fueltracker.util.FuelCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration.Companion.seconds
import java.util.Locale

private val MODE = stringPreferencesKey("fuel_widget_mode")
private val FIELD = stringPreferencesKey("fuel_widget_field")
private val PAID = stringPreferencesKey("fuel_widget_paid")
private val PRICE = stringPreferencesKey("fuel_widget_price")
private val REMAINING = stringPreferencesKey("fuel_widget_remaining")
private val ODOMETER = stringPreferencesKey("fuel_widget_odometer")
private val ERROR = stringPreferencesKey("fuel_widget_error")
private val ACTION = ActionParameters.Key<String>("fuel_action")
private val LARGE = ActionParameters.Key<Boolean>("fuel_large")
private val COMPACT = ActionParameters.Key<Boolean>("fuel_compact")
private val WIDE = ActionParameters.Key<Boolean>("fuel_wide")

private data class Snapshot(
    val vehicle: String, val grade: String, val latest: String, val average: String,
    val distance: String, val volume: String, val cost: String, val count: String
)

class FuelTrackerSmallWidget : FuelWidgetBase(false)
class FuelTrackerLargeWidget : FuelWidgetBase(true)
class FuelTrackerMiniWidget : FuelWidgetBase(false, compact = true, wide = false)
class FuelTrackerWideWidget : FuelWidgetBase(false, compact = true, wide = true)

open class FuelWidgetBase(
    private val large: Boolean,
    private val compact: Boolean = false,
    private val wide: Boolean = false
) : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Single
    override val stateDefinition = PreferencesGlanceStateDefinition

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val first = try {
            withTimeoutOrNull(10.seconds) { withContext(Dispatchers.IO) { loadSnapshot(context) } }
                ?: emptySnapshot("数据加载超时")
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("FuelTrackerWidget", "load snapshot failed", e)
            emptySnapshot("暂时无法读取数据")
        }
        val flow = observeSnapshot(context)
        provideContent {
            val data = flow.collectAsState(initial = first).value
            FuelWidgetContent(data, large, compact, wide, currentState<Preferences>())
        }
    }
}

class FuelTrackerSmallWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FuelTrackerSmallWidget()
}
class FuelTrackerLargeWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FuelTrackerLargeWidget()
}
class FuelTrackerMiniWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FuelTrackerMiniWidget()
}
class FuelTrackerWideWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FuelTrackerWideWidget()
}

class FuelWidgetActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val action = parameters[ACTION] ?: return
        if (action == "open") {
            context.startActivity(
                Intent(context, FuelEntryActivity::class.java)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_MULTIPLE_TASK or android.content.Intent.FLAG_ACTIVITY_NO_ANIMATION)
            )
            return
        }
        val large = parameters[LARGE] ?: false
        val compact = parameters[COMPACT] ?: false
        val wide = parameters[WIDE] ?: false
        var failure: String? = null

        if (action == "save") {
            try {
                withContext(Dispatchers.IO) {
                    val db = AppDatabase.getInstance(context)
                    val vehicles = db.vehicleDao().getAllVehicles()
                    val vehicle = vehicles.firstOrNull { it.isCurrent } ?: vehicles.firstOrNull()
                        ?: error("请先添加车辆")
                    require(vehicle.fuelType != "纯电动") { "当前版本不支持纯电动车辆" }
                    val state = getAppWidgetState(context, PreferencesGlanceStateDefinition, glanceId)
                    val paid = state[PAID]?.toDoubleOrNull() ?: error("请输入有效的实付金额")
                    val price = state[PRICE]?.toDoubleOrNull() ?: error("请输入有效的加油单价")
                    val remaining = state[REMAINING]?.toDoubleOrNull() ?: error("请输入加油后的剩余油量")
                    val odometer = state[ODOMETER]?.toDoubleOrNull() ?: error("请输入当前公里数")
                    require(paid.isFinite() && paid > 0.0) { "实付金额必须大于 0" }
                    require(price.isFinite() && price > 0.0) { "加油单价必须大于 0" }
                    require(remaining.isFinite() && remaining >= 0.0 && remaining <= vehicle.tankCapacity) { "剩余油量超出油箱容量" }
                    require(odometer.isFinite() && odometer > 0.0) { "公里数必须大于 0" }
                    val volume = paid / price
                    require(volume.isFinite() && volume > 0.0) { "计算出的加油量无效" }
                    db.fuelDao().insert(FuelRecord(
                        vehicleId = vehicle.id, timestamp = System.currentTimeMillis(),
                        fuelGrade = vehicle.fuelGrade.ifBlank { "92#" }, odometer = odometer,
                        volume = volume, totalAmount = paid, actualPaidAmount = paid,
                        unitPrice = price, remainingFuel = remaining
                    ))
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                failure = e.message ?: "保存失败"
            }
        }

        updateAppWidgetState(context, glanceId) { state ->
            when {
                action == "cancel" -> { state[MODE] = "summary"; state[ERROR] = "" }
                action.startsWith("field:") -> { state[FIELD] = action.substringAfter(":"); state[ERROR] = "" }
                action.startsWith("digit:") -> {
                    val key = inputKey(state[FIELD] ?: "paid")
                    val old = state[key].orEmpty()
                    if (old.length < 12) state[key] = old + action.substringAfter(":")
                    state[ERROR] = ""
                }
                action == "dot" -> {
                    val key = inputKey(state[FIELD] ?: "paid")
                    val old = state[key].orEmpty()
                    if (!old.contains('.') && old.length < 11) state[key] = if (old.isEmpty()) "0." else old + "."
                    state[ERROR] = ""
                }
                action == "delete" -> {
                    val key = inputKey(state[FIELD] ?: "paid")
                    state[key] = state[key].orEmpty().dropLast(1); state[ERROR] = ""
                }
                action == "save" && failure == null -> {
                    state[MODE] = "summary"; state[PAID] = ""; state[PRICE] = ""
                    state[REMAINING] = ""; state[ODOMETER] = ""; state[ERROR] = ""
                }
                action == "save" -> state[ERROR] = failure ?: "保存失败"
            }
        }
        when {
            large -> FuelTrackerLargeWidget().update(context, glanceId)
            compact && wide -> FuelTrackerWideWidget().update(context, glanceId)
            compact -> FuelTrackerMiniWidget().update(context, glanceId)
            else -> FuelTrackerSmallWidget().update(context, glanceId)
        }
    }
}

private fun inputKey(field: String) = when (field) {
    "price" -> PRICE
    "remaining" -> REMAINING
    "odometer" -> ODOMETER
    else -> PAID
}

@Composable
@androidx.glance.GlanceComposable
private fun FuelWidgetContent(data: Snapshot, large: Boolean, compact: Boolean, wide: Boolean, state: Preferences) {
    val darkText = ColorProvider(Color(0xFF2C2C2C), Color(0xFFE6E6E6))
    val secondary = ColorProvider(Color(0xFF626269), Color(0xFFB0B0B5))
    // Glance/RemoteViews cannot blur launcher wallpaper; use translucent glass tints.
    val surface = ColorProvider(Color(0xD9F4F4F7), Color(0xD9121218))
    val tile = ColorProvider(Color(0xAEE5E5EA), Color(0xA82C2C32))
    val accent = ColorProvider(Color(0xFF1677FF), Color(0xFF4096FF))
    Column(GlanceModifier.fillMaxSize().background(surface).cornerRadius(if (compact) 18.dp else 22.dp).padding(if (large) 12.dp else if (compact) 8.dp else 9.dp).padding(top = if (!large && !compact) 5.dp else 0.dp)) {
        if (state[MODE] == "__legacy_entry_disabled__") {
            EntryContent(data, large, compact, wide, state, darkText, secondary, tile, accent)
        } else {
            if (compact) {
                if (wide) {
                    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Column(GlanceModifier.defaultWeight()) {
                            Text(data.vehicle, maxLines = 1, style = TextStyle(color = secondary, fontSize = 9.sp))
                            Text(data.average, style = TextStyle(color = darkText, fontSize = 25.sp, fontWeight = FontWeight.Bold))
                            Text("平均油耗 · L/100km", style = TextStyle(color = secondary, fontSize = 8.sp))
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("累计里程", style = TextStyle(color = secondary, fontSize = 8.sp))
                            Text("${data.distance} km", style = TextStyle(color = darkText, fontSize = 12.sp, fontWeight = FontWeight.Bold))
                            Text("累计支付  ${data.cost} 元", style = TextStyle(color = secondary, fontSize = 9.sp))
                        }
                        Spacer(GlanceModifier.width(8.dp))
                        Text("＋", modifier = GlanceModifier.background(accent).cornerRadius(12.dp)
                            .clickable(actionRunCallback<FuelWidgetActionCallback>(actionParametersOf(ACTION to "open", COMPACT to true, WIDE to true)))
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                            style = TextStyle(color = ColorProvider(Color.White, Color.White), fontSize = 16.sp, fontWeight = FontWeight.Bold))
                    }
                } else {
                    Row(GlanceModifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                        Column(GlanceModifier.defaultWeight()) {
                            Text(data.average, style = TextStyle(color = darkText, fontSize = 24.sp, fontWeight = FontWeight.Bold))
                            Text("L/100km 平均油耗", style = TextStyle(color = secondary, fontSize = 8.sp))
                        }
                        Text("＋", modifier = GlanceModifier.background(accent).cornerRadius(12.dp)
                            .clickable(actionRunCallback<FuelWidgetActionCallback>(actionParametersOf(ACTION to "open", COMPACT to true)))
                            .padding(horizontal = 9.dp, vertical = 7.dp),
                            style = TextStyle(color = ColorProvider(Color.White, Color.White), fontSize = 15.sp, fontWeight = FontWeight.Bold))
                    }
                }
            } else {
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(GlanceModifier.defaultWeight()) {
                    Text("随记油耗", style = TextStyle(color = darkText, fontSize = if (large) 14.sp else 12.sp, fontWeight = FontWeight.Bold))
                    Text(data.vehicle, maxLines = 1, style = TextStyle(color = secondary, fontSize = 9.sp))
                }
                Text("＋ 记油耗",
                    modifier = GlanceModifier.background(accent).cornerRadius(14.dp)
                        .clickable(actionRunCallback<FuelWidgetActionCallback>(actionParametersOf(ACTION to "open", LARGE to large, COMPACT to compact, WIDE to wide)))
                        .padding(horizontal = 9.dp, vertical = 5.dp),
                    style = TextStyle(color = ColorProvider(Color.White, Color.White), fontSize = 10.sp, fontWeight = FontWeight.Bold))
            }
            Spacer(GlanceModifier.height(if (large) 5.dp else 3.dp))
            Column(
                modifier = GlanceModifier.fillMaxWidth(),
                horizontalAlignment = Alignment.Start
            ) {
                Text(
                    data.average,
                    style = TextStyle(
                        color = darkText,
                        fontSize = if (large) 28.sp else 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Text("平均油耗 · L/100km", style = TextStyle(color = secondary, fontSize = 9.sp))
            }
            Spacer(GlanceModifier.height(if (large) 7.dp else 20.dp))
            Row(GlanceModifier.fillMaxWidth().background(tile).cornerRadius(12.dp).padding(if (large) 12.dp else 9.dp)) {
                Stat("累计里程", data.distance, "km", darkText, secondary, GlanceModifier.defaultWeight())
                if (large) {
                    Stat("累计加油", data.volume, "L", darkText, secondary, GlanceModifier.defaultWeight())
                    Stat("累计支出", data.cost, "元", darkText, secondary, GlanceModifier.defaultWeight())
                    Stat("加油次数", data.count, "次", darkText, secondary, GlanceModifier.defaultWeight())
                } else {
                    // 2×2 仅显示累计里程和累计支出，不显示加油次数。
                    Stat("支出", data.cost, "元", darkText, secondary, GlanceModifier.defaultWeight())
                }
            }
            }
        }
    }
}

@Composable
@androidx.glance.GlanceComposable
private fun Stat(label: String, value: String, unit: String, text: GlanceColorProvider, secondary: GlanceColorProvider, modifier: GlanceModifier) {
    Column(modifier) {
        Text(label, maxLines = 1, style = TextStyle(color = secondary, fontSize = 8.sp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(value, maxLines = 1, style = TextStyle(color = text, fontSize = 12.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.width(2.dp))
            Text(unit, style = TextStyle(color = secondary, fontSize = 8.sp))
        }
    }
}

@Composable
@androidx.glance.GlanceComposable
private fun EntryContent(
    data: Snapshot, large: Boolean, compact: Boolean, wide: Boolean, state: Preferences, text: GlanceColorProvider,
    secondary: GlanceColorProvider, tile: GlanceColorProvider, accent: GlanceColorProvider
) {
    val field = state[FIELD] ?: "paid"
    val fields = listOf(
        Triple("paid", "实付金额", state[PAID].orEmpty()),
        Triple("price", "加油单价", state[PRICE].orEmpty()),
        Triple("remaining", "剩余油量", state[REMAINING].orEmpty()),
        Triple("odometer", "当前公里数", state[ODOMETER].orEmpty())
    )
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("记油耗", style = TextStyle(color = text, fontSize = 13.sp, fontWeight = FontWeight.Bold))
        Spacer(GlanceModifier.defaultWeight())
        Text("取消", modifier = GlanceModifier.clickable(actionRunCallback<FuelWidgetActionCallback>(actionParametersOf(ACTION to "cancel", LARGE to large, COMPACT to compact, WIDE to wide))).padding(4.dp), style = TextStyle(color = secondary, fontSize = 10.sp))
        Text("保存", modifier = GlanceModifier.background(accent).cornerRadius(9.dp)
            .clickable(actionRunCallback<FuelWidgetActionCallback>(actionParametersOf(ACTION to "save", LARGE to large, COMPACT to compact, WIDE to wide)))
            .padding(horizontal = 9.dp, vertical = 4.dp),
            style = TextStyle(color = ColorProvider(Color.White, Color(0xFF20211F)), fontSize = 10.sp, fontWeight = FontWeight.Bold))
    }
    Text(data.vehicle, maxLines = 1, style = TextStyle(color = secondary, fontSize = 8.sp))
    Row(GlanceModifier.fillMaxWidth()) {
        fields.forEach { item ->
            Text(item.second,
                modifier = GlanceModifier.defaultWeight().padding(end = 2.dp).background(if (field == item.first) accent else tile)
                    .cornerRadius(6.dp).clickable(actionRunCallback<FuelWidgetActionCallback>(actionParametersOf(ACTION to "field:${item.first}", LARGE to large, COMPACT to compact, WIDE to wide)))
                    .padding(vertical = 5.dp),
                style = TextStyle(color = if (field == item.first) ColorProvider(Color.White, Color(0xFF20211F)) else secondary, fontSize = if (large) 9.sp else 7.sp))
        }
    }
    val selected = fields.first { it.first == field }
    Row(GlanceModifier.fillMaxWidth().background(tile).cornerRadius(8.dp).padding(horizontal = 8.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(selected.second, style = TextStyle(color = secondary, fontSize = 9.sp))
        Spacer(GlanceModifier.width(8.dp))
        Text(selected.third.ifBlank { "点击数字输入" }, style = TextStyle(color = text, fontSize = if (large) 17.sp else 13.sp, fontWeight = FontWeight.Bold))
    }
    Spacer(GlanceModifier.height(3.dp))
    val keys = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(".", "0", "⌫"))
    keys.forEach { row ->
        Row(GlanceModifier.fillMaxWidth()) {
            row.forEach { key ->
                val action = when (key) { "." -> "dot"; "⌫" -> "delete"; else -> "digit:$key" }
                Text(key, modifier = GlanceModifier.defaultWeight().padding(2.dp).background(tile).cornerRadius(6.dp)
                    .clickable(actionRunCallback<FuelWidgetActionCallback>(actionParametersOf(ACTION to action, LARGE to large, COMPACT to compact, WIDE to wide)))
                    .padding(vertical = if (large) 6.dp else 3.dp),
                    style = TextStyle(color = text, fontSize = if (large) 14.sp else 11.sp, fontWeight = FontWeight.Medium))
            }
        }
    }
    state[ERROR]?.takeIf { it.isNotBlank() }?.let {
        Text(it, maxLines = 1, style = TextStyle(color = ColorProvider(Color(0xFFFF3B30), Color(0xFFFF453A)), fontSize = 8.sp))
    }
}

private suspend fun loadSnapshot(context: Context): Snapshot {
    val db = AppDatabase.getInstance(context)
    val vehicles = db.vehicleDao().getAllVehicles()
    val vehicle = vehicles.firstOrNull { it.isCurrent } ?: vehicles.firstOrNull()
        ?: return emptySnapshot("尚未添加车辆")
    return buildSnapshot(vehicle, db.fuelDao().getRecordsByVehicleId(vehicle.id))
}
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private fun observeSnapshot(context: Context): Flow<Snapshot> {
    val db = AppDatabase.getInstance(context)
    return db.vehicleDao().observeAllVehicles().flatMapLatest { vehicles ->
        val vehicle = vehicles.firstOrNull { it.isCurrent } ?: vehicles.firstOrNull()
        if (vehicle == null) flowOf(emptySnapshot("尚未添加车辆"))
        else db.fuelDao().observeRecords(vehicle.id).map { buildSnapshot(vehicle, it) }
    }
}
private fun buildSnapshot(vehicle: Vehicle, records: List<FuelRecord>): Snapshot {
    val results = FuelCalculator.calculateAll(records, vehicle)
    val latest = results.filter { FuelCalculator.isTrendUsable(it) }.maxByOrNull { it.endTimestamp }
    val summary = FuelCalculator.calculateSummary(records, vehicle)
    val refuels = records.filter { !it.isInitialRecord && it.volume > 0.0 }
    return Snapshot(
        listOf(vehicle.brand, vehicle.series).filter { it.isNotBlank() }.joinToString(" ").ifBlank { "当前车辆" },
        vehicle.fuelGrade,
        latest?.consumption?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "--",
        (summary.robustAverageConsumption ?: summary.averageConsumption)?.takeIf { it.isFinite() && it > 0.0 }?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "--",
        summary.totalDistance.takeIf { it > 0.0 }?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "--",
        refuels.sumOf { it.volume }.takeIf { it > 0.0 }?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "--",
        refuels.sumOf { it.actualPaidAmount }.takeIf { it > 0.0 }?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "--",
        refuels.size.toString()
    )
}
private fun emptySnapshot(vehicle: String) = Snapshot(vehicle, "", "--", "--", "--", "--", "--", "--")
