package com.fueltracker.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltracker.data.CarBrand
import com.fueltracker.data.CarDatabase
import com.fueltracker.data.Vehicle
import com.fueltracker.ui.components.WheelList
import com.fueltracker.ui.components.WheelStyle
import com.fueltracker.ui.miuix.MiuixAppIcons
import com.fueltracker.ui.miuix.MiuixButton
import com.fueltracker.ui.miuix.MiuixClickableItem
import com.fueltracker.ui.miuix.MiuixFieldLabel
import com.fueltracker.ui.miuix.MiuixGlassPageScaffold
import com.fueltracker.ui.miuix.MiuixGroupCard
import com.fueltracker.ui.miuix.MiuixInputItem
import com.fueltracker.ui.miuix.MiuixPageHeader
import com.fueltracker.ui.miuix.MiuixSectionHeader
import com.fueltracker.ui.miuix.MiuixSwitch
import com.fueltracker.ui.miuix.MiuixTextButton
import com.fueltracker.ui.miuix.dialogs.LocalFuelGlassBackdrop
import com.fueltracker.ui.miuix.dialogs.LocalFuelOverlayBackdrop
import com.fueltracker.ui.miuix.dialogs.MiuixBottomSheetWrapper
import com.fueltracker.ui.miuix.rememberSyncedTextFieldState
import com.fueltracker.util.AppSnackbar
import com.fueltracker.viewmodel.MainViewModel
import top.yukonga.miuix.kmp.basic.DropdownImpl
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.ListPopupColumn
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDropdownPopup
import top.yukonga.miuix.kmp.theme.MiuixTheme
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

// 预设选择列表
private val FuelTypeOptions = listOf("汽油", "柴油", "插电混动", "油电混动", "增程式")
private val GasolineGradeOptions = listOf("92#", "95#", "98#", "89#", "其他")
private val DieselGradeOptions = listOf("0# 柴油", "-10# 柴油", "-20# 柴油", "-35# 柴油", "其他")

private fun normalizeEnergyType(raw: String): String = when {
    raw.contains("插电") -> "插电混动"
    raw.contains("油电") -> "油电混动"
    raw.contains("增程") -> "增程式"
    raw.contains("柴油") -> "柴油"
    raw.contains("汽油") -> "汽油"
    else -> raw
}

private fun normalizeFuelGrade(raw: String): String {
    val num = Regex("""(-?\d+)""").find(raw)?.groupValues?.get(1) ?: return raw
    return when (num) {
        "92" -> "92#"; "95" -> "95#"; "98" -> "98#"; "89" -> "89#"
        "0" -> "0# 柴油"; "-10" -> "-10# 柴油"; "-20" -> "-20# 柴油"; "-35" -> "-35# 柴油"
        else -> raw
    }
}

