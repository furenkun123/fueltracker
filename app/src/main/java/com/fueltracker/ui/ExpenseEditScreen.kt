package com.fueltracker.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.fueltracker.data.DEFAULT_EXPENSE_CATEGORIES
import com.fueltracker.data.ExpenseCategoryStore
import com.fueltracker.data.ExpenseRecord
import com.fueltracker.ui.miuix.MiuixButton
import com.fueltracker.ui.miuix.MiuixChip
import com.fueltracker.ui.miuix.MiuixFormCard
import com.fueltracker.ui.miuix.MiuixGlassPageScaffold
import com.fueltracker.ui.miuix.MiuixPageHeader
import com.fueltracker.ui.miuix.MiuixTextField
import com.fueltracker.ui.miuix.dialogs.LocalFuelGlassBackdrop
import com.fueltracker.ui.miuix.dialogs.LocalFuelOverlayBackdrop
import com.fueltracker.ui.miuix.dialogs.MiuixConfirmDialog
import com.fueltracker.ui.miuix.dialogs.MiuixDatePickerDialog
import com.fueltracker.util.AppSnackbar
import com.fueltracker.util.toDateTimeText
import com.fueltracker.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.ButtonDefaults
import top.yukonga.miuix.kmp.basic.CircularProgressIndicator
import top.yukonga.miuix.kmp.basic.SnackbarDuration
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.basic.TextButton
import top.yukonga.miuix.kmp.glass.GlassBottomSheet
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Composable
fun ExpenseEditScreen(
    viewModel: MainViewModel,
    record: ExpenseRecord? = null,
    onBack: () -> Unit,
    onSaved: () -> Unit
) {
    val isEditMode = record != null
    val scope = rememberCoroutineScope()

    val customCategoriesState by ExpenseCategoryStore.customCategories.collectAsStateWithLifecycle()
    if (customCategoriesState == null) {
        // 显示加载状态
        CircularProgressIndicator()
        return
    }
    val customCategories = customCategoriesState!!

    // 费用表单：旋转屏幕后保留未保存的输入
    var category by rememberSaveable(record?.id) {
        mutableStateOf(record?.category ?: DEFAULT_EXPENSE_CATEGORIES.first())
    }
    // 始终保留当前记录的分类，兼容历史分类和未注册分类
    val allCategories = remember(customCategories, category) {
        val registeredCategories = DEFAULT_EXPENSE_CATEGORIES + customCategories

        if (
            category.isNotBlank() &&
            registeredCategories.none {
                it.equals(category, ignoreCase = true)
            }
        ) {
            registeredCategories + category
        } else {
            registeredCategories
        }
    }
    var amountText by rememberSaveable(record?.id) {
        mutableStateOf(
            record?.amount?.takeIf { it > 0 }?.let { "%.2f".format(it) } ?: ""
        )
    }
    var note by rememberSaveable(record?.id) {
        mutableStateOf(record?.note ?: "")
    }
    var timestamp by rememberSaveable(record?.id) {
        mutableLongStateOf(
            record?.timestamp?.takeIf { it > 0 } ?: System.currentTimeMillis()
        )
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var newCategoryName by remember { mutableStateOf("") }
    var editingCategory by remember { mutableStateOf<String?>(null) }
    var isSaving by remember { mutableStateOf(false) }
    // 新增：控制删除记录确认弹窗
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val trimmedNewName = newCategoryName.trim()
    val isDuplicate = trimmedNewName.isNotEmpty() &&
            allCategories.any { it.equals(trimmedNewName, ignoreCase = true) }
    val amount = amountText.toDoubleOrNull()
    val canSave = amount != null && amount > 0 && !isSaving
    MiuixGlassPageScaffold(
        title = if (isEditMode) "编辑费用记录" else "记费用",
        backdrop = LocalFuelGlassBackdrop.current,
        onBack = onBack
    ) { scrollModifier ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .then(scrollModifier)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MiuixPageHeader(horizontalPadding = 0.dp)

            // 分类
            MiuixFormCard {
                Text("分类", fontSize = 14.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    allCategories.forEach { cat ->
                        CategoryChip(
                            text = cat, selected = category == cat, isCustom = cat in customCategories,
                            onClick = { category = cat },
                            onLongClick = if (cat in customCategories) { { editingCategory = cat } } else null
                        )
                    }
                    CategoryChip("＋ 新建分类", selected = false, isAction = true, onClick = {
                        newCategoryName = ""; showAddCategoryDialog = true
                    })
                }
                if (customCategories.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text("提示：长按自定义分类可编辑或删除", fontSize = 11.sp, color = MiuixTheme.colorScheme.onSurfaceSecondary)
                }
            }

            // 金额
            MiuixFormCard {
                MiuixTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "金额",
                    isRequired = true,
                    suffix = "元",
                    keyboardType = KeyboardType.Decimal
                )
            }

            // 时间
            MiuixFormCard {
                Column {
                    Text("时间 *", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth().height(56.dp)
                            .background(MiuixTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                            .clickable { showDatePicker = true }.padding(horizontal = 14.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Text(timestamp.toDateTimeText(), fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MiuixTheme.colorScheme.onSurface)
                    }
                }
            }

            // 备注
            MiuixFormCard {
                MiuixTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = "备注（可选）"
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 只在编辑模式下显示删除按钮
                if (isEditMode) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(MiuixTheme.colorScheme.error.copy(alpha = 0.9f))
                            .clickable { showDeleteConfirm = true },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "删除",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            color = MiuixTheme.colorScheme.onErrorContainer
                        )
                    }
                }

                // 保存按钮，用 Box 包裹确保 weight 生效
                Box(modifier = Modifier.weight(1f)) {
                    MiuixButton(
                        text = if (isEditMode) "保存修改" else "保存",
                        enabled = canSave,
                        onClick = {
                            isSaving = true
                            val newRecord = amount?.let { record?.copy(timestamp = timestamp, category = category, amount = it, note = note.trim()) }
                                ?: amount?.let { ExpenseRecord(vehicleId = 0, timestamp = timestamp, category = category, amount = it, note = note.trim()) }

                            val onResult: (Result<Unit>) -> Unit = { result ->
                                isSaving = false
                                if (result.isSuccess) onSaved() else AppSnackbar.show(message = "保存失败：${result.exceptionOrNull()?.message}", duration = SnackbarDuration.Long)
                            }
                            if (isEditMode) newRecord?.let { viewModel.updateExpense(it, onResult) } else newRecord?.let { viewModel.addExpense(it, onResult) }
                        }
                    )
                }
            }

            Spacer(Modifier.height(24.dp))
        }
    MiuixDatePickerDialog(
            initialTimestamp = timestamp,
            show = showDatePicker,
            title = "选择时间",
            onSelected = { timestamp = it; showDatePicker = false },
            onDismiss = { showDatePicker = false }
        )

    // 新建分类弹窗
    MiuixInputDialog(
            title = "新建分类", value = newCategoryName, onValueChange = { newCategoryName = it },
            show = showAddCategoryDialog,
            placeholder = if (isDuplicate) "该分类已存在" else "如：过路费、装饰",
            confirmText = "创建", confirmEnabled = trimmedNewName.isNotEmpty() && !isDuplicate,
            onConfirm = {
                if (trimmedNewName.isNotEmpty()) {
                    scope.launch {
                        try {
                            val added = ExpenseCategoryStore.add(trimmedNewName)

                            if (added) {
                                category = trimmedNewName
                                showAddCategoryDialog = false
                            } else {
                                AppSnackbar.show(message = "分类已存在或无法创建", duration = SnackbarDuration.Short)
                            }
                        } catch (e: kotlinx.coroutines.CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            AppSnackbar.show(message = "创建分类失败：${e.message ?: "未知错误"}", duration = SnackbarDuration.Long)
                        }
                    }
                }
            },
            onDismiss = { showAddCategoryDialog = false }
        )

    // 编辑分类弹窗
    val editingCategoryName = editingCategory.orEmpty()
    EditCategoryDialog(
            currentName = editingCategoryName, existingNames = allCategories,
            show = editingCategory != null,
            onSave = { newName ->
                val cat = editingCategory ?: return@EditCategoryDialog
                viewModel.renameExpenseCategory(cat, newName) { result ->
                    result.onSuccess {
                        if (category == cat) category = newName.trim()
                        editingCategory = null
                    }.onFailure { error ->
                        AppSnackbar.show(message = error.message ?: "重命名失败", duration = SnackbarDuration.Short)
                    }
                }
            },
            onDelete = {
                val cat = editingCategory ?: return@EditCategoryDialog
                scope.launch {
                    try {
                        val removed = ExpenseCategoryStore.remove(cat)

                        if (removed) {
                            // 如果当前选中的是被删除的分类，切换到第一个默认分类
                            if (category.equals(cat, ignoreCase = true)) {
                                category = DEFAULT_EXPENSE_CATEGORIES.first()
                            }

                            editingCategory = null
                        } else {
                            AppSnackbar.show(message = "删除失败：分类不存在或已被删除", duration = SnackbarDuration.Short)
                        }
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        AppSnackbar.show(message = "删除分类失败：${e.message ?: "未知错误"}", duration = SnackbarDuration.Long)
                    }
                }
            },
            onDismiss = { editingCategory = null }
        )
    // 删除费用记录确认弹窗
    MiuixConfirmDialog(
            title = "删除费用记录？",
            message = "确定删除这笔费用记录吗？删除后无法恢复。",
            show = showDeleteConfirm && record != null,
            confirmText = "删除",
            onConfirm = {
                showDeleteConfirm = false
                isSaving = true

                // 请替换为你 ViewModel 中真实的 deleteExpense 方法名
                record?.let { deletingRecord -> viewModel.deleteExpense(deletingRecord) { result ->
                    isSaving = false
                    if (result.isSuccess) {
                        onSaved()
                    } else {
                        AppSnackbar.show(message = "删除失败：${result.exceptionOrNull()?.message}", duration = SnackbarDuration.Long)
                    }
                } }
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}

@Composable
private fun CategoryChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    isCustom: Boolean = false,
    isAction: Boolean = false,
    onLongClick: (() -> Unit)? = null
) {
    val bgColor = if (selected) {
        MiuixTheme.colorScheme.primary
    } else {
        MiuixTheme.colorScheme.surfaceVariant
    }

    val textColor = when {
        selected -> MiuixTheme.colorScheme.onPrimary
        isAction -> MiuixTheme.colorScheme.primary
        else -> MiuixTheme.colorScheme.onSurface
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bgColor)
            .combinedClickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
                onLongClick = if (isCustom) onLongClick else null
            )
    ) {
        MiuixChip(
            text = text,
            selected = selected,
            backgroundColor = bgColor,
            contentColor = textColor,
            fontWeight = if (selected || isAction) {
                FontWeight.SemiBold
            } else {
                FontWeight.Normal
            }
        )
    }
}

