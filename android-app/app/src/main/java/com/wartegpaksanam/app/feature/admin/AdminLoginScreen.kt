package com.wartegpaksanam.app.feature.admin

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.LeaderLine
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegDimens
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegSecondaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone

@Composable
fun AdminLoginScreen(
    viewModel: AdminLoginViewModel,
    onLoginSuccess: () -> Unit,
    onBackToCustomer: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var passwordVisible by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(state.loginSuccess) {
        if (state.loginSuccess) {
            viewModel.consumeLoginSuccess()
            onLoginSuccess()
        }
    }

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
                        IconButton(
                            onClick = onBackToCustomer,
                            modifier = Modifier.size(WartegDimens.MinTouchTarget)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Kembali ke Mode Pelanggan",
                                tint = WartegColors.EspressoInk
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Akses Panel Admin & Kasir",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = WartegColors.EspressoInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Warteg Pak Sanam",
                                style = MaterialTheme.typography.bodySmall,
                                color = WartegColors.InkSoft
                            )
                        }
                    }
                    HorizontalDivider(color = WartegColors.RuleBorder)
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            WartegCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .background(
                                    color = WartegColors.TerracottaAccent,
                                    shape = RoundedCornerShape(WartegDimens.ControlRadius)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Masuk Staf & Owner",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = WartegColors.EspressoInk
                            )
                            Text(
                                text = "Gunakan akun admin atau owner untuk mengelola katering dan kasir POS.",
                                style = MaterialTheme.typography.bodySmall,
                                color = WartegColors.InkSoft
                            )
                        }
                    }

                    DashedDivider()

                    if (!state.errorMessage.isNullOrBlank()) {
                        NoticeBanner(
                            tone = WartegTone.BAD,
                            message = state.errorMessage.orEmpty()
                        )
                    }

                    OutlinedTextField(
                        value = state.username,
                        onValueChange = viewModel::onUsernameChange,
                        label = { Text("Username") },
                        placeholder = { Text("Contoh: admin atau owner") },
                        singleLine = true,
                        enabled = !state.isLoading,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            imeAction = ImeAction.Next
                        ),
                        colors = wartegOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = state.password,
                        onValueChange = viewModel::onPasswordChange,
                        label = { Text("Password") },
                        singleLine = true,
                        enabled = !state.isLoading,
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
                                    contentDescription = if (passwordVisible) {
                                        "Sembunyikan password"
                                    } else {
                                        "Tampilkan password"
                                    },
                                    tint = WartegColors.InkSoft
                                )
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { viewModel.submitLogin() }
                        ),
                        colors = wartegOutlinedFieldColors(),
                        modifier = Modifier.fillMaxWidth()
                    )

                    WartegPrimaryButton(
                        text = if (state.isLoading) "Memverifikasi..." else "Masuk ke Panel Admin",
                        onClick = viewModel::submitLogin,
                        loading = state.isLoading,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            WartegCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Dns,
                                contentDescription = null,
                                tint = WartegColors.InkSoft,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Pengaturan Server API",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = WartegColors.EspressoInk
                            )
                        }
                        StatusBadge(
                            label = if (state.serverUrl.contains("vercel.app")) "Produksi" else "Kustom",
                            tone = if (state.serverUrl.contains("vercel.app")) WartegTone.OK else WartegTone.WARN
                        )
                    }

                    LeaderLine(
                        label = "Endpoint Aktif",
                        value = state.serverUrl.removePrefix("https://").removePrefix("http://")
                    )

                    WartegSecondaryButton(
                        text = "Ubah URL Server",
                        onClick = viewModel::openServerDialog,
                        enabled = !state.isLoading,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            TextButton(
                onClick = onBackToCustomer,
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = WartegDimens.MinTouchTarget)
            ) {
                Text(
                    text = "Kembali ke Halaman Pemesanan Pelanggan",
                    color = WartegColors.InkSoft,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }

    if (state.showServerDialog) {
        ServerUrlConfigDialog(
            currentInput = state.serverUrlInput,
            errorText = state.serverUrlError,
            onInputChange = viewModel::onServerUrlInputChange,
            onSelectPreset = viewModel::selectServerPreset,
            onSave = viewModel::saveServerUrl,
            onDismiss = viewModel::dismissServerDialog
        )
    }
}

@Composable
private fun ServerUrlConfigDialog(
    currentInput: String,
    errorText: String?,
    onInputChange: (String) -> Unit,
    onSelectPreset: (String) -> Unit,
    onSave: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = WartegColors.PaperCard,
        titleContentColor = WartegColors.EspressoInk,
        textContentColor = WartegColors.EspressoInk,
        title = {
            Text(
                text = "Ubah Alamat Server",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Pilih preset server atau masukkan IP LAN / domain Next.js backend Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = WartegColors.InkSoft
                )

                ADMIN_SERVER_PRESETS.forEach { preset ->
                    val selected = currentInput.trim().trimEnd('/') == preset.url.trimEnd('/')
                    Surface(
                        onClick = { onSelectPreset(preset.url) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = WartegDimens.MinTouchTarget),
                        shape = RoundedCornerShape(WartegDimens.ControlRadius),
                        color = if (selected) WartegColors.SandSurface else WartegColors.CreamBackground,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (selected) WartegColors.TerracottaAccent else WartegColors.RuleBorder
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = preset.label,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = if (selected) WartegColors.TerracottaAccent else WartegColors.EspressoInk
                            )
                            Text(
                                text = preset.url,
                                style = MaterialTheme.typography.bodySmall,
                                color = WartegColors.InkSoft,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = currentInput,
                    onValueChange = onInputChange,
                    label = { Text("URL Server Kustom") },
                    placeholder = { Text("http://192.168.1.10:3000") },
                    isError = !errorText.isNullOrBlank(),
                    supportingText = errorText?.let { msg ->
                        { Text(text = msg, color = WartegColors.BadRed) }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(onDone = { onSave() }),
                    colors = wartegOutlinedFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            WartegPrimaryButton(
                text = "Simpan Server",
                onClick = onSave
            )
        },
        dismissButton = {
            WartegSecondaryButton(
                text = "Batal",
                onClick = onDismiss
            )
        }
    )
}