@Composable
fun VehicleScreen(
    viewModel: MainViewModel,
    vehicle: Vehicle? = null,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val isEditMode = vehicle != null
    val context = LocalContext.current
    var isSaving by remember { mutableStateOf(false) }
    val carDatabase = remember { CarDatabase.get(context) }
    var allBrands by remember { mutableStateOf<List<CarBrand>>(emptyList()) }

    LaunchedEffect(Unit) {
        carDatabase.ensureCatalogLoaded()
        allBrands = carDatabase.brandsByLetter().flatMap { [l, brands] -> brands.map { CarBrand(it, l) } }
    }
    // 基础信息：旋转屏幕后保留表单内容
    var brand by rememberSaveable(vehicle?.id) {
        mutableStateOf(vehicle?.brand ?: "")
    }
    var series by rememberSaveable(vehicle?.id) {
        mutableStateOf(vehicle?.series ?: "")
    }
    var model by rememberSaveable(vehicle?.id) {
        mutableStateOf(vehicle?.model ?: "")
    }
    var year by rememberSaveable(vehicle?.id) {
        mutableStateOf(
            vehicle?.year?.let { "${it}年" }
                ?: "${Calendar.getInstance().get(Calendar.YEAR)}年"
        )
    }
    var fuelType by rememberSaveable(vehicle?.id) {
        mutableStateOf(vehicle?.fuelType ?: "汽油")
    }
    var fuelGrade by rememberSaveable(vehicle?.id) {
        mutableStateOf(vehicle?.fuelGrade ?: "95#")
    }
    var tankCapacity by rememberSaveable(vehicle?.id) {
        mutableStateOf(
            vehicle?.tankCapacity?.takeIf { it > 0 }
                ?.toString()?.removeSuffix(".0") ?: ""
        )
    }
    var deliveryDateMillis by rememberSaveable(vehicle?.id) {
        mutableStateOf(vehicle?.deliveryDate)
    }

    // 初始/当前状态
// 初始数据仅在添加车辆时录入，编辑车辆资料不改写历史初始化记录。
    var initialOdometer by rememberSaveable(vehicle?.id) {
        mutableStateOf("")
    }
    var initialFuel by rememberSaveable(vehicle?.id) {
        mutableStateOf("")
    }
    var fuelUnit by rememberSaveable(vehicle?.id) {
        mutableStateOf("L")
    }
    // 是否同时记录车辆录入时的真实加油交易
    var hasInitialRefueling by rememberSaveable(vehicle?.id) {
        mutableStateOf(false)
    }

    var initialRefuelVolume by rememberSaveable(vehicle?.id) {
        mutableStateOf("")
    }

    var initialRefuelUnitPrice by rememberSaveable(vehicle?.id) {
        mutableStateOf("")
    }

    var initialRefuelTotalAmount by rememberSaveable(vehicle?.id) {
        mutableStateOf("")
    }

    var initialRefuelDiscount by rememberSaveable(vehicle?.id) {
        mutableStateOf("")
    }

    var initialRefuelPaidAmount by rememberSaveable(vehicle?.id) {
        mutableStateOf("")
    }

    var initialRefuelingIsFull by rememberSaveable(vehicle?.id) {
        mutableStateOf(false)
    }

    // UI 状态
    var showCarPicker by remember { mutableStateOf(false) }
    var pickerStartLevel by remember { mutableStateOf(PickerLevel.BRAND) }
    var showDatePickerSheet by remember { mutableStateOf(false) }
    var showFuelTypePickerSheet by remember { mutableStateOf(false) }
    var showFuelGradePickerSheet by remember { mutableStateOf(false) }
    var seriesMenuExpanded by remember { mutableStateOf(false) }
    var seriesAnchorBounds by remember { mutableStateOf(Rect.Zero) }

    val selectedBrand = remember(brand, allBrands) { allBrands.find { it.brand == brand } }
    val currentFuelGradeOptions = remember(fuelType) { if (fuelType == "柴油") DieselGradeOptions else GasolineGradeOptions }

    LaunchedEffect(fuelType) {
        if (fuelGrade.isBlank() || fuelGrade !in currentFuelGradeOptions) {
            fuelGrade = if (fuelType == "柴油") "0# 柴油" else "95#"
        }
    }

    val formattedDeliveryDate = remember(deliveryDateMillis) {
        deliveryDateMillis?.let { java.text.SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(java.util.Date(it)) } ?: "未填写"
    }

    // === 校验逻辑 ===
    val parsedCapacity = tankCapacity.toDoubleOrNull()
    val parsedOdometer = initialOdometer.toDoubleOrNull()
    val parsedFuel = initialFuel.toDoubleOrNull()
    val parsedInitialRefuelVolume = initialRefuelVolume.toDoubleOrNull()
    val parsedInitialRefuelUnitPrice = initialRefuelUnitPrice.toDoubleOrNull()
    val parsedInitialRefuelTotalAmount = initialRefuelTotalAmount.toDoubleOrNull()
    val parsedInitialRefuelDiscount =
        if (initialRefuelDiscount.isBlank()) 0.0
        else initialRefuelDiscount.toDoubleOrNull()

    val parsedInitialRefuelPaidAmount = initialRefuelPaidAmount.toDoubleOrNull()

    val isInitialRefuelingValid = !hasInitialRefueling || run {

        parsedInitialRefuelVolume != null &&
                parsedInitialRefuelVolume.isFinite() &&
                parsedInitialRefuelVolume > 0.0 &&
                parsedCapacity != null &&
                parsedInitialRefuelVolume <= parsedCapacity &&
                parsedInitialRefuelUnitPrice != null &&
                parsedInitialRefuelUnitPrice.isFinite() &&
                parsedInitialRefuelUnitPrice > 0.0 &&
                parsedInitialRefuelTotalAmount != null &&
                parsedInitialRefuelTotalAmount.isFinite() &&
                parsedInitialRefuelTotalAmount > 0.0 &&
                parsedInitialRefuelDiscount != null &&
                parsedInitialRefuelDiscount.isFinite() &&
                parsedInitialRefuelDiscount >= 0.0 &&
                parsedInitialRefuelDiscount <= parsedInitialRefuelTotalAmount &&
                parsedInitialRefuelPaidAmount != null &&
                parsedInitialRefuelPaidAmount.isFinite() &&
                parsedInitialRefuelPaidAmount > 0.0 &&
                abs(parsedInitialRefuelVolume * parsedInitialRefuelUnitPrice - parsedInitialRefuelTotalAmount) <= 0.1 &&
                abs(parsedInitialRefuelTotalAmount - parsedInitialRefuelDiscount - parsedInitialRefuelPaidAmount) <= 0.05
    }

    val isSupportedFuelType = fuelType in FuelTypeOptions
    val isCapacityValid = parsedCapacity != null && parsedCapacity.isFinite() && parsedCapacity > 0.0
    val isOdometerValid = isEditMode ||
            (parsedOdometer != null && parsedOdometer.isFinite() && parsedOdometer > 0.0)

    val isFuelValid = isEditMode || (
            parsedFuel != null &&
                    parsedFuel.isFinite() &&
                    parsedFuel >= 0.0 &&
                    parsedCapacity != null &&
                    parsedCapacity.isFinite() &&
                    parsedCapacity > 0.0 &&
                    if (fuelUnit == "L") parsedFuel <= parsedCapacity else parsedFuel <= 100.0
            )

    val isFuelGradeValid = fuelGrade.isNotBlank()
    val canSave = brand.isNotBlank() &&
            model.isNotBlank() &&
            isSupportedFuelType &&
            isFuelGradeValid &&
            isCapacityValid &&
            isOdometerValid &&
            isFuelValid &&
            isInitialRefuelingValid

    if (showCarPicker) {
        BackHandler { showCarPicker = false }
        CarPickerFlow(
            startLevel = pickerStartLevel,
            initialBrand = brand,
            initialSeries = series,
            initialYear = year.removeSuffix("年").trim().let { if (it.isEmpty()) "" else "${it}款" },
            onBack = { showCarPicker = false },
            onPicked = { sel ->
                when (sel) {
                    is CarSelection.Full -> {
                        brand = sel.brand; series = sel.series; model = sel.trim.name
                        sel.year.removeSuffix("款").removeSuffix("年").trim().toIntOrNull()?.let { year = "${it}年" }
                        normalizeEnergyType(sel.trim.energyType).takeIf { it.isNotBlank() }?.let { fuelType = it }
                        normalizeFuelGrade(sel.trim.fuelGrade).takeIf { it.isNotBlank() }?.let { fuelGrade = it }
                        if (sel.trim.fuelTank.isNotBlank()) tankCapacity = sel.trim.fuelTank
                    }
                    is CarSelection.BrandSeriesYear -> {
                        brand = sel.brand; series = sel.series; model = ""
                        sel.year.removeSuffix("款").removeSuffix("年").trim().toIntOrNull()?.let { year = "${it}年" }
                    }
                    is CarSelection.BrandSeries -> { brand = sel.brand; series = sel.series; model = "" }
                    is CarSelection.Manual -> { brand = sel.brand; series = ""; model = "" }
                }
                showCarPicker = false
            }
        )
        return
    }

    MiuixGlassPageScaffold(
        title = if (isEditMode) "编辑车辆信息" else "添加新车辆",
        backdrop = LocalFuelGlassBackdrop.current,
        onBack = onBack
    ) { scrollModifier ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MiuixTheme.colorScheme.background)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .then(scrollModifier)
                .padding(horizontal = 16.dp)
        ) {
        // 车辆表单使用主题背景色，不显示自定义壁纸，标题也使用主题前景色。
        MiuixPageHeader(
            titleColor = MiuixTheme.colorScheme.onBackground,
            horizontalPadding = 0.dp
        )
        Spacer(modifier = Modifier.height(16.dp))

        MiuixSectionHeader(title = "车辆详细信息")

        MiuixGroupCard {
            // 品牌
            MiuixClickableItem("品牌", brand.ifBlank { "" }, "选择品牌") {
                pickerStartLevel = PickerLevel.BRAND
                showCarPicker = true
            }

            // 车系（带下拉菜单）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { seriesAnchorBounds = it.boundsInWindow() }
            ) {
                MiuixClickableItem(
                    label = "车系",
                    value = series,
                    placeholder = "选择车系",
                    showArrow = selectedBrand?.series.isNullOrEmpty(), // 没下拉菜单就显示箭头
                    onClick = {
                        pickerStartLevel = if (brand.isBlank()) PickerLevel.BRAND else PickerLevel.SERIES
                        showCarPicker = true
                    },
                    trailingContent = if (!selectedBrand?.series.isNullOrEmpty()) {
                        {
                            Icon(
                                imageVector = MiuixAppIcons.ExpandMore1,
                                contentDescription = "选择预置车系",
                                tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                                modifier = Modifier
                                    .size(24.dp)
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) { seriesMenuExpanded = true }
                            )
                        }
                    } else null
                )

                GlassDropdownPopup(
                    show = seriesMenuExpanded && seriesAnchorBounds != Rect.Zero,
                    anchorBounds = seriesAnchorBounds,
                    backdrop = LocalFuelOverlayBackdrop.current ?: LocalFuelGlassBackdrop.current,
                    onDismissRequest = { seriesMenuExpanded = false }
                ) {
                    ListPopupColumn {
                        (selectedBrand?.series ?: emptyList()).forEachIndexed { index, option ->
                            DropdownImpl(
                                text = option,
                                optionSize = selectedBrand?.series?.size ?: 0,
                                isSelected = series == option,
                                index = index,
                                onSelectedIndexChange = {
                                    series = selectedBrand?.series?.get(it) ?: ""
                                    seriesMenuExpanded = false
                                }
                            )
                        }
                    }
                }
            }

            // 年款
            MiuixClickableItem("年款", year) {
                pickerStartLevel = when {
                    brand.isBlank() -> PickerLevel.BRAND
                    series.isBlank() -> PickerLevel.SERIES
                    else -> PickerLevel.YEAR
                }
                showCarPicker = true
            }

            // 车型
            MiuixClickableItem("车型", model, "选择车型") {
                pickerStartLevel = when {
                    brand.isBlank() -> PickerLevel.BRAND
                    series.isBlank() -> PickerLevel.SERIES
                    else -> PickerLevel.TRIM
                }
                showCarPicker = true
            }

            // 能源类型
            MiuixClickableItem("能源类型", fuelType) { showFuelTypePickerSheet = true }

            MiuixClickableItem("燃油标号", fuelGrade, "未设置") { showFuelGradePickerSheet = true }

            MiuixInputItem(
                label = "油箱容量(L)",
                value = tankCapacity,
                onValueChange = { tankCapacity = it },
                placeholder = "例如：50",
                keyboardType = KeyboardType.Decimal
            )
            if (tankCapacity.isNotBlank() && (parsedCapacity == null || parsedCapacity <= 0.0)) {
                Text("油箱容量必须大于 0", fontSize = 13.sp, color = MiuixTheme.colorScheme.error, modifier = Modifier.padding(start = 16.dp, bottom = 12.dp))
            }

            HorizontalDivider(
                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )

            MiuixClickableItem("交车日期", formattedDeliveryDate, "未填写") { showDatePickerSheet = true }
        }
        Spacer(modifier = Modifier.height(14.dp))

        if (!isEditMode) {
            MiuixSectionHeader(title = "初始数据（必填）")
            MiuixGroupCard {
                MiuixInputItem(
                    label = "当前里程 (km)",
                    value = initialOdometer,
                    onValueChange = { initialOdometer = it },
                    placeholder = "必填",
                    keyboardType = KeyboardType.Decimal
                )
                if (initialOdometer.isNotBlank() && (parsedOdometer == null || parsedOdometer <= 0.0)) {
                    Text("当前里程必须大于 0", fontSize = 13.sp, color = MiuixTheme.colorScheme.error, modifier = Modifier.padding(start = 16.dp, bottom = 12.dp))
                }

                HorizontalDivider(
                    color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                    thickness = 0.5.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                MiuixFuelInputListItem(
                    title = "当前油量",
                    value = initialFuel,
                    onValueChange = { initialFuel = it },
                    unit = fuelUnit,
                    onUnitToggle = {
                        if (initialFuel.isNotBlank()) {
                            initialFuel = if (parsedFuel != null && parsedCapacity != null && parsedCapacity > 0.0) {
                                val converted = if (fuelUnit == "L") {
                                    parsedFuel / parsedCapacity * 100.0
                                } else {
                                    parsedFuel / 100.0 * parsedCapacity
                                }
                                String.format(Locale.US, "%.2f", converted).removeSuffix(".00").removeSuffix(".0")
                            } else ""
                        }
                        fuelUnit = if (fuelUnit == "L") "%" else "L"
                    },
                    placeholder = "必填"
                )
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    hasInitialRefueling = !hasInitialRefueling
                                }
                                .padding(vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "同时记录本次加油",
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MiuixTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "刚才加油了？开启后可同时记录金额和加油量",
                                    fontSize = 12.sp,
                                    color = MiuixTheme.colorScheme.onSurfaceSecondary
                                )
                            }

                            MiuixSwitch(
                                checked = hasInitialRefueling,
                                onCheckedChange = { hasInitialRefueling = it }
                            )
                        }

                        if (hasInitialRefueling) {
                            HorizontalDivider(
                                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            MiuixInputItem(
                                label = "加油量 (L)",
                                value = initialRefuelVolume,
                                onValueChange = { newValue ->
                                    initialRefuelVolume = newValue

                                    val volume = newValue.toDoubleOrNull()
                                    val price = initialRefuelUnitPrice.toDoubleOrNull()

                                    if (volume != null && price != null) {
                                        val total = volume * price
                                        if (total.isFinite()) {
                                            initialRefuelTotalAmount =
                                                String.format(Locale.US, "%.2f", total)

                                            val discount =
                                                initialRefuelDiscount.toDoubleOrNull() ?: 0.0

                                            initialRefuelPaidAmount =
                                                String.format(
                                                    Locale.US,
                                                    "%.2f",
                                                    (total - discount).coerceAtLeast(0.0)
                                                )
                                        }
                                    }
                                },
                                placeholder = "例如：30",
                                keyboardType = KeyboardType.Decimal
                            )

                            MiuixInputItem(
                                label = "单价 (元/L)",
                                value = initialRefuelUnitPrice,
                                onValueChange = { newValue ->
                                    initialRefuelUnitPrice = newValue

                                    val volume = initialRefuelVolume.toDoubleOrNull()
                                    val price = newValue.toDoubleOrNull()

                                    if (volume != null && price != null) {
                                        val total = volume * price
                                        if (total.isFinite()) {
                                            initialRefuelTotalAmount =
                                                String.format(Locale.US, "%.2f", total)

                                            val discount =
                                                initialRefuelDiscount.toDoubleOrNull() ?: 0.0

                                            initialRefuelPaidAmount =
                                                String.format(
                                                    Locale.US,
                                                    "%.2f",
                                                    (total - discount).coerceAtLeast(0.0)
                                                )
                                        }
                                    }
                                },
                                placeholder = "例如：7.00",
                                keyboardType = KeyboardType.Decimal
                            )

                            MiuixInputItem(
                                label = "原价 (元)",
                                value = initialRefuelTotalAmount,
                                onValueChange = { newValue ->
                                    initialRefuelTotalAmount = newValue

                                    val total = newValue.toDoubleOrNull()
                                    val discount =
                                        initialRefuelDiscount.toDoubleOrNull() ?: 0.0

                                    if (total != null && total.isFinite()) {
                                        initialRefuelPaidAmount =
                                            String.format(
                                                Locale.US,
                                                "%.2f",
                                                (total - discount).coerceAtLeast(0.0)
                                            )
                                    }
                                },
                                placeholder = "自动计算，也可修改",
                                keyboardType = KeyboardType.Decimal
                            )

                            MiuixInputItem(
                                label = "优惠 (元)",
                                value = initialRefuelDiscount,
                                onValueChange = { newValue ->
                                    initialRefuelDiscount = newValue

                                    val total = initialRefuelTotalAmount.toDoubleOrNull()
                                    val discount =
                                        if (newValue.isBlank()) 0.0
                                        else newValue.toDoubleOrNull()

                                    if (total != null && discount != null &&
                                        total.isFinite() && discount.isFinite()
                                    ) {
                                        initialRefuelPaidAmount =
                                            String.format(
                                                Locale.US,
                                                "%.2f",
                                                (total - discount).coerceAtLeast(0.0)
                                            )
                                    }
                                },
                                placeholder = "没有优惠可留空",
                                keyboardType = KeyboardType.Decimal
                            )

                            MiuixInputItem(
                                label = "实际支付 (元)",
                                value = initialRefuelPaidAmount,
                                onValueChange = { initialRefuelPaidAmount = it },
                                placeholder = "自动计算，也可修改",
                                keyboardType = KeyboardType.Decimal
                            )

                            HorizontalDivider(
                                color = MiuixTheme.colorScheme.onSurface.copy(alpha = 0.08f),
                                thickness = 0.5.dp,
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        initialRefuelingIsFull = !initialRefuelingIsFull

                                        if (initialRefuelingIsFull && parsedCapacity != null) {
                                            initialFuel = if (fuelUnit == "L") {
                                                String.format(Locale.US, "%.2f", parsedCapacity)
                                            } else {
                                                "100"
                                            }
                                        }
                                    }
                                    .padding(vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "本次加油已加满",
                                    fontSize = 15.sp,
                                    color = MiuixTheme.colorScheme.onSurface
                                )

                                MiuixSwitch(
                                    checked = initialRefuelingIsFull,
                                    onCheckedChange = { checked ->
                                        initialRefuelingIsFull = checked

                                        if (checked && parsedCapacity != null) {
                                            initialFuel = if (fuelUnit == "L") {
                                                String.format(Locale.US, "%.2f", parsedCapacity)
                                            } else {
                                                "100"
                                            }
                                        }
                                    }
                                )
                            }

                            Text(
                                text = "当前油量填写的是本次加油完成后的油量。\n勾选加满后，会自动将当前油量设为油箱容量。",
                                fontSize = 12.sp,
                                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                                modifier = Modifier.padding(vertical = 8.dp)
                            )

                            if (!isInitialRefuelingValid) {
                                Text(
                                    text = "请检查加油量、单价和金额。加油量 × 单价应等于原价，原价 − 优惠应等于实付。",
                                    fontSize = 12.sp,
                                    color = MiuixTheme.colorScheme.error,
                                    modifier = Modifier.padding(vertical = 8.dp)
                                )
                            }
                        }
                }
                if (initialFuel.isNotBlank() && !isFuelValid) {
                    Text(
                        text = if (fuelUnit == "L") "剩余油量不能超过油箱容量" else "百分比必须在 0～100 之间",
                        fontSize = 13.sp,
                        color = MiuixTheme.colorScheme.error,
                        modifier = Modifier.padding(start = 16.dp, bottom = 12.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(28.dp))

        MiuixButton(
            text = if (isEditMode) "保存修改" else "确认添加",
            enabled = canSave && !isSaving,
            onClick = {
                isSaving = true
                val parsedYear = year.removeSuffix("年").toIntOrNull() ?: Calendar.getInstance().get(Calendar.YEAR)
                val finalCapacity = parsedCapacity ?: (vehicle?.tankCapacity ?: 0.0)
                val finalOdometer = parsedOdometer ?: 0.0
                val inputFuel = parsedFuel ?: 0.0
                val finalFuel = if (fuelUnit == "%") (inputFuel / 100.0) * finalCapacity else inputFuel

                val baseVehicle = (vehicle ?: Vehicle(brand="", series="", model="", year=0, fuelType="", fuelGrade="", tankCapacity=0.0)).copy(
                    brand = brand.trim(), series = series.trim(), model = model.trim(),
                    year = parsedYear, fuelType = fuelType.trim(), fuelGrade = fuelGrade.trim(),
                    tankCapacity = finalCapacity,
                    deliveryDate = deliveryDateMillis
                )

                val onResult: (Result<Unit>) -> Unit = { result ->
                    isSaving = false
                    if (result.isSuccess) {
                        onSaved()
                    } else {
                        AppSnackbar.show(message = "保存失败：${result.exceptionOrNull()?.message}", duration = SnackbarDuration.Long)
                    }
                }

                if (isEditMode) {
                    viewModel.updateVehicle(baseVehicle, onResult)
                } else {
                    viewModel.addVehicle(
                        baseVehicle.copy(isCurrent = true),
                        currentOdometer = finalOdometer,
                        currentFuel = finalFuel,

                        initialRefuelingVolume = if (hasInitialRefueling) {
                            parsedInitialRefuelVolume ?: 0.0
                        } else 0.0,

                        initialRefuelingUnitPrice = if (hasInitialRefueling) {
                            parsedInitialRefuelUnitPrice ?: 0.0
                        } else 0.0,

                        initialRefuelingTotalAmount = if (hasInitialRefueling) {
                            parsedInitialRefuelTotalAmount
                        } else null,

                        initialRefuelingDiscount = if (
                            hasInitialRefueling && initialRefuelDiscount.isNotBlank()
                        ) {
                            parsedInitialRefuelDiscount
                        } else null,

                        initialRefuelingPaidAmount = if (hasInitialRefueling) {
                            parsedInitialRefuelPaidAmount ?: 0.0
                        } else 0.0,

                        initialRefuelingIsFull = hasInitialRefueling && initialRefuelingIsFull,

                        onComplete = onResult
                    )
                }
            }
        )
        Spacer(modifier = Modifier.height(32.dp))
    }

    // 弹窗
    MiuixSingleWheelPickerSheet(
            title = "选择能源类型",
            show = showFuelTypePickerSheet,
            options = FuelTypeOptions,
            currentValue = fuelType,
            onDismiss = { showFuelTypePickerSheet = false },
            onConfirm = { fuelType = it; showFuelTypePickerSheet = false }
        )
    MiuixSingleWheelPickerSheet(
            title = "选择燃油标号",
            show = showFuelGradePickerSheet,
            options = currentFuelGradeOptions,
            currentValue = fuelGrade,
            onDismiss = { showFuelGradePickerSheet = false },
            onConfirm = { fuelGrade = it; showFuelGradePickerSheet = false }
        )
    MiuixDateWheelPickerBottomSheet(
            initialMillis = deliveryDateMillis,
            show = showDatePickerSheet,
            onDismiss = { showDatePickerSheet = false },
            onClear = { deliveryDateMillis = null; showDatePickerSheet = false },
            onConfirm = { deliveryDateMillis = it; showDatePickerSheet = false }
        )
    }
}

