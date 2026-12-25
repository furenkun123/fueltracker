package com.fueltracker.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.room.withTransaction
import com.fueltracker.AppScreen
import com.fueltracker.data.AppDatabase
import com.fueltracker.data.CATEGORY_PARKING
import com.fueltracker.data.CustomCategoryEntity
import com.fueltracker.data.ExpenseCategoryStore
import com.fueltracker.data.ExpenseDao
import com.fueltracker.data.ExpenseRecord
import com.fueltracker.data.FuelRecord
import com.fueltracker.data.Vehicle
import com.fueltracker.ui.theme.VehicleCoverPreferences
import com.fueltracker.ui.theme.BottomBarPreferences
import com.fueltracker.widget.FuelTrackerSmallWidget
import com.fueltracker.widget.FuelTrackerLargeWidget
import com.fueltracker.util.BackupManager
import com.fueltracker.util.ExpenseRange
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

class MainViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val database = AppDatabase.getInstance(application)
    private val vehicleDao = database.vehicleDao()
    private val fuelDao = database.fuelDao()
    private val expenseDao: ExpenseDao = database.expenseDao()

    private data class ParkingSource(
        val vehicle: Vehicle?,
        val ready: Boolean
    )

    companion object {
        private const val TAG = "MainViewModel"
        private const val STOP_TIMEOUT = 5_000L
    }

    private fun refreshFuelWidget() {
        viewModelScope.launch {
            val context = getApplication<Application>()
            runCatching {
                val manager = GlanceAppWidgetManager(context)
                val smallIds = manager.getGlanceIds(FuelTrackerSmallWidget::class.java)
                val largeIds = manager.getGlanceIds(FuelTrackerLargeWidget::class.java)
                Log.d(TAG, "Widget refresh: small=${smallIds.size}, large=${largeIds.size}")
                smallIds.forEach { id ->
                    runCatching { FuelTrackerSmallWidget().update(context, id) }
                        .onFailure { Log.e(TAG, "Small widget update failed: id=$id", it) }
                }
                largeIds.forEach { id ->
                    runCatching { FuelTrackerLargeWidget().update(context, id) }
                        .onFailure { Log.e(TAG, "Large widget update failed: id=$id", it) }
                }
            }.onFailure { Log.e(TAG, "refreshFuelWidget failed", it) }
        }
    }

    private val _currentVehicleOverride = MutableStateFlow<Vehicle?>(null)

    // ========== 首次真实数据到达标记 ==========
// false: 数据库首次查询还没 emit，禁止任何通知操作（防重启误取消）
// true : 至少拿到过一次真实列表，后续 vehicle==null 才代表"真无车"
    private val dataReady = MutableStateFlow(false)

    init {
        viewModelScope.launch {
            try {
                vehicleDao.observeAllVehicles().first()
                dataReady.value = true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "observeAllVehicles first failed", e)
                // 降级：标记就绪，避免永远 NotReady 导致通知永不更新
                dataReady.value = true
            }
        }

        // 以 Room 的车辆数据流作为刷新依据，覆盖新增、编辑、切换、恢复备份等入口。
        // 不依赖某个 UI 按钮是否恰好调用 refreshFuelWidget()。
        viewModelScope.launch {
            vehicleDao.observeAllVehicles()
                .distinctUntilChanged()
                .collect {
                    refreshFuelWidget()
                }
        }
    }

    // =========================================================
    // 导航与页面状态
    // =========================================================
    var currentScreen by mutableStateOf(AppScreen.HOME); private set

    var expenseSelectedCategory by mutableStateOf<String?>(null); private set
    // =========================================================
// 页面筛选状态：离开页面后仍然保留
// =========================================================

    // 加油记录筛选
    var recordsFilterType by mutableStateOf("全部")
        private set

    var recordsSelectedYear by mutableIntStateOf(
        java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    )
        private set

    // 0 表示全年，1~12 表示指定月份
    var recordsSelectedMonth by mutableIntStateOf(0)
        private set

    // 费用页面筛选
    var expensesSelectedRange by mutableStateOf(ExpenseRange.ALL)
        private set

    var expensesCustomYear by mutableIntStateOf(
        java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    )
        private set

    var expensesCustomMonth by mutableIntStateOf(0)
        private set

    var expensesTrendYear by mutableStateOf<Int?>(null)
        private set

    // 首页统计筛选
    var homeStatsSelectedRange by mutableStateOf(ExpenseRange.ALL)
        private set

    var homeStatsCustomYear by mutableIntStateOf(
        java.util.Calendar.getInstance().get(java.util.Calendar.YEAR)
    )
        private set

    var homeStatsCustomMonth by mutableIntStateOf(0)
        private set

    // 首页油耗趋势图年份多选
    var homeConsumptionYears by mutableStateOf<Set<Int>>(emptySet())
        private set

// =========================================================
// 页面列表滚动位置
// =========================================================

    // 使用普通变量，避免滚动过程中持续触发 Compose 重组。
// 按页面和车辆分别保存。
    private val pageScrollPositions =
        mutableMapOf<String, Pair<Int, Int>>()

    fun getPageScrollPosition(key: String): Pair<Int, Int> {
        return pageScrollPositions[key] ?: (0 to 0)
    }

    fun savePageScrollPosition(
        key: String,
        index: Int,
        offset: Int
    ) {
        pageScrollPositions[key] =
            index.coerceAtLeast(0) to offset.coerceAtLeast(0)
    }

    fun resetPageScrollPosition(key: String) {
        pageScrollPositions[key] = 0 to 0
    }

