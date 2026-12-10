package com.wartegpaksanam.app.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wartegpaksanam.app.core.designsystem.DashedDivider
import com.wartegpaksanam.app.core.designsystem.LeaderLine
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.di.AppContainer
import com.wartegpaksanam.app.feature.customer.CekStatusScreen
import com.wartegpaksanam.app.feature.customer.CekStatusViewModel
import com.wartegpaksanam.app.feature.customer.CheckoutScreen
import com.wartegpaksanam.app.feature.customer.CheckoutViewModel
import com.wartegpaksanam.app.feature.customer.CustomerViewModelFactory
import com.wartegpaksanam.app.feature.customer.InvoiceScreen
import com.wartegpaksanam.app.feature.customer.InvoiceViewModel
import com.wartegpaksanam.app.feature.customer.KatalogScreen
import com.wartegpaksanam.app.feature.customer.KatalogViewModel
import com.wartegpaksanam.app.feature.customer.PanduanScreen
import com.wartegpaksanam.app.feature.customer.PembayaranScreen
import com.wartegpaksanam.app.feature.customer.PembayaranViewModel

object WartegRoutes {
    const val CUSTOMER_KATALOG = "customer/katalog"
    const val CUSTOMER_CHECKOUT = "customer/checkout"
    const val CUSTOMER_PEMBAYARAN = "customer/pembayaran/{kode}/{token}"
    const val CUSTOMER_INVOICE = "customer/invoice/{kode}/{token}"
    const val CUSTOMER_CEK_STATUS = "customer/cek-status"
    const val CUSTOMER_PANDUAN = "customer/panduan"

    const val ADMIN_LOGIN = "admin/login"
    const val ADMIN_DASHBOARD = "admin/dashboard"

    fun pembayaranRoute(kode: String, token: String): String =
        "customer/pembayaran/${Uri.encode(kode)}/${Uri.encode(token)}"

    fun invoiceRoute(kode: String, token: String): String =
        "customer/invoice/${Uri.encode(kode)}/${Uri.encode(token)}"
}