@Composable
private fun EditCategoryDialog(
    currentName: String,
    existingNames: List<String>,
    show: Boolean,
    onSave: (String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf(currentName) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    LaunchedEffect(show, currentName) {
        if (show) {
            name = currentName
            showDeleteConfirm = false
        }
    }
    val trimmed = name.trim()
    val isDuplicate = trimmed.isNotEmpty() &&
            !trimmed.equals(currentName, ignoreCase = true) &&
            existingNames.any { it.equals(trimmed, ignoreCase = true) }

    val isValid = trimmed.isNotEmpty() &&
            !trimmed.equals(currentName, ignoreCase = true) &&
            !isDuplicate

    MiuixConfirmDialog(
            title = "删除分类",
            message = "确定删除分类「$currentName」吗？\n\n已有记录不会丢失，仍保留原分类标签。",
            show = show && showDeleteConfirm,
            confirmText = "删除",
            onConfirm = { onDelete() },
            onDismiss = { showDeleteConfirm = false }
        )
    GlassBottomSheet(
            onDismissRequest = onDismiss,
            show = show && !showDeleteConfirm,
            backdrop = LocalFuelOverlayBackdrop.current ?: LocalFuelGlassBackdrop.current,
            title = "编辑分类",
            startAction = {
                TextButton(
                    text = "取消",
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(
                        color = androidx.compose.ui.graphics.Color.Transparent,
                        textColor = MiuixTheme.colorScheme.onSurfaceSecondary
                    )
                )
            },
            endAction = {
                TextButton(
                    text = "保存",
                    onClick = { onSave(name) },
                    enabled = isValid,
                    colors = ButtonDefaults.textButtonColorsPrimary()
                )
            },
            containerColor = MiuixTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 24.dp)
            ) {
                MiuixTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "分类名"
                )
                Spacer(Modifier.height(16.dp))
                TextButton(
                    text = "删除分类",
                    onClick = { showDeleteConfirm = true },
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.textButtonColors(
                        color = MiuixTheme.colorScheme.error.copy(alpha = 0.12f),
                        textColor = MiuixTheme.colorScheme.error
                    )
                )
            }
        }
}

@Composable
private fun MiuixInputDialog(
    title: String, value: String, onValueChange: (String) -> Unit, placeholder: String,
    confirmText: String, confirmEnabled: Boolean, show: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit
) {
    GlassBottomSheet(
        onDismissRequest = onDismiss,
        show = show,
        backdrop = LocalFuelOverlayBackdrop.current ?: LocalFuelGlassBackdrop.current,
        title = title,
        startAction = {
            TextButton(
                text = "取消",
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(
                    color = androidx.compose.ui.graphics.Color.Transparent,
                    textColor = MiuixTheme.colorScheme.onSurfaceSecondary
                )
            )
        },
        endAction = {
            TextButton(
                text = confirmText,
                onClick = onConfirm,
                enabled = confirmEnabled,
                colors = ButtonDefaults.textButtonColorsPrimary()
            )
        },
        containerColor = MiuixTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            MiuixTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = placeholder
            )
            Spacer(Modifier.height(12.dp))
        }
    }
}
