package com.fueltracker.ui.miuix

import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.size
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.view.WindowCompat
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.glass.GlassIconButton
import top.yukonga.miuix.kmp.theme.MiuixTheme
import android.os.Build
import android.view.Window
import com.fueltracker.ui.theme.adaptiveBackgroundTitleColor

private val LocalPageTitle = staticCompositionLocalOf { "" }
private val LocalPageBack = staticCompositionLocalOf<(() -> Unit)?> { null }
private val LocalPageBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Popup host and inset owner for secondary pages, without a fixed top bar. */
@Composable
fun MiuixGlassPageScaffold(
    title: String,
    backdrop: Backdrop?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    includeNavigationBarInset: Boolean = true,
    content: @Composable (Modifier) -> Unit
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0)
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    if (includeNavigationBarInset) {
                        WindowInsets.navigationBars.only(WindowInsetsSides.Bottom)
                    } else {
                        WindowInsets(0)
                    }
                )
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
        ) {
            CompositionLocalProvider(
                LocalPageTitle provides title,
                LocalPageBack provides onBack,
                LocalPageBackdrop provides backdrop
            ) {
                content(Modifier)
            }
        }
    }
}

/** A page heading that belongs to the scrollable page content. */
@Composable
fun MiuixPageHeader(
    modifier: Modifier = Modifier,
    title: String? = null,
    onBack: (() -> Unit)? = LocalPageBack.current,
    titleColor: Color? = null,
    horizontalPadding: Dp = 16.dp,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val resolvedTitle = title ?: LocalPageTitle.current
    val resolvedTitleColor = titleColor
        ?: adaptiveBackgroundTitleColor(MiuixTheme.colorScheme.onBackground)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars.only(WindowInsetsSides.Top))
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        onBack?.let { back -> MiuixBackButton(onClick = back, iconTint = resolvedTitleColor) }
        Text(
            text = resolvedTitle,
            modifier = Modifier.weight(1f),
            color = resolvedTitleColor,
            style = MiuixTheme.textStyles.title1,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        actions()
    }
}

@Composable
fun MiuixTopBarIconButton(
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String? = null,
    containerSize: Dp = 46.dp,
    iconSize: Dp = 24.dp,
    iconTint: Color = MiuixTheme.colorScheme.onSurface,
    containerColor: Color = MiuixTheme.colorScheme.surfaceVariant,
    backdrop: Backdrop? = LocalPageBackdrop.current
) {
    GlassIconButton(
        onClick = onClick,
        modifier = modifier,
        size = containerSize,
        fill = containerColor,
        backdrop = backdrop
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun MiuixBackButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconTint: Color = MiuixTheme.colorScheme.onBackground
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = MiuixAppIcons.ChevronBackward,
            contentDescription = "返回",
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
    }
}

/** Keeps system status-bar icon contrast synchronized while page content scrolls. */
@Suppress("DEPRECATION")
private fun Window.setTransparentStatusBarLegacy() {
    statusBarColor = android.graphics.Color.TRANSPARENT
}

@Composable
fun MiuixTopBar(
    statusBarDarkIcons: Boolean
) {
    val view = LocalView.current

    SideEffect {
        val window = (view.parent as? DialogWindowProvider)?.window
            ?: view.context.findActivity()?.window

        window?.let {
            // 启用 Edge-to-Edge
            WindowCompat.setDecorFitsSystemWindows(it, false)

            // Android 15 及以上由 Edge-to-Edge 处理透明状态栏
            // 旧版本显式设置透明状态栏
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
                it.setTransparentStatusBarLegacy()
            }

            // 控制状态栏图标明暗
            WindowCompat.getInsetsController(it, view).apply {
                isAppearanceLightStatusBars = statusBarDarkIcons
            }
        }
    }
}


private tailrec fun Context.findActivity(): android.app.Activity? {
    return when (this) {
        is android.app.Activity -> this
        is ContextWrapper -> baseContext.findActivity()
        else -> null
    }
}
