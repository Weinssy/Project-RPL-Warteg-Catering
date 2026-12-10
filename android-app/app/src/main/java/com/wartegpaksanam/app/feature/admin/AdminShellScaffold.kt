package com.wartegpaksanam.app.feature.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ExitToApp
import androidx.compose.material.icons.automirrored.outlined.ListAlt
import androidx.compose.material.icons.outlined.AddBox
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.ManageAccounts
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.navigation.WartegRoutes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

private data class AdminNavItem(
    val route: String,
    val label: String,
    val icon: ImageVector,
    val ownerOnly: Boolean = false
)

private val ADMIN_PRIMARY_TABS = listOf(
    AdminNavItem(WartegRoutes.ADMIN_DASHBOARD, "Beranda", Icons.Outlined.Dashboard),
    AdminNavItem(WartegRoutes.ADMIN_POS, "Kasir POS", Icons.Outlined.PointOfSale),
    AdminNavItem(WartegRoutes.ADMIN_VERIFIKASI, "Verifikasi", Icons.Outlined.VerifiedUser),
    AdminNavItem(WartegRoutes.ADMIN_PEMESAN, "Pemesan", Icons.AutoMirrored.Outlined.ListAlt)
)

private val ADMIN_MORE_ROUTES = setOf(
    WartegRoutes.ADMIN_REKAP,
    WartegRoutes.ADMIN_MENU_HARIAN,
    WartegRoutes.ADMIN_TAMBAH_MENU,
    WartegRoutes.ADMIN_QRIS,
    WartegRoutes.ADMIN_AKUN,
    WartegRoutes.ADMIN_PROFIL
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminShellScaffold(
    title: String,
    currentRoute: String,
    currentAdmin: AdminUserDto?,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String = "Panel Admin & Kasir POS",
    isLoggingOut: Boolean = false,
    snackbarHostState: SnackbarHostState = remember { SnackbarHostState() },
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    var showMoreSheet by remember { mutableStateOf(false) }
    val isOwner = currentAdmin?.role?.equals("owner", ignoreCase = true) == true

    val sheetMenuItems = remember(isOwner) {
        buildList {
            add(AdminNavItem(WartegRoutes.ADMIN_REKAP, "Rekap & Kalender", Icons.Outlined.CalendarMonth))
            add(AdminNavItem(WartegRoutes.ADMIN_MENU_HARIAN, "Menu Harian", Icons.Outlined.RestaurantMenu))
            add(AdminNavItem(WartegRoutes.ADMIN_TAMBAH_MENU, "Tambah Menu", Icons.Outlined.AddBox))
            add(AdminNavItem(WartegRoutes.ADMIN_PROFIL, "Profil Saya", Icons.Outlined.Person))
            if (isOwner) {
                add(AdminNavItem(WartegRoutes.ADMIN_QRIS, "Pengaturan QRIS", Icons.Outlined.QrCode2, ownerOnly = true))
                add(AdminNavItem(WartegRoutes.ADMIN_AKUN, "Kelola Akun", Icons.Outlined.ManageAccounts, ownerOnly = true))
            }
        }
    }

    Scaffold(
        modifier = modifier,
        containerColor = WartegColors.CreamBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            AdminTopAppBar(
                title = title,
                subtitle = subtitle,
                currentAdmin = currentAdmin,
                trailingAction = trailingAction
            )
        },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = WartegColors.RuleBorder, thickness = 1.dp)
                NavigationBar(
                    containerColor = WartegColors.PaperCard,
                    contentColor = WartegColors.EspressoInk,
                    tonalElevation = 0.dp
                ) {
                    ADMIN_PRIMARY_TABS.forEach { item ->
                        val selected = currentRoute == item.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                if (!selected) {
                                    onNavigateRoute(item.route)
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label
                                )
                            },
                            label = {
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = WartegColors.TerracottaAccent,
                                selectedTextColor = WartegColors.TerracottaAccent,
                                indicatorColor = WartegColors.SandSurface,
                                unselectedIconColor = WartegColors.InkSoft,
                                unselectedTextColor = WartegColors.InkSoft
                            )
                        )
                    }

                    val moreSelected = currentRoute in ADMIN_MORE_ROUTES || showMoreSheet
                    NavigationBarItem(
                        selected = moreSelected,
                        onClick = { showMoreSheet = true },
                        icon = {
                            Icon(
                                imageVector = Icons.Outlined.MoreHoriz,
                                contentDescription = "Lainnya"
                            )
                        },
                        label = {
                            Text(
                                text = "Lainnya",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (moreSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = WartegColors.TerracottaAccent,
                            selectedTextColor = WartegColors.TerracottaAccent,
                            indicatorColor = WartegColors.SandSurface,
                            unselectedIconColor = WartegColors.InkSoft,
                            unselectedTextColor = WartegColors.InkSoft
                        )
                    )
                }
            }
        },
        content = content
    )

    if (showMoreSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMoreSheet = false },
            sheetState = sheetState,
            containerColor = WartegColors.PaperCard,
            contentColor = WartegColors.EspressoInk
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(WartegDimens.CardRadius),
                    color = WartegColors.CreamBackground,
                    border = BorderStroke(1.dp, WartegColors.RuleBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentAdmin?.nama?.ifBlank { currentAdmin.username } ?: "Staf Warteg",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = WartegColors.EspressoInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = currentAdmin?.let { "@${it.username}" } ?: "Sesi Admin Aktif",
                                style = MaterialTheme.typography.bodySmall,
                                color = WartegColors.InkSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(
                            label = if (isOwner) "Owner" else "Admin",
                            tone = if (isOwner) WartegTone.OK else WartegTone.NEUTRAL
                        )
                    }
                }

                Text(
                    text = "Menu Operasional & Pengaturan",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.InkSoft,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
                )

                sheetMenuItems.forEach { item ->
                    val active = currentRoute == item.route
                    AdminSheetActionRow(
                        label = item.label,
                        icon = item.icon,
                        selected = active,
                        badgeText = if (item.ownerOnly) "Owner" else null,
                        onClick = {
                            showMoreSheet = false
                            if (!active) {
                                onNavigateRoute(item.route)
                            }
                        }
                    )
                }

                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 4.dp),
                    color = WartegColors.RuleBorder
                )

                AdminSheetActionRow(
                    label = "Kembali ke Mode Pelanggan",
                    icon = Icons.Outlined.Storefront,
                    selected = false,
                    onClick = {
                        showMoreSheet = false
                        onBackToCustomer()
                    }
                )

                AdminSheetActionRow(
                    label = if (isLoggingOut) "Sedang Keluar..." else "Keluar dari Panel Admin",
                    icon = Icons.AutoMirrored.Outlined.ExitToApp,
                    selected = false,
                    isDanger = true,
                    enabled = !isLoggingOut,
                    onClick = {
                        showMoreSheet = false
                        onLogout()
                    }
                )
            }
        }
    }
}

