package com.wartegpaksanam.app.feature.customer

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.LocalOffer
import androidx.compose.material.icons.outlined.RestaurantMenu
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.wartegpaksanam.app.core.designsystem.EmptyStateView
import com.wartegpaksanam.app.core.designsystem.LoadingView
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.util.BusinessRules
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.core.util.WartegConstants
import com.wartegpaksanam.app.data.model.CatalogMenuItemDto
import com.wartegpaksanam.app.data.model.DailyQuotaDto
import com.wartegpaksanam.app.navigation.WartegRoutes
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private data class CategoryOption(
    val key: String,
    val label: String
)

private val CATALOG_CATEGORIES = listOf(
    CategoryOption("semua", "Semua"),
    CategoryOption("paket", "Paket Box"),
    CategoryOption("nasi", "Nasi"),
    CategoryOption("lauk", "Lauk Utama"),
    CategoryOption("sayur", "Sayur & Minum")
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun CustomerTopAppBar(
    subtitle: String,
    onAdminTrigger: () -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val haptic = LocalHapticFeedback.current
    Surface(
        color = WartegColors.PaperCard,
        contentColor = WartegColors.EspressoInk
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 60.dp)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onNavigateBack != null) {
                    IconButton(
                        onClick = onNavigateBack,
                        modifier = Modifier.size(WartegDimens.MinTouchTarget)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Kembali",
                            tint = WartegColors.EspressoInk
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(WartegDimens.ControlRadius))
                        .combinedClickable(
                            onClick = {},
                            onLongClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                onAdminTrigger()
                            }
                        )
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(
                                color = WartegColors.TerracottaAccent,
                                shape = RoundedCornerShape(WartegDimens.ControlRadius)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "WP",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.ExtraBold),
                            color = Color.White
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "WARTEG PAK SANAM",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.5.sp
                            ),
                            color = WartegColors.EspressoInk,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = WartegColors.InkSoft,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (trailingAction != null) {
                    trailingAction()
                }
            }
            HorizontalDivider(color = WartegColors.RuleBorder, thickness = 1.dp)
        }
    }
}

@Composable
internal fun CustomerBottomBar(
    currentRoute: String,
    onNavigateRoute: (String) -> Unit
) {
    Column {
        HorizontalDivider(color = WartegColors.RuleBorder, thickness = 1.dp)
        NavigationBar(
            containerColor = WartegColors.PaperCard,
            contentColor = WartegColors.EspressoInk,
            tonalElevation = 0.dp
        ) {
            val items = listOf(
                Triple(WartegRoutes.CUSTOMER_KATALOG, "Menu", Icons.Outlined.RestaurantMenu),
                Triple(WartegRoutes.CUSTOMER_CEK_STATUS, "Cek Status", Icons.AutoMirrored.Outlined.ReceiptLong),
                Triple(WartegRoutes.CUSTOMER_PANDUAN, "Panduan", Icons.AutoMirrored.Outlined.HelpOutline)
            )
            items.forEach { (route, label, icon) ->
                val selected = currentRoute == route
                NavigationBarItem(
                    selected = selected,
                    onClick = { if (!selected) onNavigateRoute(route) },
                    icon = { Icon(imageVector = icon, contentDescription = label) },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            maxLines = 1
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
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PickupDatePickerDialog(
    selectedIsoDate: String,
    onDateSelected: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val minDate = remember { BusinessRules.minPickupDate() }
    val maxDate = remember { BusinessRules.maxPickupDate() }
    val initialDate = remember(selectedIsoDate) {
        runCatching { LocalDate.parse(selectedIsoDate) }
            .getOrElse { minDate }
            .coerceIn(minDate, maxDate)
    }
    val initialMillis = remember(initialDate) {
        initialDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }

    val selectableDates = remember(minDate, maxDate) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                val date = Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate()
                return !date.isBefore(minDate) && !date.isAfter(maxDate)
            }

            override fun isSelectableYear(year: Int): Boolean {
                return year in minDate.year..maxDate.year
            }
        }
    }

    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis,
        yearRange = minDate.year..maxDate.year,
        selectableDates = selectableDates
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    val millis = datePickerState.selectedDateMillis
                    if (millis != null) {
                        val chosen = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                        onDateSelected(chosen.toString())
                    }
                    onDismiss()
                }
            ) {
                Text("Pilih", color = WartegColors.TerracottaAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = WartegColors.InkSoft)
            }
        }
    ) {
        DatePicker(state = datePickerState)
    }
}

