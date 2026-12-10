package com.wartegpaksanam.app.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.wartegpaksanam.app.core.designsystem.NoticeBanner
import com.wartegpaksanam.app.core.designsystem.StatusBadge
import com.wartegpaksanam.app.core.designsystem.WartegCard
import com.wartegpaksanam.app.core.designsystem.WartegColors
import com.wartegpaksanam.app.core.designsystem.WartegPrimaryButton
import com.wartegpaksanam.app.core.designsystem.WartegTone
import com.wartegpaksanam.app.data.model.AdminUserDto
import com.wartegpaksanam.app.di.AppContainer
import com.wartegpaksanam.app.feature.admin.AdminCoreViewModelFactory
import com.wartegpaksanam.app.feature.admin.AdminLoginScreen
import com.wartegpaksanam.app.feature.admin.AdminLoginViewModel
import com.wartegpaksanam.app.feature.admin.AdminShellScaffold
import com.wartegpaksanam.app.feature.admin.AdminShellViewModel
import com.wartegpaksanam.app.feature.admin.DashboardScreen
import com.wartegpaksanam.app.feature.admin.DashboardViewModel
import com.wartegpaksanam.app.feature.admin.PemesanScreen
import com.wartegpaksanam.app.feature.admin.PemesanViewModel
import com.wartegpaksanam.app.feature.admin.RekapScreen
import com.wartegpaksanam.app.feature.admin.RekapViewModel
import com.wartegpaksanam.app.feature.admin.VerifikasiScreen
import com.wartegpaksanam.app.feature.admin.VerifikasiViewModel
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
import com.wartegpaksanam.app.feature.pos.FastPosScreen
import com.wartegpaksanam.app.feature.pos.FastPosViewModel
import com.wartegpaksanam.app.feature.pos.FastPosViewModelFactory

object WartegRoutes {
    const val CUSTOMER_KATALOG = "customer/katalog"
    const val CUSTOMER_CHECKOUT = "customer/checkout"
    const val CUSTOMER_PEMBAYARAN = "customer/pembayaran/{kode}/{token}"
    const val CUSTOMER_INVOICE = "customer/invoice/{kode}/{token}"
    const val CUSTOMER_CEK_STATUS = "customer/cek-status"
    const val CUSTOMER_PANDUAN = "customer/panduan"

    const val ADMIN_LOGIN = "admin/login"
    const val ADMIN_DASHBOARD = "admin/dashboard"
    const val ADMIN_POS = "admin/pos"
    const val ADMIN_VERIFIKASI = "admin/verifikasi"
    const val ADMIN_PEMESAN = "admin/pemesan"
    const val ADMIN_REKAP = "admin/rekap"
    const val ADMIN_MENU_HARIAN = "admin/menu-harian"
    const val ADMIN_TAMBAH_MENU = "admin/tambah-menu"
    const val ADMIN_QRIS = "admin/qris"
    const val ADMIN_AKUN = "admin/akun"
    const val ADMIN_PROFIL = "admin/profil"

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

    val adminFactory = AdminCoreViewModelFactory(
        adminRepository = container.adminRepository,
        posRepository = container.posRepository,
        preferences = container.preferences
    )
    val adminShellViewModel: AdminShellViewModel = viewModel(factory = adminFactory)
    val currentAdmin by adminShellViewModel.currentAdmin.collectAsStateWithLifecycle()
    val isLoggingOut by adminShellViewModel.isLoggingOut.collectAsStateWithLifecycle()

    val adminRoutes = listOf(
        WartegRoutes.ADMIN_DASHBOARD,
        WartegRoutes.ADMIN_POS,
        WartegRoutes.ADMIN_VERIFIKASI,
        WartegRoutes.ADMIN_PEMESAN,
        WartegRoutes.ADMIN_REKAP,
        WartegRoutes.ADMIN_MENU_HARIAN,
        WartegRoutes.ADMIN_TAMBAH_MENU,
        WartegRoutes.ADMIN_QRIS,
        WartegRoutes.ADMIN_AKUN,
        WartegRoutes.ADMIN_PROFIL
    )