@Composable
private fun MiuixSingleWheelPickerSheet(
    title: String,
    options: List<String>,
    currentValue: String,
    show: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var selectedValue by remember { mutableStateOf(currentValue.ifBlank { options.firstOrNull() ?: "" }) }
    LaunchedEffect(show, currentValue) {
        if (show) selectedValue = currentValue.ifBlank { options.firstOrNull() ?: "" }
    }
    MiuixBottomSheetWrapper(title = title, show = show, onDismiss = onDismiss, onConfirm = { onConfirm(selectedValue) }) {
        WheelList(selectedValue = selectedValue, items = options, modifier = Modifier.fillMaxWidth(), visibleCount = 5, style = WheelStyle.WithBackground, onChange = { selectedValue = it })
    }
}

@Composable
private fun MiuixDateWheelPickerBottomSheet(
    initialMillis: Long?,
    show: Boolean,
    onDismiss: () -> Unit,
    onClear: () -> Unit,
    onConfirm: (Long) -> Unit
) {
    val calendar = remember(initialMillis) { Calendar.getInstance().apply { timeInMillis = initialMillis ?: System.currentTimeMillis() } }
    var year by remember { mutableIntStateOf(calendar.get(Calendar.YEAR)) }
    var month by remember { mutableIntStateOf(calendar.get(Calendar.MONTH) + 1) }
    var day by remember { mutableIntStateOf(calendar.get(Calendar.DAY_OF_MONTH)) }
    LaunchedEffect(show, initialMillis) {
        if (show) {
            year = calendar.get(Calendar.YEAR)
            month = calendar.get(Calendar.MONTH) + 1
            day = calendar.get(Calendar.DAY_OF_MONTH)
        }
    }
    val maxDays = remember(year, month) { Calendar.getInstance().apply { clear(); set(year, month - 1, 1) }.getActualMaximum(Calendar.DAY_OF_MONTH) }

    LaunchedEffect(maxDays) { if (day > maxDays) day = maxDays }

    MiuixBottomSheetWrapper(title = "选择提车日期", show = show, onDismiss = onDismiss, onConfirm = {
        val result = Calendar.getInstance().apply { clear(); set(year, month - 1, day) }
        onConfirm(result.timeInMillis)
    }) {
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 2.dp), horizontalArrangement = Arrangement.End) {
            MiuixTextButton("不选择（设为空）", MiuixTheme.colorScheme.error, onClick = onClear)
        }
        Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WheelList(selectedValue = year, items = (2005..Calendar.getInstance().get(Calendar.YEAR) + 1).toList().reversed(), itemLabel = { "${it}年" }, modifier = Modifier.weight(1f), style = WheelStyle.Plain, onChange = { year = it })
            WheelList(selectedValue = month, items = (1..12).toList(), itemLabel = { "${it}月" }, modifier = Modifier.weight(1f), style = WheelStyle.Plain, onChange = { month = it })
            WheelList(selectedValue = day, items = (1..maxDays).toList(), itemLabel = { "${it}日" }, modifier = Modifier.weight(1f), style = WheelStyle.Plain, onChange = { day = it })
        }
    }
}