@Composable
fun WartegNavGraph(
    container: AppContainer,
    navController: NavHostController = rememberNavController()
) {
    val navigateCustomerTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(WartegRoutes.CUSTOMER_KATALOG) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openHiddenAdminEntry: () -> Unit = {
        val hasSession = !container.preferences.currentAdminToken().isNullOrBlank()
        val target = if (hasSession) WartegRoutes.ADMIN_DASHBOARD else WartegRoutes.ADMIN_LOGIN
        navController.navigate(target) {
            launchSingleTop = true
        }
    }

    NavHost(
        navController = navController,
        startDestination = WartegRoutes.CUSTOMER_KATALOG
    ) {
        composable(WartegRoutes.CUSTOMER_KATALOG) {
            val viewModel: KatalogViewModel = viewModel(
                factory = CustomerViewModelFactory(container.customerRepository)
            )
            KatalogScreen(
                viewModel = viewModel,
                onNavigateToCheckout = {
                    navController.navigate(WartegRoutes.CUSTOMER_CHECKOUT)
                },
                onNavigateRoute = navigateCustomerTab,
                onAdminTrigger = openHiddenAdminEntry
            )
        }

        composable(WartegRoutes.CUSTOMER_CHECKOUT) {
            val viewModel: CheckoutViewModel = viewModel(
                factory = CustomerViewModelFactory(container.customerRepository)
            )
            CheckoutScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onOrderCreated = { kode, token ->
                    navController.navigate(WartegRoutes.pembayaranRoute(kode, token)) {
                        popUpTo(WartegRoutes.CUSTOMER_KATALOG) {
                            inclusive = false
                        }
                    }
                },
                onAdminTrigger = openHiddenAdminEntry
            )
        }

        composable(
            route = WartegRoutes.CUSTOMER_PEMBAYARAN,
            arguments = listOf(
                navArgument("kode") { type = NavType.StringType },
                navArgument("token") { type = NavType.StringType }
            )
        ) { entry ->
            val kode = entry.arguments?.getString("kode").orEmpty()
            val token = entry.arguments?.getString("token").orEmpty()
            val viewModel: PembayaranViewModel = viewModel(
                factory = CustomerViewModelFactory(
                    repository = container.customerRepository,
                    kode = kode,
                    token = token
                )
            )
            PembayaranScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToInvoice = { orderKode, orderToken ->
                    navController.navigate(WartegRoutes.invoiceRoute(orderKode, orderToken))
                },
                onAdminTrigger = openHiddenAdminEntry
            )
        }

        composable(
            route = WartegRoutes.CUSTOMER_INVOICE,
            arguments = listOf(
                navArgument("kode") { type = NavType.StringType },
                navArgument("token") { type = NavType.StringType }
            )
        ) { entry ->
            val kode = entry.arguments?.getString("kode").orEmpty()
            val token = entry.arguments?.getString("token").orEmpty()
            val viewModel: InvoiceViewModel = viewModel(
                factory = CustomerViewModelFactory(
                    repository = container.customerRepository,
                    kode = kode,
                    token = token
                )
            )
            InvoiceScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onAdminTrigger = openHiddenAdminEntry
            )
        }

        composable(WartegRoutes.CUSTOMER_CEK_STATUS) {
            val viewModel: CekStatusViewModel = viewModel(
                factory = CustomerViewModelFactory(container.customerRepository)
            )
            CekStatusScreen(
                viewModel = viewModel,
                onNavigateRoute = navigateCustomerTab,
                onOpenPembayaran = { kode, token ->
                    navController.navigate(WartegRoutes.pembayaranRoute(kode, token))
                },
                onOpenInvoice = { kode, token ->
                    navController.navigate(WartegRoutes.invoiceRoute(kode, token))
                },
                onAdminTrigger = openHiddenAdminEntry
            )
        }

        composable(WartegRoutes.CUSTOMER_PANDUAN) {
            PanduanScreen(
                onNavigateRoute = navigateCustomerTab,
                onAdminTrigger = openHiddenAdminEntry
            )
        }

        composable(WartegRoutes.ADMIN_LOGIN) {
            AdminEntryPlaceholderScreen(
                title = "Pintu Masuk Admin & Kasir POS",
                hasValidSession = false,
                serverUrl = container.preferences.currentBaseUrl(),
                onBackToCustomer = { navController.popBackStack() }
            )
        }

        composable(WartegRoutes.ADMIN_DASHBOARD) {
            AdminEntryPlaceholderScreen(
                title = "Dashboard Admin & Kasir POS",
                hasValidSession = true,
                serverUrl = container.preferences.currentBaseUrl(),
                onBackToCustomer = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun AdminEntryPlaceholderScreen(
    title: String,
    hasValidSession: Boolean,
    serverUrl: String,
    onBackToCustomer: () -> Unit
) {
    Scaffold(
        containerColor = WartegColors.CreamBackground
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            WartegCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatusBadge(
                        label = if (hasValidSession) "Sesi Admin Aktif" else "Akses Admin Tersembunyi",
                        tone = if (hasValidSession) WartegTone.OK else WartegTone.NEUTRAL
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                        color = WartegColors.EspressoInk
                    )
                    DashedDivider()
                    LeaderLine(
                        label = "Server API",
                        value = serverUrl.removePrefix("https://").removePrefix("http://")
                    )
                }
            }

            NoticeBanner(
                tone = WartegTone.NEUTRAL,
                message = "Pintu masuk tersembunyi berhasil dibuka. Layar login dan manajemen Admin/POS akan disambungkan pada tahap berikutnya."
            )

            Spacer(modifier = Modifier.height(4.dp))

            WartegPrimaryButton(
                text = "Kembali ke Halaman Pelanggan",
                onClick = onBackToCustomer,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