// =========================================================
// 筛选状态更新方法
// =========================================================

    fun updateRecordsFilter(
        type: String,
        year: Int = recordsSelectedYear,
        month: Int = recordsSelectedMonth
    ) {
        recordsFilterType = type
        recordsSelectedYear = year
        recordsSelectedMonth = month
    }

    fun updateExpensesRange(
        range: ExpenseRange,
        year: Int = expensesCustomYear,
        month: Int = expensesCustomMonth
    ) {
        expensesSelectedRange = range
        expensesCustomYear = year
        expensesCustomMonth = month
    }

    fun updateExpensesTrendYear(year: Int?) {
        expensesTrendYear = year
    }

    fun updateHomeStatsRange(
        range: ExpenseRange,
        year: Int = homeStatsCustomYear,
        month: Int = homeStatsCustomMonth
    ) {
        homeStatsSelectedRange = range
        homeStatsCustomYear = year
        homeStatsCustomMonth = month
    }

    fun updateHomeConsumptionYears(years: Set<Int>) {
        homeConsumptionYears = years
    }
    var editFuelOrigin by mutableStateOf(AppScreen.RECORDS); private set
    var editExpenseOrigin by mutableStateOf(AppScreen.EXPENSES); private set
    var addVehicleOrigin by mutableStateOf(AppScreen.HOME); private set
    var editingRecord by mutableStateOf<FuelRecord?>(null); private set
    var editingVehicle by mutableStateOf<Vehicle?>(null); private set
    var editingExpense by mutableStateOf<ExpenseRecord?>(null); private set
    var isBackupOperationRunning by mutableStateOf(false); private set
    var isBottomBarVisible by mutableStateOf(true); private set

    // 控制底栏样式的持久化状态（默认悬浮）
    var isFloatingBottomBar by mutableStateOf(BottomBarPreferences.isFloating)
        private set

    fun toggleFloatingBottomBar() {
        val newValue = !isFloatingBottomBar
        BottomBarPreferences.setFloating(
            getApplication(),
            newValue
        )
        isFloatingBottomBar = newValue
    }

    fun navigateTo(screen: AppScreen) {
        currentScreen = screen
        isBottomBarVisible = true
    }

    fun updateExpenseSelectedCategory(category: String?) {
        expenseSelectedCategory = category
    }

    fun editFuel(record: FuelRecord, origin: AppScreen) {
        editingRecord = record
        editFuelOrigin = origin
        currentScreen = AppScreen.EDIT_FUEL
    }

    fun editVehicle(vehicle: Vehicle) {
        editingVehicle = vehicle
        currentScreen = AppScreen.EDIT_VEHICLE
    }

    fun editExpenseRecord(record: ExpenseRecord, targetScreen: AppScreen, origin: AppScreen) {
        editingExpense = record
        editExpenseOrigin = origin
        currentScreen = targetScreen
    }

    fun navigateToAddVehicle(origin: AppScreen) {
        addVehicleOrigin = origin
        currentScreen = AppScreen.ADD_VEHICLE
    }

    // 👇 控制右下角悬浮加号（FAB）的显隐
    var isFabVisible by mutableStateOf(true)
        private set

    fun updateFabVisibility(visible: Boolean) {
        if (isFabVisible != visible) isFabVisible = visible
    }

    fun clearEditingStates() {
        editingRecord = null
        editingVehicle = null
        editingExpense = null
    }

    // =========================================================
    // 数据流状态
    // =========================================================
    val vehicles: StateFlow<List<Vehicle>> = vehicleDao.observeAllVehicles()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    val currentVehicle: StateFlow<Vehicle?> = combine(
        vehicleDao.observeCurrentVehicle(),
        _currentVehicleOverride,
        vehicles
    ) { dbVehicle, overrideVehicle, allVehicles ->
        overrideVehicle ?: dbVehicle ?: allVehicles.firstOrNull { it.isCurrent } ?: allVehicles.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val records: StateFlow<List<FuelRecord>> = currentVehicle
        .flatMapLatest { vehicle -> if (vehicle == null) flowOf(emptyList()) else fuelDao.observeRecords(vehicle.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val expenses: StateFlow<List<ExpenseRecord>> = currentVehicle
        .flatMapLatest { vehicle -> if (vehicle == null) flowOf(emptyList()) else expenseDao.observeByVehicle(vehicle.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), emptyList())

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeParking: StateFlow<ExpenseRecord?> = currentVehicle
        .flatMapLatest { vehicle -> if (vehicle == null) flowOf(null) else expenseDao.observeActiveParking(vehicle.id) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT), null)

    // =========================================================
// 停车通知同步（唯一入口）
//
// 关键点：
// - 用底层 DAO Flow 组合，避免 currentVehicle/activeParking
//   的 stateIn 初始值 null 造成"误判为无停车"
// - stateIn 初始值为 NotReady，首次真实数据到达前
//   UI 层不会执行任何 cancel/show
// - 切换车辆、重启、DB 增删改，都通过此流自动同步
// =========================================================
    @OptIn(ExperimentalCoroutinesApi::class)
    val parkingNotificationState: StateFlow<ParkingNotificationState> =
        combine(
            vehicleDao.observeCurrentVehicle(),
            _currentVehicleOverride,
            vehicleDao.observeAllVehicles(),
            dataReady
        ) { dbVehicle, overrideVehicle, allVehicles, ready ->
            ParkingSource(
                vehicle = overrideVehicle ?: dbVehicle
                ?: allVehicles.firstOrNull { it.isCurrent }
                ?: allVehicles.firstOrNull(),
                ready = ready
            )
        }
            .distinctUntilChanged()
            .flatMapLatest { source ->
                when {
                    // ① 首次真实数据未到达：绝不操作通知
                    !source.ready ->
                        flowOf<ParkingNotificationState>(ParkingNotificationState.NotReady)

                    // ② 已就绪但确实无车（首次安装 / 删除所有车辆）
                    source.vehicle == null ->
                        flowOf<ParkingNotificationState>(ParkingNotificationState.Hidden)

                    // ③ 有车：观察其停车记录
                    else ->
                        expenseDao.observeActiveParking(source.vehicle.id).map { parking ->
                            if (parking != null && parking.isActive && !parking.notificationIgnored) {
                                ParkingNotificationState.Visible(
                                    vehicleId = source.vehicle.id,
                                    locationName = parking.locationName,
                                    floor = parking.floor,
                                    area = parking.area,
                                    spotNumber = parking.spotNumber
                                )
                            } else {
                                ParkingNotificationState.Hidden
                            }
                        }
                }
            }
            .stateIn(
                viewModelScope,
                SharingStarted.WhileSubscribed(STOP_TIMEOUT),
                ParkingNotificationState.NotReady
            )

    // =========================================================
    // 核心数据校验 (业务规则闭环)
    // =========================================================
    private fun requireNonNegative(value: Double, fieldName: String) {
        require(value.isFinite() && value >= 0.0) { "${fieldName}必须是有效的非负数" }
    }

    private fun requireNullableNonNegative(value: Double?, fieldName: String) {
        if (value != null) requireNonNegative(value, fieldName)
    }

    private fun validateFuelRecord(record: FuelRecord) {
        require(record.timestamp > 0L) { "记录时间无效" }

        requireNullableNonNegative(record.odometer, "里程")
        requireNullableNonNegative(record.remainingFuel, "剩余油量")
        requireNullableNonNegative(record.initialFuel, "初始油量")
        requireNullableNonNegative(record.consumption, "油耗")

        require(record.volume.isFinite() && record.volume >= 0.0) {
            "加油量必须是有效的非负数"
        }

        if (record.isInitialRecord && record.volume == 0.0) {
            // 纯初始状态：没有同时记录加油交易
            require(record.unitPrice == 0.0) {
                "未记录初始加油时，单价必须为 0"
            }
            require(record.actualPaidAmount == 0.0) {
                "未记录初始加油时，实付金额必须为 0"
            }
            require(record.totalAmount == null || record.totalAmount == 0.0) {
                "未记录初始加油时，原价必须为空"
            }
            require(record.discount == null || record.discount == 0.0) {
                "未记录初始加油时，优惠金额必须为空"
            }
        } else {
            // 普通加油记录，或者包含真实加油交易的初始记录
            require(record.volume > 0.0) {
                "加油量必须大于 0"
            }
            require(record.unitPrice.isFinite() && record.unitPrice > 0.0) {
                "单价必须大于 0"
            }
            requireNonNegative(record.actualPaidAmount, "实付金额")

            if (record.isInitialRecord) {
                require(record.totalAmount != null && record.totalAmount > 0.0) {
                    "初始加油原价必须大于 0"
                }
            }
        }

        if (record.hasMissedRecord) {
            require(
                record.missedOdometer != null &&
                        record.missedOdometer.isFinite() &&
                        record.missedOdometer > 0.0
            ) {
                "漏记里程必须大于 0"
            }

            require(
                record.missedVolume != null &&
                        record.missedVolume.isFinite() &&
                        record.missedVolume > 0.0
            ) {
                "漏记加油量必须大于 0"
            }

            if (record.odometer != null) {
                require(record.missedOdometer < record.odometer) {
                    "漏记里程必须小于当前里程"
                }
            }
        } else {
            require(
                record.missedOdometer == null &&
                        record.missedVolume == null
            ) {
                "未勾选漏记时，漏记字段必须为空"
            }
        }

        requireNullableNonNegative(record.totalAmount, "原价")
        requireNullableNonNegative(record.discount, "优惠金额")

        val total = record.totalAmount
        val discount = record.discount
        val paid = record.actualPaidAmount

        if (total != null) {
            if (discount != null) {
                require(discount <= total) {
                    "优惠金额不能超过原价"
                }
                require(abs((total - discount) - paid) <= 0.05) {
                    "原价减去优惠金额应等于实付金额"
                }
            } else {
                require(abs(total - paid) <= 0.05) {
                    "原价应等于实付金额"
                }
            }
        }

        // 只要存在真实加油交易，就必须校验油量和单价
        if (record.volume > 0.0) {
            val expectedTotal = record.volume * record.unitPrice

            require(abs(expectedTotal - (total ?: 0.0)) <= 0.1) {
                "加油量乘以单价应近似等于原价"
            }
        }
    }
    private fun validateExpenseRecord(record: ExpenseRecord) {
        require(record.timestamp > 0L) { "费用时间无效" }
        require(record.category.isNotBlank()) { "费用分类不能为空" }
        require(record.amount.isFinite() && record.amount >= 0.0) { "费用金额必须是有效的非负数" }

        if (record.category != CATEGORY_PARKING) {
            require(!record.isActive) { "非停车分类不能设置为激活状态" }
        }
    }

    private suspend fun getCurrentVehicleFromDatabase(): Vehicle? {
        val allVehicles = vehicleDao.getAllVehicles()
        return allVehicles.firstOrNull { it.isCurrent } ?: allVehicles.firstOrNull()
    }

    private suspend fun requireVehicleExists(vehicleId: Long): Vehicle {
        require(vehicleId > 0L) { "车辆 ID 无效" }
        val vehicle = vehicleDao.getVehicleById(vehicleId) ?: throw IllegalArgumentException("车辆不存在：$vehicleId")

        // 👇 兜底：如果数据库里查出这辆车的油箱容量已经是 Infinity，直接拦截
        require(vehicle.fuelType != "纯电动") { "当前版本不支持纯电动车辆" }
        require(vehicle.tankCapacity.isFinite() && vehicle.tankCapacity > 0.0) {
            "该车辆的油箱容量数据异常，请先前往设置编辑车辆修正"
        }
        return vehicle
    }

    // =========================================================
    // 车辆操作
    // =========================================================
    fun addVehicle(
        vehicle: Vehicle,
        currentOdometer: Double,
        currentFuel: Double?,
        initialRefuelingVolume: Double = 0.0,
        initialRefuelingUnitPrice: Double = 0.0,
        initialRefuelingTotalAmount: Double? = null,
        initialRefuelingDiscount: Double? = null,
        initialRefuelingPaidAmount: Double = 0.0,
        initialRefuelingIsFull: Boolean = false,
        onComplete: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = try {
                require(vehicle.brand.isNotBlank() && vehicle.model.isNotBlank()) { "车辆品牌和车型不能为空" }
                require(vehicle.fuelType.isNotBlank()) { "能源类型不能为空" }
                require(currentOdometer.isFinite() && currentOdometer > 0.0) { "新车当前里程必须大于 0" }

                require(vehicle.fuelType != "纯电动") { "当前版本不支持纯电动车辆" }
                require(vehicle.fuelGrade.isNotBlank()) { "燃油标号不能为空" }
                require(vehicle.tankCapacity.isFinite() && vehicle.tankCapacity > 0.0) {
                    "油箱容量必须大于 0 的有限数值"
                }
                require(currentFuel != null && currentFuel.isFinite() &&
                        currentFuel >= 0.0 && currentFuel <= vehicle.tankCapacity) {
                    "当前剩余油量必须填写，且不能超过油箱容量"
                }
                require(
                    initialRefuelingVolume.isFinite() &&
                            initialRefuelingVolume >= 0.0
                ) {
                    "初始加油量无效"
                }

                val hasInitialRefueling = initialRefuelingVolume > 0.0

                if (hasInitialRefueling) {
                    require(initialRefuelingVolume <= vehicle.tankCapacity) {
                        "初始加油量不能超过油箱容量"
                    }

                    require(
                        initialRefuelingUnitPrice.isFinite() &&
                                initialRefuelingUnitPrice > 0.0
                    ) {
                        "初始加油单价必须大于 0"
                    }

                    val total = initialRefuelingTotalAmount
                        ?: throw IllegalArgumentException("初始加油原价不能为空")

                    val discount = initialRefuelingDiscount ?: 0.0

                    require(total.isFinite() && total > 0.0) {
                        "初始加油原价必须大于 0"
                    }

                    require(discount.isFinite() && discount >= 0.0 && discount <= total) {
                        "初始加油优惠金额无效"
                    }

                    require(
                        initialRefuelingPaidAmount.isFinite() &&
                                initialRefuelingPaidAmount > 0.0
                    ) {
                        "初始加油实付金额必须大于 0"
                    }

                    require(
                        abs(total - discount - initialRefuelingPaidAmount) <= 0.05
                    ) {
                        "初始加油原价减优惠金额应等于实付金额"
                    }

                    require(
                        abs(initialRefuelingVolume * initialRefuelingUnitPrice - total) <= 0.1
                    ) {
                        "初始加油量乘以单价应等于原价"
                    }

                    if (initialRefuelingIsFull) {
                        require(abs(currentFuel - vehicle.tankCapacity) <= 0.01) {
                            "已勾选加满，当前油量必须等于油箱容量"
                        }
                    }
                } else {
                    require(
                        initialRefuelingUnitPrice == 0.0 &&
                                initialRefuelingTotalAmount == null &&
                                initialRefuelingDiscount == null &&
                                initialRefuelingPaidAmount == 0.0 &&
                                !initialRefuelingIsFull
                    ) {
                        "未启用初始加油时，不应包含交易数据"
                    }
                }

                val insertedVehicle = vehicle.copy(isCurrent = true)
                val newId = database.withTransaction {
                    val id = vehicleDao.insertAsCurrent(insertedVehicle)
                    val initialTimestamp = maxOf(
                        System.currentTimeMillis(),
                        insertedVehicle.deliveryDate ?: 0L
                    )
                    fuelDao.insert(
                        FuelRecord(
                            vehicleId = id,
                            timestamp = initialTimestamp,
                            fuelGrade = insertedVehicle.fuelGrade,
                            odometer = currentOdometer,

                            // 初始记录可以同时包含真实加油交易
                            volume = if (hasInitialRefueling) initialRefuelingVolume else 0.0,
                            totalAmount = if (hasInitialRefueling) initialRefuelingTotalAmount else null,
                            discount = if (hasInitialRefueling) initialRefuelingDiscount else null,
                            actualPaidAmount = if (hasInitialRefueling) initialRefuelingPaidAmount else 0.0,
                            unitPrice = if (hasInitialRefueling) initialRefuelingUnitPrice else 0.0,

                            isFull = hasInitialRefueling && initialRefuelingIsFull,
                            isInitialRecord = true,
                            initialFuel = currentFuel,
                            note = "车辆初始记录"
                        )                    )
                    id
                }

                _currentVehicleOverride.value = insertedVehicle.copy(id = newId)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "addVehicle failed", e)
                Result.failure(e)
            }
            if (result.isSuccess) refreshFuelWidget()
            onComplete(result)
        }
    }

    fun setCurrentVehicle(targetVehicle: Vehicle) {
        viewModelScope.launch {
            val prev = _currentVehicleOverride.value
            try {
                val actual = vehicleDao.getVehicleById(targetVehicle.id)
                    ?: throw IllegalArgumentException("目标车辆不存在")

                if (actual.isCurrent && currentVehicle.value?.id == actual.id) {
                    _currentVehicleOverride.value = null
                    return@launch
                }

                // 先更新 UI 当前车辆，再提交 Room；组件刷新必须在事务提交后执行。
                _currentVehicleOverride.value = actual.copy(isCurrent = true)
                vehicleDao.setCurrentVehicle(actual.id)

                val committed = vehicleDao.getVehicleById(actual.id)
                    ?: throw IllegalStateException("切换车辆后无法重新读取车辆")
                check(committed.isCurrent) { "切换车辆未成功写入当前车辆状态" }

                _currentVehicleOverride.value = null

                // 在当前协程中等待 Glance 更新完成，避免启动子协程后切换流程先结束。
                try {
                    val context = getApplication<Application>()
                    val manager = GlanceAppWidgetManager(context)
                    val smallIds = manager.getGlanceIds(FuelTrackerSmallWidget::class.java)
                    val largeIds = manager.getGlanceIds(FuelTrackerLargeWidget::class.java)
                    Log.d(
                        TAG,
                        "Vehicle switched to id=${committed.id}; smallWidgets=${smallIds.size}; largeWidgets=${largeIds.size}"
                    )
                    smallIds.forEach { glanceId ->
                        try {
                            FuelTrackerSmallWidget().update(context, glanceId)
                            Log.d(TAG, "Small widget update submitted: id=$glanceId")
                        } catch (widgetError: Exception) {
                            Log.e(TAG, "Small widget update failed: id=$glanceId", widgetError)
                        }
                    }
                    largeIds.forEach { glanceId ->
                        try {
                            FuelTrackerLargeWidget().update(context, glanceId)
                            Log.d(TAG, "Large widget update submitted: id=$glanceId")
                        } catch (widgetError: Exception) {
                            Log.e(TAG, "Large widget update failed: id=$glanceId", widgetError)
                        }
                    }
                } catch (widgetError: Exception) {
                    Log.e(TAG, "Vehicle-switch widget refresh failed while querying IDs", widgetError)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "setCurrentVehicle failed", e)
                _currentVehicleOverride.value = prev
            }
        }
    }

    fun updateVehicle(vehicle: Vehicle, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val prev = _currentVehicleOverride.value

            val result = try {
                require(vehicle.brand.isNotBlank() && vehicle.model.isNotBlank()) {
                    "车辆品牌和车型不能为空"
                }
                require(vehicle.fuelType.isNotBlank()) {
                    "能源类型不能为空"
                }
                require(vehicle.fuelType != "纯电动") {
                    "当前版本不支持纯电动车辆"
                }
                require(vehicle.fuelGrade.isNotBlank()) {
                    "燃油标号不能为空"
                }
                require(vehicle.tankCapacity.isFinite() && vehicle.tankCapacity > 0.0) {
                    "油箱容量必须大于 0 的有限数值"
                }

                // 校验初始记录与新油箱容量是否兼容，并在同一事务中更新车辆
                val updated = database.withTransaction {
                    val old = vehicleDao.getVehicleById(vehicle.id)
                        ?: throw IllegalArgumentException("车辆不存在")

                    val initialRecords = fuelDao.getRecordsByVehicleId(vehicle.id)
                        .filter { it.isInitialRecord }

                    require(initialRecords.size <= 1) {
                        "该车辆存在多条初始记录，无法修改车辆资料"
                    }

                    initialRecords.singleOrNull()?.let { initial ->
                        val initialFuel = initial.initialFuel ?: initial.remainingFuel
                        ?: throw IllegalArgumentException("车辆初始油量缺失，无法修改油箱容量")

                        require(
                            initialFuel.isFinite() &&
                                    initialFuel >= 0.0 &&
                                    initialFuel <= vehicle.tankCapacity + 1e-6
                        ) {
                            "新的油箱容量不能小于车辆初始油量"
                        }

                        require(initial.volume.isFinite() && initial.volume >= 0.0) {
                            "初始加油量数据异常"
                        }

                        if (initial.volume > 0.0) {
                            require(initial.volume <= vehicle.tankCapacity + 1e-6) {
                                "新的油箱容量不能小于初始加油量"
                            }
                        } else {
                            require(!initial.isFull) {
                                "未记录初始加油交易，不能标记为已加满"
                            }
                        }

                        if (initial.isFull) {
                            require(abs(initialFuel - vehicle.tankCapacity) <= 0.01) {
                                "初始记录标记为已加满，新的油箱容量必须与初始油量一致"
                            }
                        }
                    }

                    val updatedVehicle = vehicle.copy(isCurrent = old.isCurrent)

                    if (vehicleDao.update(updatedVehicle) != 1) {
                        throw IllegalStateException("更新失败，车辆可能已被删除")
                    }

                    updatedVehicle
                }

                // 数据库提交成功后，再更新当前车辆状态
                if (currentVehicle.value?.id == vehicle.id || prev?.id == vehicle.id) {
                    _currentVehicleOverride.value = updated
                }

                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "updateVehicle failed", e)
                _currentVehicleOverride.value = prev
                Result.failure(e)
            }

            if (result.isSuccess) refreshFuelWidget()
            onComplete(result)
        }
    }
    fun deleteVehicle(vehicle: Vehicle) {
        viewModelScope.launch {
            val oldOverride = _currentVehicleOverride.value
            try {
                val [wasCurrent, next] = database.withTransaction {
                    val actual = vehicleDao.getVehicleById(vehicle.id) ?: return@withTransaction Pair(false, null)
                    val isCur = actual.isCurrent || currentVehicle.value?.id == actual.id || oldOverride?.id == actual.id
                    val nextV = if (isCur) vehicleDao.getAnotherVehicle(actual.id) else null
                    fuelDao.deleteByVehicleId(actual.id)
                    expenseDao.deleteByVehicleId(actual.id)
                    vehicleDao.delete(actual)
                    if (isCur && nextV != null) vehicleDao.setCurrentVehicle(nextV.id)
                    Pair(isCur, nextV)
                }
                // 数据库删除成功后，清理该车辆的封面及图片权限
                VehicleCoverPreferences.clearVehicleSettings(
                    getApplication<Application>().applicationContext,
                    vehicle.id
                )
                if (wasCurrent) _currentVehicleOverride.value = next?.copy(isCurrent = true)
                refreshFuelWidget()
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Log.e(TAG, "deleteVehicle failed", e)
                _currentVehicleOverride.value = oldOverride
            }
        }
    }

    // =========================================================
    // 加油记录操作
    // =========================================================
    fun addFuelRecord(record: FuelRecord, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = try {
                require(!record.isInitialRecord) {
                    "车辆初始记录只能在添加车辆时创建，不能作为普通加油记录新增"
                }
                validateFuelRecord(record)
                val vehicle = getCurrentVehicleFromDatabase() ?: throw IllegalStateException("没有当前车辆")
                val targetVehicleId = vehicle.id
                requireVehicleExists(targetVehicleId)

                fuelDao.insert(
                    record.copy(id = 0L, vehicleId = targetVehicleId, fuelGrade = record.fuelGrade.ifBlank { vehicle.fuelGrade })
                )
                Result.success(Unit)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Log.e(TAG, "addFuelRecord failed", e)
                Result.failure(e)
            }
            if (result.isSuccess) refreshFuelWidget()
            onComplete(result)
        }
    }

    fun updateFuelRecord(record: FuelRecord, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = try {
                require(record.id > 0L) { "加油记录 ID 无效" }
                validateFuelRecord(record)

                val existing = fuelDao.getRecordById(record.id)
                    ?: throw IllegalArgumentException("记录不存在")

                require(record.vehicleId == existing.vehicleId) {
                    "不能通过编辑更改所属车辆"
                }

                require(record.isInitialRecord == existing.isInitialRecord) {
                    "不能改变记录类型"
                }

                require(record.isInitialRecord == existing.isInitialRecord) {
                    "不能改变记录类型"
                }

                val ownerVehicle = requireVehicleExists(existing.vehicleId)

                if (existing.isInitialRecord) {
                    val fuel = record.initialFuel
                        ?: throw IllegalArgumentException("初始油量不能为空")

                    require(fuel <= ownerVehicle.tankCapacity) {
                        "初始油量不能超过油箱容量"
                    }

                    if (record.volume == 0.0) {
                        require(!record.isFull) {
                            "未记录初始加油时，不能标记为已加满"
                        }
                    } else {
                        require(record.volume <= ownerVehicle.tankCapacity + 1e-6) {
                            "初始加油量不能超过油箱容量"
                        }

                        if (record.isFull) {
                            require(abs(fuel - ownerVehicle.tankCapacity) <= 0.01) {
                                "已勾选加满，初始油量必须等于油箱容量"
                            }
                        }
                    }
                }
                // 👇 DAO 必须返回 Int
                if (fuelDao.update(record) != 1) {
                    throw IllegalStateException("更新失败，记录可能已被删除")
                }
                Result.success(Unit)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Log.e(TAG, "updateFuelRecord failed", e)
                Result.failure(e)
            }
            if (result.isSuccess) refreshFuelWidget()
            onComplete(result)
        }
    }

    fun deleteRecord(
        record: FuelRecord,
        onComplete: (Result<Unit>) -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = try {
                val existing = fuelDao.getRecordById(record.id)
                    ?: throw IllegalArgumentException("记录不存在")

                // 必须先判断记录类型，再执行数据库删除
                require(!existing.isInitialRecord) {
                    "车辆初始记录不能删除"
                }

                if (fuelDao.delete(existing) != 1) {
                    throw IllegalStateException("删除失败")
                }

                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "deleteRecord failed", e)
                Result.failure(e)
            }

            if (result.isSuccess) refreshFuelWidget()
            onComplete(result)
        }
    }
    // =========================================================
    // 费用操作
    // =========================================================
    fun addExpense(record: ExpenseRecord, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = try {
                val vehicle = getCurrentVehicleFromDatabase() ?: throw IllegalStateException("没有当前车辆")

                // 👇 修复：先归一化，再校验
                val normalized = if (record.category != CATEGORY_PARKING) {
                    record.copy(isActive = false)
                } else {
                    record
                }
                validateExpenseRecord(normalized)

                val toInsert = normalized.copy(id = 0L, vehicleId = vehicle.id)

                if (toInsert.category == CATEGORY_PARKING && toInsert.isActive) {
                    expenseDao.insertParkingAsActive(toInsert)
                } else {
                    expenseDao.insert(toInsert)
                }
                Result.success(Unit)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Log.e(TAG, "addExpense failed", e)
                Result.failure(e)
            }
            onComplete(result)
        }
    }

    fun updateExpense(record: ExpenseRecord, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = try {
                require(record.id > 0L) { "费用 ID 无效" }

                // 👇 修复：先归一化，再校验
                val normalized = if (record.category != CATEGORY_PARKING) {
                    record.copy(isActive = false)
                } else {
                    record
                }
                validateExpenseRecord(normalized)

                val existing = expenseDao.getById(record.id) ?: throw IllegalArgumentException("记录不存在")
                require(record.vehicleId == existing.vehicleId) { "不能更改所属车辆" }
                requireVehicleExists(existing.vehicleId)

                if (normalized.category == CATEGORY_PARKING && normalized.isActive) {
                    expenseDao.updateParkingAsActive(normalized)
                } else {
                    if (expenseDao.update(normalized) != 1) {
                        throw IllegalStateException("更新失败，记录可能已被删除")
                    }
                }
                Result.success(Unit)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Log.e(TAG, "updateExpense failed", e)
                Result.failure(e)
            }
            onComplete(result)
        }
    }

    fun deleteExpense(record: ExpenseRecord, onComplete: (Result<Unit>) -> Unit = {}) {
        viewModelScope.launch {
            val result = try {
                val existing = expenseDao.getById(record.id) ?: throw IllegalArgumentException("记录不存在")
                // 👇 DAO 必须返回 Int
                if (expenseDao.delete(existing) != 1) {
                    throw IllegalStateException("删除失败")
                }
                Result.success(Unit)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Log.e(TAG, "deleteExpense failed", e)
                Result.failure(e)
            }
            onComplete(result)
        }
    }

    fun clearActiveParking() {
        viewModelScope.launch {
            try {
                getCurrentVehicleFromDatabase()?.let { expenseDao.deactivateAllParking(it.id) }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { Log.e(TAG, "clearActiveParking failed", e) }
        }
    }

    fun ignoreActiveParkingNotification() {
        viewModelScope.launch {
            try {
                val v = getCurrentVehicleFromDatabase() ?: return@launch
                expenseDao.getActiveParking(v.id)?.let { expenseDao.markNotificationIgnored(it.id) }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) { Log.e(TAG, "ignoreActiveParkingNotification failed", e) }
        }
    }


    fun renameExpenseCategory(
        oldName: String,
        newName: String,
        onComplete: (Result<Unit>) -> Unit
    ) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                try {
                    val trimmed = newName.trim()
                    val currentCustomList = ExpenseCategoryStore.getCustom()

                    val existing = currentCustomList.find {
                        it.equals(oldName.trim(), ignoreCase = true)
                    }

                    requireNotNull(existing) {
                        "原分类不存在"
                    }

                    require(trimmed.isNotEmpty()) {
                        "名称不能为空"
                    }

                    require(!existing.equals(trimmed, ignoreCase = true)) {
                        "名称无变化或仅大小写不同"
                    }

                    require(
                        ExpenseCategoryStore.DEFAULT_EXPENSE_CATEGORIES.none {
                            it.equals(trimmed, ignoreCase = true)
                        }
                    ) {
                        "不能与默认分类重名"
                    }

                    require(currentCustomList.none {
                        !it.equals(existing, ignoreCase = true) &&
                                it.equals(trimmed, ignoreCase = true)
                    }) {
                        "分类已存在"
                    }

                    database.withTransaction {
                        val dao = database.customCategoryDao()

                        val deleted = dao.delete(existing)

                        check(deleted == 1) {
                            "原分类已不存在，请刷新后重试"
                        }

                        val inserted = dao.insert(
                            CustomCategoryEntity(trimmed)
                        )

                        check(inserted != -1L) {
                            "新分类名称已存在"
                        }

                        val updated = expenseDao.renameCategory(
                            existing,
                            trimmed
                        )

                        // 不强制 updated > 0：
                        // 该分类可能尚未被任何费用记录使用。
                        check(updated >= 0) {
                            "历史费用更新失败"
                        }
                    }

                    Result.success(Unit)

                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e(TAG, "renameExpenseCategory failed", e)
                    Result.failure(e)
                }
            }

            onComplete(result)
        }
    }


    // =========================================================
    // 备份恢复
    // =========================================================

    fun createBackup(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        if (isBackupOperationRunning) return onResult(Result.failure(IllegalStateException("操作进行中")))
        isBackupOperationRunning = true

        viewModelScope.launch {
            // 👇 修复：用局部变量保存结果，防止回调异常触发二次回调
            val res = try {
                BackupManager.writeBackupToUri(getApplication(), uri)
                Result.success(Unit)
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Log.e(TAG, "createBackup failed", e)
                Result.failure(e)
            } finally {
                isBackupOperationRunning = false
            }
            onResult(res)
        }
    }

    fun restoreBackup(uri: Uri, onResult: (Result<Unit>) -> Unit) {
        if (isBackupOperationRunning) return onResult(Result.failure(IllegalStateException("操作进行中")))
        isBackupOperationRunning = true

        viewModelScope.launch {
            val res = try {
                // 统一在 BackupManager 内完成 DB + SP 的原子化恢复
                BackupManager.restoreFromUri(getApplication(), uri)
                _currentVehicleOverride.value = null   // 让 Room Flow 重新驱动当前车辆
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "restoreBackup failed", e)
                Result.failure(e)
            } finally {
                isBackupOperationRunning = false
            }
            onResult(res)
        }
    }

    fun checkIsJsonFile(uri: Uri, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val isJson = try {
                withContext(Dispatchers.IO) { isJsonFileUri(getApplication(), uri) }
            } catch (e: CancellationException) { throw e
            } catch (e: Exception) {
                Log.w(TAG, "checkIsJsonFile failed", e)
                false
            }
            onResult(isJson)
        }
    }

    // =========================================================
    // CSV 导入（去重键增强 & 统一校验）
    // =========================================================
    fun importFuelRecords(
        targetVehicleId: Long,
        recordsToImport: List<FuelRecord>,
        onResult: (Result<Int>) -> Unit
    ) {
        viewModelScope.launch {
            val res = try {
                val count = database.withTransaction {

                    // 使用导入开始时确定的车辆，不再重新读取当前车辆
                    val vehicle = requireVehicleExists(targetVehicleId)

                    // 查询目标车辆已有的加油记录
                    val seen = fuelDao.getRecordsByVehicleId(targetVehicleId)
                        .map {
                            listOf(
                                it.timestamp,
                                it.odometer,
                                it.actualPaidAmount,
                                it.volume,
                                it.unitPrice
                            )
                        }
                        .toMutableSet()

                    var importCount = 0

                    recordsToImport.forEach { source ->

                        // 防止记录与本次导入指定车辆不一致
                        require(source.vehicleId == targetVehicleId) {
                            "导入记录与目标车辆不一致"
                        }
                        require(!source.isInitialRecord) {
                            "导入文件不能包含车辆初始记录"
                        }

                        validateFuelRecord(source)

                        val key = listOf(
                            source.timestamp,
                            source.odometer,
                            source.actualPaidAmount,
                            source.volume,
                            source.unitPrice
                        )

                        if (seen.add(key)) {
                            fuelDao.insert(
                                source.copy(
                                    id = 0L,
                                    vehicleId = targetVehicleId,
                                    fuelGrade = source.fuelGrade.ifBlank {
                                        vehicle.fuelGrade
                                    }
                                )
                            )
                            importCount++
                        }
                    }

                    importCount
                }

                Result.success(count)

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "导入加油失败", e)
                Result.failure(e)
            }

            onResult(res)
        }
    }
    fun importExpenseRecords(
        targetVehicleId: Long,
        recordsToImport: List<ExpenseRecord>,
        onResult: (Result<Int>) -> Unit
    ) {
        viewModelScope.launch {
            val res = try {
                val count = database.withTransaction {

                    // 确认导入目标车辆仍然存在
                    if (vehicleDao.getVehicleById(targetVehicleId) == null) {
                        throw IllegalStateException(
                            "导入目标车辆已不存在，请重新选择车辆后再导入"
                        )
                    }

                    // 统计目标车辆中，每种记录已经存在的数量
                    val existingCounts = expenseDao.getAll()
                        .asSequence()
                        .filter { it.vehicleId == targetVehicleId }
                        .groupingBy {
                            listOf(
                                it.timestamp,
                                it.amount,
                                it.category,
                                it.note
                            )
                        }
                        .eachCount()

                    // 统计本次 CSV 中，每种记录出现的次数
                    val importedCounts = mutableMapOf<List<Any>, Int>()

                    var importCount = 0

                    recordsToImport.forEach { source ->

                        // 防止记录与本次导入指定车辆不一致
                        require(source.vehicleId == targetVehicleId) {
                            "导入记录与目标车辆不一致"
                        }

                        // 非停车分类不允许处于激活状态
                        val normalized = if (source.category != CATEGORY_PARKING) {
                            source.copy(isActive = false)
                        } else {
                            source
                        }

                        validateExpenseRecord(normalized)

                        // 构建记录匹配键
                        val key: List<Any> = listOf(
                            normalized.timestamp,
                            normalized.amount,
                            normalized.category,
                            normalized.note
                        )

                        // 当前记录在本次 CSV 中是第几次出现
                        val occurrence = (importedCounts[key] ?: 0) + 1
                        importedCounts[key] = occurrence

                        // 数据库中已经存在多少条相同记录
                        val existingCount = existingCounts[key] ?: 0

                        // CSV 中的出现次数超过数据库已有数量，才需要新增
                        if (occurrence > existingCount) {

                            val toInsert = normalized.copy(
                                id = 0L,
                                vehicleId = targetVehicleId
                            )

                            if (
                                toInsert.category == CATEGORY_PARKING &&
                                toInsert.isActive
                            ) {
                                expenseDao.insertParkingAsActive(toInsert)
                            } else {
                                expenseDao.insert(toInsert)
                            }

                            importCount++
                        }
                    }

                    importCount
                }

                Result.success(count)

            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "导入费用失败", e)
                Result.failure(e)
            }

            onResult(res)
        }
    }
    // =========================================================
    // 辅助工具
    // =========================================================
    private fun isJsonFileUri(context: Context, uri: Uri): Boolean {
        return try {
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                index >= 0 && cursor.moveToFirst() && cursor.getString(index)?.endsWith(".json", ignoreCase = true) == true
            } ?: false
        } catch (e: Exception) {
            Log.w(TAG, "query displayName failed", e)
            false
        }
    }
}
sealed interface ParkingNotificationState {
    /** 数据库首次加载完成前，禁止任何通知操作（防止重启误取消） */
    data object NotReady : ParkingNotificationState
    /** 当前车辆没有有效的激活停车记录，应取消通知 */
    data object Hidden : ParkingNotificationState
    /** 应显示的通知内容 */
    data class Visible(
        val vehicleId: Long,
        val locationName: String?,
        val floor: String?,
        val area: String?,
        val spotNumber: String?
    ) : ParkingNotificationState
}