@Composable
internal fun QuantityInputDialog(
    menuNama: String,
    unitLabel: String,
    currentQty: Int,
    isBox: Boolean,
    onConfirm: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var textValue by remember(currentQty) {
        mutableStateOf(if (currentQty > 0) currentQty.toString() else "")
    }
    val presets = if (isBox) listOf(10, 25, 50, 80) else listOf(5, 10, 20, 30)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WartegColors.PaperCard,
        title = {
            Text(
                text = "Atur Jumlah $menuNama",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = WartegColors.EspressoInk
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = textValue,
                    onValueChange = { raw ->
                        textValue = raw.filter { it.isDigit() }.take(4)
                    },
                    label = { Text("Jumlah ($unitLabel)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            onConfirm(textValue.toIntOrNull() ?: 0)
                            onDismiss()
                        }
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        Surface(
                            onClick = { textValue = preset.toString() },
                            shape = RoundedCornerShape(WartegDimens.ControlRadius),
                            color = WartegColors.SandSurface,
                            border = BorderStroke(1.dp, WartegColors.RuleBorder),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(
                                    minWidth = WartegDimens.MinTouchTarget,
                                    minHeight = WartegDimens.MinTouchTarget
                                )
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "$preset",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WartegColors.EspressoInk,
                                    textAlign = TextAlign.Center,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
                Text(
                    text = if (isBox) {
                        "Pesanan box dihitung ke kuota harian 120 box. Minimal total 10 box per transaksi."
                    } else {
                        "Tambahan porsi lauk/sayur tidak mengurangi kuota 120 box."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(textValue.toIntOrNull() ?: 0)
                    onDismiss()
                }
            ) {
                Text("Simpan", color = WartegColors.TerracottaAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal", color = WartegColors.InkSoft)
            }
        }
    )
}

@Composable
fun KatalogScreen(
    viewModel: KatalogViewModel,
    onNavigateToCheckout: () -> Unit,
    onNavigateRoute: (String) -> Unit,
    onAdminTrigger: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showDatePicker by remember { mutableStateOf(false) }
    var editingMenu by remember { mutableStateOf<CatalogMenuItemDto?>(null) }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    Scaffold(
        containerColor = WartegColors.CreamBackground,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            CustomerTopAppBar(
                subtitle = "Katering Nasi Box • Cilandak Barat",
                onAdminTrigger = onAdminTrigger
            )
        },
        bottomBar = {
            Column(modifier = Modifier.navigationBarsPadding()) {
                if (state.pricing.totalItems > 0) {
                    StickyCheckoutBar(
                        totalBox = state.pricing.totalBox,
                        totalPorsi = state.pricing.totalPorsi,
                        nominalBayar = state.pricing.nominalBayar,
                        diskon = state.pricing.diskon,
                        onCheckoutClick = onNavigateToCheckout
                    )
                }
                CustomerBottomBar(
                    currentRoute = WartegRoutes.CUSTOMER_KATALOG,
                    onNavigateRoute = onNavigateRoute
                )
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                PickupDateCard(
                    selectedIsoDate = state.tanggalAmbil,
                    availableDates = state.availableDates,
                    onSelectDate = viewModel::selectDate,
                    onOpenCalendar = { showDatePicker = true }
                )
            }

            item {
                DailyQuotaBanner(
                    quota = state.quota,
                    selectedBoxInCart = state.pricing.totalBox
                )
            }

            item {
                DiscountPromoBanner(
                    totalBox = state.pricing.totalBox,
                    boxNeeded = state.pricing.boxNeededForDiscount,
                    diskon = state.pricing.diskon
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = state.searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        placeholder = { Text("Cari paket nasi box, lauk, atau sayur...") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = WartegColors.InkSoft
                            )
                        },
                        trailingIcon = {
                            if (state.searchQuery.isNotEmpty()) {
                                IconButton(onClick = { viewModel.updateSearchQuery("") }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Hapus pencarian",
                                        tint = WartegColors.InkSoft
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(WartegDimens.ControlRadius),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = WartegColors.PaperCard,
                            unfocusedContainerColor = WartegColors.PaperCard,
                            focusedBorderColor = WartegColors.TerracottaAccent,
                            unfocusedBorderColor = WartegColors.RuleBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(CATALOG_CATEGORIES, key = { it.key }) { cat ->
                            val selected = state.selectedCategory == cat.key
                            FilterChip(
                                selected = selected,
                                onClick = { viewModel.selectCategory(cat.key) },
                                label = {
                                    Text(
                                        text = cat.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                },
                                shape = RoundedCornerShape(WartegDimens.ControlRadius),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = WartegColors.TerracottaAccent,
                                    selectedLabelColor = Color.White,
                                    containerColor = WartegColors.PaperCard,
                                    labelColor = WartegColors.EspressoInk
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = WartegColors.RuleBorder,
                                    selectedBorderColor = WartegColors.TerracottaAccent
                                ),
                                modifier = Modifier.defaultMinSize(
                                    minWidth = WartegDimens.MinTouchTarget,
                                    minHeight = WartegDimens.MinTouchTarget
                                )
                            )
                        }
                    }
                }
            }

            if (state.isLoading && state.menus.isEmpty()) {
                item {
                    LoadingView(message = "Memuat menu & kuota dapur...")
                }
            } else if (!state.errorMessage.isNullOrBlank() && state.menus.isEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        NoticeBanner(
                            tone = WartegTone.BAD,
                            title = "Gagal Memuat Katalog",
                            message = state.errorMessage!!
                        )
                        WartegPrimaryButton(
                            text = "Coba Muat Ulang",
                            onClick = { viewModel.loadCatalog(state.tanggalAmbil) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            } else if (state.filteredMenus.isEmpty()) {
                item {
                    EmptyStateView(
                        message = "Tidak ada menu yang cocok dengan filter atau pencarian pada tanggal ini.",
                        actionLabel = if (state.selectedCategory != "semua" || state.searchQuery.isNotBlank()) {
                            "Tampilkan Semua Menu"
                        } else null,
                        onAction = {
                            viewModel.selectCategory("semua")
                            viewModel.updateSearchQuery("")
                        }
                    )
                }
            } else {
                if (!state.errorMessage.isNullOrBlank()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            NoticeBanner(
                                tone = WartegTone.BAD,
                                title = "Gagal Memuat Kuota Tanggal Ini",
                                message = state.errorMessage!!
                            )
                            WartegPrimaryButton(
                                text = "Muat Ulang Kuota & Menu",
                                onClick = { viewModel.loadCatalog(state.tanggalAmbil) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                items(state.filteredMenus, key = { it.id }) { menu ->
                    val qty = state.quantities[menu.id] ?: 0
                    val isBox = CustomerCartEngine.isBoxMenu(menu)
                    val otherBoxes = if (isBox) {
                        maxOf(0, state.pricing.totalBox - qty)
                    } else 0
                    val maxAllowed = if (!menu.aktif || !menu.tersediaHariIni || menu.sisaStokHariIni <= 0) {
                        0
                    } else if (isBox) {
                        minOf(menu.sisaStokHariIni, maxOf(0, state.sisaKuota - otherBoxes))
                    } else {
                        menu.sisaStokHariIni
                    }

                    CatalogMenuCard(
                        menu = menu,
                        qty = qty,
                        isBox = isBox,
                        maxAllowed = maxAllowed,
                        onDecrement = { viewModel.decrementMenu(menu) },
                        onIncrement = { viewModel.incrementMenu(menu) },
                        onOpenQtyInput = { editingMenu = menu }
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        PickupDatePickerDialog(
            selectedIsoDate = state.tanggalAmbil,
            onDateSelected = viewModel::selectDate,
            onDismiss = { showDatePicker = false }
        )
    }

    editingMenu?.let { menu ->
        val isBox = CustomerCartEngine.isBoxMenu(menu)
        QuantityInputDialog(
            menuNama = menu.nama,
            unitLabel = if (isBox) "box" else "porsi",
            currentQty = state.quantities[menu.id] ?: 0,
            isBox = isBox,
            onConfirm = { newQty -> viewModel.setMenuQuantity(menu, newQty) },
            onDismiss = { editingMenu = null }
        )
    }
}

@Composable
private fun PickupDateCard(
    selectedIsoDate: String,
    availableDates: List<LocalDate>,
    onSelectDate: (String) -> Unit,
    onOpenCalendar: () -> Unit
) {
    val chipFormatter = remember { DateTimeFormatter.ofPattern("EEE, d MMM", Locale.forLanguageTag("id-ID")) }
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Tanggal Pengambilan (H+1 s.d. H+30)",
                        style = MaterialTheme.typography.labelMedium,
                        color = WartegColors.InkSoft
                    )
                    Text(
                        text = Formatters.formatTanggalIndo(selectedIsoDate),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk
                    )
                }
                Surface(
                    onClick = onOpenCalendar,
                    shape = RoundedCornerShape(WartegDimens.ControlRadius),
                    color = WartegColors.SandSurface,
                    border = BorderStroke(1.dp, WartegColors.RuleBorder),
                    modifier = Modifier.defaultMinSize(
                        minWidth = WartegDimens.MinTouchTarget,
                        minHeight = WartegDimens.MinTouchTarget
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CalendarMonth,
                            contentDescription = "Pilih tanggal kalender",
                            tint = WartegColors.EspressoInk,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Kalender",
                            style = MaterialTheme.typography.labelLarge,
                            color = WartegColors.EspressoInk
                        )
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableDates, key = { it.toString() }) { date ->
                    val iso = date.toString()
                    val selected = iso == selectedIsoDate
                    Surface(
                        onClick = { onSelectDate(iso) },
                        shape = RoundedCornerShape(WartegDimens.ControlRadius),
                        color = if (selected) WartegColors.TerracottaAccent else WartegColors.CreamBackground,
                        border = BorderStroke(
                            1.dp,
                            if (selected) WartegColors.TerracottaAccent else WartegColors.RuleBorder
                        ),
                        modifier = Modifier.defaultMinSize(
                            minWidth = WartegDimens.MinTouchTarget,
                            minHeight = WartegDimens.MinTouchTarget
                        )
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = date.format(chipFormatter),
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (selected) Color.White else WartegColors.EspressoInk,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyQuotaBanner(
    quota: DailyQuotaDto?,
    selectedBoxInCart: Int
) {
    val kapasitas = quota?.kapasitas ?: WartegConstants.KAPASITAS_HARIAN
    val terpakai = quota?.terpakai ?: 0
    val sisa = quota?.sisa ?: 0
    val usedFraction = if (quota == null) {
        0f
    } else {
        (terpakai.toFloat() / kapasitas.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    }
    val tone = when {
        quota == null -> WartegTone.NEUTRAL
        sisa <= 0 -> WartegTone.BAD
        sisa < WartegConstants.MINIMAL_BOX -> WartegTone.WARN
        else -> WartegTone.OK
    }
    val progressColor = when (tone) {
        WartegTone.BAD -> WartegColors.BadRed
        WartegTone.WARN -> WartegColors.WarnAmber
        WartegTone.NEUTRAL -> WartegColors.EdgeMuted
        else -> WartegColors.OkGreen
    }

    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kuota Dapur Harian",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
                StatusBadge(
                    label = if (quota == null) "Kuota belum termuat" else "Sisa $sisa / $kapasitas box",
                    tone = tone
                )
            }
            LinearProgressIndicator(
                progress = { usedFraction },
                color = progressColor,
                trackColor = WartegColors.SandSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
            )
            Text(
                text = when {
                    quota == null ->
                        "Memuat atau menunggu konfirmasi kuota dapur untuk tanggal yang dipilih."
                    selectedBoxInCart > 0 ->
                        "Terpesan hari ini: $terpakai box • Di keranjang Anda: $selectedBoxInCart box (min. ${WartegConstants.MINIMAL_BOX} box)"
                    else ->
                        "Minimal pemesanan ${WartegConstants.MINIMAL_BOX} box utama per transaksi. Lauk & sayur tambahan tidak mengurangi kuota box."
                },
                style = MaterialTheme.typography.bodySmall,
                color = WartegColors.InkSoft
            )
        }
    }
}

@Composable
private fun DiscountPromoBanner(
    totalBox: Int,
    boxNeeded: Int,
    diskon: Int
) {
    val eligible = totalBox >= WartegConstants.MIN_BOX_DISKON
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(WartegDimens.ControlRadius),
        color = if (eligible) WartegColors.OkGreenBg else WartegColors.WarnAmberBg,
        border = BorderStroke(
            1.dp,
            if (eligible) WartegColors.OkGreen.copy(alpha = 0.25f) else WartegColors.WarnAmber.copy(alpha = 0.2f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.LocalOffer,
                contentDescription = null,
                tint = if (eligible) WartegColors.OkGreen else WartegColors.WarnAmber,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = if (eligible) {
                    "Diskon ${WartegConstants.PERSEN_DISKON}% aktif! Hemat ${Formatters.formatRupiah(diskon)} untuk pesanan >= ${WartegConstants.MIN_BOX_DISKON} box."
                } else if (totalBox > 0) {
                    "Tambah $boxNeeded box lagi untuk otomatis mendapat diskon ${WartegConstants.PERSEN_DISKON}% (>= ${WartegConstants.MIN_BOX_DISKON} box)."
                } else {
                    "Pesan mulai ${WartegConstants.MIN_BOX_DISKON} box utama dan dapatkan diskon ${WartegConstants.PERSEN_DISKON}% otomatis dari total tagihan."
                },
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (eligible) WartegColors.OkGreen else WartegColors.WarnAmber
            )
        }
    }
}

@Composable
private fun CatalogMenuCard(
    menu: CatalogMenuItemDto,
    qty: Int,
    isBox: Boolean,
    maxAllowed: Int,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onOpenQtyInput: () -> Unit
) {
    val unitLabel = if (isBox) "box" else "porsi"
    val isOutOfStock = !menu.aktif || !menu.tersediaHariIni || menu.sisaStokHariIni <= 0

    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(WartegDimens.ControlRadius))
                    .background(WartegColors.SandSurface),
                contentAlignment = Alignment.Center
            ) {
                if (menu.fotoUrl.isNotBlank()) {
                    AsyncImage(
                        model = menu.fotoUrl,
                        contentDescription = menu.nama,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.RestaurantMenu,
                        contentDescription = null,
                        tint = WartegColors.EdgeMuted,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StatusBadge(
                        label = menu.kategori.uppercase(Locale.ROOT),
                        tone = if (isBox) WartegTone.NEUTRAL else WartegTone.WARN
                    )
                    Text(
                        text = if (isOutOfStock) "Habis" else "Stok ${menu.sisaStokHariIni} $unitLabel",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = if (isOutOfStock) WartegColors.BadRed else WartegColors.InkSoft
                    )
                }

                Text(
                    text = menu.nama,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (!menu.deskripsi.isNullOrBlank()) {
                    Text(
                        text = menu.deskripsi,
                        style = MaterialTheme.typography.bodySmall,
                        color = WartegColors.InkSoft,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = Formatters.formatRupiah(menu.harga),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = WartegColors.TerracottaAccent
                        )
                        Text(
                            text = "per $unitLabel",
                            style = MaterialTheme.typography.labelSmall,
                            color = WartegColors.InkSoft
                        )
                    }

                    CatalogQuantityControl(
                        qty = qty,
                        canDecrement = qty > 0,
                        canIncrement = !isOutOfStock && qty < maxAllowed,
                        enabledInput = !isOutOfStock && (maxAllowed > 0 || qty > 0),
                        onDecrement = onDecrement,
                        onIncrement = onIncrement,
                        onOpenInput = onOpenQtyInput
                    )
                }
            }
        }
    }
}

@Composable
private fun CatalogQuantityControl(
    qty: Int,
    canDecrement: Boolean,
    canIncrement: Boolean,
    enabledInput: Boolean,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onOpenInput: () -> Unit
) {
    val controlShape = RoundedCornerShape(WartegDimens.ControlRadius)
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Surface(
            onClick = onDecrement,
            enabled = canDecrement,
            modifier = Modifier.size(WartegDimens.MinTouchTarget),
            shape = controlShape,
            color = if (canDecrement) WartegColors.PaperCard else WartegColors.SandSurface,
            border = BorderStroke(
                1.dp,
                if (canDecrement) WartegColors.EdgeMuted else WartegColors.RuleBorder
            )
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Remove,
                    contentDescription = "Kurangi jumlah",
                    tint = if (canDecrement) WartegColors.EspressoInk else WartegColors.EdgeMuted
                )
            }
        }

        Surface(
            shape = controlShape,
            color = WartegColors.CreamBackground,
            border = BorderStroke(1.dp, WartegColors.RuleBorder),
            modifier = Modifier
                .defaultMinSize(
                    minWidth = WartegDimens.MinTouchTarget,
                    minHeight = WartegDimens.MinTouchTarget
                )
                .clip(controlShape)
                .clickable(enabled = enabledInput, onClick = onOpenInput)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            ) {
                Text(
                    text = qty.toString(),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = WartegColors.EspressoInk,
                    textAlign = TextAlign.Center
                )
            }
        }

        Surface(
            onClick = onIncrement,
            enabled = canIncrement,
            modifier = Modifier.size(WartegDimens.MinTouchTarget),
            shape = controlShape,
            color = if (canIncrement) WartegColors.TerracottaAccent else WartegColors.SandSurface,
            border = if (canIncrement) null else BorderStroke(1.dp, WartegColors.RuleBorder)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Tambah jumlah",
                    tint = if (canIncrement) Color.White else WartegColors.EdgeMuted
                )
            }
        }
    }
}

@Composable
private fun StickyCheckoutBar(
    totalBox: Int,
    totalPorsi: Int,
    nominalBayar: Int,
    diskon: Int,
    onCheckoutClick: () -> Unit
) {
    Surface(
        color = WartegColors.PaperCard,
        contentColor = WartegColors.EspressoInk
    ) {
        Column {
            HorizontalDivider(color = WartegColors.RuleBorder, thickness = 1.dp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val countSummary = buildString {
                        append("$totalBox box")
                        if (totalPorsi > 0) append(" + $totalPorsi porsi")
                    }
                    Text(
                        text = countSummary,
                        style = MaterialTheme.typography.labelMedium,
                        color = WartegColors.InkSoft
                    )
                    Text(
                        text = Formatters.formatRupiah(nominalBayar),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = WartegColors.EspressoInk
                    )
                    if (diskon > 0) {
                        Text(
                            text = "Hemat ${Formatters.formatRupiah(diskon)} (Diskon 5%)",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.OkGreen
                        )
                    } else if (totalBox < WartegConstants.MINIMAL_BOX) {
                        Text(
                            text = "Minimal ${WartegConstants.MINIMAL_BOX} box untuk checkout",
                            style = MaterialTheme.typography.labelSmall,
                            color = WartegColors.WarnAmber
                        )
                    }
                }

                WartegPrimaryButton(
                    text = "Checkout",
                    onClick = onCheckoutClick,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.ShoppingBag,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
    }
}
