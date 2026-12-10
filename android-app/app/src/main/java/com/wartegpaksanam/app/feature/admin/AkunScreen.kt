package com.wartegpaksanam.app.feature.admin

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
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
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.EmptyStateView
import com.wartegpaksanam.app.core.designsystem.LoadingView
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDangerButton
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.core.util.Formatters
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.navigation.WartegRoutes

@Composable
fun AkunScreen(
    viewModel: AkunViewModel,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    val accessState = if (state.isSessionHydrated) {
        resolveOwnerAccessState(state.sessionAdmin, isSessionHydrated = true)
    } else {
        resolveOwnerAccessState(currentAdmin, isSessionHydrated = false)
    }

    LaunchedEffect(state.feedbackMessage) {
        val msg = state.feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val activeAdmin = state.sessionAdmin ?: currentAdmin

    AdminShellScaffold(
        title = "Kelola Akun Staf",
        subtitle = "Khusus Owner • Tambah & hapus admin/kasir",
        currentRoute = WartegRoutes.ADMIN_AKUN,
        currentAdmin = activeAdmin,
        isLoggingOut = isLoggingOut,
        snackbarHostState = snackbarHostState,
        onNavigateRoute = onNavigateRoute,
        onBackToCustomer = onBackToCustomer,
        onLogout = onLogout,
        trailingAction = {
            if (accessState == OwnerAccessState.GRANTED) {
                IconButton(
                    onClick = viewModel::loadAccounts,
                    enabled = !state.isLoading,
                    modifier = Modifier.size(WartegDimens.MinTouchTarget)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "Muat ulang daftar akun",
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
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    WartegCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Tambah Akun Baru",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = WartegColors.EspressoInk
                                )
                                StatusBadge(label = "Owner Only", tone = WartegTone.OK)
                            }

                            if (!state.formErrorMessage.isNullOrBlank()) {
                                NoticeBanner(
                                    tone = WartegTone.BAD,
                                    message = state.formErrorMessage.orEmpty()
                                )
                            }

                            OutlinedTextField(
                                value = state.newNama,
                                onValueChange = viewModel::onNewNamaChange,
                                label = { Text("Nama Lengkap *") },
                                placeholder = { Text("Minimal 2 karakter") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                colors = wartegOutlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = state.newUsername,
                                onValueChange = viewModel::onNewUsernameChange,
                                label = { Text("Username *") },
                                placeholder = { Text("Minimal 3 karakter") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                                colors = wartegOutlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            OutlinedTextField(
                                value = state.newPassword,
                                onValueChange = viewModel::onNewPasswordChange,
                                label = { Text("Password *") },
                                placeholder = { Text("Minimal 6 karakter") },
                                singleLine = true,
                                visualTransformation = if (passwordVisible) {
                                    VisualTransformation.None
                                } else {
                                    PasswordVisualTransformation()
                                },
                                trailingIcon = {
                                    IconButton(
                                        onClick = { passwordVisible = !passwordVisible },
                                        modifier = Modifier.size(WartegDimens.MinTouchTarget)
                                    ) {
                                        Icon(
                                            imageVector = if (passwordVisible) {
                                                Icons.Outlined.VisibilityOff
                                            } else {
                                                Icons.Outlined.Visibility
                                            },
                                            contentDescription = "Tampilkan/sembunyikan password",
                                            tint = WartegColors.InkSoft
                                        )
                                    }
                                },
                                keyboardOptions = KeyboardOptions(
                                    keyboardType = KeyboardType.Password,
                                    imeAction = ImeAction.Done
                                ),
                                colors = wartegOutlinedFieldColors(),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = "Peran Akun *",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = WartegColors.InkSoft
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("admin" to "Admin / Kasir", "owner" to "Owner").forEach { (roleKey, label) ->
                                        val selected = state.newRole.equals(roleKey, ignoreCase = true)
                                        FilterChip(
                                            selected = selected,
                                            onClick = { viewModel.onNewRoleChange(roleKey) },
                                            label = { Text(label) },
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
                                            modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
                                        )
                                    }
                                }
                            }

                            WartegPrimaryButton(
                                text = "Buat Akun Staf",
                                onClick = viewModel::createAccount,
                                loading = state.isCreating,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.PersonAdd,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                if (!state.errorMessage.isNullOrBlank()) {
                    item {
                        NoticeBanner(
                            tone = WartegTone.BAD,
                            message = state.errorMessage.orEmpty()
                        )
                    }
                }

                item {
                    Text(
                        text = "Daftar Akun Terdaftar (${state.accounts.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk
                    )
                }

                if (state.isLoading && state.accounts.isEmpty()) {
                    item {
                        LoadingView(message = "Memuat daftar akun...")
                    }
                } else if (state.accounts.isEmpty()) {
                    item {
                        EmptyStateView(
                            message = "Belum ada data akun staf.",
                            actionLabel = "Muat Ulang",
                            onAction = viewModel::loadAccounts
                        )
                    }
                } else {
                    items(state.accounts, key = { it.id }) { account ->
                        val isSelf = activeAdmin?.id == account.id
                        AccountListItemCard(
                            account = account,
                            isCurrentUser = isSelf,
                            onDeleteClick = { viewModel.requestDeleteAccount(account) }
                        )
                    }
                }
            }
        }
    }

    state.deletingAccount?.let { account ->
        AlertDialog(
            onDismissRequest = viewModel::dismissDeleteDialog,
            containerColor = WartegColors.PaperCard,
            title = {
                Text(
                    text = "Hapus Akun Staf?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = WartegColors.EspressoInk
                )
            },
            text = {
                Text(
                    text = "Akun \"${account.nama}\" (@${account.username}) akan dihapus permanen dan tidak bisa masuk lagi.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = WartegColors.InkSoft
                )
            },
            confirmButton = {
                WartegDangerButton(
                    text = "Hapus Akun",
                    onClick = viewModel::confirmDeleteAccount,
                    loading = state.isDeleting
                )
            },
            dismissButton = {
                TextButton(
                    onClick = viewModel::dismissDeleteDialog,
                    enabled = !state.isDeleting,
                    modifier = Modifier.defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
                ) {
                    Text("Batal", color = WartegColors.InkSoft)
                }
            }
        )
    }
}

@Composable
private fun AccountListItemCard(
    account: AdminUserDto,
    isCurrentUser: Boolean,
    onDeleteClick: () -> Unit
) {
    val isOwner = isOwnerAdmin(account)
    WartegCard(modifier = Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(WartegColors.SandSurface),
                    contentAlignment = Alignment.Center
                ) {
                    val photoUrl = account.fotoUrl
                    if (!photoUrl.isNullOrBlank()) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = account.nama,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Person,
                            contentDescription = null,
                            tint = WartegColors.EspressoInk,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = account.nama.ifBlank { account.username },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = buildString {
                            append("@${account.username}")
                            if (account.jabatan.isNotBlank()) {
                                append(" • ${account.jabatan}")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = WartegColors.InkSoft,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                StatusBadge(
                    label = if (isOwner) "Owner" else "Admin",
                    tone = if (isOwner) WartegTone.OK else WartegTone.NEUTRAL
                )
            }

            if (!account.terakhirLogin.isNullOrBlank()) {
                Text(
                    text = "Login terakhir: ${Formatters.formatDateTimeWib(account.terakhirLogin)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )
            }

            DashedDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isCurrentUser) {
                    StatusBadge(label = "Akun Aktif Anda", tone = WartegTone.WARN)
                    Spacer(modifier = Modifier.size(8.dp))
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }
                WartegDangerButton(
                    text = if (isCurrentUser) "Sedang Login" else "Hapus Akun",
                    onClick = onDeleteClick,
                    enabled = !isCurrentUser,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }
    }
}
