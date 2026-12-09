# FuelTracker（随记油耗）

一款用于记录车辆油耗和日常用车开支的 Android 应用。FuelTracker 使用 Kotlin、Jetpack Compose 和 Room 构建，数据优先保存在本地设备，并以 Miuix 组件呈现贴近 MIUI / HyperOS 的界面。

![FuelTracker 界面预览](https://github.com/user-attachments/assets/c217f8fb-eadf-4393-befc-a1ca97206981)
![FuelTracker 界面预览](https://github.com/user-attachments/assets/acf1b8e3-fbd8-4919-965f-d5b8e645c92b)
![FuelTracker 界面预览](https://github.com/user-attachments/assets/ce3e5352-d449-4179-bf7f-1123b73fbfc1)


## 交流与反馈

欢迎通过 QQ 群交流使用体验、反馈问题或提出建议：

[加入 QQ 群](https://qm.qq.com/q/FiXPEN4Ysm)

## 功能

- **油耗记录与统计**：按加油记录计算油耗，查看平均油耗、加油量、费用和油耗趋势；提供不同计算方式与异常数据识别。
- **多车辆管理**：添加、编辑、切换车辆，分别查看各车辆的记录与统计。
- **用车费用管理**：记录停车、保养、高速等开支，并按类别查看费用。
- **停车辅助**：保存停车位置、楼层和车位信息，可使用定位辅助记录；此功能可在设置中关闭。
- **数据迁移与备份**：导出、恢复 JSON 备份，或导入小熊油耗网页版导出的 CSV 历史记录。
- **界面个性化**：支持深色模式、自定义背景，以及 Miuix 玻璃和模糊效果。

## 油耗计算说明

油耗统计以连续加油记录建立计算区间，满箱记录是计算的重要依据。初始里程记录、后续里程和加油量、是否加满以及记录间隔等都会影响可用区间和统计结果。漏记、非满箱或数据异常时，部分记录可能无法形成有效的油耗结果。

应用提供多种计算方式，结果可能存在差异。油耗结果是根据用户录入数据计算的参考值，不应作为车辆检测或维修判断的唯一依据。

## 技术栈

| 技术                             | 用途                             |
|----------------------------------|----------------------------------|
| Kotlin、Jetpack Compose          | Android 应用与声明式界面         |
| Miuix                            | Compose 组件、偏好设置与玻璃效果 |
| Room                             | 本地数据库                       |
| ViewModel、StateFlow、Coroutines | 页面状态与异步任务               |
| Kotlinx Serialization            | JSON 数据序列化与备份            |

## 项目结构

```text
FuelTracker/

├── app/
│   ├── build.gradle.kts             # Android 模块、SDK、构建类型与依赖
│   ├── proguard-rules.pro           # R8/ProGuard 规则
│   ├── schemas/                     # Room 数据库版本 4–7 的 Schema 快照
│   └── src/
│       ├── main/
│       │   ├── assets/
│       │   │   └── car_brands.json  # 本地车型、年款和车辆参数目录
│       │   ├── keepRules/
│       │   │   └── rules.keep       # 供构建流程使用的保留规则
│       │   ├── res/
│       │   │   ├── drawable/        # 启动器图标矢量图层
│       │   │   ├── mipmap-*/        # 各屏幕密度的应用图标
│       │   │   ├── values/          # 颜色、字符串和系统主题资源
│       │   │   └── xml/             # Android 自动备份与数据提取规则
│       │   ├── java/com/fueltracker/
│       │   │   ├── data/            # Room 持久化与车辆目录
│       │   │   │   ├── AppDatabase.kt          # 应用数据库及迁移
│       │   │   │   ├── FuelRecord.kt            # 加油记录实体
│       │   │   │   ├── FuelDao.kt               # 加油记录查询
│       │   │   │   ├── ExpenseRecord.kt         # 费用记录实体
│       │   │   │   ├── ExpenseDao.kt            # 费用记录查询
│       │   │   │   ├── Vehicle.kt               # 车辆实体
│       │   │   │   ├── VehicleDao.kt            # 车辆查询
│       │   │   │   ├── CustomCategoryEntity.kt  # 自定义费用类别实体
│       │   │   │   ├── CustomCategoryDao.kt     # 自定义类别查询
│       │   │   │   ├── ExpenseCategoryStore.kt  # 费用类别存取
│       │   │   │   ├── CarBrand.kt              # 品牌与车型数据模型
│       │   │   │   ├── CarCatalog.kt            # 车型目录读取与访问
│       │   │   │   └── CarDatabase.kt           # 车辆目录数据库封装
│       │   │   ├── notif/           # 停车通知与通知动作接收
│       │   │   │   ├── ParkingNotification.kt
│       │   │   │   └── ParkingActionReceiver.kt
│       │   │   ├── ui/              # Compose 页面与可复用界面
│       │   │   │   ├── HomeScreen.kt             # 首页统计与车辆卡片
│       │   │   │   ├── RecordsScreen.kt          # 加油记录列表
│       │   │   │   ├── ExpenseScreen.kt          # 费用统计与列表
│       │   │   │   ├── ExpenseEditScreen.kt      # 新增/编辑费用
│       │   │   │   ├── FuelScreen.kt             # 新增/编辑加油记录
│       │   │   │   ├── ParkingScreen.kt          # 停车记录与辅助
│       │   │   │   ├── VehicleScreen.kt          # 新增/编辑车辆
│       │   │   │   ├── SettingsScreen.kt         # 设置入口与选项
│       │   │   │   ├── SettingsComponents.kt     # 设置页卡片与行组件
│       │   │   │   ├── BrandSelectorScreen.kt    # 品牌选择
│       │   │   │   ├── CarPickerFlow.kt          # 车型选择流程
│       │   │   │   ├── CarPickerPages.kt         # 车系、年款等选择页
│       │   │   │   ├── CarCatalogHelper.kt       # 车型筛选与展示辅助
│       │   │   │   ├── DateBoundary.kt           # 日期范围辅助
│       │   │   │   ├── components/               # 页面共用 UI 组件
│       │   │   │   │   ├── VehicleCard.kt        # 车辆信息卡片
│       │   │   │   │   ├── TrendCharts.kt        # 油耗趋势图表
│       │   │   │   │   ├── ExpenseCards.kt       # 费用统计卡片
│       │   │   │   │   ├── WheelList.kt          # 滚轮选择列表
│       │   │   │   │   ├── LazyColumnScrollbar.kt
│       │   │   │   │   ├── ScrollHideEffect.kt   # 随滚动显隐效果
│       │   │   │   │   ├── VehicleCoverCropSheet.kt   # 车辆封面裁剪
│       │   │   │   │   └── VehicleCoverEditorSheet.kt # 车辆封面编辑
│       │   │   │   ├── miuix/                    # Miuix 控件封装
│       │   │   │   │   ├── MiuixCards.kt         # 卡片与分组
│       │   │   │   │   ├── MiuixButtons.kt       # 按钮
│       │   │   │   │   ├── MiuixControls.kt      # 开关等控件
│       │   │   │   │   ├── MiuixInputFields.kt   # 输入框
│       │   │   │   │   ├── MiuixChips.kt         # 筛选标签
│       │   │   │   │   ├── MiuixNavigationBar.kt # 底部导航栏
│       │   │   │   │   ├── MiuixTopBar.kt        # 顶栏与页面标题
│       │   │   │   │   ├── MiuixAppIcons.kt      # 应用图标映射
│       │   │   │   │   └── dialogs/              # 日期、设置、更新和底部弹层
│       │   │   │   └── theme/                    # 主题和个性化背景
│       │   │   │       ├── Theme.kt
│       │   │   │       ├── ThemeMode.kt
│       │   │   │       ├── ThemePreferences.kt
│       │   │   │       ├── Color.kt
│       │   │   │       ├── Type.kt
│       │   │   │       ├── BackgroundPreferences.kt
│       │   │   │       ├── AdaptiveBackgroundText.kt
│       │   │   │       └── VehicleCoverPreferences.kt
│       │   │   ├── util/           # 业务计算、备份、导入与系统能力
│       │   │   │   ├── FuelCalculator.kt         # 油耗计算
│       │   │   │   ├── ExpenseCalculator.kt      # 费用统计
│       │   │   │   ├── BackupManager.kt           # JSON 备份与恢复
│       │   │   │   ├── XiaoxiongCsvImporter.kt    # 小熊油耗 CSV 导入
│       │   │   │   ├── LocationHelper.kt          # 定位与地址解析
│       │   │   │   ├── FormatUtils.kt             # 数值和日期格式化
│       │   │   │   ├── ParkingFeaturePreferences.kt
│       │   │   │   ├── OutlierSensitivityPreferences.kt
│       │   │   │   ├── UpdateLogManager.kt        # 更新说明状态
│       │   │   │   └── AppSnackbar.kt             # 应用提示消息
│       │   │   ├── viewmodel/
│       │   │   │   └── MainViewModel.kt           # 页面状态、导航与数据操作
│       │   │   ├── FuelTrackerApp.kt              # Compose 应用入口与主导航
│       │   │   ├── FuelTrackerApplication.kt      # Application 初始化
│       │   │   └── MainActivity.kt                # Android Activity 入口
│       │   └── AndroidManifest.xml
│       └── test/java/com/fueltracker/util/
│           ├── FuelCalculatorTest.kt             # 油耗计算测试
│           └── ExpenseCalculatorTest.kt          # 费用计算测试
└── README.md
```

## 构建与运行

### 环境要求

- Android Studio
- JDK 25（Gradle Daemon 工具链）；项目 Java 源码兼容级别为 17
- Android SDK：compileSdk 37.2，minSdk 33（Android 13）

### 在 Android Studio 中运行

1. 使用 Android Studio 打开项目根目录。
2. 等待 Gradle 同步完成。
3. 选择 `app` 运行配置并运行到设备或模拟器。

也可以通过 Gradle Wrapper 编译：

```bash
./gradlew :app:assembleDebug
```

Windows PowerShell：

```powershell
.\gradlew.bat :app:assembleDebug
```

## 数据、隐私与第三方资料

车辆信息、加油记录、费用、停车信息和应用设置主要保存在设备本地。应用不提供账号系统或开发者自建云同步服务。停车辅助使用定位时需要系统授权；地址文字解析由 Android `Geocoder` 提供，可能依赖设备或系统服务的网络能力。

JSON 备份是未额外加密的普通文件，可能包含个人车辆和用车记录，请妥善保存。导入或恢复前建议先备份当前数据。

项目内置车型资料位于 `app/src/main/assets/car_brands.json`。资料可能存在遗漏或误差，车辆参数请以厂商资料和车辆说明书为准。本项目与资料来源网站没有官方合作或授权关系。

小熊油耗 CSV 导入仅用于兼容用户自行导出的个人历史记录。本项目与小熊油耗及其运营方没有官方合作、授权或隶属关系，也不包含其程序代码、用户数据库或在线服务。导入者应确保拥有相关数据的合法使用权限。


## 许可

项目源代码采用 [Apache License 2.0](LICENSE)。第三方依赖及车辆数据库等外部资料不属于本项目源代码许可范围，并分别遵循其适用的许可或使用规定。

Copyright 2026 furenkun123
