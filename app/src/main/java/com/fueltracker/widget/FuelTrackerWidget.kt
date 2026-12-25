package com.fueltracker.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.action.actionStartActivity
import android.content.Intent
import androidx.glance.LocalContext
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.color.ColorProvider
import androidx.glance.unit.ColorProvider as GlanceColorProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltracker.data.AppDatabase
import com.fueltracker.util.FuelCalculator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.util.Locale

private data class FuelWidgetSnapshot(
    val vehicleName: String,
    val latestConsumption: String,
    val averageConsumption: String,
    val totalDistance: String,
    val totalVolume: String,
    val totalCost: String,
    val refuelCount: String
)

class FuelTrackerWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(
        setOf(
            DpSize(180.dp, 110.dp),
            DpSize(180.dp, 230.dp)
        )
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        android.util.Log.d("FuelTrackerWidget", "provideGlance START id=$id")
        // 数据读取必须有边界：Glance 在内容生成前失败时会一直显示 initialLayout。
        // 数据库首次打开、迁移或统计计算异常时，使用可见错误状态代替无限加载。
        val snapshot = try {
            withTimeoutOrNull(10_000L) {
                withContext(Dispatchers.IO) {
                    loadSnapshot(context)
                }
            } ?: run {
                android.util.Log.w("FuelTrackerWidget", "数据加载超时 id=$id")
                FuelWidgetSnapshot(
                "数据加载超时",
                "--", "--", "--", "--", "--", "--"
                )
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            android.util.Log.e("FuelTrackerWidget", "加载组件数据失败", e)
            FuelWidgetSnapshot(
                "暂时无法读取数据",
                "--", "--", "--", "--", "--", "--"
            )
        }

        android.util.Log.d("FuelTrackerWidget", "provideGlance DATA_READY id=$id vehicle=${snapshot.vehicleName} latest=${snapshot.latestConsumption}")
        // provideContent 后 Glance 会保持当前 composition 一段时间；
        // update() 不会重启仍在运行的 provideGlance，因此必须在 composition 内订阅 Room Flow。
        val snapshotFlow = observeSnapshot(context)
        provideContent {
            val liveSnapshot = snapshotFlow.collectAsState(initial = snapshot).value
            FuelTrackerWidgetContent(liveSnapshot)
        }
        android.util.Log.d("FuelTrackerWidget", "provideGlance CONTENT_PROVIDED id=$id")
    }
}

class FuelTrackerWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = FuelTrackerWidget()

    override fun onReceive(context: Context, intent: Intent) {
        android.util.Log.d(
            "FuelTrackerWidget",
            "Receiver onReceive action=${intent.action}"
        )
        super.onReceive(context, intent)
    }
}

private suspend fun loadSnapshot(context: Context): FuelWidgetSnapshot {
    val database = AppDatabase.getInstance(context)
    val vehicles = database.vehicleDao().getAllVehicles()
    val vehicle = vehicles.firstOrNull { it.isCurrent } ?: vehicles.firstOrNull()

    if (vehicle == null) {
        return FuelWidgetSnapshot("尚未添加车辆", "--", "--", "--", "--", "--", "--")
    }

    val records = database.fuelDao().getRecordsByVehicleId(vehicle.id)
    return buildSnapshot(vehicle, records)
}

private fun observeSnapshot(context: Context): Flow<FuelWidgetSnapshot> {
    val database = AppDatabase.getInstance(context)
    return database.vehicleDao().observeAllVehicles()
        .flatMapLatest { vehicles ->
            val vehicle = vehicles.firstOrNull { it.isCurrent } ?: vehicles.firstOrNull()
            if (vehicle == null) {
                flowOf(FuelWidgetSnapshot("尚未添加车辆", "--", "--", "--", "--", "--", "--"))
            } else {
                database.fuelDao().observeRecords(vehicle.id)
                    .map { records -> buildSnapshot(vehicle, records) }
            }
        }
}

