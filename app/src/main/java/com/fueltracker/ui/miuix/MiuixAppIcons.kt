package com.fueltracker.ui.miuix

import androidx.compose.ui.graphics.vector.ImageVector
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.symbol.Add
import top.yukonga.miuix.kmp.icon.symbol.Backup
import top.yukonga.miuix.kmp.icon.symbol.Book
import top.yukonga.miuix.kmp.icon.symbol.Car
import top.yukonga.miuix.kmp.icon.symbol.ChevronBackward
import top.yukonga.miuix.kmp.icon.symbol.ChevronForward
import top.yukonga.miuix.kmp.icon.symbol.Close1
import top.yukonga.miuix.kmp.icon.symbol.Computer
import top.yukonga.miuix.kmp.icon.symbol.Delete
import top.yukonga.miuix.kmp.icon.symbol.DisplayBrightness
import top.yukonga.miuix.kmp.icon.symbol.Download
import top.yukonga.miuix.kmp.icon.symbol.Edit
import top.yukonga.miuix.kmp.icon.symbol.ExpandMore1
import top.yukonga.miuix.kmp.icon.symbol.EyeProtection
import top.yukonga.miuix.kmp.icon.symbol.Financial
import top.yukonga.miuix.kmp.icon.symbol.Folder
import top.yukonga.miuix.kmp.icon.symbol.HomeScreen
import top.yukonga.miuix.kmp.icon.symbol.Info
import top.yukonga.miuix.kmp.icon.symbol.Location
import top.yukonga.miuix.kmp.icon.symbol.NoContent
import top.yukonga.miuix.kmp.icon.symbol.Notifications
import top.yukonga.miuix.kmp.icon.symbol.Ok
import top.yukonga.miuix.kmp.icon.symbol.Privacy
import top.yukonga.miuix.kmp.icon.symbol.Recent
import top.yukonga.miuix.kmp.icon.symbol.Search
import top.yukonga.miuix.kmp.icon.symbol.SearchBoxClear
import top.yukonga.miuix.kmp.icon.symbol.Security1
import top.yukonga.miuix.kmp.icon.symbol.Settings
import top.yukonga.miuix.kmp.icon.symbol.SwapSmallWindows
import top.yukonga.miuix.kmp.icon.symbol.SystemPersonalization
import top.yukonga.miuix.kmp.icon.symbol.Theme
import top.yukonga.miuix.kmp.icon.symbol.TopNavigation
import top.yukonga.miuix.kmp.icon.symbol.Tune
import top.yukonga.miuix.kmp.icon.symbol.UploadCloud
import top.yukonga.miuix.kmp.symbol.SymbolWeights
import top.yukonga.miuix.kmp.symbol.toImageVector

/** Cached Miuix symbols used by application-owned controls that require ImageVector. */
object MiuixAppIcons {
    private fun vector(symbol: top.yukonga.miuix.kmp.symbol.VariableSymbol): ImageVector =
        symbol.toImageVector(weight = SymbolWeights.Regular)

    val Add by lazy { vector(MiuixIcons.Symbol.Add) }
    val Backup by lazy { vector(MiuixIcons.Symbol.Backup) }
    val Book by lazy { vector(MiuixIcons.Symbol.Book) }
    val Car by lazy { vector(MiuixIcons.Symbol.Car) }
    val ChevronBackward by lazy { vector(MiuixIcons.Symbol.ChevronBackward) }
    val ChevronForward by lazy { vector(MiuixIcons.Symbol.ChevronForward) }
    val Close1 by lazy { vector(MiuixIcons.Symbol.Close1) }
    val Computer by lazy { vector(MiuixIcons.Symbol.Computer) }
    val Delete by lazy { vector(MiuixIcons.Symbol.Delete) }
    val DisplayBrightness by lazy { vector(MiuixIcons.Symbol.DisplayBrightness) }
    val Download by lazy { vector(MiuixIcons.Symbol.Download) }
    val Edit by lazy { vector(MiuixIcons.Symbol.Edit) }
    val ExpandMore1 by lazy { vector(MiuixIcons.Symbol.ExpandMore1) }
    val EyeProtection by lazy { vector(MiuixIcons.Symbol.EyeProtection) }
    val Financial by lazy { vector(MiuixIcons.Symbol.Financial) }
    val Folder by lazy { vector(MiuixIcons.Symbol.Folder) }
    val HomeScreen by lazy { vector(MiuixIcons.Symbol.HomeScreen) }
    val Info by lazy { vector(MiuixIcons.Symbol.Info) }
    val Location by lazy { vector(MiuixIcons.Symbol.Location) }
    val NoContent by lazy { vector(MiuixIcons.Symbol.NoContent) }
    val Notifications by lazy { vector(MiuixIcons.Symbol.Notifications) }
    val Ok by lazy { vector(MiuixIcons.Symbol.Ok) }
    val Privacy by lazy { vector(MiuixIcons.Symbol.Privacy) }
    val Recent by lazy { vector(MiuixIcons.Symbol.Recent) }
    val Search by lazy { vector(MiuixIcons.Symbol.Search) }
    val SearchBoxClear by lazy { vector(MiuixIcons.Symbol.SearchBoxClear) }
    val Security1 by lazy { vector(MiuixIcons.Symbol.Security1) }
    val Settings by lazy { vector(MiuixIcons.Symbol.Settings) }
    val SwapSmallWindows by lazy { vector(MiuixIcons.Symbol.SwapSmallWindows) }
    val SystemPersonalization by lazy { vector(MiuixIcons.Symbol.SystemPersonalization) }
    val Theme by lazy { vector(MiuixIcons.Symbol.Theme) }
    val TopNavigation by lazy { vector(MiuixIcons.Symbol.TopNavigation) }
    val Tune by lazy { vector(MiuixIcons.Symbol.Tune) }
    val UploadCloud by lazy { vector(MiuixIcons.Symbol.UploadCloud) }
}
