package com.fueltracker.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltracker.ui.miuix.MiuixCard
import com.fueltracker.ui.miuix.MiuixFilterChip
import com.fueltracker.ui.miuix.MiuixTextButton
import com.fueltracker.ui.miuix.dialogs.MiuixBottomSheetWrapper
import com.fueltracker.util.ExpenseRange
import com.fueltracker.util.ExpenseSummary
import com.fueltracker.util.MonthTrendPoint
import com.fueltracker.util.StructureItem
import com.fueltracker.util.toIntMoneyText
import com.fueltracker.util.toMoneyText
import com.fueltracker.util.toPercentText
import com.fueltracker.util.toPlainMoneyText
import kotlinx.coroutines.flow.firstOrNull
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Locale

private data class ExpenseTrendDisplayPoint(
    val year: Int,
    val month: Int?,
    val value: Double
)

@Composable
fun SummaryCard(
    summary: ExpenseSummary,
    selectedRange: ExpenseRange,
    rangeLabel: String,
    onRangeSelected: (ExpenseRange) -> Unit,
    onCustomClick: () -> Unit
) {
    MiuixCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {

            // 👈 将标题和筛选按钮放在同一个 Row 里
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween, // 两端对齐
                verticalAlignment = Alignment.CenterVertically
            ) {
                // 左侧：全部支出
                Text(
                    text = if (summary.rangeLabel == "全部") "全部支出" else "${summary.rangeLabel}支出",
                    fontSize = 13.sp,                       // 👈 统一为 13.sp
                    fontWeight = FontWeight.SemiBold,       // 👈 统一为 SemiBold
                    maxLines = 1
                )

                Spacer(modifier = Modifier.width(12.dp))

                // 右侧：筛选按钮组
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End), // 靠右对齐
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    MiuixFilterChip("全部", selectedRange == ExpenseRange.ALL) { onRangeSelected(ExpenseRange.ALL) }
                    MiuixFilterChip("本月", selectedRange == ExpenseRange.MONTH) { onRangeSelected(ExpenseRange.MONTH) }
                    MiuixFilterChip("今年", selectedRange == ExpenseRange.YEAR) { onRangeSelected(ExpenseRange.YEAR) }
                    MiuixFilterChip(
                        text = if (selectedRange == ExpenseRange.CUSTOM_MONTH) rangeLabel else "选年月",
                        selected = selectedRange == ExpenseRange.CUSTOM_MONTH,
                        onClick = onCustomClick
                    )
                }
            }

            // 下面是金额和笔数（保持不变）
            Row(verticalAlignment = Alignment.Bottom) {
                Text("¥", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(bottom = 4.dp))
                Text(summary.totalAmount.toPlainMoneyText(), fontSize = 32.sp, fontWeight = FontWeight.Bold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Column {
                    Text("笔数", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                    Text("${summary.count} 笔", fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                if (summary.showDaily) {
                    Column {
                        Text("日均", fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                        Text(summary.dailyAverage.toMoneyText(), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseTrendCard(
    points: List<MonthTrendPoint>,
    allYearPoints: List<MonthTrendPoint> = points,
    years: List<Int>,
    selectedYear: Int?,
    selectedCategory: String? = null,
    onYearSelected: (Int?) -> Unit
) {
    val primaryColor = MiuixTheme.colorScheme.primary
    val onSurfaceColor = MiuixTheme.colorScheme.onSurface
    val onSurfaceVariantColor = MiuixTheme.colorScheme.onSurfaceSecondary
    val textMeasurer = rememberTextMeasurer()

    // 弹窗与临时选中状态
    var showYearPicker by remember { mutableStateOf(false) }
    var tempSelectedYear by remember { mutableStateOf<Int?>(null) }
    var annualView by rememberSaveable { mutableStateOf(false) }

    val displayPoints = remember(points, allYearPoints, annualView) {
        if (annualView) {
            allYearPoints.groupBy { it.year }
                .map { [year, monthlyPoints] ->
                    ExpenseTrendDisplayPoint(year, null, monthlyPoints.sumOf { it.value })
                }
                .sortedBy { it.year }
        } else {
            points.map { ExpenseTrendDisplayPoint(it.year, it.month, it.value) }
        }
    }

    val selectedYearText = if (selectedYear == null) "全部年份" else "${selectedYear}年"

    MiuixCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp)) {
            // 标题行
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    buildString {
                        append("费用趋势")
                        selectedCategory?.let { append(" · $it") }
                        if (annualView) {
                            append(" · 年度")
                        } else {
                            selectedYear?.let { append(" · ${it}年") }
                            if (selectedCategory == null && selectedYear == null) append(" · 全部")
                        }
                    },
                    fontSize = 13.sp, fontWeight = FontWeight.SemiBold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MiuixFilterChip(
                        text = "按月",
                        selected = !annualView,
                        onClick = { annualView = false }
                    )
                    MiuixFilterChip(
                        text = "按年",
                        selected = annualView,
                        onClick = { annualView = true }
                    )
                    if (!annualView) {
                        MiuixFilterChip(
                            text = "$selectedYearText ▼",
                            selected = true,
                            onClick = {
                                tempSelectedYear = selectedYear
                                showYearPicker = true
                            }
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))

            if (displayPoints.isEmpty()) {
                Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    Text("该范围暂无费用记录", fontSize = 12.sp, color = onSurfaceVariantColor)
                }
            } else {
                val maxValue = displayPoints.maxOf { it.value }
                val yMax = if (maxValue > 0) maxValue * 1.15 else 1.0

                val valueLayouts = remember(displayPoints, onSurfaceColor) {
                    displayPoints.map {
                        textMeasurer.measure(
                            it.value.toIntMoneyText(),
                            TextStyle(
                                color = onSurfaceColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }

                val timeLayouts = remember(displayPoints, onSurfaceVariantColor, annualView) {
                    displayPoints.map { point ->
                        val label = if (annualView) {
                            "${point.year}年"
                        } else {
                            String.format(
                                Locale.getDefault(),
                                "%02d/%02d",
                                point.year % 100,
                                point.month ?: 1
                            )
                        }
                        textMeasurer.measure(
                            label,
                            TextStyle(color = onSurfaceVariantColor, fontSize = 9.sp)
                        )
                    }
                }

                val scrollState = rememberScrollState()
                val visibleCount = if (annualView) 8 else 10
                val barCount = displayPoints.size

                LaunchedEffect(barCount, selectedYear, annualView) {
                    if (barCount > visibleCount) {
                        snapshotFlow { scrollState.maxValue }.firstOrNull { it > 0 }
                            ?.let { scrollState.scrollTo(it) }
                    } else {
                        scrollState.scrollTo(0)
                    }
                }

                BoxWithConstraints(Modifier.fillMaxWidth()) {
                    val chartWidth =
                        if (barCount <= visibleCount) maxWidth else (maxWidth / visibleCount) * barCount

                    Box(Modifier.fillMaxWidth().horizontalScroll(scrollState)) {
                        Canvas(Modifier.width(chartWidth).height(180.dp)) {
                            val topSpace = 32.dp.toPx()
                            val chartHeight = 110.dp.toPx()
                            val bottomY = topSpace + chartHeight

                            val slotWidth = size.width / barCount

                            val coordinates = displayPoints.mapIndexed { index, point ->
                                val x = index * slotWidth + slotWidth / 2f
                                val y = bottomY - (chartHeight * (point.value / yMax).toFloat()
                                    .coerceIn(0f, 1f))
                                Offset(x, y)
                            }

                            val areaPath = androidx.compose.ui.graphics.Path().apply {
                                moveTo(coordinates.first().x, bottomY)
                                coordinates.forEach { lineTo(it.x, it.y) }
                                lineTo(coordinates.last().x, bottomY)
                                close()
                            }
                            drawPath(
                                path = areaPath,
                                brush = androidx.compose.ui.graphics.Brush.verticalGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.3f),
                                        Color.Transparent
                                    ),
                                    startY = topSpace,
                                    endY = bottomY
                                )
                            )

                            val linePath = androidx.compose.ui.graphics.Path().apply {
                                moveTo(coordinates.first().x, coordinates.first().y)
                                coordinates.drop(1).forEach { lineTo(it.x, it.y) }
                            }
                            drawPath(
                                path = linePath,
                                color = primaryColor,
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx())
                            )

                            displayPoints.forEachIndexed { index, point ->
                                val centerPoint = coordinates[index]

                                drawCircle(
                                    color = Color.White,
                                    radius = 3.5.dp.toPx(),
                                    center = centerPoint
                                )
                                drawCircle(
                                    color = primaryColor,
                                    radius = 2.5.dp.toPx(),
                                    center = centerPoint
                                )

                                val textLayout = valueLayouts[index]
                                val textX = (centerPoint.x - textLayout.size.width / 2f).coerceIn(
                                    0f,
                                    size.width - textLayout.size.width
                                )

                                var isAbove = index == 0 || point.value >= displayPoints[index - 1].value

                                if (isAbove && (centerPoint.y - textLayout.size.height - 4.dp.toPx() < 0f)) {
                                    isAbove = false
                                }
                                if (!isAbove && (centerPoint.y + textLayout.size.height + 4.dp.toPx() > bottomY - 16.dp.toPx())) {
                                    isAbove = true
                                }

                                val textY = if (isAbove) {
                                    centerPoint.y - textLayout.size.height - 4.dp.toPx()
                                } else {
                                    centerPoint.y + 4.dp.toPx()
                                }

                                drawText(textLayout, topLeft = Offset(textX, textY))

                                val timeLayout = timeLayouts[index]
                                val timeX = (centerPoint.x - timeLayout.size.width / 2f).coerceIn(
                                    0f,
                                    size.width - timeLayout.size.width
                                )
                                val timeY = bottomY + 6.dp.toPx()

                                drawText(timeLayout, topLeft = Offset(timeX, timeY))
                            }
                        }
                    }
                }
            }
        }
    }

    // 👇 核心修复：弹窗放在 Canvas 和 BoxWithConstraints 外部，直接放在 Composable 函数内
    // 年份选择弹窗
    val yearOptions = listOf<Int?>(null) + years

    MiuixBottomSheetWrapper(
        title = "选择年份",
        show = showYearPicker,
        onDismiss = { showYearPicker = false },
        onConfirm = {
            onYearSelected(tempSelectedYear)
            showYearPicker = false
        }
    ) {
        WheelList(
            selectedValue = tempSelectedYear,
            items = yearOptions,
            modifier = Modifier.fillMaxWidth(),
            visibleCount = 3,
            style = WheelStyle.WithBackground,
            itemLabel = { it?.let { y -> "${y}年" } ?: "全部年份" },
            onChange = { tempSelectedYear = it }
        )
    }
}

@Composable
fun ExpenseStructureCard(items: List<StructureItem>, selectedCategory: String?, onCategoryClick: (String) -> Unit) {
    MiuixCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("费用结构", fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(if (selectedCategory == null) "点击筛选" else "已筛选 $selectedCategory", fontSize = 11.sp, color = if (selectedCategory == null) MiuixTheme.colorScheme.onSurfaceSecondary else MiuixTheme.colorScheme.primary)
            }
            items.forEach { item ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable { onCategoryClick(item.name) }.padding(vertical = 6.dp, horizontal = 4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(item.name, fontSize = 14.sp, fontWeight = if (item.name == selectedCategory) FontWeight.Bold else FontWeight.Normal, color = if (item.name == selectedCategory) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.onSurface)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(item.amount.toMoneyText(), fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                            Text(item.ratio.toPercentText(), fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary, modifier = Modifier.width(36.dp))
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(MiuixTheme.colorScheme.surfaceVariant)) {
                        Box(Modifier.fillMaxWidth(item.ratio.coerceIn(0f, 1f)).fillMaxHeight().background(if (item.name == selectedCategory) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.primary.copy(alpha = 0.85f)))
                    }
                }
            }
        }
    }
}

@Composable
fun ExpenseDetailItemCard(title: String, time: String, amount: Double, onEdit: () -> Unit) {
    MiuixCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(2.dp))
                    Text(time, fontSize = 12.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    MiuixTextButton("编辑", MiuixTheme.colorScheme.primary, onClick = onEdit)
                }
            }
            Text(amount.toMoneyText(), fontSize = 22.sp, fontWeight = FontWeight.Bold)
        }
    }
}