private fun buildSnapshot(
    vehicle: com.fueltracker.data.Vehicle,
    records: List<com.fueltracker.data.FuelRecord>
): FuelWidgetSnapshot {
    val results = FuelCalculator.calculateAll(records, vehicle)
    val latest = results
        .filter { FuelCalculator.isTrendUsable(it) }
        .maxByOrNull { it.endTimestamp }
    val summary = FuelCalculator.calculateSummary(records, vehicle)

    val refuels = records.filter { !it.isInitialRecord && it.volume > 0.0 }
    val totalVolume = refuels.sumOf { it.volume }
    val totalCost = refuels.sumOf { it.actualPaidAmount }

    return FuelWidgetSnapshot(
        vehicleName = listOf(vehicle.brand, vehicle.series, vehicle.model)
            .filter { it.isNotBlank() }
            .joinToString(" ")
            .ifBlank { "当前车辆" },
        latestConsumption = latest?.consumption?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "--",
        averageConsumption = (summary.robustAverageConsumption ?: summary.averageConsumption)
            ?.takeIf { it.isFinite() && it > 0.0 }
            ?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "--",
        totalDistance = summary.totalDistance.takeIf { it > 0.0 }
            ?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "--",
        totalVolume = totalVolume.takeIf { it > 0.0 }
            ?.let { String.format(Locale.getDefault(), "%.1f", it) } ?: "--",
        totalCost = totalCost.takeIf { it > 0.0 }
            ?.let { String.format(Locale.getDefault(), "%.0f", it) } ?: "--",
        refuelCount = refuels.size.toString()
    )
}

