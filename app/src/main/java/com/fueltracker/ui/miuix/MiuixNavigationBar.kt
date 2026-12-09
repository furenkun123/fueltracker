package com.fueltracker.ui.miuix

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import top.yukonga.miuix.kmp.blur.Backdrop
import top.yukonga.miuix.kmp.blur.drawBackdrop
import top.yukonga.miuix.kmp.blur.textureBlurEffect
import top.yukonga.miuix.kmp.basic.FloatingNavigationBar
import top.yukonga.miuix.kmp.basic.FloatingNavigationBarItem
import top.yukonga.miuix.kmp.basic.NavigationBar
import top.yukonga.miuix.kmp.basic.NavigationBarItem
import top.yukonga.miuix.kmp.glass.GlassNavigationBar
import top.yukonga.miuix.kmp.glass.GlassNavigationBarDefaults
import top.yukonga.miuix.kmp.glass.GlassNavigationItem
import top.yukonga.miuix.kmp.theme.MiuixTheme

data class AppNavItem(val icon: ImageVector, val label: String)

@Composable
fun MiuixNavigationBar(
    modifier: Modifier = Modifier,
    isFloating: Boolean = true,
    backdrop: Backdrop? = null,
    selectedIndex: Int = 0,
    onSelectedIndexChange: (Int) -> Unit,
    items: List<AppNavItem>
) {
    Box(modifier = modifier.fillMaxWidth()) {
        if (isFloating && backdrop != null) {
            val glassItems = remember(items) {
                items.map { item ->
                    GlassNavigationItem(
                        icon = item.icon,
                        label = item.label,
                        contentDescription = item.label
                    )
                }
            }

            val baseMaterial = GlassNavigationBarDefaults.material()

            val transparentMaterial = baseMaterial.copy(
                first = baseMaterial.first.copy(
                    color = baseMaterial.first.color.copy(
                        alpha = baseMaterial.first.color.alpha * 0.65f
                    )
                ),
                second = baseMaterial.second?.let { layer ->
                    layer.copy(
                        color = layer.color.copy(
                        alpha = layer.color.alpha * 0.45f
                        )
                    )
                },
                third = baseMaterial.third?.let { layer ->
                    layer.copy(
                        color = layer.color.copy(
                        alpha = layer.color.alpha * 0.45f
                        )
                    )
                }
            )

            GlassNavigationBar(
                items = glassItems,
                selectedIndex = selectedIndex,
                onSelect = onSelectedIndexChange,
                backdrop = backdrop,
                material = transparentMaterial,
                selectedColor = if (MiuixTheme.isDynamicColor) {
                    MiuixTheme.colorScheme.primary
                } else {
                    MiuixTheme.colorScheme.onBackground
                },
                unselectedColor = MiuixTheme.colorScheme.onBackground,
                modifier = Modifier.padding(horizontal = 24.dp)
            )
        } else if (isFloating) {
            FloatingNavigationBar(modifier = Modifier.padding(horizontal = 24.dp)) {
                items.forEachIndexed { index, item ->
                    FloatingNavigationBarItem(
                        selected = selectedIndex == index,
                        onClick = { onSelectedIndexChange(index) },
                        icon = item.icon,
                        label = item.label
                    )
                }
            }
        } else {
            if (backdrop != null) {
                val barTint = MiuixTheme.colorScheme.surface.copy(alpha = 0.64f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .drawBackdrop(
                            backdrop = backdrop,
                            shape = { RectangleShape },
                            effects = { textureBlurEffect(blurRadiusX = 18f) },
                            onDrawSurface = {
                                drawRect(barTint)
                            }
                        )
                ) {
                    NavigationBar(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color.Transparent,
                        showDivider = false
                    ) {
                        items.forEachIndexed { index, item ->
                            NavigationBarItem(
                                selected = selectedIndex == index,
                                onClick = { onSelectedIndexChange(index) },
                                icon = item.icon,
                                label = item.label
                            )
                        }
                    }
                }
            } else {
                NavigationBar(modifier = Modifier.fillMaxWidth()) {
                    items.forEachIndexed { index, item ->
                        NavigationBarItem(
                            selected = selectedIndex == index,
                            onClick = { onSelectedIndexChange(index) },
                            icon = item.icon,
                            label = item.label
                        )
                    }
                }
            }
        }
    }
}
