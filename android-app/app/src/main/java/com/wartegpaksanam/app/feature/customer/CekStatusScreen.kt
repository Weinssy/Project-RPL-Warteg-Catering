package com.wartegpaksanam.app.feature.customer

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wartegpaksanam.app.core.datastore.SavedCustomerOrderRef
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.EmptyStateView
import com.wartegpaksanam.app.core.designsystem.LeaderLine
import com.wartegpaksanam.app.core.designsystem.LoadingView
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegSecondaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.data.model.OrderWithDetailsDto
import com.wartegpaksanam.app.navigation.WartegRoutes

@Composable
fun CekStatusScreen(
    viewModel: CekStatusViewModel,
    onNavigateRoute: (String) -> Unit,
    onOpenPembayaran: (kode: String, token: String) -> Unit,
    onOpenInvoice: (kode: String, token: String) -> Unit,
    onAdminTrigger: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = WartegColors.CreamBackground,
        topBar = {
            CustomerTopAppBar(
                subtitle = "Lacak Status Pesanan Katering",
                onAdminTrigger = onAdminTrigger
            )
        },
        bottomBar = {
            CustomerBottomBar(
                currentRoute = WartegRoutes.CUSTOMER_CEK_STATUS,
                onNavigateRoute = onNavigateRoute
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.savedHistory.orders.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Akses Cepat Pesanan Tersimpan",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(state.savedHistory.orders, key = { it.kode }) { saved ->
                                SavedOrderQuickCard(
                                    saved = saved,
                                    onOpenPayment = { onOpenPembayaran(saved.kode, saved.tokenNota) },
                                    onOpenInvoice = { onOpenInvoice(saved.kode, saved.tokenNota) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Cari Pesanan dengan Nomor WhatsApp",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )

                        OutlinedTextField(
                            value = state.noWaInput,
                            onValueChange = viewModel::onNoWaChange,
                            label = { Text("Nomor WhatsApp") },
                            placeholder = { Text("Contoh: 081234567890") },
                            isError = !state.validationError.isNullOrBlank(),
                            supportingText = state.validationError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = WartegColors.CreamBackground,
                                unfocusedContainerColor = WartegColors.CreamBackground,
                                focusedBorderColor = WartegColors.TerracottaAccent,
                                unfocusedBorderColor = WartegColors.RuleBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = state.kodeInput,
                            onValueChange = viewModel::onKodeChange,
                            label = { Text("Kode Pesanan (Opsional)") },
                            placeholder = { Text("Contoh: WPS-20261210-001") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Characters,
                                imeAction = ImeAction.Search
                            ),
                            keyboardActions = KeyboardActions(
                                onSearch = { viewModel.searchOrders() }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = WartegColors.CreamBackground,
                                unfocusedContainerColor = WartegColors.CreamBackground,
                                focusedBorderColor = WartegColors.TerracottaAccent,
                                unfocusedBorderColor = WartegColors.RuleBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        WartegPrimaryButton(
                            text = "Cek Status Pesanan",
                            onClick = { viewModel.searchOrders() },
                            loading = state.isLoading,
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (state.isLoading) {
                item {
                    LoadingView(message = "Mencari riwayat pesanan...")
                }
            } else if (!state.errorMessage.isNullOrBlank()) {
                item {
                    NoticeBanner(
                        tone = WartegTone.BAD,
                        title = "Gagal Mencari Pesanan",
                        message = state.errorMessage!!
                    )
                }
            } else if (state.hasSearched && state.orders.isEmpty()) {
                item {
                    EmptyStateView(
                        message = "Belum ditemukan pesanan katering untuk nomor WhatsApp dan kode tersebut."
                    )
                }
            } else {
                items(state.orders, key = { it.id }) { order ->
                    val resolvedToken = order.tokenNota?.takeIf { it.isNotBlank() }
                        ?: state.savedHistory.orders
                            .firstOrNull { it.kode.equals(order.kode, ignoreCase = true) }
                            ?.tokenNota
                            .orEmpty()

                    OrderStatusResultCard(
                        order = order,
                        hasToken = resolvedToken.isNotBlank(),
                        onOpenPayment = { onOpenPembayaran(order.kode, resolvedToken) },
                        onOpenInvoice = { onOpenInvoice(order.kode, resolvedToken) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedOrderQuickCard(
    saved: SavedCustomerOrderRef,
    onOpenPayment: () -> Unit,
    onOpenInvoice: () -> Unit
) {
    WartegCard(
        onClick = onOpenPayment,
        contentPadding = PaddingValues(12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = saved.kode,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                color = WartegColors.TerracottaAccent
            )
            Text(
                text = "WA: ${saved.noWa}",
                style = MaterialTheme.typography.bodySmall,
                color = WartegColors.InkSoft
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WartegSecondaryButton(
                    text = "Bayar",
                    onClick = onOpenPayment
                )
                WartegSecondaryButton(
                    text = "Nota",
                    onClick = onOpenInvoice
                )
            }
        }
    }
}

@Composable
private fun OrderStatusResultCard(
    order: OrderWithDetailsDto,
    hasToken: Boolean,
    onOpenPayment: () -> Unit,
    onOpenInvoice: () -> Unit
) {
    val paymentMeta = Formatters.getPaymentStatusMeta(order.statusBayar)
    val kitchenMeta = Formatters.getKitchenStatusMeta(order.status)

    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = order.kode,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                    color = WartegColors.EspressoInk
                )
                StatusBadge(label = paymentMeta.label, tone = paymentMeta.tone)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Status Dapur",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )
                StatusBadge(label = kitchenMeta.label, tone = kitchenMeta.tone)
            }

            if (order.statusBayar == "ditolak" && !order.alasanTolak.isNullOrBlank()) {
                NoticeBanner(
                    tone = WartegTone.BAD,
                    title = "Alasan Penolakan",
                    message = order.alasanTolak
                )
            }

            DashedDivider()

            LeaderLine(label = "Pemesan", value = order.namaPelanggan)
            LeaderLine(
                label = "Jadwal Ambil",
                value = "${Formatters.formatTanggalSingkat(order.tanggalAmbil)}, ${Formatters.formatJamWib(order.jamAmbil)}"
            )
            LeaderLine(label = "Total Box Utama", value = "${order.totalBox} box")
            LeaderLine(
                label = "Total Tagihan",
                value = Formatters.formatRupiah(order.nominalBayar),
                bold = true
            )

            if (hasToken) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    WartegPrimaryButton(
                        text = "Pembayaran",
                        onClick = onOpenPayment,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Payments,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                    WartegSecondaryButton(
                        text = "Invoice",
                        onClick = onOpenInvoice,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ReceiptLong,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}
