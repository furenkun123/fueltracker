package com.fueltracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltracker.data.FuelRecord
import com.fueltracker.ui.miuix.MiuixCard
import com.fueltracker.ui.miuix.MiuixFilterChip
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Calendar

private data class MonthlyFuelExpensePoint(
    val year: Int,
    val month: Int,
    val amount: Double
)

@Composable
fun MonthlyFuelExpenseCard(records: List<FuelRecord>) {
    val secondaryColor = MiuixTheme.colorScheme.onSurfaceSecondary
    val surfaceColor = MiuixTheme.colorScheme.onSurface
    val barColor = MiuixTheme.colorScheme.primary
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val scrollState = rememberScrollState()

    val monthlyPoints = remember(records) {
        val transactions = records
            .filter { it.actualPaidAmount.isFinite() && it.actualPaidAmount > 0.0 }
        val amountsByMonth = transactions
            .groupBy { record ->
                Calendar.getInstance().apply { timeInMillis = record.timestamp }
                    .let { it.get(Calendar.YEAR) * 12 + it.get(Calendar.MONTH) }
            }
            .mapValues { (_, monthRecords) -> monthRecords.sumOf { it.actualPaidAmount } }
            .filterValues { it.isFinite() && it > 0.0 }

        amountsByMonth.toSortedMap().map { (monthIndex, amount) ->
            MonthlyFuelExpensePoint(
                year = Math.floorDiv(monthIndex, 12),
                month = Math.floorMod(monthIndex, 12) + 1,
                amount = amount
            )
        }
    }

    LaunchedEffect(monthlyPoints) {
        withFrameNanos { }
        scrollState.scrollTo(scrollState.maxValue)
    }

    val maxAmount = monthlyPoints.maxOfOrNull { it.amount } ?: 0.0
    val yMax = maxAmount.takeIf { it > 0.0 } ?: 1.0

    MiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "每月加油费用",
                style = MiuixTheme.textStyles.title4,
                fontWeight = FontWeight.SemiBold,
                color = surfaceColor
            )

            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val axisWidth = 44.dp
                val plotViewportWidth = (maxWidth - axisWidth).coerceAtLeast(0.dp)
                val slotWidth = plotViewportWidth / 8
                val contentWidth = slotWidth * maxOf(8, monthlyPoints.size)
                val chartHeight = 176.dp
                val topPadding = with(density) { 18.dp.toPx() }
                val bottomPadding = with(density) { 30.dp.toPx() }

                if (monthlyPoints.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(chartHeight),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "暂无加油费用数据",
                            fontSize = 12.sp,
                            color = secondaryColor
                        )
                    }
                } else Row(modifier = Modifier.fillMaxWidth()) {
                    Canvas(
                        modifier = Modifier
                            .width(axisWidth)
                            .height(chartHeight)
                    ) {
                        val labelArea = with(density) { 14.dp.toPx() }
                        val plotTop = topPadding + labelArea
                        val plotHeight = size.height - plotTop - bottomPadding
                        for (step in 0..2) {
                            val fraction = step / 2f
                            val y = plotTop + plotHeight * (1f - fraction)
                            val label = textMeasurer.measure(
                                if (step == 0) "0" else formatChartAmount(yMax * fraction),
                                TextStyle(color = secondaryColor, fontSize = 9.sp)
                            )
                            drawText(
                                label,
                                topLeft = Offset(
                                    size.width - label.size.width - 5.dp.toPx(),
                                    y - label.size.height / 2f
                                )
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .width(plotViewportWidth)
                            .height(chartHeight)
                            .horizontalScroll(scrollState)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .width(contentWidth)
                                .height(chartHeight)
                        ) {
                            val labelArea = with(density) { 14.dp.toPx() }
                            val plotTop = topPadding + labelArea
                            val plotHeight = size.height - plotTop - bottomPadding
                            val slotWidthPx = size.width / maxOf(8, monthlyPoints.size)
                            val labelStyle = TextStyle(color = secondaryColor, fontSize = 8.sp)
                            val amountStyle = TextStyle(color = secondaryColor, fontSize = 8.sp)

                            for (step in 0..2) {
                                val fraction = step / 2f
                                val y = plotTop + plotHeight * (1f - fraction)
                                drawLine(
                                    color = surfaceColor.copy(alpha = 0.12f),
                                    start = Offset(0f, y),
                                    end = Offset(size.width, y),
                                    strokeWidth = 1.dp.toPx()
                                )
                            }

                            monthlyPoints.forEachIndexed { index, point ->
                                val centerX = slotWidthPx * (index + 0.5f)
                                val barHeight = (point.amount / yMax).toFloat() * plotHeight
                                if (barHeight > 0f) {
                                    val barTop = plotTop + plotHeight - barHeight
                                    drawRoundRect(
                                        color = barColor,
                                        topLeft = Offset(
                                            centerX - slotWidthPx * 0.28f,
                                            barTop
                                        ),
                                        size = androidx.compose.ui.geometry.Size(
                                            slotWidthPx * 0.56f,
                                            barHeight
                                        ),
                                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx())
                                    )

                                    val amountLabel = textMeasurer.measure(
                                        formatChartAmount(point.amount),
                                        amountStyle
                                    )
                                    drawText(
                                        amountLabel,
                                        topLeft = Offset(
                                            centerX - amountLabel.size.width / 2f,
                                            (barTop - amountLabel.size.height - 2.dp.toPx())
                                                .coerceAtLeast(topPadding - 2.dp.toPx())
                                        )
                                    )
                                }

                                val monthLabel = textMeasurer.measure(
                                    "%02d/%02d".format(point.year % 100, point.month),
                                    labelStyle
                                )
                                drawText(
                                    monthLabel,
                                    topLeft = Offset(
                                        centerX - monthLabel.size.width / 2f,
                                        size.height - monthLabel.size.height
                                    )
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "金额（元） · 左右滑动查看月份",
                fontSize = 11.sp,
                color = secondaryColor
            )
        }
    }
}

private fun formatChartAmount(amount: Double): String = when {
    amount >= 10_000.0 -> "%.1f万".format(amount / 10_000.0)
    amount < 1.0 -> "%.2f".format(amount)
    amount < 10.0 -> "%.1f".format(amount)
    else -> "%.0f".format(amount)
}

data class ConsumptionTrendPoint(
    val timestamp: Long,
    val value: Double,
    val distance: Double,
    val recordId: Long
)

// =================================================
// 趋势图
// =================================================

private data class MonthlyConsumptionPoint(
    val year: Int,
    val month: Int,
    val value: Double,
    val distance: Double,
    val count: Int
)

private val consumptionYearColors = listOf(
    Color(0xFF3988E8),
    Color(0xFF20A67A),
    Color(0xFFFF9845),
    Color(0xFF9B75D7),
    Color(0xFFE36B82),
    Color(0xFF20A6B8)
)

@Composable
fun ConsumptionTrendCard(
    points: List<ConsumptionTrendPoint>,
    years: List<Int>,
    selectedYears: Set<Int>,
    onYearsSelected: (Set<Int>) -> Unit
) {
    val onSurfaceColor = MiuixTheme.colorScheme.onSurface
    val secondaryColor = MiuixTheme.colorScheme.onSurfaceSecondary

    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    // 空集合代表全部年份
    val activeYears = remember(years, selectedYears) {
        if (selectedYears.isEmpty()) {
            years
        } else {
            years.filter { it in selectedYears }
        }
    }

    // 按年份、月份分组，计算加权平均油耗
    val monthlyPoints = remember(points, activeYears) {
        points
            .filter { point ->
                val year = Calendar.getInstance().apply {
                    timeInMillis = point.timestamp
                }.get(Calendar.YEAR)

                year in activeYears &&
                        point.value.isFinite() &&
                        point.distance.isFinite() &&
                        point.distance > 0.0
            }
            .groupBy { point ->
                val calendar = Calendar.getInstance().apply {
                    timeInMillis = point.timestamp
                }
                calendar.get(Calendar.YEAR) to (calendar.get(Calendar.MONTH) + 1)
            }
            .mapNotNull { (key, monthRecords) ->
                val totalDistance = monthRecords.sumOf { it.distance }
                if (!totalDistance.isFinite() || totalDistance <= 0.0) {
                    return@mapNotNull null
                }

                val weightedConsumption = monthRecords.sumOf {
                    it.value * it.distance
                } / totalDistance

                if (!weightedConsumption.isFinite()) {
                    return@mapNotNull null
                }

                MonthlyConsumptionPoint(
                    year = key.first,
                    month = key.second,
                    value = weightedConsumption,
                    distance = totalDistance,
                    count = monthRecords.size
                )
            }
            .sortedWith(compareBy({ it.year }, { it.month }))
    }

    // Y 轴范围
    val minValue = monthlyPoints.minOfOrNull { it.value } ?: 0.0
    val maxValue = monthlyPoints.maxOfOrNull { it.value } ?: 0.0

    val valueRange = (maxValue - minValue).takeIf { it > 0.0 } ?: 1.0

    val yMin = (minValue - valueRange * 0.15).coerceAtLeast(0.0)
    val yMax = maxValue + valueRange * 0.15

    val actualRange = (yMax - yMin).takeIf { it > 0.0 } ?: 1.0

    val chartHeight = 160.dp

    // 点击命中半径
    val touchRadiusPx = with(density) { 18.dp.toPx() }
    val overlapRadiusPx = with(density) { 7.dp.toPx() }

    // 选中的月份，年份 + 月份；数据或筛选年份变化时自动清空选择
    val selectedKeyState = remember(points, activeYears) {
        mutableStateOf<Pair<Int, Int>?>(null)
    }
    // 点击位置存在多个候选点时，暂存候选年份和月份
    val overlapCandidatesState = remember(points, activeYears) {
        mutableStateOf<List<Pair<Int, Int>>>(emptyList())
    }

    val selectedPoint = remember(monthlyPoints, selectedKeyState.value) {
        monthlyPoints.firstOrNull {
            (it.year to it.month) == selectedKeyState.value
        }
    }

    val valueTextStyle = remember(onSurfaceColor) {
        TextStyle(color = onSurfaceColor, fontSize = 9.sp)
    }

    val monthTextStyle = remember(secondaryColor) {
        TextStyle(color = secondaryColor, fontSize = 9.sp)
    }

    // 根据年份固定颜色
    fun yearColor(year: Int): Color {
        val index = years.indexOf(year).coerceAtLeast(0)
        return consumptionYearColors[index % consumptionYearColors.size]
    }

    MiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "油耗趋势",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )

            // 年份多选
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MiuixFilterChip(
                    "全部",
                    selectedYears.isEmpty()
                ) {
                    onYearsSelected(emptySet())
                }

                years.forEach { year ->
                    val isSelected = selectedYears.isEmpty() || year in selectedYears

                    MiuixFilterChip(
                        "${year}年",
                        isSelected
                    ) {
                        val nextSelection = when {
                            selectedYears.isEmpty() -> setOf(year)
                            year in selectedYears -> selectedYears - year
                            else -> selectedYears + year
                        }
                        onYearsSelected(nextSelection)
                    }
                }
            }

            if (monthlyPoints.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "没有可比较的有效油耗数据",
                        fontSize = 12.sp,
                        color = secondaryColor
                    )
                }
            } else {
                // 年份图例
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    activeYears.forEach { year ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Canvas(modifier = Modifier.width(9.dp).height(9.dp)) {
                                drawCircle(color = yearColor(year))
                            }
                            Text(
                                text = "${year}年",
                                fontSize = 11.sp,
                                color = secondaryColor
                            )
                        }
                    }
                }

                val plotPointsByYear = remember(monthlyPoints) {
                    monthlyPoints.groupBy { it.year }
                }

                // 固定 Y 轴 + 固定 12 个月图表
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.Top
                ) {
                    // 左侧 Y 轴：加宽到 42dp，数字右对齐留 8dp 内边距
                    Canvas(
                        modifier = Modifier
                            .width(18.dp)
                            .height(chartHeight)
                    ) {
                        val topPadding = 12.dp.toPx()
                        val bottomPadding = 25.dp.toPx()

                        val plotHeight = size.height - topPadding - bottomPadding

                        for (i in 0..2) {
                            val fraction = i / 2f
                            val y = topPadding + plotHeight * fraction
                            val value = yMax - actualRange * fraction

                            val label = textMeasurer.measure(
                                "%.1f".format(value),
                                valueTextStyle
                            )

                            drawText(
                                label,
                                topLeft = Offset(
                                    0f,
                                    y - label.size.height / 2f
                                )
                            )
                        }
                    }

                    // 右侧图表：固定显示 12 个月
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(chartHeight)
                            .pointerInput(monthlyPoints, yMin, yMax) {
                                detectTapGestures { tapOffset ->
                                    val slotWidth = size.width / 12f

                                    val topPadding = 12.dp.toPx()
                                    val bottomPadding = 25.dp.toPx()
                                    val plotHeight = size.height - topPadding - bottomPadding

                                    // 找出点击范围内的所有数据点
                                    val hitPoints = monthlyPoints.mapNotNull { point ->
                                        val x = (point.month - 0.5f) * slotWidth
                                        val y = topPadding +
                                                plotHeight *
                                                ((yMax - point.value) / actualRange).toFloat()

                                        val dx = tapOffset.x - x
                                        val dy = tapOffset.y - y
                                        val distanceSquared = dx * dx + dy * dy

                                        if (distanceSquared <= touchRadiusPx * touchRadiusPx) {
                                            point to distanceSquared
                                        } else {
                                            null
                                        }
                                    }.sortedBy { it.second }

                                    when {
                                        hitPoints.isEmpty() -> {
                                            selectedKeyState.value = null
                                            overlapCandidatesState.value = emptyList()
                                        }

                                        hitPoints.size == 1 -> {
                                            val point = hitPoints.first().first
                                            selectedKeyState.value = point.year to point.month
                                            overlapCandidatesState.value = emptyList()
                                        }

                                        else -> {
                                            val nearestDistance = hitPoints.first().second

                                            // 只把距离最近点足够近的其他点视为重叠
                                            val overlappingPoints = hitPoints.filter {
                                                it.second <= nearestDistance + overlapRadiusPx * overlapRadiusPx
                                            }

                                            if (overlappingPoints.size > 1) {
                                                selectedKeyState.value = null
                                                overlapCandidatesState.value = overlappingPoints.map {
                                                    it.first.year to it.first.month
                                                }.distinct()
                                            } else {
                                                val point = hitPoints.first().first
                                                selectedKeyState.value = point.year to point.month
                                                overlapCandidatesState.value = emptyList()
                                            }
                                        }
                                    }
                                }
                            }
                    ) {
                        val topPadding = 12.dp.toPx()
                        val bottomPadding = 25.dp.toPx()

                        val plotHeight = size.height - topPadding - bottomPadding
                        val slotWidth = size.width / 12f

                        // 横向网格线
                        for (i in 0..2) {
                            val fraction = i / 2f
                            val y = topPadding + plotHeight * fraction

                            drawLine(
                                color = onSurfaceColor.copy(alpha = 0.10f),
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 1.dp.toPx()
                            )
                        }

                        // 1～12 月标签
                        for (month in 1..12) {
                            val x = (month - 0.5f) * slotWidth

                            val label = textMeasurer.measure(
                                "${month}月",
                                monthTextStyle
                            )

                            drawText(
                                label,
                                topLeft = Offset(
                                    x - label.size.width / 2f,
                                    size.height - label.size.height
                                )
                            )
                        }

                        // 每年一条折线
                        activeYears.forEach { year ->
                            val color = yearColor(year)

                            // 选中某个年份后，其他年份降低透明度
                            val isDimmed = selectedKeyState.value
                                ?.first
                                ?.let { it != year } == true

                            val displayColor = color.copy(
                                alpha = if (isDimmed) 0.18f else 1f
                            )

                            val yearPoints = plotPointsByYear[year]
                                .orEmpty()
                                .associateBy { it.month }

                            var previousPoint: MonthlyConsumptionPoint? = null

                            for (month in 1..12) {
                                val point = yearPoints[month] ?: continue

                                val x = (month - 0.5f) * slotWidth
                                val y = topPadding +
                                        plotHeight *
                                        ((yMax - point.value) / actualRange).toFloat()

                                // 连接相邻月份
                                previousPoint?.let { previous ->
                                    val previousX = (previous.month - 0.5f) * slotWidth
                                    val previousY = topPadding +
                                            plotHeight *
                                            ((yMax - previous.value) / actualRange).toFloat()

                                    drawLine(
                                        color = displayColor,
                                        start = Offset(previousX, previousY),
                                        end = Offset(x, y),
                                        strokeWidth = 2.dp.toPx()
                                    )
                                }

                                // 选中点增加外圈
                                val isSelected = selectedKeyState.value == (year to month)

                                if (isSelected) {
                                    drawCircle(
                                        color = color.copy(alpha = 0.22f),
                                        radius = 9.dp.toPx(),
                                        center = Offset(x, y)
                                    )
                                }

                                drawCircle(
                                    color = displayColor,
                                    radius = if (isSelected) 5.dp.toPx() else 3.5.dp.toPx(),
                                    center = Offset(x, y)
                                )
                                previousPoint = point
                            }
                        }
                    }
                }
                // 多个数据点重叠时，显示候选年份
                if (overlapCandidatesState.value.isNotEmpty()) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = "选择年份",
                            fontSize = 10.sp,
                            color = secondaryColor
                        )

                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            overlapCandidatesState.value.forEach { key ->
                                val candidate = monthlyPoints.firstOrNull {
                                    it.year == key.first && it.month == key.second
                                }

                                if (candidate != null) {
                                    MiuixFilterChip(
                                        "${candidate.year}年 · %.2f".format(candidate.value),
                                        false
                                    ) {
                                        selectedKeyState.value = key
                                        overlapCandidatesState.value = emptyList()
                                    }
                                }
                            }
                        }
                    }
                }

                // 点击数据点后显示对应月份的详情
                if (selectedPoint != null) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "${selectedPoint.year}年${selectedPoint.month}月",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = yearColor(selectedPoint.year)
                        )
                        Text(
                            text = "平均油耗：%.2f L/100km".format(selectedPoint.value),
                            fontSize = 12.sp,
                            color = onSurfaceColor
                        )
                        Text(
                            text = "行驶距离：%.1f km    有效区间：%d 个".format(
                                selectedPoint.distance,
                                selectedPoint.count
                            ),
                            fontSize = 11.sp,
                            color = secondaryColor
                        )
                    }
                } else {
                    Text(
                        text = "点击折线上的圆点查看当月数据",
                        fontSize = 10.sp,
                        color = secondaryColor
                    )
                }
            }

            Text(
                text = "单位：L/100km · 按月份加权平均 · 每个点代表当月有效油耗",
                fontSize = 10.sp,
                color = secondaryColor
            )
        }
    }
}
