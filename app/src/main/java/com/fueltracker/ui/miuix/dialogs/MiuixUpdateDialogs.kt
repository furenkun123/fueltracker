package com.fueltracker.ui.miuix.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fueltracker.util.UpdateLogManager
import top.yukonga.miuix.kmp.glass.GlassDialog
import top.yukonga.miuix.kmp.glass.GlassDialogButton
import top.yukonga.miuix.kmp.glass.GlassDialogButtonRole
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme
import androidx.compose.ui.unit.DpSize


// ============================================================
// 更新日志弹窗（启动时）
// ============================================================
@Composable
fun MiuixUpdateLogDialog(
    entries: List<UpdateLogManager.UpdateLogEntry>,
    show: Boolean = true,
    onDismissFinished: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    GlassDialog(
        onDismissRequest = onDismiss,
        onDismissFinished = onDismissFinished,
        show = show,
        backdrop = LocalFuelOverlayBackdrop.current ?: LocalFuelGlassBackdrop.current,
        title = "更新内容",
        containerColor = MiuixTheme.colorScheme.surface,
        maxWidth = 420.dp,
        outsideMargin = DpSize(16.dp, 48.dp),
        insideMargin = DpSize(24.dp, 20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                items(entries, key = { it.versionCode }) { entry ->
                    UpdateLogEntryItem(entry)
                }
            }
            Spacer(Modifier.height(16.dp))
            GlassDialogButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                cornerRadius = 24.dp,
                role = GlassDialogButtonRole.Primary
            ) {
                Text(
                    text = "我知道了",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MiuixTheme.colorScheme.onPrimary
                )
            }
        }
    }
}

// ============================================================
// 设置页里的历史更新弹窗
// ============================================================
@Composable
fun MiuixUpdateHistoryDialog(show: Boolean = true, onDismiss: () -> Unit) {
    val allLogs = remember { UpdateLogManager.getAllUpdateLogs() }
    MiuixScrollableSettingsDialog(title = "更新历史", buttonText = "关闭", show = show, onDismiss = onDismiss, spacedContent = true) {
        allLogs.forEach { entry ->
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                UpdateLogEntryItem(entry)
            }
        }
    }
}

// ============================================================
// 内部共用的单个版本记录 UI
// ============================================================
@Composable
private fun UpdateLogEntryItem(entry: UpdateLogManager.UpdateLogEntry) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "v${entry.versionName}",
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            color = MiuixTheme.colorScheme.primary
        )
        entry.items.forEach { line ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(
                    modifier = Modifier
                        .padding(top = 8.dp)
                        .size(4.dp)
                        .clip(CircleShape)
                        .background(MiuixTheme.colorScheme.onSurfaceSecondary)
                )
                Text(
                    text = line,
                    fontSize = 14.sp,
                    color = MiuixTheme.colorScheme.onSurface,
                    lineHeight = 21.sp,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