@Composable
private fun MiuixFuelInputListItem(
    title: String,
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    onUnitToggle: () -> Unit,
    placeholder: String
) {
    val textFieldState = rememberSyncedTextFieldState(value, onValueChange)
    // 根据输入内容动态调整宽度，让单位始终紧跟数字
    val inputWidth = (
            (value.length.coerceAtLeast(2) * 9) + 20
            ).coerceAtLeast(50).dp

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MiuixFieldLabel(
            text = "$title ($unit)",
            modifier = Modifier.width(110.dp)
        )
        // 与普通 MiuixInputItem 保持相同的输入起始位置
        Spacer(modifier = Modifier.width(12.dp))
        // 纯数字输入框
        BasicTextField(
            state = textFieldState,
            lineLimits = androidx.compose.foundation.text.input.TextFieldLineLimits.SingleLine,
            textStyle = TextStyle(
                fontSize = 15.sp,
                color = MiuixTheme.colorScheme.onSurface,
                textAlign = TextAlign.Start
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Decimal
            ),
            modifier = Modifier
                .width(inputWidth)
                .height(56.dp),
            decorator = androidx.compose.foundation.text.input.TextFieldDecorator { innerTextField ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (textFieldState.text.isEmpty()) {
                        Text(
                            text = placeholder,
                            fontSize = 15.sp,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    innerTextField()
                }
            }
        )


        Spacer(modifier = Modifier.weight(1f))

        // 单位切换按钮
        Row(
            modifier = Modifier
                .padding(start = 8.dp, end = 16.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(
                    MiuixTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                )
                .clickable(onClick = onUnitToggle)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = MiuixAppIcons.SwapSmallWindows,
                contentDescription = "切换油量单位",
                modifier = Modifier.size(16.dp),
                tint = MiuixTheme.colorScheme.onSurfaceSecondary
            )
        }
    }
}
