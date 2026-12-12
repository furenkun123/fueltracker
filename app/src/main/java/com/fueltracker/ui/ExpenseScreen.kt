package com.fueltracker.ui

import com.fueltracker.ui.miuix.MiuixAppIcons

import com.fueltracker.util.AppSnackbar
import top.yukonga.miuix.kmp.basic.SnackbarDuration

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltracker.data.ExpenseRecord
import com.fueltracker.data.FuelRecord
import com.fueltracker.ui.components.ExpenseDetailItemCard
import com.fueltracker.ui.components.ExpenseStructureCard
import com.fueltracker.ui.components.ExpenseTrendCard
import com.fueltracker.ui.components.LazyColumnScrollbar
import com.fueltracker.ui.components.SummaryCard
import com.fueltracker.ui.components.scrollToHideFab
import com.fueltracker.ui.miuix.MiuixCard
import com.fueltracker.ui.miuix.MiuixGlassPageScaffold
import com.fueltracker.ui.miuix.MiuixPageHeader
import com.fueltracker.ui.miuix.dialogs.LocalFuelGlassBackdrop
import com.fueltracker.ui.miuix.dialogs.MiuixConfirmDialog
import com.fueltracker.ui.miuix.dialogs.MiuixYearMonthSheet
import com.fueltracker.ui.theme.adaptiveBackgroundTitleColor
import com.fueltracker.util.ExpenseRange
import com.fueltracker.util.buildMonthTrend
import com.fueltracker.util.buildStructureData
import com.fueltracker.util.computeExpenseRange
import com.fueltracker.util.computeSummary
import com.fueltracker.util.getYear
import com.fueltracker.util.inRange
import com.fueltracker.util.isFuelTransaction
import com.fueltracker.util.toDateTimeTextWithYear
import com.fueltracker.util.toMoneyText
import com.fueltracker.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButton
import top.yukonga.miuix.kmp.glass.GlassFloatingActionButtonDefaults
import top.yukonga.miuix.kmp.material.GlassColorBlendMode
import top.yukonga.miuix.kmp.material.GlassColorLayer
import top.yukonga.miuix.kmp.theme.MiuixTheme

private const val CATEGORY_FUEL = "加油"

private sealed class ExpenseListItem {
    abstract val id: Long
    abstract val timestamp: Long
    abstract val title: String
    abstract val amount: Double

    data class Fuel(val record: FuelRecord) : ExpenseListItem() {
        override val id = record.id
        override val timestamp = record.timestamp
        override val title = "加油"
        override val amount = record.actualPaidAmount
    }

    data class Expense(val record: ExpenseRecord) : ExpenseListItem() {
        override val id = record.id
        override val timestamp = record.timestamp
        override val title = record.category
        override val amount = record.amount
    }
}

