package com.wartegpaksanam.app.feature.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.wartegpaksanam.app.core.designsystem.LoadingView
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.navigation.WartegRoutes

@Composable
fun QrisSettingsScreen(
    viewModel: QrisSettingsViewModel,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val accessState = if (state.isSessionHydrated) {
        resolveOwnerAccessState(state.sessionAdmin, isSessionHydrated = true)
    } else {
        resolveOwnerAccessState(currentAdmin, isSessionHydrated = false)
    }

    val mediaCallbacks = rememberImageUploadCallbacks(
        isBusy = state.isUploadingQris || state.isSaving || accessState != OwnerAccessState.GRANTED,
        onFileReady = viewModel::uploadQrisImage,
        onError = viewModel::showFeedback
    )

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    AdminShellScaffold(
        title = "Pengaturan QRIS",
        subtitle = "Khusus Owner • Merchant & Gambar QRIS",
        currentRoute = WartegRoutes.ADMIN_QRIS,
        currentAdmin = currentAdmin ?: state.sessionAdmin,
        isLoggingOut = isLoggingOut,
        snackbarHostState = snackbarHostState,
        onNavigateRoute = onNavigateRoute,
        onBackToCustomer = onBackToCustomer,
        onLogout = onLogout,
        trailingAction = {
            if (accessState == OwnerAccessState.GRANTED) {
                IconButton(
                    onClick = viewModel::loadConfig,
                    enabled = !state.isLoading,
                    modifier = Modifier.size(WartegDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Muat ulang pengaturan QRIS",
                        tint = WartegColors.EspressoInk
                    )
                }
            }
        }
    ) { innerPadding ->
        OwnerAccessGate(
            accessState = accessState,
            onBackToDashboard = { onNavigateRoute(WartegRoutes.ADMIN_DASHBOARD) },
            modifier = Modifier.padding(innerPadding)
        ) {
            if (state.isLoading && !state.configLoaded) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingView(message = "Memuat pengaturan QRIS...")
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .imePadding(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!state.errorMessage.isNullOrBlank()) {
                        item {
                            NoticeBanner(
                                tone = WartegTone.BAD,
                                message = state.errorMessage.orEmpty()
                            )
                        }
                    }

                    item {
                        WartegCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                RowOrHeaderBadge(
                                    title = "Pratinjau QRIS Aktif",
                                    badge = "Owner Only"
                                )

                                Box(
                                    modifier = Modifier
                                        .widthIn(max = 260.dp)
                                        .fillMaxWidth()
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(WartegDimens.CardRadius))
                                        .background(WartegColors.CreamBackground),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (state.qrisPreviewUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = state.qrisPreviewUrl,
                                            contentDescription = "Gambar QRIS merchant",
                                            contentScale = ContentScale.Fit,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(8.dp)
                                        )
                                    } else {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.QrCode2,
                                                contentDescription = null,
                                                tint = WartegColors.EdgeMuted,
                                                modifier = Modifier.size(48.dp)
                                            )
                                            Text(
                                                text = "Gambar QRIS belum tersedia",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = WartegColors.InkSoft
                                            )
                                        }
                                    }
                                }

                                ImageSourceButtonsRow(
                                    isUploading = state.isUploadingQris,
                                    isPreparing = mediaCallbacks.isPreparing,
                                    onCaptureCamera = mediaCallbacks.launchCamera,
                                    onPickGallery = mediaCallbacks.launchGallery
                                )

                                Text(
                                    text = "Unggah foto QRIS dari kamera atau galeri, lalu tekan Simpan Pengaturan QRIS.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = WartegColors.InkSoft,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }

                    item {
                        WartegCard(modifier = Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text(
                                    text = "Detail Merchant & Batas Bayar",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = WartegColors.EspressoInk
                                )

                                OutlinedTextField(
                                    value = state.namaMerchant,
                                    onValueChange = viewModel::onNamaMerchantChange,
                                    label = { Text("Nama Merchant QRIS *") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    colors = wartegOutlinedFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = state.nmid,
                                    onValueChange = viewModel::onNmidChange,
                                    label = { Text("NMID *") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                    colors = wartegOutlinedFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = state.batasBayarJam,
                                    onValueChange = viewModel::onBatasBayarJamChange,
                                    label = { Text("Batas Waktu Pembayaran (1–72 Jam) *") },
                                    suffix = { Text("jam") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Number,
                                        imeAction = ImeAction.Next
                                    ),
                                    colors = wartegOutlinedFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                OutlinedTextField(
                                    value = state.instruksi,
                                    onValueChange = viewModel::onInstruksiChange,
                                    label = { Text("Instruksi Pembayaran Pelanggan *") },
                                    minLines = 3,
                                    maxLines = 6,
                                    colors = wartegOutlinedFieldColors(),
                                    modifier = Modifier.fillMaxWidth()
                                )

                                Spacer(modifier = Modifier.size(2.dp))

                                WartegPrimaryButton(
                                    text = "Simpan Pengaturan QRIS",
                                    onClick = viewModel::saveConfig,
                                    enabled = !state.isUploadingQris && !mediaCallbacks.isPreparing,
                                    loading = state.isSaving,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Save,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RowOrHeaderBadge(
    title: String,
    badge: String
) {
    androidx.compose.foundation.layout.Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = WartegColors.EspressoInk
        )
        StatusBadge(label = badge, tone = WartegTone.OK)
    }
}
