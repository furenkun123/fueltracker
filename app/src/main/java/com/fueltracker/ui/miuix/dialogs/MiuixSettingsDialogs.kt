
package com.fueltracker.ui.miuix.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextDecoration
import kotlin.time.Duration.Companion.milliseconds

// ============================================================
// 公共弹窗外壳
// ============================================================

@Composable
fun MiuixScrollableSettingsDialog(
    title: String,
    buttonText: String,
    show: Boolean = true,
    onDismiss: () -> Unit,
    dismissOnRequest: Boolean = true,
    buttonEnabled: Boolean = true,
    buttonHint: String? = null,
    acknowledgmentAtScrollEnd: Boolean = false,
    onDismissFinished: (() -> Unit)? = null,
    centeredTitle: Boolean = false,
    spacedContent: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val scrollState = rememberScrollState()
    val hasReachedScrollEnd by remember(scrollState) {
        derivedStateOf {
            scrollState.maxValue == 0 || scrollState.value >= scrollState.maxValue
        }
    }
    val canPressButton = buttonEnabled &&
            (!acknowledgmentAtScrollEnd || hasReachedScrollEnd)

    GlassDialog(
        title = if (centeredTitle) null else title,
        show = show,
        onDismissRequest = { if (dismissOnRequest) onDismiss() },
        onDismissFinished = onDismissFinished,
        backdrop = LocalFuelOverlayBackdrop.current ?: LocalFuelGlassBackdrop.current,
        containerColor = MiuixTheme.colorScheme.surface,
        cornerRadius = 28.dp,
        insideMargin = DpSize(24.dp, 20.dp),
        maxWidth = 420.dp
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            if (centeredTitle) {
                Text(
                    text = title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 18.dp)
                        .semantics { heading() },
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MiuixTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(scrollState)
            ) {
                SelectionContainer {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = if (spacedContent) {
                            Arrangement.spacedBy(12.dp)
                        } else {
                            Arrangement.Top
                        }
                    ) {
                        content()
                    }
                }

                if (acknowledgmentAtScrollEnd) {
                    buttonHint?.let { hint ->
                        Text(
                            text = hint,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            fontSize = 12.sp,
                            color = MiuixTheme.colorScheme.onSurfaceSecondary,
                            textAlign = TextAlign.Center
                        )
                    }

                    Spacer(Modifier.height(16.dp))
                    AcknowledgmentButton(
                        text = buttonText,
                        enabled = canPressButton,
                        onClick = onDismiss
                    )
                    Spacer(Modifier.height(4.dp))
                }
            }

            if (!acknowledgmentAtScrollEnd) {
                buttonHint?.let { hint ->
                    Text(
                        text = hint,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary,
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(Modifier.height(20.dp))
                AcknowledgmentButton(
                    text = buttonText,
                    enabled = canPressButton,
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
private fun AcknowledgmentButton(
    text: String,
    enabled: Boolean,
    onClick: () -> Unit
) {
    GlassDialogButton(
        onClick = { if (enabled) onClick() },
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        cornerRadius = 24.dp,
        role = GlassDialogButtonRole.Primary
    ) {
        Text(
            text = text,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            color = MiuixTheme.colorScheme.onPrimary
        )
    }
}

// ============================================================
// 隐私政策内容模型
// ============================================================

private data class PrivacyInfoSection(
    val title: String,
    val body: String
)

// ============================================================
// 隐私政策
// ============================================================

@Composable
fun MiuixPrivacyDialog(
    show: Boolean = true,
    requiredAcknowledgment: Boolean = false,
    onDismissFinished: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {

    val sections = remember {
        listOf(

            PrivacyInfoSection(
                title = "一、应用基本说明",
                body = """
                FuelTracker（随记油耗）是一款个人车辆油耗与用车费用管理工具。
                1. 应用以本地数据存储为主要设计方式，不提供用户账号注册、云端账号体系或跨设备自动同步功能。
                2. 本应用不运营用于收集用户记账数据的自建服务器。车辆、加油、费用和停车等核心业务数据由应用保存在当前设备中。
                3. 本隐私政策适用于 FuelTracker 应用本身。用户通过系统浏览器或外部应用访问第三方网页时，应同时参考对应第三方的隐私政策。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "二、信息处理范围",
                body = """
                为实现应用功能，应用会处理用户主动填写或选择的以下信息：
                1. 车辆信息：车辆品牌、车系、年款、车型、能源类型、油箱容量及车辆相关配置，用于车辆管理和油耗计算。
                2. 加油记录：加油时间、里程、加油量、燃油标号、油价、原价、优惠金额、实际支付金额、是否加满、加油前剩余油量（如用户填写）及备注，用于油耗计算和历史记录查询。
                3. 费用记录：费用时间、金额、费用分类、停车地点、楼层、区域、车位号、出发地、目的地及备注，用于车辆费用统计。
                4. 个性化设置：主题模式、背景设置及相关界面偏好，用于保存应用显示状态。
                5. 用户选择的文件：通过系统文件选择器主动选择的 CSV、JSON 等文件，用于数据导入、导出和迁移。
                上述信息主要用于应用本身的功能，不用于广告画像或商业营销。用户不填写某项可选信息时，不影响其他主要功能的使用。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "三、位置权限",
                body = """
                应用仅在停车记录功能中使用位置权限，用于辅助填写停车地点。
                需要使用定位功能时，应用会申请 Android 系统的位置权限。获得授权后，应用使用 GPS 卫星定位获取当前位置，并通过 Android Geocoder 地址解析服务尝试转换为区县、街道或附近地点等文字描述。
                需要注意：
                1. 应用使用 GPS_PROVIDER 获取位置，不使用 NETWORK_PROVIDER 进行网络定位。GPS 卫星定位本身不需要互联网连接。
                2. 应用会优先主动请求 GPS 当前位置，最多等待约 15 秒。主动定位未获取到结果时，会尝试使用最近 10 分钟内的 GPS 缓存位置。GPS 获取到坐标后，应用会尝试通过 Android Geocoder 将坐标转换为文字地址，地址解析最多再等待约 10 秒；超时或失败时，会尝试显示 GPS 经纬度。实际定位效果可能受到卫星信号、设备环境和系统定位服务状态影响。
                3. Android Geocoder 是系统提供的地址解析接口，可能使用网络服务。即使 GPS 已成功获取坐标，在没有网络或地址解析服务不可用时，也可能无法获得区县、街道或 POI 名称。
                4. 地址解析失败时，应用会尝试显示 GPS 经纬度，供用户确认或手动填写停车位置。
                5. 定位结果仅供用户确认，用户可以自行修改或填写停车地点。进入新建停车页面时，如果已经授权定位权限，应用可能自动尝试获取位置。
                6. GPS 坐标不会作为独立的经纬度字段写入停车记录。如果离线时返回的是经纬度文字，并由用户确认后保存，该文字会作为停车地点信息保存在设备本地数据库中。
                7. 应用将坐标交给 Android Geocoder 接口进行地址解析。该接口背后的具体服务提供方、网络请求方式及数据处理方式由设备系统或相应服务提供方决定，可能涉及网络传输，本应用无法控制其内部处理过程。
                8. 位置信息可能属于敏感个人信息。用户可以拒绝定位权限，改为手动填写停车位置，不影响其他主要功能。应用仅在需要使用定位功能时请求相应授权。
            """.trimIndent()

            ),

            PrivacyInfoSection(
                title = "四、通知权限",
                body = """
                1. 应用可以使用 Android 通知功能显示停车提醒。
                2. 通知内容可能包含停车地点、楼层、区域和车位号，方便用户取车。
                3. 在 Android 13 及以上系统中，应用会在需要时请求通知权限。用户可以拒绝授权或随时在系统设置中关闭通知。
                4. 通知内容的锁屏显示范围取决于设备系统的通知隐私设置。如用户担心停车信息在锁屏泄露，建议在系统设置中关闭该应用的通知详情或锁屏显示。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "五、本地存储与数据安全",
                body = """
                1. 车辆、加油记录、费用记录、自定义分类及停车信息主要保存在应用本地数据库中。
                2. 应用不提供自动云同步功能，也不会主动将上述业务记录发送到开发者自建服务器。
                3. 应用使用 Android 本地存储机制管理数据库和设置数据。应用声明禁用了 Android 自动备份功能。
                4. 但本地存储并不意味着绝对安全。设备丢失、损坏、系统故障、应用数据被清除或卸载，都可能造成未备份的数据丢失。
                5. 应用内提供单条记录的编辑和删除功能，用户也可以通过 Android 系统设置清除应用数据或卸载应用。清除应用数据或卸载应用会删除本地数据库中的业务记录，但不会自动删除用户此前导出的备份文件。
                请根据需要定期导出备份，并妥善保管。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "六、数据备份与文件导入",
                body = """
                1. 应用提供 JSON 数据备份和恢复功能，也支持导入小熊油耗导出的 CSV 历史数据。
                2. 相关文件由用户通过 Android 系统文件选择器主动选择。
                3. 备份文件包含车辆信息、加油记录、费用记录、停车信息及自定义分类等数据。
                4. JSON 备份文件目前为普通文本格式，不应视为加密文件。能够访问该文件的其他应用或人员，可能读取其中的信息。
                5. 请勿将包含真实车辆信息、停车地点、车位号和费用记录的备份文件公开上传或随意发送给他人。
                6. 恢复备份可能覆盖当前已有数据，操作前建议先备份当前数据，并确认选择了正确的文件。
                7. 用户导出的 JSON、CSV 等文件独立于应用数据库保存。删除应用内记录或卸载应用，不会自动删除用户此前导出的文件。
                8. 小熊油耗 CSV 导入功能仅用于兼容用户从小熊油耗网页版自行导出的个人历史记录，方便用户迁移和管理自己的用车数据。本应用不提供小熊油耗的官方服务，也不代表与小熊油耗或其运营方存在合作、授权或隶属关系。
                9. 「小熊油耗」为其原权利人所有的产品名称及相关标识。本应用仅提供数据格式兼容功能，不包含小熊油耗的原始程序代码、官方用户数据库或其在线服务。
                10. 用户应确保自行导入的数据及文件具有合法使用权限，不应导入、传播或公开分享未经授权的他人个人数据。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "七、第三方服务与外部网页",
                body = """
                应用不提供自建用户数据上传服务。在使用以下功能时，可能涉及 Android 系统或第三方服务：
                1. 位置解析（Geocoder）：应用调用 Android 系统 Geocoder 接口，将 GPS 坐标转换为文字地址。根据 Android 官方接口说明，地址解析服务可能访问网络，也可能在没有可用后端服务时返回空结果。具体服务提供方及其数据处理行为取决于设备系统和系统服务配置。
                2. 定位服务：应用通过 Android LocationManager 使用 GPS_PROVIDER 获取卫星定位，不主动使用 NETWORK_PROVIDER 进行网络定位。
                3. 外部网页：用户主动点击查看更新、访问项目主页或打开小熊油耗网页时，应用会调用系统处理程序打开对应网页。
                4. 文件访问：用户通过系统文件选择器选择导入文件或保存备份文件。
                5. 通知与系统权限：通知显示、定位授权和文件选择由 Android 系统及相关系统组件提供。
                需要说明的是，本应用不运营自建地址解析服务器，也不会主动将定位数据上传至开发者自建服务器。但 Geocoder 的具体实现可能涉及系统或第三方服务的网络请求，开发者无法通过 Android 接口确认实际服务提供方、服务器位置或其内部数据处理方式。
                打开外部网页后，浏览器及对应网站可能按照其自身隐私政策处理访问信息。应用不会主动将本地数据库或备份内容附加到这些网页请求中。
                第三方系统服务和网站的具体数据处理行为，应以其各自的说明或隐私政策为准。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "八、未成年人保护",
                body = """
                1. 本应用主要面向个人车辆使用和用车费用管理，不专门面向未成年人设计。
                2. 未成年人应在监护人指导下使用本应用。监护人应帮助未成年人理解本应用的本地数据存储、文件导出和位置权限等事项。
                3. 如果监护人发现未成年人在未经同意的情况下使用本应用或导出了包含个人信息的文件，建议及时删除相关记录和文件。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "九、数据保存与删除",
                body = """
                1. 应用不会主动设定用户记账数据的云端保存期限。
                2. 数据会保留在设备中，直到用户主动删除相关记录、清除应用数据或卸载应用。
                3. 用户可以通过应用提供的编辑和删除功能管理记录，也可以通过 Android 系统设置清除应用数据。
                4. 用户主动导出的 JSON、CSV 等文件独立于应用数据库保存。删除应用内记录或卸载应用，不会自动删除用户此前导出的文件。
                5. 如需删除已导出的备份文件，用户需要自行通过系统文件管理工具或保存位置对应的应用进行删除。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "十、用户的权利",
                body = """
                用户可以根据自身需要：
                1. 自行查看、修改和删除应用内记录。
                2. 通过 JSON 备份功能导出自己的业务数据。
                3. 通过系统权限设置关闭定位或通知权限，撤回相应授权。
                4. 停止使用应用并卸载应用，或通过系统设置清除应用数据。
                5. 通过项目反馈渠道提出隐私或数据处理方面的问题。请勿在公开反馈中上传包含真实车辆、位置、费用或其他个人信息的备份文件。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "十一、隐私政策更新",
                body = """
                1. 当应用功能、权限使用方式或数据处理方式发生较大变化时，开发者可能更新本隐私政策。
                2. 更新后的内容会随应用版本发布，并在必要时通过应用内提示告知用户。
                3. 建议用户在更新版本后查看隐私政策的变化。本政策的最新更新日期会在应用内展示。
            """.trimIndent()
            ),

            PrivacyInfoSection(
                title = "十二、开发者与联系渠道",
                body = """
            应用名称：FuelTracker（随记油耗）
            开发者：[酷安@丶安静的梦](https://www.coolapk.com/u/732187)
            项目主页：[fueltracker](https://github.com/furenkun123/fueltracker)
            隐私问题、功能反馈及数据处理相关问题，可以通过 GitHub 项目反馈渠道、酷安、QQ群联系维护者。
            请勿在公开反馈中上传包含真实车辆、位置、费用或其他个人信息的备份文件。
            """.trimIndent()
            )
        )
    }
    MiuixScrollableSettingsDialog(
        title = "隐私政策与数据说明",
        buttonText = if (requiredAcknowledgment) "我已了解" else "关闭",
        show = show,
        onDismiss = onDismiss,
        dismissOnRequest = !requiredAcknowledgment,
        acknowledgmentAtScrollEnd = requiredAcknowledgment,
        onDismissFinished = onDismissFinished,
        centeredTitle = true
    ) {
        Text(
            text = "FuelTracker（随记油耗）",
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 4.dp)
        )

        Text(
            text = "生效日期：2026年10月12日 · 最后更新：2026年11月13日",
            fontSize = 12.sp,
            color = MiuixTheme.colorScheme.onSurfaceSecondary,
            modifier = Modifier.padding(bottom = 10.dp)
        )

        sections.forEach { section ->
            PrivacySection(
                title = section.title,
                body = section.body
            )
        }
    }
}
@Composable
private fun PrivacyBodyText(body: String) {
    val linkColor = MiuixTheme.colorScheme.primary

    val annotatedBody = remember(body, linkColor) {
        buildAnnotatedString {
            val linkRegex = Regex(
                """\[([^]]+)]\((https?://[^)\s]+)\)"""
            )

            val linkStyles = TextLinkStyles(
                style = SpanStyle(
                    color = linkColor,
                    textDecoration = TextDecoration.Underline
                )
            )

            var lastIndex = 0

            linkRegex.findAll(body).forEach { match ->
                // 添加链接之前的普通文字
                append(body.substring(lastIndex, match.range.first))

                val linkText = match.groupValues[1]
                val linkUrl = match.groupValues[2]

                // 添加可点击链接
                withLink(
                    LinkAnnotation.Url(
                        url = linkUrl,
                        styles = linkStyles
                    )
                ) {
                    append(linkText)
                }

                lastIndex = match.range.last + 1
            }

            // 添加剩余普通文字
            append(body.substring(lastIndex))
        }
    }

    Text(
        text = annotatedBody,
        fontSize = 13.sp,
        color = MiuixTheme.colorScheme.onSurfaceSecondary,
        lineHeight = 21.sp
    )
}

// ============================================================
// 隐私政策小节
// ============================================================

@Composable
private fun PrivacySection(
    title: String,
    body: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = title,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            color = MiuixTheme.colorScheme.onSurface
        )

        Spacer(Modifier.height(6.dp))

        PrivacyBodyText(body)
    }
}

// ============================================================
// 应用说明
// ============================================================

private data class InstructionItem(
    val title: String,
    val body: String
)

@Composable
fun MiuixInstructionsDialog(
    show: Boolean = true,
    requiredAcknowledgment: Boolean = false,
    acknowledgmentAtScrollEnd: Boolean = requiredAcknowledgment,
    minimumReadSeconds: Int = if (requiredAcknowledgment) 15 else 0,
    dismissOnRequest: Boolean = !requiredAcknowledgment,
    onDismiss: () -> Unit
) {
    var secondsRemaining by remember(show, minimumReadSeconds) {
        mutableIntStateOf(if (show) minimumReadSeconds.coerceAtLeast(0) else 0)
    }

    LaunchedEffect(show, minimumReadSeconds) {
        if (show && minimumReadSeconds > 0) {
            secondsRemaining = minimumReadSeconds
            while (secondsRemaining > 0) {
                delay(1_000.milliseconds)
                secondsRemaining -= 1
            }
        } else {
            secondsRemaining = 0
        }
    }

    val canAcknowledge = minimumReadSeconds <= 0 || secondsRemaining == 0

    val instructions = remember {
        listOf(

            InstructionItem(
                title = "先添加车辆",
                body = """
                    1. 在首页点右上角设置图标，进入“车辆信息”，选择“添加新车辆”。
                    2. 按页面提示选择品牌、车系和车型并填写车辆资料。添加多辆车后，可在“车辆信息”中切换当前车辆；加油和费用记录会归属到当时选中的车辆。
                """.trimIndent()
            ),
            InstructionItem(
                title = "记录加油",
                body = """
                    1. 在首页点右下角“加油”按钮，或打开底部“记录”页修改加油记录。
                    2. 每次都按加油当时的仪表读数填写里程、实际加油量和时间。提交前核对日期、里程和单位；错误、遗漏或乱序时间会影响区间判断。
                    3. “加满”只在实际加满油箱时勾选。普通非满箱记录可以作为区间中的加油量累计，但它本身不会结束一个油耗计算区间。
                    4. 首次记录若要求建立初始数据，请准确填写当时的仪表里程和油箱内实际剩余油量；油箱容量需要在车辆资料中填写有效值。不要把初始剩余油量误填成加油量或油箱容量。
                """.trimIndent()
            ),
            InstructionItem(
                title = "油耗和累计公里数为什么会显示 -- 或 0",
                body = """
                    1. 初始估算需要填写有效的初始里程、剩余油量和油箱容量。数据不完整时，可以从后续第一次有效的加满记录开始计算。
                    2. 油耗需要两次有效的加满记录才能计算。中间可以加油，但要如实填写油量；没有勾选“加满”的记录不会结算区间。
                    3. 每次加油都要填写正确的仪表里程，里程必须大于 0，且不能明显倒退或异常跳变。缺少里程的记录可能无法参与计算。
                    4. 请尽量准确填写加油日期、时间和仪表里程。算法会检查时间与里程是否相互吻合。
                    5. 首页油耗和累计里程只统计有效的加油区间，不是简单用最后里程减去最初里程。没有有效区间时，油耗会显示“--”，累计里程可能为 0。
                    6. 如果一直没有统计结果，请检查初始数据、油箱容量、加油记录、日期里程，以及是否正确勾选“加满”。
                """.trimIndent()
            ),
            InstructionItem(
                title = "管理记录和费用",
                body = """
                    1. 底部“记录”页查看加油历史，“费用”页管理停车、高速、保养、保险等支出，并查看费用统计。
                    2. 选择记录可查看详情并进行编辑或删除。修改历史数据后，相关统计会随之变化。
                    3. 如需补记遗漏的加油，请尽量依据小票或行程记录填写实际里程和油量，避免凭空估算。
                """.trimIndent()
            ),
            InstructionItem(
                title = "停车功能（默认关闭）",
                body = """
                    1. 如需记录停车，在“设置与数据”→“用车功能”中打开“启用停车功能”；开启后首页加号菜单会出现停车入口。
                    2. 可填写停车地点、楼层、区域、车位号和备注。定位权限为可选项，也可以手动填写；定位或地址解析结果请确认后再保存。
                    3. 停车记录和提醒只在启用功能后使用。关闭停车功能不会删除已有停车记录。
                """.trimIndent()
            ),
            InstructionItem(
                title = "备份与小熊数据迁移",
                body = """
                    1. 在“设置与数据”→“备份”中可以导出 JSON 备份或恢复备份。恢复可能覆盖当前数据，操作前建议先导出一份备份。
                    2. 小熊油耗 CSV 操作位于“备份”→“小熊油耗数据迁移”，可分别导入加油记录、费用记录，或打开小熊网页导出数据。
                    3. 导入前建议备份并选择对应类型的 CSV 文件。导入后检查日期、里程、金额和分类是否符合预期。
                    4. JSON 备份可能包含车辆及历史用车数据，请妥善保管。小熊 CSV 导入仅用于个人数据格式兼容和迁移，与小熊油耗不存在官方合作关系。
                """.trimIndent()
            ),
            InstructionItem(
                title = "个性化与计算设置",
                body = """
                    1. 在“设置与数据”→“个性化”中调整主题、背景和悬浮式底栏等显示选项。
                    2. 在“用车功能”中可以启用停车功能或调整“偏离值识别”。一般建议保持标准模式；宽松模式适合补录或导入较多历史数据时使用，切换后统计结果可能变化。
                    3. 长按首页车辆卡片可编辑车辆封面。背景图片和封面属于本机显示设置，换机前请按页面提供的方式另行保存。
                """.trimIndent()
            )
        )
    }

    MiuixScrollableSettingsDialog(
        title = "应用说明",
        buttonText = if (acknowledgmentAtScrollEnd) "我已阅读" else "关闭",
        show = show,
        onDismiss = onDismiss,
        dismissOnRequest = dismissOnRequest,
        buttonEnabled = canAcknowledge,
        buttonHint = if (acknowledgmentAtScrollEnd) {
            if (minimumReadSeconds > 0 && !canAcknowledge) {
                "请阅读并滚动到说明末尾；${secondsRemaining} 秒后可点击“我已阅读”。"
            } else {
                "请滚动到说明末尾后点击“我已阅读”。"
            }
        } else {
            null
        },
        acknowledgmentAtScrollEnd = acknowledgmentAtScrollEnd,
        centeredTitle = true,
        spacedContent = true
    ) {
        instructions.forEachIndexed { index, item ->
            MiuixInstructionItem(
                index = index + 1,
                title = item.title,
                body = item.body
            )
        }
    }
}

// ============================================================
// 应用说明条目
// ============================================================

@Composable
private fun MiuixInstructionItem(
    index: Int,
    title: String,
    body: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(
            modifier = Modifier
                .padding(top = 2.dp)
                .size(23.dp)
                .clip(CircleShape)
                .background(MiuixTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = index.toString(),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onPrimaryContainer
            )
        }

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                text = title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MiuixTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(4.dp))

            Text(
                text = body,
                fontSize = 13.sp,
                color = MiuixTheme.colorScheme.onSurfaceSecondary,
                lineHeight = 21.sp
            )
        }
    }
}