@Composable
fun ExpenseScreen(
    viewModel: MainViewModel,
    selectedCategory: String?,
    onSelectedCategoryChange: (String?) -> Unit,
    onAddExpense: () -> Unit,
    onEditExpense: (ExpenseRecord) -> Unit,
    onEditFuel: (FuelRecord) -> Unit
) {
    val vehicle by viewModel.currentVehicle.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val fuelRecords by viewModel.records.collectAsStateWithLifecycle()

    var deletingItem by remember { mutableStateOf<ExpenseListItem?>(null) }

    val selectedRange = viewModel.expensesSelectedRange
    val customYear = viewModel.expensesCustomYear
    val customMonth = viewModel.expensesCustomMonth
    val scope = rememberCoroutineScope()
    val dateBoundaryKey = rememberDateBoundaryKey()

    var showYearMonthPicker by remember { mutableStateOf(false) }

    val availableYears = remember(
        expenses,
        fuelRecords,
        dateBoundaryKey
    ) {
        val currentYear = System.currentTimeMillis().getYear()
        (
                expenses.map { it.timestamp.getYear() } +
                        fuelRecords.filter { it.isFuelTransaction() }.map { it.timestamp.getYear() } +
                        currentYear
                ).distinct().sortedDescending()
    }

    val rangeBounds = remember(
        selectedRange,
        customYear,
        customMonth,
        dateBoundaryKey
    ) {
        computeExpenseRange(selectedRange, customYear, customMonth)
    }

    val rangeLabel = when (selectedRange) {
        ExpenseRange.CUSTOM_MONTH if customMonth == 0 -> "${customYear}全年"
        ExpenseRange.CUSTOM_MONTH -> "${customYear}年${customMonth}月"
        else -> selectedRange.label
    }

    val summary = remember(
        expenses,
        fuelRecords,
        rangeBounds,
        rangeLabel,
        dateBoundaryKey
    ) {
        computeSummary(expenses, fuelRecords, rangeBounds, rangeLabel)
    }

    val selectedTrendYear = viewModel.expensesTrendYear

    val trendYears = remember(expenses, fuelRecords) {
        (
                expenses.map { it.timestamp.getYear() } +
                        fuelRecords.filter { it.isFuelTransaction() }.map { it.timestamp.getYear() }
                ).distinct().sortedDescending()
    }

    LaunchedEffect(trendYears) {
        if (selectedTrendYear != null && selectedTrendYear !in trendYears) {
            viewModel.updateExpensesTrendYear(null)
        }
    }

    val structureItems = remember(expenses, fuelRecords, rangeBounds) {
        buildStructureData(expenses, fuelRecords, rangeBounds)
    }

    val filteredItems: List<ExpenseListItem> = remember(expenses, fuelRecords, rangeBounds, selectedCategory) {
        val [start, end] = rangeBounds
        val list = mutableListOf<ExpenseListItem>()
        val includeFuel = selectedCategory == null || selectedCategory == CATEGORY_FUEL
        val includeExpense = selectedCategory == null || selectedCategory != CATEGORY_FUEL

        if (includeFuel) {
            fuelRecords.filter {
                it.isFuelTransaction() && inRange(it.timestamp, start, end)
            }.forEach {
                list.add(ExpenseListItem.Fuel(it))
            }
        }
        if (includeExpense) {
            expenses.filter { inRange(it.timestamp, start, end) && (selectedCategory == null || it.category == selectedCategory) }
                .forEach { list.add(ExpenseListItem.Expense(it)) }
        }
        list.sortedByDescending { it.timestamp }
    }


    val monthTrend = remember(expenses, fuelRecords, selectedTrendYear, selectedCategory) {
        buildMonthTrend(expenses, fuelRecords, selectedTrendYear, selectedCategory)
    }

    val isEmpty = expenses.isEmpty() &&
            fuelRecords.none { it.isFuelTransaction() }

    val currentVehicle by viewModel.currentVehicle.collectAsStateWithLifecycle()
    val scrollKey = "expenses:${currentVehicle?.id ?: "none"}"

    val savedScroll = remember(viewModel, scrollKey) {
        viewModel.getPageScrollPosition(scrollKey)
    }

    val listState = key(scrollKey) {
        rememberLazyListState(
            initialFirstVisibleItemIndex = savedScroll.first,
            initialFirstVisibleItemScrollOffset = savedScroll.second
        )
    }

    LaunchedEffect(listState, scrollKey) {
        androidx.compose.runtime.snapshotFlow {
            listState.firstVisibleItemIndex to
                    listState.firstVisibleItemScrollOffset
        }.collect { [index, offset] ->
            viewModel.savePageScrollPosition(scrollKey, index, offset)
        }
    }

    fun resetExpenseList() {
        viewModel.resetPageScrollPosition(scrollKey)

        scope.launch {
            listState.scrollToItem(0)
        }
    }


    MiuixGlassPageScaffold(
        title = "费用",
        backdrop = LocalFuelGlassBackdrop.current,
        includeNavigationBarInset = false
    ) { scrollModifier ->
      Box(modifier = Modifier.fillMaxSize()) {
        // 统一用 LazyColumn，空状态也放进去，确保标题在所有状态下都能显示并跟随滚动
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .scrollToHideFab(listState, viewModel)
                .then(scrollModifier),
            contentPadding = PaddingValues(
                top = 0.dp,
                bottom = 112.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "page_title") {
                MiuixPageHeader()
            }

            if (isEmpty) {
                item(key = "empty_state") {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(300.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            "还没有费用记录\n点右下角 ＋ 添加",
                            fontSize = 14.sp,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary
                        )
                    }
                }
            } else {
                item(key = "summary") {
                    SummaryCard(
                        summary,
                        selectedRange,
                        rangeLabel,
                        {
                            viewModel.updateExpensesRange(it)
                            resetExpenseList()
                        },
                        { showYearMonthPicker = true }
                    )
                }

                if (trendYears.isNotEmpty()) {
                    item(key = "trend") {
                        ExpenseTrendCard(
                            points = monthTrend,
                            allYearPoints = remember(expenses, fuelRecords, selectedCategory) {
                                buildMonthTrend(expenses, fuelRecords, null, selectedCategory)
                            },
                            years = trendYears,
                            selectedYear = selectedTrendYear,
                            selectedCategory = selectedCategory,
                            onYearSelected = {
                                viewModel.updateExpensesTrendYear(it)
                            }
                        )
                    }
                }

                if (structureItems.isNotEmpty()) {
                    item(key = "structure") {
                        ExpenseStructureCard(structureItems, selectedCategory) { category ->
                            onSelectedCategoryChange(
                                if (selectedCategory == category) null else category
                            )
                        }
                    }
                }
            }

            item(key = "list_header") {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (selectedCategory == null) "明细" else "明细 · $selectedCategory",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = adaptiveBackgroundTitleColor(
                            MiuixTheme.colorScheme.onSurface
                        )
                    )
                    if (selectedCategory != null) {
                        Box(
                            Modifier.clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    onSelectedCategoryChange(null)
                                    resetExpenseList()
                                }
                                .padding(8.dp)
                        ) {
                            Text("清除", fontSize = 12.sp, color = MiuixTheme.colorScheme.primary)
                        }
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item(key = "list_empty") {
                    MiuixCard(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                        Text(
                            "该范围内没有记录",
                            fontSize = 13.sp,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                items(
                    items = filteredItems,
                    key = { item ->
                        when (item) {
                            is ExpenseListItem.Fuel -> "fuel_${item.id}"
                            is ExpenseListItem.Expense -> "expense_${item.id}"
                        }
                    }
                ) { item ->
                    ExpenseDetailItemCard(
                        title = item.title,
                        time = item.timestamp.toDateTimeTextWithYear(),
                        amount = item.amount,
                        onEdit = {
                            if (item is ExpenseListItem.Fuel) {
                                onEditFuel(item.record)
                            } else {
                                onEditExpense((item as ExpenseListItem.Expense).record)
                            }
                        }
                    )
                }
            }
        }
        LazyColumnScrollbar(
            listState = listState,
            modifier = Modifier.align(Alignment.CenterEnd),
            width = 5.dp
        )

        // 👈 悬浮按钮
        AnimatedVisibility(
            visible = vehicle != null && viewModel.isFabVisible,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.8f),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 28.dp,
                    bottom = 112.dp
                )
        ) {
            GlassFloatingActionButton(
                onClick = onAddExpense,
                backdrop = LocalFuelGlassBackdrop.current,
                fill = Color(0xFFFF9500),
                material = GlassFloatingActionButtonDefaults.material().copy(
                    third = GlassColorLayer(
                        Color(0xFFFF9500).copy(alpha = 0.92f),
                        GlassColorBlendMode.SrcOver
                    )
                )
            ) {
                Icon(MiuixAppIcons.Financial, "记费用", tint = Color.White)
            }
        }
    }

    MiuixYearMonthSheet(
            customYear,
            customMonth,
            availableYears,
            show = showYearMonthPicker,
            onDismiss = { showYearMonthPicker = false },
            onConfirm = { y, m ->
            viewModel.updateExpensesRange(
                ExpenseRange.CUSTOM_MONTH,
                y,
                m
            )

            resetExpenseList()
            showYearMonthPicker = false
            }
        )

    val item = deletingItem
    val isFuel = item is ExpenseListItem.Fuel
    val title = if (isFuel) "删除加油记录" else "删除费用记录"
    val message = when (item) {
        is ExpenseListItem.Fuel -> "确定删除这条 ${item.amount.toMoneyText()} 的加油记录吗？\n\n删除后相关油耗计算会重新推导。"
        is ExpenseListItem.Expense -> "确定删除这条 ${item.title} ${item.amount.toMoneyText()} 的记录吗？"
        null -> ""
    }

        MiuixConfirmDialog(
            title = title,
            message = message,
            show = item != null,
            confirmText = "删除",
            onConfirm = {
                val callback: (Result<*>) -> Unit = { result ->
                    if (result.isSuccess) {
                        deletingItem = null
                    } else {
                        AppSnackbar.show(message = "删除失败：${result.exceptionOrNull()?.message}", duration = SnackbarDuration.Short)
                    }
                }
                when (item) {
                    is ExpenseListItem.Fuel -> viewModel.deleteRecord(item.record, callback)
                    is ExpenseListItem.Expense -> viewModel.deleteExpense(item.record, callback)
                    null -> Unit
                }
            },
            onDismiss = { deletingItem = null }
        )
    }
}