@Composable
private fun AdminTopAppBar(
    title: String,
    subtitle: String,
    currentAdmin: AdminUserDto?,
    trailingAction: (@Composable () -> Unit)?
) {
    Surface(
        color = WartegColors.PaperCard,
        contentColor = WartegColors.EspressoInk
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .background(
                            color = WartegColors.EspressoInk,
                            shape = RoundedCornerShape(WartegDimens.ControlRadius)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "WP",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                        color = WartegColors.CreamBackground
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append(subtitle)
                            if (currentAdmin != null) {
                                append(" • ")
                                append(currentAdmin.nama.ifBlank { currentAdmin.username })
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = WartegColors.InkSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (trailingAction != null) {
                    Spacer(modifier = Modifier.width(8.dp))
                    trailingAction()
                }
            }
            HorizontalDivider(color = WartegColors.RuleBorder, thickness = 1.dp)
        }
    }
}

@Composable
private fun AdminSheetActionRow(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    badgeText: String? = null,
    isDanger: Boolean = false,
    enabled: Boolean = true
) {
    val bgColor = when {
        isDanger -> WartegColors.BadRedBg
        selected -> WartegColors.SandSurface
        else -> WartegColors.PaperCard
    }
    val fgColor = when {
        isDanger -> WartegColors.BadRed
        selected -> WartegColors.TerracottaAccent
        else -> WartegColors.EspressoInk
    }
    val borderColor = when {
        isDanger -> WartegColors.BadRed.copy(alpha = 0.25f)
        selected -> WartegColors.TerracottaAccent.copy(alpha = 0.4f)
        else -> WartegColors.RuleBorder
    }

    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = WartegDimens.MinTouchTarget),
        shape = RoundedCornerShape(WartegDimens.ControlRadius),
        color = bgColor,
        contentColor = fgColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (selected || isDanger) FontWeight.Bold else FontWeight.Medium
                ),
                color = fgColor,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!badgeText.isNullOrBlank()) {
                StatusBadge(label = badgeText, tone = WartegTone.OK)
            }
        }
    }
}

@Composable
internal fun wartegOutlinedFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = WartegColors.TerracottaAccent,
    unfocusedBorderColor = WartegColors.EdgeMuted,
    errorBorderColor = WartegColors.BadRed,
    focusedLabelColor = WartegColors.TerracottaAccent,
    unfocusedLabelColor = WartegColors.InkSoft,
    cursorColor = WartegColors.TerracottaAccent,
    focusedContainerColor = WartegColors.PaperCard,
    unfocusedContainerColor = WartegColors.PaperCard
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AdminDatePickerDialog(
    initialIsoDate: String,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val parsedInitial = remember(initialIsoDate) {
        runCatching { LocalDate.parse(initialIsoDate.take(10)) }
            .getOrElse { LocalDate.now() }
    }
    val initialMillis = remember(parsedInitial) {
        parsedInitial.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = pickerState.selectedDateMillis
                    if (millis != null) {
                        val chosen = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onDateSelected(chosen.toString())
                    }
                    onDismiss()
                },
                modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
            ) {
                Text(
                    text = "Pilih",
                    color = WartegColors.TerracottaAccent,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
            ) {
                Text("Batal", color = WartegColors.InkSoft)
            }
        }
    ) {
        DatePicker(state = pickerState)
    }
}
