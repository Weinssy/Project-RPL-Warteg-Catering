package com.wartegpaksanam.app.feature.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LockReset
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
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
import com.wartegpaksanam.app.core.designsystem.WartegSecondaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.navigation.WartegRoutes

@Composable
fun ProfilScreen(
    viewModel: ProfilViewModel,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var oldPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var newPasswordVisible by rememberSaveable { mutableStateOf(false) }
    var confirmPasswordVisible by rememberSaveable { mutableStateOf(false) }

    val mediaCallbacks = rememberImageUploadCallbacks(
        isBusy = state.isUploadingAvatar || state.isSavingProfile,
        onFileReady = viewModel::uploadAvatar,
        onError = viewModel::showFeedback
    )

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val effectiveAdmin = currentAdmin ?: state.currentAdmin
    val isOwner = isOwnerAdmin(effectiveAdmin)

    AdminShellScaffold(
        title = "Profil Saya",
        subtitle = "Biodata akun & ubah kata sandi",
        currentRoute = WartegRoutes.ADMIN_PROFIL,
        currentAdmin = effectiveAdmin,
        isLoggingOut = isLoggingOut,
        snackbarHostState = snackbarHostState,
        onNavigateRoute = onNavigateRoute,
        onBackToCustomer = onBackToCustomer,
        onLogout = onLogout,
        trailingAction = {
            IconButton(
                onClick = viewModel::refreshProfile,
                enabled = !state.isLoading,
                modifier = Modifier.size(WartegDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Refresh,
                    contentDescription = "Muat ulang profil",
                    tint = WartegColors.EspressoInk
                )
            }
        }
    ) { innerPadding ->
        if (state.isLoading && effectiveAdmin == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                LoadingView(message = "Memuat profil akun...")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    WartegCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(68.dp)
                                        .clip(CircleShape)
                                        .background(WartegColors.SandSurface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    val preview = state.fotoPreviewUrl
                                    if (!preview.isNullOrBlank()) {
                                        AsyncImage(
                                            model = preview,
                                            contentDescription = "Foto profil admin",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Person,
                                            contentDescription = null,
                                            tint = WartegColors.EspressoInk,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = state.nama.ifBlank { effectiveAdmin?.nama.orEmpty() },
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = WartegColors.EspressoInk,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "@${state.username.ifBlank { effectiveAdmin?.username.orEmpty() }}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WartegColors.InkSoft,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    StatusBadge(
                                        label = if (isOwner) "Owner" else "Admin / Kasir",
                                        tone = if (isOwner) WartegTone.OK else WartegTone.NEUTRAL
                                    )
                                }
                            }

                            ImageSourceButtonsRow(
                                isUploading = state.isUploadingAvatar,
                                isPreparing = mediaCallbacks.isPreparing,
                                onCaptureCamera = mediaCallbacks.launchCamera,
                                onPickGallery = mediaCallbacks.launchGallery
                            )

                            Text(
                                text = "Pilih foto dari kamera atau galeri, lalu tekan Simpan Profil untuk menerapkan perubahan.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WartegColors.InkSoft
                            )
                        }
                    }
                }

                item {
                    WartegCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Biodata Akun",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = WartegColors.EspressoInk
                            )

                            if (!state.profileErrorMessage.isNullOrBlank()) {
                                NoticeBanner(
                                    tone = WartegTone.BAD,
                                    message = state.profileErrorMessage.orEmpty()
                                )
                            }

                            OutlinedTextField(
                                value = state.nama,
                                onValueChange = viewModel::onNamaChange,
                                label = { Text("Nama Lengkap *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                colors = wartegOutlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = state.username,
                                onValueChange = viewModel::onUsernameChange,
                                label = { Text("Username *") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                colors = wartegOutlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = state.jabatan,
                                onValueChange = viewModel::onJabatanChange,
                                label = { Text("Jabatan (Opsional)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                colors = wartegOutlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = state.email,
                                onValueChange = viewModel::onEmailChange,
                                label = { Text("Email (Opsional)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Email,
                                    imeAction = ImeAction.Next
                                ),
                                colors = wartegOutlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = state.noHp,
                                onValueChange = viewModel::onNoHpChange,
                                label = { Text("Nomor HP / WhatsApp (Opsional)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Phone,
                                    imeAction = ImeAction.Done
                                ),
                                colors = wartegOutlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            WartegPrimaryButton(
                                text = "Simpan Profil",
                                onClick = viewModel::saveProfile,
                                enabled = !state.isUploadingAvatar && !mediaCallbacks.isPreparing,
                                loading = state.isSavingProfile,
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

                item {
                    WartegCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Ubah Password",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = WartegColors.EspressoInk
                            )

                            if (!state.passwordErrorMessage.isNullOrBlank()) {
                                NoticeBanner(
                                    tone = WartegTone.BAD,
                                    message = state.passwordErrorMessage.orEmpty()
                                )
                            }

                            PasswordField(
                                value = state.passwordLama,
                                onValueChange = viewModel::onPasswordLamaChange,
                                label = "Password Saat Ini *",
                                visible = oldPasswordVisible,
                                onToggleVisibility = { oldPasswordVisible = !oldPasswordVisible },
                                imeAction = ImeAction.Next
                            )

                            PasswordField(
                                value = state.passwordBaru,
                                onValueChange = viewModel::onPasswordBaruChange,
                                label = "Password Baru (min. 6 karakter) *",
                                visible = newPasswordVisible,
                                onToggleVisibility = { newPasswordVisible = !newPasswordVisible },
                                imeAction = ImeAction.Next
                            )

                            PasswordField(
                                value = state.konfirmasiPassword,
                                onValueChange = viewModel::onKonfirmasiPasswordChange,
                                label = "Konfirmasi Password Baru *",
                                visible = confirmPasswordVisible,
                                onToggleVisibility = { confirmPasswordVisible = !confirmPasswordVisible },
                                imeAction = ImeAction.Done
                            )

                            WartegSecondaryButton(
                                text = "Perbarui Password",
                                onClick = viewModel::changePassword,
                                loading = state.isChangingPassword,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.LockReset,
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

@Composable
private fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    imeAction: ImeAction
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(
                onClick = onToggleVisibility,
                modifier = Modifier.size(WartegDimens.MinTouchTarget)
            ) {
                Icon(
                    imageVector = if (visible) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                    contentDescription = "Tampilkan/sembunyikan password",
                    tint = WartegColors.InkSoft
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.Password,
            imeAction = imeAction
        ),
        colors = wartegOutlinedFieldColors(),
        modifier = Modifier.fillMaxWidth()
    )
}