    val navigateAdminRoute: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(WartegRoutes.ADMIN_DASHBOARD) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    val clearAdminBackStackToLogin: () -> Unit = {
        adminRoutes.forEach { route ->
            navController.clearBackStack(route)
        }
        navController.navigate(WartegRoutes.ADMIN_LOGIN) {
            popUpTo(WartegRoutes.CUSTOMER_KATALOG) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    val backToCustomerMode: () -> Unit = {
        adminRoutes.forEach { route ->
            navController.clearBackStack(route)
        }
        navController.navigate(WartegRoutes.CUSTOMER_KATALOG) {
            popUpTo(WartegRoutes.CUSTOMER_KATALOG) {
                inclusive = false
            }
            launchSingleTop = true
        }
    }

    val logoutAdmin: () -> Unit = {
        adminShellViewModel.logout {
            clearAdminBackStackToLogin()
        }
    }

    LaunchedEffect(container.onUnauthorizedFlow) {
        container.onUnauthorizedFlow.collect {
            val activeRoute = navController.currentDestination?.route
            if (activeRoute != null &&
                activeRoute.startsWith("admin/") &&
                activeRoute != WartegRoutes.ADMIN_LOGIN
            ) {
                clearAdminBackStackToLogin()
            }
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
            val viewModel: AdminLoginViewModel = viewModel(factory = adminFactory)
            AdminLoginScreen(
                viewModel = viewModel,
                onLoginSuccess = {
                    navController.navigate(WartegRoutes.ADMIN_DASHBOARD) {
                        popUpTo(WartegRoutes.ADMIN_LOGIN) {
                            inclusive = true
                        }
                        launchSingleTop = true
                    }
                },
                onBackToCustomer = backToCustomerMode
            )
        }

        composable(WartegRoutes.ADMIN_DASHBOARD) {
            val viewModel: DashboardViewModel = viewModel(factory = adminFactory)
            DashboardScreen(
                viewModel = viewModel,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                onNavigateRoute = navigateAdminRoute,
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }

        composable(WartegRoutes.ADMIN_VERIFIKASI) {
            val viewModel: VerifikasiViewModel = viewModel(factory = adminFactory)
            VerifikasiScreen(
                viewModel = viewModel,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                onNavigateRoute = navigateAdminRoute,
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }

        composable(WartegRoutes.ADMIN_PEMESAN) {
            val viewModel: PemesanViewModel = viewModel(factory = adminFactory)
            PemesanScreen(
                viewModel = viewModel,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                onNavigateRoute = navigateAdminRoute,
                onOpenInvoice = { kode, token ->
                    navController.navigate(WartegRoutes.invoiceRoute(kode, token))
                },
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }

        composable(WartegRoutes.ADMIN_REKAP) {
            val viewModel: RekapViewModel = viewModel(factory = adminFactory)
            RekapScreen(
                viewModel = viewModel,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                onNavigateRoute = navigateAdminRoute,
                onOpenInvoice = { kode, token ->
                    navController.navigate(WartegRoutes.invoiceRoute(kode, token))
                },
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }

        composable(WartegRoutes.ADMIN_POS) {
            val viewModel: FastPosViewModel = viewModel(
                factory = FastPosViewModelFactory(
                    posRepository = container.posRepository,
                    adminRepository = container.adminRepository
                )
            )
            FastPosScreen(
                viewModel = viewModel,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                onNavigateRoute = navigateAdminRoute,
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }

        composable(WartegRoutes.ADMIN_MENU_HARIAN) {
            AdminFeaturePlaceholderScreen(
                title = "Menu Harian",
                subtitle = "Kelola stok & ketersediaan menu",
                description = "Modul Menu Harian akan disambungkan pada Task 10.",
                currentRoute = WartegRoutes.ADMIN_MENU_HARIAN,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                onNavigateRoute = navigateAdminRoute,
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }

        composable(WartegRoutes.ADMIN_TAMBAH_MENU) {
            AdminFeaturePlaceholderScreen(
                title = "Tambah Menu",
                subtitle = "Tambah menu katering & POS baru",
                description = "Modul Tambah Menu akan disambungkan pada Task 10.",
                currentRoute = WartegRoutes.ADMIN_TAMBAH_MENU,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                onNavigateRoute = navigateAdminRoute,
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }

        composable(WartegRoutes.ADMIN_QRIS) {
            AdminFeaturePlaceholderScreen(
                title = "Pengaturan QRIS",
                subtitle = "Konfigurasi merchant & gambar QRIS",
                description = "Modul Pengaturan QRIS (khusus Owner) akan disambungkan pada Task 10.",
                currentRoute = WartegRoutes.ADMIN_QRIS,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                ownerOnly = true,
                onNavigateRoute = navigateAdminRoute,
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }

        composable(WartegRoutes.ADMIN_AKUN) {
            AdminFeaturePlaceholderScreen(
                title = "Kelola Akun",
                subtitle = "Manajemen akun admin & kasir",
                description = "Modul Kelola Akun (khusus Owner) akan disambungkan pada Task 10.",
                currentRoute = WartegRoutes.ADMIN_AKUN,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                ownerOnly = true,
                onNavigateRoute = navigateAdminRoute,
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }

        composable(WartegRoutes.ADMIN_PROFIL) {
            AdminFeaturePlaceholderScreen(
                title = "Profil Saya",
                subtitle = "Informasi akun & ubah password",
                description = "Modul Profil Admin akan disambungkan pada Task 10.",
                currentRoute = WartegRoutes.ADMIN_PROFIL,
                currentAdmin = currentAdmin,
                isLoggingOut = isLoggingOut,
                onNavigateRoute = navigateAdminRoute,
                onBackToCustomer = backToCustomerMode,
                onLogout = logoutAdmin
            )
        }
    }
}

@Composable
private fun AdminFeaturePlaceholderScreen(
    title: String,
    subtitle: String,
    description: String,
    currentRoute: String,
    currentAdmin: AdminUserDto?,
    isLoggingOut: Boolean,
    ownerOnly: Boolean = false,
    onNavigateRoute: (String) -> Unit,
    onBackToCustomer: () -> Unit,
    onLogout: () -> Unit
) {
    val isOwner = currentAdmin?.role?.equals("owner", ignoreCase = true) == true
    val accessDenied = ownerOnly && currentAdmin != null && !isOwner

    AdminShellScaffold(
        title = title,
        subtitle = subtitle,
        currentRoute = currentRoute,
        currentAdmin = currentAdmin,
        isLoggingOut = isLoggingOut,
        onNavigateRoute = onNavigateRoute,
        onBackToCustomer = onBackToCustomer,
        onLogout = onLogout
    ) { innerPadding: PaddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (accessDenied) {
                NoticeBanner(
                    tone = WartegTone.BAD,
                    title = "Akses Ditolak",
                    message = "Fitur ini khusus untuk akun Owner."
                )
            } else {
                WartegCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(
                            label = if (ownerOnly) "Khusus Owner" else "Menunggu Integrasi",
                            tone = WartegTone.NEUTRAL
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = WartegColors.EspressoInk
                        )
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = WartegColors.InkSoft
                        )
                    }
                }
            }

            WartegPrimaryButton(
                text = "Kembali ke Dashboard",
                onClick = { onNavigateRoute(WartegRoutes.ADMIN_DASHBOARD) },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
