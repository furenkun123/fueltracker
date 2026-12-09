
package com.fueltracker.ui

import com.fueltracker.ui.miuix.MiuixAppIcons

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltracker.data.Vehicle
import com.fueltracker.ui.miuix.MiuixCard
import top.yukonga.miuix.kmp.basic.BasicComponent
import top.yukonga.miuix.kmp.basic.HorizontalDivider
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Surface
import top.yukonga.miuix.kmp.basic.Switch
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.graphics.graphicsLayer

// =========================================================
// 可展开目录卡片
// =========================================================

@Composable
internal fun SettingsDirectory(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    animateSizeChanges: Boolean = true,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    MiuixCard(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (animateSizeChanges) {
                    Modifier.animateContentSize(
                        animationSpec = tween(durationMillis = 350)
                    )
                } else {
                    Modifier
                }
            ),
        cornerRadius = 16.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onClick)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            MiuixTheme.colorScheme.primary.copy(alpha = 0.10f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MiuixTheme.colorScheme.primary,
                        modifier = Modifier.size(21.dp)
                    )
                }

                Spacer(Modifier.width(14.dp))

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        title,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MiuixTheme.colorScheme.onSurface
                    )

                    Text(
                        subtitle,
                        fontSize = 12.sp,
                        color = MiuixTheme.colorScheme.onSurfaceSecondary
                    )
                }

                Icon(
                    MiuixAppIcons.ChevronForward,
                    contentDescription = if (expanded) "收起" else "展开",
                    tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier
                        .size(22.dp)
                        .graphicsLayer {
                            rotationZ = if (expanded) 90f else 0f
                        }
                )
            }

            if (expanded) {
                HorizontalDivider(
                    color = MiuixTheme.colorScheme.surfaceVariant,
                    thickness = 0.6.dp,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    content = content
                )
            }
        }
    }
}

@Composable
internal fun SettingsSubdirectory(
    icon: ImageVector,
    title: String,
    subtitle: String,
    expanded: Boolean,
    onClick: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MiuixTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    fontSize = 12.sp,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary
                )
            }
            Icon(
                imageVector = MiuixAppIcons.ChevronForward,
                contentDescription = if (expanded) "收起" else "展开",
                tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = if (expanded) 90f else 0f }
            )
        }

        if (expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp)
            ) {
                content()
            }
        }
    }
}

// =========================================================
// 设置项分割线
// =========================================================

@Composable
internal fun SettingsDivider() {
    HorizontalDivider(
        color = MiuixTheme.colorScheme.surfaceVariant,
        thickness = 0.6.dp,
        modifier = Modifier.padding(start = 50.dp, end = 16.dp)
    )
}

// =========================================================
// 紧凑设置行
// =========================================================

@Composable
fun SettingsArrowRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingText: String? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    BasicComponent(
        enabled = enabled,
        onClick = onClick,
        onClickLabel = title,
        role = Role.Button,
        startAction = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                modifier = Modifier.size(21.dp)
            )
        },
        endActions = {
            if (trailingText != null) {
                Text(
                    text = trailingText,
                    style = MiuixTheme.textStyles.body2,
                    color = MiuixTheme.colorScheme.onSurfaceSecondary,
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
            Icon(
                imageVector = MiuixAppIcons.ChevronForward,
                contentDescription = null,
                tint = if (enabled) MiuixTheme.colorScheme.onSurfaceVariantActions else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body1.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Medium,
                color = if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSecondaryVariant
            )
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.body2.copy(fontSize = 13.sp),
                color = if (enabled) MiuixTheme.colorScheme.onSurfaceSecondary else MiuixTheme.colorScheme.disabledOnSecondaryVariant
            )
        }
    }
}

// =========================================================
// 紧凑开关行
// =========================================================

@Composable
fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    BasicComponent(
        enabled = enabled,
        onClick = { onCheckedChange(!checked) },
        onClickLabel = title,
        role = Role.Switch,
        startAction = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MiuixTheme.colorScheme.primary else MiuixTheme.colorScheme.disabledOnSecondaryVariant,
                modifier = Modifier.size(21.dp)
            )
        },
        endActions = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                enabled = enabled
            )
        }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MiuixTheme.textStyles.body1.copy(fontSize = 15.sp),
                fontWeight = FontWeight.Medium,
                color = if (enabled) MiuixTheme.colorScheme.onSurface else MiuixTheme.colorScheme.disabledOnSecondaryVariant
            )
            Text(
                text = subtitle,
                style = MiuixTheme.textStyles.body2.copy(fontSize = 13.sp),
                color = if (enabled) MiuixTheme.colorScheme.onSurfaceSecondary else MiuixTheme.colorScheme.disabledOnSecondaryVariant
            )
        }
    }
}

// =========================================================
// 车辆信息行
// =========================================================

@Composable
internal fun VehicleItemCard(
    vehicle: Vehicle,
    onSelect: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onSelect)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (vehicle.isCurrent) {
                        MiuixTheme.colorScheme.primary.copy(alpha = 0.12f)
                    } else {
                        MiuixTheme.colorScheme.surfaceVariant
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                MiuixAppIcons.Car,
                null,
                tint = if (vehicle.isCurrent) {
                    MiuixTheme.colorScheme.primary
                } else {
                    MiuixTheme.colorScheme.onSurfaceSecondary
                },
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(
            modifier = Modifier.weight(1f)
        ) {
            Text(
                listOf(vehicle.brand, vehicle.series, vehicle.model)
                    .filter { it.isNotBlank() }
                    .joinToString(" "),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MiuixTheme.colorScheme.onSurface
            )

            Spacer(Modifier.height(4.dp))

            Text(
                "${vehicle.year}款 | ${vehicle.fuelType} | 油箱 ${vehicle.tankCapacity}L",
                fontSize = 12.sp,
                color = MiuixTheme.colorScheme.onSurfaceSecondary
            )
        }

        Spacer(Modifier.width(8.dp))

        Column(
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (vehicle.isCurrent) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = MiuixTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        "当前使用",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = MiuixTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(
                            horizontal = 6.dp,
                            vertical = 2.dp
                        )
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        MiuixAppIcons.Edit,
                        "编辑",
                        tint = MiuixTheme.colorScheme.onSurfaceSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        MiuixAppIcons.Delete,
                        "删除",
                        tint = MiuixTheme.colorScheme.error.copy(alpha = 0.9f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