@androidx.glance.GlanceComposable
@androidx.compose.runtime.Composable
private fun FuelTrackerWidgetContent(snapshot: FuelWidgetSnapshot) {
    val context = LocalContext.current
    val expanded = LocalSize.current.height >= 190.dp
    val textColor = ColorProvider(Color(0xFF242522), Color(0xFFF0F0EC))
    val secondaryColor = ColorProvider(Color(0xFF777872), Color(0xFFAAA99F))
    val surfaceColor = ColorProvider(Color(0xFFF0F0EC), Color(0xFF20211F))
    val buttonColor = ColorProvider(Color(0xFF30312E), Color(0xFFE6E6E0))

    if (!expanded) {
        // 2×2：用紧凑的三段式布局填满高度，避免只显示主油耗和一个按钮。
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(surfaceColor)
                .cornerRadius(24.dp)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "随记油耗",
                    style = TextStyle(color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.width(6.dp))
                Text(
                    text = snapshot.vehicleName,
                    maxLines = 1,
                    style = TextStyle(color = secondaryColor, fontSize = 10.sp)
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = "＋ 加油",
                    modifier = GlanceModifier
                        .background(buttonColor)
                        .cornerRadius(14.dp)
                        .clickable(actionStartActivity(Intent(context, QuickFuelEntryActivity::class.java)))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFFFFFFF), Color(0xFF20211F)),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(GlanceModifier.height(5.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = snapshot.latestConsumption,
                        style = TextStyle(color = textColor, fontSize = 29.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "最近油耗 · L/100km",
                        style = TextStyle(color = secondaryColor, fontSize = 9.sp)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = snapshot.averageConsumption,
                        style = TextStyle(color = textColor, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "历史平均",
                        style = TextStyle(color = secondaryColor, fontSize = 9.sp)
                    )
                }
            }

            Spacer(GlanceModifier.height(5.dp))

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ColorProvider(Color(0xFFE7E7E1), Color(0xFF292A27)))
                    .cornerRadius(12.dp)
                    .padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompactWidgetMetric("累计里程", snapshot.totalDistance, "km", textColor, secondaryColor, GlanceModifier.defaultWeight())
                CompactWidgetMetric("累计支出", snapshot.totalCost, "元", textColor, secondaryColor, GlanceModifier.defaultWeight())
                CompactWidgetMetric("加油次数", snapshot.refuelCount, "次", textColor, secondaryColor, GlanceModifier.defaultWeight())
            }
        }
    } else {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(surfaceColor)
                .cornerRadius(24.dp)
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "随记油耗",
                    style = TextStyle(color = textColor, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                )
                Spacer(GlanceModifier.width(7.dp))
                Text(
                    text = snapshot.vehicleName,
                    maxLines = 1,
                    style = TextStyle(color = secondaryColor, fontSize = 11.sp)
                )
                Spacer(GlanceModifier.defaultWeight())
                Text(
                    text = "＋ 加油",
                    modifier = GlanceModifier
                        .background(buttonColor)
                        .cornerRadius(16.dp)
                        .clickable(actionStartActivity(Intent(context, QuickFuelEntryActivity::class.java)))
                        .padding(horizontal = 11.dp, vertical = 5.dp),
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFFFFFFF), Color(0xFF20211F)),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
            }

            Spacer(GlanceModifier.height(12.dp))

            Row(
                modifier = GlanceModifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = GlanceModifier.defaultWeight()) {
                    Text(
                        text = snapshot.latestConsumption,
                        style = TextStyle(color = textColor, fontSize = 34.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "最近有效油耗 · L/100km",
                        style = TextStyle(color = secondaryColor, fontSize = 10.sp)
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = snapshot.averageConsumption,
                        style = TextStyle(color = textColor, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "历史平均",
                        style = TextStyle(color = secondaryColor, fontSize = 10.sp)
                    )
                }
            }

            Spacer(GlanceModifier.height(15.dp))

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ColorProvider(Color(0xFFE7E7E1), Color(0xFF292A27)))
                    .cornerRadius(14.dp)
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                WidgetMetric("累计里程", snapshot.totalDistance, "km", textColor, secondaryColor, GlanceModifier.defaultWeight())
                WidgetMetric("累计加油", snapshot.totalVolume, "L", textColor, secondaryColor, GlanceModifier.defaultWeight())
            }

            Spacer(GlanceModifier.height(10.dp))

            Row(
                modifier = GlanceModifier
                    .fillMaxWidth()
                    .background(ColorProvider(Color(0xFFE7E7E1), Color(0xFF292A27)))
                    .cornerRadius(14.dp)
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            ) {
                WidgetMetric("累计支出", snapshot.totalCost, "元", textColor, secondaryColor, GlanceModifier.defaultWeight())
                WidgetMetric("加油次数", snapshot.refuelCount, "次", textColor, secondaryColor, GlanceModifier.defaultWeight())
            }
        }
    }
}

@androidx.glance.GlanceComposable
@androidx.compose.runtime.Composable
private fun CompactWidgetMetric(
    label: String,
    value: String,
    unit: String,
    textColor: GlanceColorProvider,
    secondaryColor: GlanceColorProvider,
    modifier: GlanceModifier
) {
    Column(modifier = modifier) {
        Text(text = label, style = TextStyle(color = secondaryColor, fontSize = 8.sp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = value, style = TextStyle(color = textColor, fontSize = 13.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.width(2.dp))
            Text(text = unit, style = TextStyle(color = secondaryColor, fontSize = 8.sp))
        }
    }
}

@androidx.glance.GlanceComposable
@androidx.compose.runtime.Composable
private fun WidgetMetric(
    label: String,
    value: String,
    unit: String,
    textColor: GlanceColorProvider,
    secondaryColor: GlanceColorProvider,
    modifier: GlanceModifier
) {
    Column(modifier = modifier) {
        Text(text = label, style = TextStyle(color = secondaryColor, fontSize = 10.sp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(text = value, style = TextStyle(color = textColor, fontSize = 16.sp, fontWeight = FontWeight.Bold))
            Spacer(GlanceModifier.width(3.dp))
            Text(text = unit, style = TextStyle(color = secondaryColor, fontSize = 9.sp))
        }
    }
}
