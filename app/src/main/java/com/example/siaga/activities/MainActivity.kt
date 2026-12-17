package com.example.siaga.activities

import android.Manifest
import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.TextWatcher
import android.text.style.StyleSpan
import android.transition.ChangeBounds
import android.transition.ChangeClipBounds
import android.transition.ChangeTransform
import android.transition.TransitionSet
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Spinner
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import androidx.lifecycle.lifecycleScope
import com.example.siaga.R
import com.example.siaga.helpers.BrandLogoHelper
import com.example.siaga.views.LiquidGlassBottomBar
import com.example.siaga.views.LiquidGlassMath
import com.google.android.material.card.MaterialCardView
import com.example.siaga.adapters.LaporanAdapter
import com.example.siaga.controllers.BmkgDashboardController
import com.example.siaga.controllers.MapLayerMode
import com.example.siaga.controllers.MapSiagaController
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.GpsLocationManager
import com.example.siaga.helpers.HomeContentState
import com.example.siaga.helpers.HomeTab
import com.example.siaga.helpers.PhotoCompressionHelper
import com.example.siaga.helpers.ReportFilterHelper
import com.example.siaga.helpers.ReportPeriodFilter
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.helpers.SiagaNotifier
import com.example.siaga.helpers.SplashDestination
import com.example.siaga.helpers.applySystemBarInsets
import com.example.siaga.models.ApiResult
import com.example.siaga.models.KategoriLaporan
import com.example.siaga.models.Laporan
import com.example.siaga.models.Pengguna
import com.example.siaga.models.PreferensiNotifikasi
import com.example.siaga.models.RingkasanLaporan
import com.example.siaga.models.StatusLaporan
import com.example.siaga.models.Tanggapan
import com.example.siaga.services.BmkgRepository
import com.example.siaga.services.SiagaRemoteRepository
import com.example.siaga.views.ZoomableImageView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.switchmaterial.SwitchMaterial
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private lateinit var sessionHandler: SessionHandler
    private lateinit var repository: SiagaRemoteRepository
    private lateinit var bmkgRepository: BmkgRepository
    private lateinit var gpsManager: GpsLocationManager
    private lateinit var laporanAdapter: LaporanAdapter
    private lateinit var bmkgController: BmkgDashboardController
    private lateinit var mapController: MapSiagaController

    private lateinit var loginRoot: View
    private lateinit var authenticatedShell: View
    private lateinit var authLoginContainer: View
    private lateinit var loginSuccessBanner: View
    private lateinit var loginSuccessText: TextView
    private lateinit var loginTopBanner: View
    private lateinit var loginLogoRow: View
    private lateinit var loginLogoTitle: TextView
    private lateinit var homeHeaderBrandTitle: TextView
    private lateinit var loginEmailLabel: TextView
    private lateinit var loginEmailBox: View
    private lateinit var loginEmailIcon: ImageView
    private lateinit var loginEmailInput: EditText
    private lateinit var loginPasswordLabel: TextView
    private lateinit var loginPasswordBox: View
    private lateinit var loginPasswordIcon: ImageView
    private lateinit var loginPasswordInput: EditText
    private lateinit var btnLoginTogglePass: ImageButton
    private lateinit var loginErrorRow: View
    private lateinit var loginErrorText: TextView
    private lateinit var btnForgotPassword: View
    private lateinit var loginSubmitButton: MaterialButton
    private lateinit var loginEmergencyBanner: View
    private lateinit var loginEmergencyText: TextView
    private lateinit var btnSwitchToRegister: View

    private lateinit var authRegisterContainer: View
    private lateinit var registerTopBar: View
    private lateinit var btnRegisterBack: View
    private lateinit var regNameLabel: TextView
    private lateinit var regNameInput: EditText
    private lateinit var regNameErrorText: TextView
    private lateinit var regEmailLabel: TextView
    private lateinit var regEmailBox: View
    private lateinit var regEmailInput: EditText
    private lateinit var regEmailErrorIcon: View
    private lateinit var regEmailErrorText: TextView
    private lateinit var regPhoneInput: EditText
    private lateinit var regPasswordLabel: TextView
    private lateinit var regPasswordBox: View
    private lateinit var regPasswordInput: EditText
    private lateinit var btnRegTogglePass: ImageButton
    private lateinit var regPasswordHelperText: TextView
    private lateinit var regConfirmLabel: TextView
    private lateinit var regConfirmBox: View
    private lateinit var regConfirmInput: EditText
    private lateinit var btnRegToggleConfirm: ImageButton
    private lateinit var regConfirmErrorText: TextView
    private lateinit var regTermsCheck: CheckBox
    private lateinit var btnRegTermsLink: View
    private lateinit var regTermsErrorText: TextView
    private lateinit var regServerErrorText: TextView
    private lateinit var regSubmitButton: MaterialButton
    private lateinit var btnSwitchToLogin: View

    private lateinit var homeScrollView: ScrollView
    private lateinit var tabBerandaContainer: View
    private lateinit var tabPetaContainer: View
    private lateinit var tabLaporanContainer: View
    private lateinit var tabProfilContainer: View
    private lateinit var bottomNav: View
    private lateinit var bottomNavCompose: ComposeView
    private var liquidNavSelectedIndex by mutableIntStateOf(0)
    private var liquidNavShowCenterLapor by mutableStateOf(true)

    private lateinit var notificationButton: View
    private lateinit var homeProfileAvatar: ImageView
    private lateinit var homeGreetingLabel: TextView
    private lateinit var homeStaffNotice: TextView
    private lateinit var weatherWarningCard: View
    private lateinit var heroReportCard: MaterialCardView
    private lateinit var homeCreateReportButton: MaterialButton
    private var hasPlayedSplashEntrance: Boolean = false
    private lateinit var menuCuacaCard: View
    private lateinit var menuEvakuasiCard: View
    private lateinit var menuRawanCard: View
    private lateinit var menuRiwayatCard: View
    private lateinit var summaryWaitingCard: View
    private lateinit var summaryNeedInfoCard: View
    private lateinit var summaryWaitingCount: TextView
    private lateinit var summaryNeedInfoCount: TextView
    private lateinit var monitoringAdminPanel: View
    private lateinit var monitoringNeedInfoPill: TextView
    private lateinit var monitoringVerifiedPill: TextView
    private lateinit var monitoringRejectedPill: TextView
    private lateinit var monitoringCategoryBreakdownText: TextView
    private lateinit var seeAllReportsButton: TextView
    private lateinit var homeLoadingPanel: View
    private lateinit var homeErrorPanel: View
    private lateinit var homeErrorMessage: TextView
    private lateinit var homeRetryButton: MaterialButton
    private lateinit var homeEmptyPanel: View
    private lateinit var homeEmptyCreateButton: MaterialButton
    private lateinit var recentReportsContainer: LinearLayout
    private lateinit var emergencyInfoBanner: View
    private lateinit var emergencyInfoText: TextView

    private lateinit var headerBerandaRow: View
    private lateinit var headerPetaRow: View
    private lateinit var headerLaporanRow: View
    private lateinit var headerProfilRow: View
    private lateinit var btnLaporanHeaderSearch: View
    private lateinit var reportsSearchInput: EditText
    private lateinit var reportsFilterChips: ChipGroup
    private lateinit var spinnerFilterCategory: Spinner
    private lateinit var reportsPeriodChips: ChipGroup
    private lateinit var laporanOfflineBanner: View
    private lateinit var btnLaporanOfflineReload: View
    private lateinit var laporanSearchAndFilterGroup: View
    private lateinit var laporanLoadingPanel: View
    private lateinit var laporanEmptyPanel: View
    private lateinit var btnLaporanEmptyCreate: MaterialButton
    private lateinit var laporanErrorPanel: View
    private lateinit var laporanErrorSubtitle: TextView
    private lateinit var btnLaporanErrorRetry: MaterialButton
    private lateinit var reportsEmptyText: TextView
    private lateinit var allReportsContainer: LinearLayout

    private lateinit var profilAvatarContainer: View
    private lateinit var profileAvatarImage: ImageView
    private lateinit var profileReporterName: TextView
    private lateinit var profileReporterEmail: TextView
    private lateinit var profileReporterPhone: TextView
    private lateinit var profilStatTotalCard: View
    private lateinit var profilStatTotalCount: TextView
    private lateinit var profilStatResolvedCard: View
    private lateinit var profilStatResolvedCount: TextView
    private lateinit var menuProfilEdit: View
    private lateinit var menuProfilPassword: View
    private lateinit var menuProfilDeveloper: View
    private lateinit var menuProfilAbout: View
    private lateinit var menuProfilNotif: View
    private lateinit var logoutButton: MaterialButton

    private var isRegisterMode: Boolean = false
    private var isGuestMode: Boolean = false
    private var isReportsOffline: Boolean = false
    private var currentHomeState: HomeContentState = HomeContentState.Loading
    private var currentTab: HomeTab = HomeTab.BERANDA
    private var cachedReports: List<Laporan> = emptyList()
    private var localGuestReports: MutableList<Laporan> = mutableListOf()
    private var cachedCategories: List<KategoriLaporan> = emptyList()
    private var activeStatusFilter: StatusLaporan? = null
    private var activeCategoryFilter: String? = null
    private var activePeriodFilter: ReportPeriodFilter = ReportPeriodFilter.SEMUA
    private var isBindingPrefs: Boolean = false
    private var isBindingCategorySpinner: Boolean = false

    private var pendingPhotoCallback: ((List<Uri>) -> Unit)? = null

    private val runtimePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val locGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        bmkgController.onLocationPermissionResult(locGranted)
    }

    private val profileAvatarPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@registerForActivityResult
        profileAvatarImage.setImageURI(uri)
        homeProfileAvatar.setImageURI(uri)
        if (isGuestMode || sessionHandler.readToken().isNullOrBlank()) return@registerForActivityResult

        lifecycleScope.launch {
            var compressed: List<File> = emptyList()
            try {
                compressed = PhotoCompressionHelper.compressUris(this@MainActivity, listOf(uri), maxCount = 1)
                val photoFile = compressed.firstOrNull()
                if (photoFile == null) {
                    Snackbar.make(authenticatedShell, "Gagal memproses file foto profil.", Snackbar.LENGTH_SHORT).show()
                    return@launch
                }
                when (val res = repository.uploadProfilePhoto(photoFile)) {
                    is ApiResult.Success -> {
                        sessionHandler.updateUserProfile(res.data)
                        profileAvatarImage.tag = res.data.fotoProfil
                        Snackbar.make(authenticatedShell, "Foto profil tersimpan di database.", Snackbar.LENGTH_SHORT).show()
                    }
                    is ApiResult.Unauthorized -> handleUnauthorized()
                    is ApiResult.ValidationError -> {
                        val msg = res.fields.values.flatten().firstOrNull() ?: res.message
                        Snackbar.make(authenticatedShell, msg, Snackbar.LENGTH_LONG).show()
                    }
                    is ApiResult.Failure -> {
                        Snackbar.make(authenticatedShell, res.message, Snackbar.LENGTH_LONG).show()
                    }
                }
            } finally {
                PhotoCompressionHelper.cleanupFiles(compressed)
            }
        }
    }

    private val forgotPasswordLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            val email = result.data?.getStringExtra(LupaKataSandiActivity.EXTRA_INIT_EMAIL)
            if (!email.isNullOrBlank()) {
                loginEmailInput.setText(email)
            }
        }
    }

    private val changePasswordLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == UbahKataSandiActivity.RESULT_UNAUTHORIZED) {
            handleUnauthorized()
        }
    }

    private val aboutLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        when (result.data?.getStringExtra(Config.EXTRA_ABOUT_ADMIN_ACTION)) {
            AboutActivity.ADMIN_ACTION_CATEGORIES -> openManageCategoriesDialog()
            AboutActivity.ADMIN_ACTION_USERS -> openManageUsersDialog()
            else -> if (!isGuestMode) {
                loadRemoteHomeData()
            }
        }
    }

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(3),
    ) { uris ->
        pendingPhotoCallback?.invoke(uris)
        pendingPhotoCallback = null
    }

    private val createReportLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == BuatLaporanActivity.RESULT_UNAUTHORIZED) {
            handleUnauthorized()
            return@registerForActivityResult
        }
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val data = result.data
        val draftTitle = data?.getStringExtra(BuatLaporanActivity.EXTRA_RESULT_TITLE)
        if (!draftTitle.isNullOrBlank()) {
            val nextId = System.currentTimeMillis()
            val draft = Laporan(
                id = nextId,
                noLaporan = "LPM-LOKAL-${(nextId % 1000).toString().padStart(3, '0')}",
                judul = draftTitle,
                deskripsi = data.getStringExtra(BuatLaporanActivity.EXTRA_RESULT_DESC).orEmpty(),
                kategori = data.getStringExtra(BuatLaporanActivity.EXTRA_RESULT_CATEGORY) ?: "Banjir",
                lokasi = data.getStringExtra(BuatLaporanActivity.EXTRA_RESULT_LOCATION).orEmpty(),
                status = StatusLaporan.MENUNGGU,
                tanggal = "Baru saja",
                lintang = data.getDoubleExtra(BuatLaporanActivity.EXTRA_RESULT_LAT, -6.9175),
                bujur = data.getDoubleExtra(BuatLaporanActivity.EXTRA_RESULT_LON, 107.6191),
                waktuKejadian = data.getStringExtra(BuatLaporanActivity.EXTRA_RESULT_TIME) ?: "Baru saja",
            )
            localGuestReports.add(0, draft)
            val combined = localGuestReports + defaultShowcaseReports()
            renderHomeState(ReportFilterHelper.buildReadyState(combined, totalServer = combined.size))
        } else if (!isGuestMode) {
            loadRemoteHomeData()
        }
    }

    private val editReportLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == UbahLaporanActivity.RESULT_UNAUTHORIZED) {
            handleUnauthorized()
            return@registerForActivityResult
        }
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult
        val editedId = data.getLongExtra(UbahLaporanActivity.EXTRA_REPORT_ID, -1L)
        val newTitle = data.getStringExtra(UbahLaporanActivity.EXTRA_TITLE).orEmpty()
        val newCat = data.getStringExtra(UbahLaporanActivity.EXTRA_CATEGORY_NAME).orEmpty()
        val newCatId = data.getLongExtra(UbahLaporanActivity.EXTRA_CATEGORY_ID, 1L)
        val newLoc = data.getStringExtra(UbahLaporanActivity.EXTRA_LOCATION).orEmpty()
        val newDesc = data.getStringExtra(UbahLaporanActivity.EXTRA_DESC).orEmpty()
        val newLat = data.getDoubleExtra(UbahLaporanActivity.EXTRA_LAT, Double.NaN).takeIf { !it.isNaN() }
        val newLon = data.getDoubleExtra(UbahLaporanActivity.EXTRA_LON, Double.NaN).takeIf { !it.isNaN() }
        val newTime = data.getStringExtra(UbahLaporanActivity.EXTRA_INCIDENT_TIME).orEmpty()

        val guestIdx = localGuestReports.indexOfFirst { it.id == editedId }
        if (guestIdx >= 0) {
            val prev = localGuestReports[guestIdx]
            localGuestReports[guestIdx] = prev.copy(
                judul = newTitle.ifBlank { prev.judul },
                kategori = newCat.ifBlank { prev.kategori },
                idKategori = if (newCatId > 0L) newCatId else prev.idKategori,
                lokasi = newLoc.ifBlank { prev.lokasi },
                deskripsi = newDesc.ifBlank { prev.deskripsi },
                lintang = newLat ?: prev.lintang,
                bujur = newLon ?: prev.bujur,
                waktuKejadian = newTime.ifBlank { prev.waktuKejadian },
            )
        }

        val updatedList = cachedReports.map { item ->
            if (item.id == editedId) {
                item.copy(
                    judul = newTitle.ifBlank { item.judul },
                    kategori = newCat.ifBlank { item.kategori },
                    idKategori = if (newCatId > 0L) newCatId else item.idKategori,
                    lokasi = newLoc.ifBlank { item.lokasi },
                    deskripsi = newDesc.ifBlank { item.deskripsi },
                    lintang = newLat ?: item.lintang,
                    bujur = newLon ?: item.bujur,
                    waktuKejadian = newTime.ifBlank { item.waktuKejadian },
                )
            } else {
                item
            }
        }
        if (updatedList.isNotEmpty()) {
            renderHomeState(ReportFilterHelper.buildReadyState(updatedList, totalServer = updatedList.size))
        }
        if (!isGuestMode && editedId !in 101L..199L) {
            loadRemoteHomeData()
        }
    }

    private val detailReportLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == DetailLaporanActivity.RESULT_UNAUTHORIZED) {
            handleUnauthorized()
            return@registerForActivityResult
        }
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult
        val action = data.getStringExtra(DetailLaporanActivity.EXTRA_ACTION).orEmpty()

        @Suppress("DEPRECATION")
        val updatedReport = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            data.getSerializableExtra(Config.EXTRA_LAPORAN, Laporan::class.java)
        } else {
            data.getSerializableExtra(Config.EXTRA_LAPORAN) as? Laporan
        }

        when (action) {
            DetailLaporanActivity.ACTION_OPEN_MAP -> {
                val lat = data.getDoubleExtra(DetailLaporanActivity.EXTRA_MAP_LAT, Double.NaN)
                val lon = data.getDoubleExtra(DetailLaporanActivity.EXTRA_MAP_LON, Double.NaN)
                val reportId = data.getLongExtra(DetailLaporanActivity.EXTRA_REPORT_ID, -1L)
                if (!lat.isNaN() && !lon.isNaN()) {
                    switchTab(HomeTab.PETA)
                    mapController.focusOnExternalCoordinate(lat, lon, reportId)
                }
            }
            DetailLaporanActivity.ACTION_EDIT_REPORT -> {
                if (updatedReport != null) {
                    openEditReportActivity(updatedReport)
                }
            }
            DetailLaporanActivity.ACTION_DELETE_REPORT -> {
                if (updatedReport != null) {
                    confirmDeleteReport(updatedReport)
                }
            }
            DetailLaporanActivity.ACTION_CREATE_NEW_REPORT -> {
                val category = data.getStringExtra(Config.EXTRA_PRESELECTED_CATEGORY)
                openCreateReportDialog(category)
            }
            DetailLaporanActivity.ACTION_REFRESH_HOME -> {
                if (updatedReport != null) {
                    val guestIdx = localGuestReports.indexOfFirst { it.id == updatedReport.id }
                    if (guestIdx >= 0) {
                        localGuestReports[guestIdx] = updatedReport
                    }
                    val updatedList = cachedReports.map { if (it.id == updatedReport.id) updatedReport else it }
                    if (updatedList.isNotEmpty()) {
                        renderHomeState(ReportFilterHelper.buildReadyState(updatedList, totalServer = updatedList.size))
                    }
                }
                if (!isGuestMode) {
                    loadRemoteHomeData()
                }
            }
        }
    }

    private val peringatanDiniLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult
        if (data.getStringExtra(PeringatanDiniActivity.EXTRA_ACTION) == PeringatanDiniActivity.ACTION_CREATE_REPORT) {
            val category = data.getStringExtra(Config.EXTRA_PRESELECTED_CATEGORY)
            openCreateReportDialog(category)
        }
    }

    private val informasiCuacaLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode == RESULT_OK) {
            bmkgController.syncLocationFromSession()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        configureSplashHeroSharedTransition()
        setContentView(R.layout.activity_main)

        sessionHandler = SessionHandler(this)
        repository = SiagaRemoteRepository(sessionHandler)
        bmkgRepository = BmkgRepository(weatherDiskCache = sessionHandler)
        gpsManager = GpsLocationManager(this)
        laporanAdapter = LaporanAdapter(
            context = this,
            scope = lifecycleScope,
            sessionHandler = sessionHandler,
            bmkgRepository = bmkgRepository,
        ).apply {
            setOnItemClickCallback(
                object : LaporanAdapter.OnItemClickCallback {
                    override fun onItemClicked(data: Laporan) {
                        openReportDetailDialog(data)
                    }
                },
            )
            setOnItemClickWithViewCallback(
                object : LaporanAdapter.OnItemClickWithViewCallback {
                    override fun onItemClicked(data: Laporan, sharedView: View) {
                        openReportDetailDialog(data, sharedView)
                    }
                },
            )
            setOnItemLongClickCallback(
                object : LaporanAdapter.OnItemLongClickCallback {
                    override fun onItemLongClicked(data: Laporan): Boolean {
                        return if (data.status == StatusLaporan.MENUNGGU && currentUserRole() == ROLE_MASYARAKAT) {
                            confirmDeleteReport(data)
                            true
                        } else {
                            false
                        }
                    }
                },
            )
        }
        SiagaNotifier.ensureChannel(this)

        bindViews()
        mapController = MapSiagaController(
            activity = this,
            scope = lifecycleScope,
            sessionHandler = sessionHandler,
            repository = repository,
            isStaffRole = { isStaffAccount() },
            currentCoordinatesProvider = {
                if (::bmkgController.isInitialized) bmkgController.currentCoordinatesOrNull() else null
            },
            onRequestLocationPermission = { requestRuntimePermissions() },
            onOpenReportDetail = { report ->
                val ownId = sessionHandler.readUserProfile()?.id
                val isOwnOrStaff = isStaffAccount() ||
                    cachedReports.any { it.id == report.id } ||
                    (ownId != null && ownId > 0L && report.idPengguna == ownId)
                openReportDetailDialog(
                    summaryReport = report,
                    sharedView = null,
                    isReadOnlyPublic = !isOwnOrStaff,
                )
            },
            onOpenNearestEvacuation = { lat, lon ->
                openInformasiEvakuasiActivity(overrideLat = lat, overrideLon = lon)
            },
            bmkgRepository = bmkgRepository,
        )
        bmkgController = BmkgDashboardController(
            activity = this,
            scope = lifecycleScope,
            sessionHandler = sessionHandler,
            repository = bmkgRepository,
            siagaRepository = repository,
            gpsManager = gpsManager,
            onRequestLocationPermission = { requestRuntimePermissions() },
            onOpenCreateReportFromWarning = {
                if (isGuestMode) {
                    showLoginScreen(errorMessage = null)
                } else {
                    openCreateReportDialog()
                }
            },
            isStaffRole = { isStaffAccount() },
            onDashboardContextUpdated = { lokasi, gps, gempa ->
                if (::mapController.isInitialized) {
                    mapController.updateOperationalData(cachedReports, lokasi, gps, gempa)
                }
            },
        )
        mapController.onMapCreate(savedInstanceState)
        applyShellInsets()
        renderEmergencyBannerText()
        bindActions()

        renderEntryRoute()
        handleNotificationActionIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationActionIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        mapController.onMapStart()
        if (authenticatedShell.visibility == View.VISIBLE) {
            bmkgController.onStart()
        }
    }

    override fun onResume() {
        super.onResume()
        mapController.onMapResume()
    }

    override fun onPause() {
        mapController.onMapPause()
        super.onPause()
    }

    override fun onStop() {
        bmkgController.onStop()
        mapController.onMapStop()
        super.onStop()
    }

    override fun onDestroy() {
        mapController.onMapDestroy()
        super.onDestroy()
    }

    override fun onLowMemory() {
        super.onLowMemory()
        mapController.onMapLowMemory()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        mapController.onMapSaveInstanceState(outState)
    }

    private fun requestRuntimePermissions() {
        val perms = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !SiagaNotifier.hasNotificationPermission(this)
        ) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        runtimePermissionLauncher.launch(perms.toTypedArray())
    }

    private fun launchPhotoPicker(onPicked: (List<Uri>) -> Unit) {
        pendingPhotoCallback = onPicked
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    private fun handleNotificationActionIntent(targetIntent: Intent?) {
        if (targetIntent == null) return
        if (targetIntent.getBooleanExtra(SiagaNotifier.EXTRA_OPEN_CREATE_REPORT, false) &&
            !isGuestMode &&
            !sessionHandler.readToken().isNullOrBlank()
        ) {
            targetIntent.removeExtra(SiagaNotifier.EXTRA_OPEN_CREATE_REPORT)
            if (currentUserRole() == ROLE_MASYARAKAT) {
                openCreateReportDialog()
            }
        }
    }

    private fun currentUserRole(): String =
        sessionHandler.readUserProfile()?.peran?.trim()?.lowercase() ?: ROLE_MASYARAKAT

    private fun isStaffAccount(): Boolean {
        val role = currentUserRole()
        return !isGuestMode && (role == ROLE_ADMIN || role == ROLE_PETUGAS)
    }

    private fun bindViews() {
        loginRoot = findViewById(R.id.loginRoot)
        authenticatedShell = findViewById(R.id.authenticatedShell)
        authLoginContainer = findViewById(R.id.authLoginContainer)
        loginSuccessBanner = findViewById(R.id.loginSuccessBanner)
        loginSuccessText = findViewById(R.id.loginSuccessText)
        loginTopBanner = findViewById(R.id.loginTopBanner)
        loginLogoRow = findViewById(R.id.loginLogoRow)
        loginLogoTitle = findViewById(R.id.loginLogoTitle)
        homeHeaderBrandTitle = findViewById(R.id.homeHeaderBrandTitle)
        BrandLogoHelper.applyTwoToneWordmark(loginLogoTitle)
        BrandLogoHelper.applyTwoToneWordmark(homeHeaderBrandTitle)
        loginEmailLabel = findViewById(R.id.loginEmailLabel)
        loginEmailBox = findViewById(R.id.loginEmailBox)
        loginEmailIcon = findViewById(R.id.loginEmailIcon)
        loginEmailInput = findViewById(R.id.loginEmailInput)
        loginPasswordLabel = findViewById(R.id.loginPasswordLabel)
        loginPasswordBox = findViewById(R.id.loginPasswordBox)
        loginPasswordIcon = findViewById(R.id.loginPasswordIcon)
        loginPasswordInput = findViewById(R.id.loginPasswordInput)
        btnLoginTogglePass = findViewById(R.id.btnLoginTogglePass)
        loginErrorRow = findViewById(R.id.loginErrorRow)
        loginErrorText = findViewById(R.id.loginErrorText)
        btnForgotPassword = findViewById(R.id.btnForgotPassword)
        loginSubmitButton = findViewById(R.id.loginSubmitButton)
        loginEmergencyBanner = findViewById(R.id.loginEmergencyBanner)
        loginEmergencyText = findViewById(R.id.loginEmergencyText)
        btnSwitchToRegister = findViewById(R.id.btnSwitchToRegister)

        authRegisterContainer = findViewById(R.id.authRegisterContainer)
        registerTopBar = findViewById(R.id.registerTopBar)
        btnRegisterBack = findViewById(R.id.btnRegisterBack)
        regNameLabel = findViewById(R.id.regNameLabel)
        regNameInput = findViewById(R.id.regNameInput)
        regNameErrorText = findViewById(R.id.regNameErrorText)
        regEmailLabel = findViewById(R.id.regEmailLabel)
        regEmailBox = findViewById(R.id.regEmailBox)
        regEmailInput = findViewById(R.id.regEmailInput)
        regEmailErrorIcon = findViewById(R.id.regEmailErrorIcon)
        regEmailErrorText = findViewById(R.id.regEmailErrorText)
        regPhoneInput = findViewById(R.id.regPhoneInput)
        regPasswordLabel = findViewById(R.id.regPasswordLabel)
        regPasswordBox = findViewById(R.id.regPasswordBox)
        regPasswordInput = findViewById(R.id.regPasswordInput)
        btnRegTogglePass = findViewById(R.id.btnRegTogglePass)
        regPasswordHelperText = findViewById(R.id.regPasswordHelperText)
        regConfirmLabel = findViewById(R.id.regConfirmLabel)
        regConfirmBox = findViewById(R.id.regConfirmBox)
        regConfirmInput = findViewById(R.id.regConfirmInput)
        btnRegToggleConfirm = findViewById(R.id.btnRegToggleConfirm)
        regConfirmErrorText = findViewById(R.id.regConfirmErrorText)
        regTermsCheck = findViewById(R.id.regTermsCheck)
        btnRegTermsLink = findViewById(R.id.btnRegTermsLink)
        regTermsErrorText = findViewById(R.id.regTermsErrorText)
        regServerErrorText = findViewById(R.id.regServerErrorText)
        regSubmitButton = findViewById(R.id.regSubmitButton)
        btnSwitchToLogin = findViewById(R.id.btnSwitchToLogin)

        homeScrollView = findViewById(R.id.homeScrollView)
        tabBerandaContainer = findViewById(R.id.tabBerandaContainer)
        tabPetaContainer = findViewById(R.id.tabPetaContainer)
        tabLaporanContainer = findViewById(R.id.tabLaporanContainer)
        tabProfilContainer = findViewById(R.id.tabProfilContainer)
        bottomNav = findViewById(R.id.bottomNav)
        bottomNavCompose = findViewById(R.id.bottomNavCompose)

        notificationButton = findViewById(R.id.notificationButton)
        homeProfileAvatar = findViewById(R.id.homeProfileAvatar)
        homeGreetingLabel = findViewById(R.id.homeGreetingLabel)
        homeStaffNotice = findViewById(R.id.homeStaffNotice)
        weatherWarningCard = findViewById(R.id.weatherWarningCard)
        heroReportCard = findViewById(R.id.heroReportCard)
        homeCreateReportButton = findViewById(R.id.homeCreateReportButton)
        menuCuacaCard = findViewById(R.id.menuCuacaCard)
        menuEvakuasiCard = findViewById(R.id.menuEvakuasiCard)
        menuRawanCard = findViewById(R.id.menuRawanCard)
        menuRiwayatCard = findViewById(R.id.menuRiwayatCard)
        summaryWaitingCard = findViewById(R.id.summaryWaitingCard)
        summaryNeedInfoCard = findViewById(R.id.summaryNeedInfoCard)
        summaryWaitingCount = findViewById(R.id.summaryWaitingCount)
        summaryNeedInfoCount = findViewById(R.id.summaryNeedInfoCount)
        monitoringAdminPanel = findViewById(R.id.monitoringAdminPanel)
        monitoringNeedInfoPill = findViewById(R.id.monitoringNeedInfoPill)
        monitoringVerifiedPill = findViewById(R.id.monitoringVerifiedPill)
        monitoringRejectedPill = findViewById(R.id.monitoringRejectedPill)
        monitoringCategoryBreakdownText = findViewById(R.id.monitoringCategoryBreakdownText)
        seeAllReportsButton = findViewById(R.id.seeAllReportsButton)
        homeLoadingPanel = findViewById(R.id.homeLoadingPanel)
        homeErrorPanel = findViewById(R.id.homeErrorPanel)
        homeErrorMessage = findViewById(R.id.homeErrorMessage)
        homeRetryButton = findViewById(R.id.homeRetryButton)
        homeEmptyPanel = findViewById(R.id.homeEmptyPanel)
        homeEmptyCreateButton = findViewById(R.id.homeEmptyCreateButton)
        recentReportsContainer = findViewById(R.id.recentReportsContainer)
        emergencyInfoBanner = findViewById(R.id.emergencyInfoBanner)
        emergencyInfoText = findViewById(R.id.emergencyInfoText)

        headerBerandaRow = findViewById(R.id.headerBerandaRow)
        headerPetaRow = findViewById(R.id.headerPetaRow)
        headerLaporanRow = findViewById(R.id.headerLaporanRow)
        headerProfilRow = findViewById(R.id.headerProfilRow)
        btnLaporanHeaderSearch = findViewById(R.id.btnLaporanHeaderSearch)
        reportsSearchInput = findViewById(R.id.reportsSearchInput)
        reportsFilterChips = findViewById(R.id.reportsFilterChips)
        spinnerFilterCategory = findViewById(R.id.spinnerFilterCategory)
        reportsPeriodChips = findViewById(R.id.reportsPeriodChips)
        laporanOfflineBanner = findViewById(R.id.laporanOfflineBanner)
        btnLaporanOfflineReload = findViewById(R.id.btnLaporanOfflineReload)
        laporanSearchAndFilterGroup = findViewById(R.id.laporanSearchAndFilterGroup)
        laporanLoadingPanel = findViewById(R.id.laporanLoadingPanel)
        laporanEmptyPanel = findViewById(R.id.laporanEmptyPanel)
        btnLaporanEmptyCreate = findViewById(R.id.btnLaporanEmptyCreate)
        laporanErrorPanel = findViewById(R.id.laporanErrorPanel)
        laporanErrorSubtitle = findViewById(R.id.laporanErrorSubtitle)
        btnLaporanErrorRetry = findViewById(R.id.btnLaporanErrorRetry)
        reportsEmptyText = findViewById(R.id.reportsEmptyText)
        allReportsContainer = findViewById(R.id.allReportsContainer)

        profilAvatarContainer = findViewById(R.id.profilAvatarContainer)
        profileAvatarImage = findViewById(R.id.profileAvatarImage)
        profileReporterName = findViewById(R.id.profileReporterName)
        profileReporterEmail = findViewById(R.id.profileReporterEmail)
        profileReporterPhone = findViewById(R.id.profileReporterPhone)
        profilStatTotalCard = findViewById(R.id.profilStatTotalCard)
        profilStatTotalCount = findViewById(R.id.profilStatTotalCount)
        profilStatResolvedCard = findViewById(R.id.profilStatResolvedCard)
        profilStatResolvedCount = findViewById(R.id.profilStatResolvedCount)
        menuProfilEdit = findViewById(R.id.menuProfilEdit)
        menuProfilPassword = findViewById(R.id.menuProfilPassword)
        menuProfilDeveloper = findViewById(R.id.menuProfilDeveloper)
        menuProfilAbout = findViewById(R.id.menuProfilAbout)
        menuProfilNotif = findViewById(R.id.menuProfilNotif)
        logoutButton = findViewById(R.id.logoutButton)
    }

    private fun applyShellInsets() {
        val loginContainer = findViewById<View>(R.id.loginContainer)
        val bannerTopBase = loginTopBanner.paddingTop
        val regBarTopBase = registerTopBar.paddingTop
        val loginBottomBase = loginContainer.paddingBottom
        ViewCompat.setOnApplyWindowInsetsListener(loginRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            loginTopBanner.updatePadding(top = bannerTopBase + bars.top)
            registerTopBar.updatePadding(top = regBarTopBase + bars.top)
            loginContainer.updatePadding(
                left = bars.left,
                right = bars.right,
                bottom = loginBottomBase + bars.bottom,
            )
            insets
        }

        val topBar = findViewById<View>(R.id.topHeaderBar)
        val tabHostFrame = findViewById<View>(R.id.tabHostFrame)
        val topBaseLeft = topBar.paddingLeft
        val topBaseTop = topBar.paddingTop
        val topBaseRight = topBar.paddingRight
        val hostBaseBottom = tabHostFrame.paddingBottom

        ViewCompat.setOnApplyWindowInsetsListener(authenticatedShell) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            topBar.updatePadding(
                left = topBaseLeft + bars.left,
                top = topBaseTop + bars.top,
                right = topBaseRight + bars.right,
            )
            tabHostFrame.updatePadding(bottom = hostBaseBottom + bars.bottom)
            insets
        }
    }

    private fun renderEmergencyBannerText() {
        val prefix = getString(R.string.home_emergency_prefix)
        val number = getString(R.string.home_emergency_number)
        val suffix = getString(R.string.home_emergency_suffix)
        val spannable = SpannableStringBuilder().append(prefix)
        val start = spannable.length
        spannable.append(number)
        spannable.setSpan(
            StyleSpan(Typeface.BOLD),
            start,
            spannable.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        spannable.append(suffix)
        emergencyInfoText.text = spannable

        val authPrefix = getString(R.string.auth_emergency_prefix)
        val authNum = getString(R.string.auth_emergency_number)
        val authSuffix = getString(R.string.auth_emergency_suffix)
        val authSpan = SpannableStringBuilder().append(authPrefix)
        val authStart = authSpan.length
        authSpan.append(authNum)
        authSpan.setSpan(
            StyleSpan(Typeface.BOLD),
            authStart,
            authSpan.length,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        authSpan.append(authSuffix)
        loginEmergencyText.text = authSpan
    }

    private fun bindActions() {
        loginLogoRow.setOnClickListener { openServerUrlDialog() }
        btnLoginTogglePass.setOnClickListener { togglePasswordVisibility(loginPasswordInput, btnLoginTogglePass) }
        btnForgotPassword.setOnClickListener { openForgotPasswordDialog() }
        loginSubmitButton.setOnClickListener { submitLoginForm() }
        loginEmergencyBanner.setOnClickListener { openEmergencyDialDialog() }
        btnSwitchToRegister.setOnClickListener { setAuthMode(register = true) }

        btnRegisterBack.setOnClickListener { setAuthMode(register = false) }
        btnSwitchToLogin.setOnClickListener { setAuthMode(register = false) }
        btnRegTogglePass.setOnClickListener { togglePasswordVisibility(regPasswordInput, btnRegTogglePass) }
        btnRegToggleConfirm.setOnClickListener { togglePasswordVisibility(regConfirmInput, btnRegToggleConfirm) }
        btnRegTermsLink.setOnClickListener { openTermsDialog() }
        regSubmitButton.setOnClickListener { submitRegisterForm() }

        val clearLoginErrorWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                clearLoginValidationError()
            }
        }
        loginEmailInput.addTextChangedListener(clearLoginErrorWatcher)
        loginPasswordInput.addTextChangedListener(clearLoginErrorWatcher)

        regNameInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (!s.isNullOrBlank()) {
                        regNameInput.setBackgroundResource(R.drawable.bg_buat_input)
                        regNameErrorText.visibility = View.GONE
                    }
                }
            },
        )
        regEmailInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    clearRegEmailError()
                }
            },
        )
        regPasswordInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    regPasswordBox.setBackgroundResource(R.drawable.bg_buat_input)
                    regPasswordHelperText.setTextColor(ContextCompat.getColor(this@MainActivity, R.color.lapormas_ink_muted))
                }
            },
        )
        regConfirmInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    regConfirmBox.setBackgroundResource(R.drawable.bg_buat_input)
                    regConfirmErrorText.visibility = View.GONE
                }
            },
        )
        regTermsCheck.setOnCheckedChangeListener { _, checked ->
            if (checked) regTermsErrorText.visibility = View.GONE
        }

        notificationButton.setOnClickListener { openPeringatanDiniActivity() }
        homeProfileAvatar.setOnClickListener { switchTab(HomeTab.PROFIL) }
        weatherWarningCard.setOnClickListener { openInformasiCuacaActivity() }

        homeCreateReportButton.setOnClickListener { openCreateReportDialog() }
        homeEmptyCreateButton.setOnClickListener { openCreateReportDialog() }
        homeRetryButton.setOnClickListener { loadRemoteHomeData() }

        menuCuacaCard.setOnClickListener { openInformasiCuacaActivity() }
        menuEvakuasiCard.setOnClickListener { openInformasiEvakuasiActivity() }
        menuRawanCard.setOnClickListener { openTitikRawanTerdekatActivity() }
        menuRiwayatCard.setOnClickListener { startActivity(Intent(this, RiwayatBencanaActivity::class.java)) }

        summaryWaitingCard.setOnClickListener { jumpToFilteredReports(R.id.chipWaiting) }
        summaryNeedInfoCard.setOnClickListener { jumpToFilteredReports(R.id.chipNeedInfo) }

        seeAllReportsButton.setOnClickListener { resetReportFiltersAndOpenLaporan() }
        emergencyInfoBanner.setOnClickListener { openEmergencyDialDialog() }

        btnLaporanHeaderSearch.setOnClickListener {
            homeScrollView.smoothScrollTo(0, 0)
            reportsSearchInput.requestFocus()
            val imm = getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.showSoftInput(reportsSearchInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
        }
        btnLaporanOfflineReload.setOnClickListener {
            if (isGuestMode) {
                enterGuestDashboard()
            } else {
                loadRemoteHomeData()
            }
        }
        btnLaporanEmptyCreate.setOnClickListener { openCreateReportDialog() }
        btnLaporanErrorRetry.setOnClickListener { loadRemoteHomeData() }

        monitoringNeedInfoPill.setOnClickListener { jumpToFilteredReports(R.id.chipNeedInfo) }
        monitoringVerifiedPill.setOnClickListener { jumpToFilteredReports(R.id.chipVerified) }
        monitoringRejectedPill.setOnClickListener { jumpToFilteredReports(R.id.chipRejected) }

        reportsSearchInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    renderFilteredReports()
                }
            },
        )

        reportsFilterChips.setOnCheckedStateChangeListener { _, checkedIds ->
            activeStatusFilter = when (checkedIds.firstOrNull()) {
                R.id.chipWaiting -> StatusLaporan.MENUNGGU
                R.id.chipNeedInfo -> StatusLaporan.PERLU_INFO
                R.id.chipVerified -> StatusLaporan.DIVERIFIKASI
                R.id.chipProcess -> StatusLaporan.DIPROSES
                R.id.chipResolved -> StatusLaporan.SELESAI
                R.id.chipRejected -> StatusLaporan.DITOLAK
                else -> null
            }
            renderFilteredReports()
        }

        spinnerFilterCategory.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (isBindingCategorySpinner) return
                activeCategoryFilter = if (position <= 0) {
                    null
                } else {
                    parent?.getItemAtPosition(position)?.toString()
                }
                renderFilteredReports()
            }

            override fun onNothingSelected(parent: AdapterView<*>?) = Unit
        }

        reportsPeriodChips.setOnCheckedStateChangeListener { _, checkedIds ->
            activePeriodFilter = when (checkedIds.firstOrNull()) {
                R.id.chipPeriod7d -> ReportPeriodFilter.TUJUH_HARI
                R.id.chipPeriod30d -> ReportPeriodFilter.TIGA_PULUH_HARI
                else -> ReportPeriodFilter.SEMUA
            }
            renderFilteredReports()
        }

        profilAvatarContainer.setOnClickListener {
            profileAvatarPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }
        profilStatTotalCard.setOnClickListener { resetReportFiltersAndOpenLaporan() }
        profilStatResolvedCard.setOnClickListener { jumpToFilteredReports(R.id.chipResolved) }
        menuProfilEdit.setOnClickListener { openEditProfileDialog() }
        menuProfilPassword.setOnClickListener { openChangePasswordDialog() }
        menuProfilDeveloper.setOnClickListener { openAboutScreen() }
        menuProfilAbout.setOnClickListener { openAboutScreen() }
        menuProfilNotif.setOnClickListener { openNotificationPrefsDialog() }

        logoutButton.setOnClickListener { performLogout() }

        setupLiquidGlassBottomBar()
    }

    private fun setupLiquidGlassBottomBar() {
        bottomNavCompose.setViewCompositionStrategy(
            ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed,
        )
        bottomNavCompose.setContent {
            val tabs = remember { LiquidGlassMath.siagaTabs() }
            val onTabSelected = remember {
                { index: Int ->
                    val target = when (index) {
                        0 -> HomeTab.BERANDA
                        1 -> HomeTab.PETA
                        2 -> HomeTab.LAPORAN
                        else -> HomeTab.PROFIL
                    }
                    if (currentTab != target) {
                        switchTab(target)
                    }
                }
            }
            val onCenterActionClick = remember { { openCreateReportDialog() } }
            LiquidGlassBottomBar(
                selectedIndex = liquidNavSelectedIndex,
                tabs = tabs,
                centerLabel = getString(R.string.nav_create),
                showCenterAction = liquidNavShowCenterLapor,
                backdropSourceView = homeScrollView,
                onTabSelected = onTabSelected,
                onCenterActionClick = onCenterActionClick,
            )
        }
    }

    private fun resetReportFiltersAndOpenLaporan() {
        activeStatusFilter = null
        activeCategoryFilter = null
        activePeriodFilter = ReportPeriodFilter.SEMUA
        reportsSearchInput.setText("")
        reportsFilterChips.check(R.id.chipAll)
        reportsPeriodChips.check(R.id.chipPeriodAll)
        refreshCategoryFilterSpinner()
        switchTab(HomeTab.LAPORAN)
    }

    private fun openEmergencyDialDialog() {
        val fullMsg = getString(R.string.home_emergency_prefix) +
            getString(R.string.home_emergency_number) +
            getString(R.string.home_emergency_suffix)
        AlertDialog.Builder(this)
            .setTitle("Layanan Darurat 112")
            .setMessage(fullMsg)
            .setNegativeButton(R.string.detail_btn_close, null)
            .setPositiveButton("Hubungi 112") { _, _ ->
                startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112")))
            }
            .show()
    }

    private fun jumpToFilteredReports(chipId: Int) {
        reportsFilterChips.check(chipId)
        switchTab(HomeTab.LAPORAN)
    }

    private fun openNotificationPrefsDialog() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_profil_notifikasi, null)
        val switchGempa = view.findViewById<SwitchMaterial>(R.id.switchNotifGempa)
        val switchCuaca = view.findViewById<SwitchMaterial>(R.id.switchNotifCuaca)
        val switchBanjir = view.findViewById<SwitchMaterial>(R.id.switchNotifBanjir)
        val switchAdmin = view.findViewById<SwitchMaterial>(R.id.switchNotifAdmin)
        val switchScopeLocal = view.findViewById<SwitchMaterial>(R.id.switchNotifScopeLocal)
        val switchReducedMotion = view.findViewById<SwitchMaterial>(R.id.switchReducedMotion)

        val current = sessionHandler.readPreferensiNotifikasi()
        isBindingPrefs = true
        switchGempa.isChecked = current.gempa
        switchCuaca.isChecked = current.cuacaEkstrem
        switchBanjir.isChecked = current.banjirLongsor
        switchAdmin.isChecked = current.peringatanAdmin
        switchScopeLocal.isChecked = current.hanyaWilayahSaya
        switchReducedMotion.isChecked = sessionHandler.isReducedMotionPreferred()
        isBindingPrefs = false

        val savePrefs = {
            if (!isBindingPrefs) {
                sessionHandler.savePreferensiNotifikasi(
                    PreferensiNotifikasi(
                        gempa = switchGempa.isChecked,
                        cuacaEkstrem = switchCuaca.isChecked,
                        banjirLongsor = switchBanjir.isChecked,
                        peringatanAdmin = switchAdmin.isChecked,
                        hanyaWilayahSaya = switchScopeLocal.isChecked,
                    ),
                )
                bmkgController.refreshWarningsFromPrefs()
            }
        }

        switchGempa.setOnCheckedChangeListener { _, _ -> savePrefs() }
        switchCuaca.setOnCheckedChangeListener { _, _ -> savePrefs() }
        switchBanjir.setOnCheckedChangeListener { _, _ -> savePrefs() }
        switchAdmin.setOnCheckedChangeListener { _, _ -> savePrefs() }
        switchScopeLocal.setOnCheckedChangeListener { _, _ -> savePrefs() }
        switchReducedMotion.setOnCheckedChangeListener { _, isChecked ->
            if (!isBindingPrefs) {
                sessionHandler.setReducedMotionPreferred(isChecked)
            }
        }

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.profil_menu_notif)
            .setView(view)
            .setPositiveButton(R.string.detail_btn_close, null)
            .create()
        SiagaMotion.showDialogAsymmetric(dialog)
    }

    private fun renderEntryRoute() {
        val extra = intent.getStringExtra(EXTRA_DESTINATION)
        val hasToken = !sessionHandler.readToken().isNullOrBlank()
        when {
            hasToken -> showAuthenticatedHome()
            extra == SplashDestination.HOME.name -> enterGuestDashboard()
            else -> showLoginScreen(errorMessage = null)
        }
    }

    private fun showLoginScreen(errorMessage: String?) {
        isGuestMode = false
        bmkgController.onStop()
        loginRoot.visibility = View.VISIBLE
        authenticatedShell.visibility = View.GONE
        setAuthMode(register = false)
        if (errorMessage.isNullOrBlank()) {
            clearLoginValidationError()
        } else {
            showLoginValidationError(errorMessage)
        }
    }

    private fun setAuthMode(register: Boolean) {
        isRegisterMode = register
        authLoginContainer.visibility = if (register) View.GONE else View.VISIBLE
        authRegisterContainer.visibility = if (register) View.VISIBLE else View.GONE
        if (register) {
            loginSuccessBanner.visibility = View.GONE
        }
        clearLoginValidationError()
        clearRegisterErrors()
        (loginRoot as? ScrollView)?.scrollTo(0, 0)
    }

    private fun togglePasswordVisibility(editText: EditText, toggleBtn: ImageButton) {
        val selStart = editText.selectionStart
        val selEnd = editText.selectionEnd
        val isHidden = (editText.inputType and InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD) !=
            InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        editText.inputType = if (isHidden) {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        } else {
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        toggleBtn.setImageResource(if (isHidden) R.drawable.ic_eye_on else R.drawable.ic_eye_off)
        if (selStart >= 0 && selEnd >= 0) {
            editText.setSelection(selStart.coerceAtMost(editText.text.length), selEnd.coerceAtMost(editText.text.length))
        }
    }

    private fun showLoginValidationError(message: String) {
        val errColor = ContextCompat.getColor(this, R.color.lapormas_auth_error)
        loginEmailLabel.setTextColor(errColor)
        loginPasswordLabel.setTextColor(errColor)
        loginEmailBox.setBackgroundResource(R.drawable.bg_buat_input_error)
        loginPasswordBox.setBackgroundResource(R.drawable.bg_buat_input_error)
        loginEmailIcon.setColorFilter(errColor)
        loginPasswordIcon.setColorFilter(errColor)
        loginErrorRow.setOnClickListener(null)
        loginErrorRow.visibility = View.VISIBLE
        loginErrorText.text = message
    }

    private fun clearLoginValidationError() {
        val inkPrimary = ContextCompat.getColor(this, R.color.lapormas_ink_primary)
        val inkMuted = ContextCompat.getColor(this, R.color.lapormas_ink_muted)
        loginEmailLabel.setTextColor(inkPrimary)
        loginPasswordLabel.setTextColor(inkPrimary)
        loginEmailBox.setBackgroundResource(R.drawable.bg_buat_input)
        loginPasswordBox.setBackgroundResource(R.drawable.bg_buat_input)
        loginEmailIcon.setColorFilter(inkMuted)
        loginPasswordIcon.setColorFilter(inkMuted)
        loginErrorRow.visibility = View.GONE
    }

    private fun clearRegEmailError() {
        regEmailLabel.setTextColor(ContextCompat.getColor(this, R.color.lapormas_ink_primary))
        regEmailBox.setBackgroundResource(R.drawable.bg_buat_input)
        regEmailErrorIcon.visibility = View.GONE
        regEmailErrorText.visibility = View.GONE
    }

    private fun clearRegisterErrors() {
        regNameInput.setBackgroundResource(R.drawable.bg_buat_input)
        regNameErrorText.visibility = View.GONE
        clearRegEmailError()
        regPasswordBox.setBackgroundResource(R.drawable.bg_buat_input)
        regPasswordHelperText.setTextColor(ContextCompat.getColor(this, R.color.lapormas_ink_muted))
        regConfirmBox.setBackgroundResource(R.drawable.bg_buat_input)
        regConfirmErrorText.visibility = View.GONE
        regTermsErrorText.visibility = View.GONE
        regServerErrorText.setOnClickListener(null)
        regServerErrorText.visibility = View.GONE
    }

    private fun submitLoginForm() {
        val email = loginEmailInput.text.toString().trim()
        val password = loginPasswordInput.text.toString()

        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showLoginValidationError(getString(R.string.error_auth_email_format))
            return
        }
        if (password.isEmpty()) {
            showLoginValidationError(getString(R.string.error_auth_password_required))
            return
        }

        clearLoginValidationError()
        loginSuccessBanner.visibility = View.GONE
        SiagaMotion.morphButtonLoading(loginSubmitButton, getString(R.string.auth_loading_text))

        lifecycleScope.launch {
            val result = repository.login(email, password)

            when (result) {
                is ApiResult.Success -> {
                    val token = result.data.token.orEmpty()
                    if (token.isBlank()) {
                        SiagaMotion.morphButtonErrorReset(loginSubmitButton, getString(R.string.login_btn_submit))
                        showLoginValidationError(getString(R.string.auth_invalid_credentials))
                        return@launch
                    }
                    sessionHandler.saveSession(token, result.data.pengguna)
                    loginPasswordInput.text?.clear()
                    SiagaMotion.morphButtonSuccess(loginSubmitButton, getString(R.string.motion_cta_success_sent)) {
                        SiagaMotion.morphButtonErrorReset(loginSubmitButton, getString(R.string.login_btn_submit))
                        showAuthenticatedHome()
                    }
                }
                is ApiResult.Unauthorized -> {
                    SiagaMotion.morphButtonErrorReset(loginSubmitButton, getString(R.string.login_btn_submit))
                    showLoginValidationError(getString(R.string.auth_invalid_credentials))
                }
                is ApiResult.ValidationError -> {
                    SiagaMotion.morphButtonErrorReset(loginSubmitButton, getString(R.string.login_btn_submit))
                    val details = result.fields.values.flatten().firstOrNull()
                    showLoginValidationError(details ?: result.message)
                }
                is ApiResult.Failure -> {
                    SiagaMotion.morphButtonErrorReset(loginSubmitButton, getString(R.string.login_btn_submit))
                    showLoginValidationError(
                        "${result.message} (Server: ${sessionHandler.readBaseUrl()}, ketuk baris ini untuk ubah IP)",
                    )
                    loginErrorRow.setOnClickListener { openServerUrlDialog() }
                }
            }
        }
    }

    private fun submitRegisterForm() {
        clearRegisterErrors()
        val nama = regNameInput.text.toString().trim()
        val email = regEmailInput.text.toString().trim()
        val phone = regPhoneInput.text.toString().trim()
        val password = regPasswordInput.text.toString()
        val confirm = regConfirmInput.text.toString()

        var hasError = false
        val errColor = ContextCompat.getColor(this, R.color.lapormas_auth_error)

        if (nama.isEmpty()) {
            regNameInput.setBackgroundResource(R.drawable.bg_buat_input_error)
            regNameErrorText.visibility = View.VISIBLE
            regNameErrorText.setText(R.string.error_auth_name_required)
            hasError = true
        }
        if (email.isEmpty() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            regEmailLabel.setTextColor(errColor)
            regEmailBox.setBackgroundResource(R.drawable.bg_buat_input_error)
            regEmailErrorIcon.visibility = View.VISIBLE
            regEmailErrorText.visibility = View.VISIBLE
            regEmailErrorText.setText(R.string.error_auth_email_format)
            hasError = true
        }
        if (password.length < 8) {
            regPasswordBox.setBackgroundResource(R.drawable.bg_buat_input_error)
            regPasswordHelperText.setTextColor(errColor)
            hasError = true
        }
        if (confirm != password || confirm.isEmpty()) {
            regConfirmBox.setBackgroundResource(R.drawable.bg_buat_input_error)
            regConfirmErrorText.visibility = View.VISIBLE
            regConfirmErrorText.setText(R.string.error_auth_password_mismatch)
            hasError = true
        }
        if (!regTermsCheck.isChecked) {
            regTermsErrorText.visibility = View.VISIBLE
            regTermsErrorText.setText(R.string.error_auth_terms_required)
            hasError = true
        }
        if (hasError) return

        SiagaMotion.morphButtonLoading(regSubmitButton, getString(R.string.auth_loading_text))

        lifecycleScope.launch {
            val result = repository.register(nama, email, phone, password)

            when (result) {
                is ApiResult.Success -> {
                    sessionHandler.clearToken()
                    regNameInput.text?.clear()
                    regEmailInput.text?.clear()
                    regPhoneInput.text?.clear()
                    regPasswordInput.text?.clear()
                    regConfirmInput.text?.clear()
                    regTermsCheck.isChecked = false
                    SiagaMotion.morphButtonSuccess(regSubmitButton, getString(R.string.motion_cta_success_saved)) {
                        SiagaMotion.morphButtonErrorReset(regSubmitButton, getString(R.string.auth_reg_btn_submit))
                        setAuthMode(register = false)
                        loginEmailInput.setText(email)
                        loginPasswordInput.text?.clear()
                        loginSuccessBanner.visibility = View.VISIBLE
                        loginSuccessText.text = getString(R.string.auth_register_success_banner)
                        val dialog = AlertDialog.Builder(this@MainActivity)
                            .setTitle(R.string.auth_register_success_dialog_title)
                            .setMessage(R.string.auth_register_success_dialog_body)
                            .setPositiveButton(R.string.auth_btn_go_login) { _, _ ->
                                loginPasswordInput.requestFocus()
                            }
                            .create()
                        SiagaMotion.showDialogAsymmetric(dialog)
                    }
                }
                is ApiResult.ValidationError -> {
                    SiagaMotion.morphButtonErrorReset(regSubmitButton, getString(R.string.auth_reg_btn_submit))
                    val details = result.fields.values.flatten().joinToString("\n")
                    regServerErrorText.visibility = View.VISIBLE
                    regServerErrorText.text = details.ifBlank { result.message }
                }
                is ApiResult.Unauthorized -> {
                    SiagaMotion.morphButtonErrorReset(regSubmitButton, getString(R.string.auth_reg_btn_submit))
                    regServerErrorText.visibility = View.VISIBLE
                    regServerErrorText.text = result.message
                }
                is ApiResult.Failure -> {
                    SiagaMotion.morphButtonErrorReset(regSubmitButton, getString(R.string.auth_reg_btn_submit))
                    regServerErrorText.visibility = View.VISIBLE
                    regServerErrorText.text =
                        "${result.message}\nServer: ${sessionHandler.readBaseUrl()} (ketuk untuk ubah IP)"
                    regServerErrorText.setOnClickListener { openServerUrlDialog() }
                }
            }
        }
    }

    private fun openForgotPasswordDialog() {
        val intent = Intent(this, LupaKataSandiActivity::class.java).apply {
            val typed = loginEmailInput.text.toString().trim()
            if (typed.isNotEmpty()) {
                putExtra(LupaKataSandiActivity.EXTRA_INIT_EMAIL, typed)
            }
        }
        forgotPasswordLauncher.launch(intent)
    }

    private fun openServerUrlDialog() {
        val density = resources.displayMetrics.density
        val pad = (20 * density).roundToInt()
        val input = EditText(this).apply {
            setText(sessionHandler.readBaseUrl())
            hint = getString(R.string.login_server_url_hint)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
            minHeight = (48 * density).roundToInt()
        }
        val helper = TextView(this).apply {
            text = "HP hotspot: http://192.168.108.199:8000/api/\nEmulator Android: http://10.0.2.2:8000/api/\nUSB adb reverse: http://127.0.0.1:8000/api/"
            textSize = 12f
            setTextColor(ContextCompat.getColor(this@MainActivity, R.color.lapormas_ink_muted))
            setPadding(0, (8 * density).roundToInt(), 0, 0)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
            addView(input)
            addView(helper)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.profile_server_title)
            .setView(box)
            .setNeutralButton("Reset Default") { _, _ ->
                sessionHandler.saveBaseUrl(Config.BASE_URL)
            }
            .setNegativeButton(R.string.form_btn_cancel, null)
            .setPositiveButton("Simpan") { _, _ ->
                sessionHandler.saveBaseUrl(input.text.toString())
            }
            .show()
    }

    private fun openTermsDialog() {
        AlertDialog.Builder(this)
            .setTitle(R.string.auth_reg_terms_link)
            .setMessage(
                "Dengan mendaftar di LAPORMAS, pengguna setuju untuk mengirimkan laporan kejadian bencana yang benar, menyertakan lokasi yang akurat, dan tidak menyalahgunakan layanan pelaporan.",
            )
            .setPositiveButton(R.string.detail_btn_close, null)
            .show()
    }

    private fun showAuthenticatedHome() {
        isGuestMode = false
        loginRoot.visibility = View.GONE
        authenticatedShell.visibility = View.VISIBLE
        renderProfileMetadata()
        switchTab(HomeTab.BERANDA)
        runSplashDashboardEntranceIfNeeded()
        bmkgController.start(autoRequestPermission = true)
        mapController.refreshRoleVisibility()
        loadRemoteHomeData()
    }

    private fun configureSplashHeroSharedTransition() {
        window.sharedElementEnterTransition = TransitionSet().apply {
            addTransition(ChangeBounds())
            addTransition(ChangeTransform())
            addTransition(ChangeClipBounds())
            duration = 480L
            interpolator = FastOutSlowInInterpolator()
        }
    }

    private fun runSplashDashboardEntranceIfNeeded() {
        if (hasPlayedSplashEntrance) return
        hasPlayedSplashEntrance = true

        val fromSplashMorph = intent.getBooleanExtra(Config.EXTRA_FROM_SPLASH_MORPH, false)
        if (!fromSplashMorph || SiagaMotion.isReducedMotionEnabled(this)) return

        val startColor = ContextCompat.getColor(this, R.color.lapormas_splash_royal_blue)
        val endColor = ContextCompat.getColor(this, R.color.lapormas_hero_blue)
        heroReportCard.setCardBackgroundColor(startColor)
        ValueAnimator.ofObject(ArgbEvaluator(), startColor, endColor).apply {
            duration = 480L
            interpolator = FastOutSlowInInterpolator()
            addUpdateListener { anim ->
                heroReportCard.setCardBackgroundColor(anim.animatedValue as Int)
            }
            start()
        }

        val beranda = tabBerandaContainer as? ViewGroup ?: return
        val density = resources.displayMetrics.density
        val slideOffsetPx = 18f * density
        val staggerInterpolator = DecelerateInterpolator(1.3f)
        var order = 0
        for (i in 0 until beranda.childCount) {
            val child = beranda.getChildAt(i)
            if (child === heroReportCard || child.visibility != View.VISIBLE) continue
            child.alpha = 0f
            child.translationY = slideOffsetPx
            child.animate()
                .alpha(1f)
                .translationY(0f)
                .setStartDelay(90L + order * 45L)
                .setDuration(300L)
                .setInterpolator(staggerInterpolator)
                .start()
            order++
        }
    }

    private fun enterGuestDashboard() {
        isGuestMode = true
        isReportsOffline = false
        loginRoot.visibility = View.GONE
        authenticatedShell.visibility = View.VISIBLE
        if (cachedCategories.isEmpty()) {
            cachedCategories = defaultCategoriesFallback()
        }
        renderProfileMetadata()
        switchTab(HomeTab.BERANDA)
        bmkgController.start(autoRequestPermission = true)
        mapController.refreshRoleVisibility()
        val items = if (localGuestReports.isEmpty()) {
            defaultShowcaseReports()
        } else {
            localGuestReports + defaultShowcaseReports()
        }
        renderHomeState(ReportFilterHelper.buildReadyState(items, totalServer = items.size))
    }

    private fun renderProfileMetadata() {
        if (isGuestMode) {
            homeGreetingLabel.text = getString(R.string.home_greeting_default)
            homeCreateReportButton.visibility = View.VISIBLE
            homeEmptyCreateButton.visibility = View.VISIBLE
            homeStaffNotice.visibility = View.GONE
            monitoringAdminPanel.visibility = View.GONE
            liquidNavShowCenterLapor = true
            profileReporterName.text = getString(R.string.profil_default_name)
            profileReporterEmail.text = getString(R.string.profil_default_email)
            profileReporterPhone.text = getString(R.string.profil_default_phone)
            profileAvatarImage.tag = null
            profileAvatarImage.setImageResource(R.drawable.ic_profil_person_placeholder)
            homeProfileAvatar.setImageResource(R.drawable.ic_profile_placeholder)
            logoutButton.setText(R.string.profil_btn_exit)
            bmkgController.refreshStaffVisibility()
            mapController.refreshRoleVisibility()
            return
        }

        logoutButton.setText(R.string.profil_btn_exit)
        val profile = sessionHandler.readUserProfile()
        val reporterName = profile?.nama ?: sessionHandler.readReporterName()
        homeGreetingLabel.text = if (reporterName.isNullOrBlank()) {
            getString(R.string.home_greeting_default)
        } else {
            getString(R.string.home_greeting_format, reporterName)
        }

        val isCitizen = (profile?.peran ?: ROLE_MASYARAKAT) == ROLE_MASYARAKAT
        homeCreateReportButton.visibility = if (isCitizen) View.VISIBLE else View.GONE
        homeEmptyCreateButton.visibility = if (isCitizen) View.VISIBLE else View.GONE
        homeStaffNotice.visibility = if (isCitizen) View.GONE else View.VISIBLE
        liquidNavShowCenterLapor = isCitizen

        profileReporterName.text = reporterName ?: getString(R.string.profil_default_name)
        profileReporterEmail.text = profile?.email ?: getString(R.string.profil_default_email)
        profileReporterPhone.text = profile?.noHp?.takeIf { it.isNotBlank() } ?: getString(R.string.profil_default_phone)
        loadProfileAvatarIfNeeded(profile?.fotoProfil)
        bmkgController.refreshStaffVisibility()
        mapController.refreshRoleVisibility()
    }

    private fun loadProfileAvatarIfNeeded(rawAvatarUrl: String?) {
        val trimmed = rawAvatarUrl?.trim()?.takeIf { it.isNotEmpty() }
        if (trimmed == null) {
            if (profileAvatarImage.tag != null) {
                profileAvatarImage.tag = null
                profileAvatarImage.setImageResource(R.drawable.ic_profil_person_placeholder)
                homeProfileAvatar.setImageResource(R.drawable.ic_profile_placeholder)
            }
            return
        }
        if (profileAvatarImage.tag == trimmed) return
        val origin = sessionHandler.readBaseUrl().removeSuffix("/api/").removeSuffix("/api")
        val fullUrl = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
            trimmed
        } else {
            val clean = trimmed.trimStart('/')
            if (clean.startsWith("storage/")) "$origin/$clean" else "$origin/storage/$clean"
        }
        profileAvatarImage.tag = trimmed
        lifecycleScope.launch {
            val imgRes = bmkgRepository.fetchImageWithMeta(fullUrl)
            if (imgRes is ApiResult.Success) {
                val bmp = BitmapFactory.decodeByteArray(imgRes.data.first, 0, imgRes.data.first.size)
                if (bmp != null) {
                    profileAvatarImage.setImageBitmap(bmp)
                    homeProfileAvatar.setImageBitmap(bmp)
                }
            }
        }
    }

    private fun switchTab(tab: HomeTab) {
        currentTab = tab
        headerBerandaRow.visibility = if (tab == HomeTab.BERANDA) View.VISIBLE else View.GONE
        headerPetaRow.visibility = if (tab == HomeTab.PETA) View.VISIBLE else View.GONE
        headerLaporanRow.visibility = if (tab == HomeTab.LAPORAN) View.VISIBLE else View.GONE
        headerProfilRow.visibility = if (tab == HomeTab.PROFIL) View.VISIBLE else View.GONE
        tabBerandaContainer.visibility = if (tab == HomeTab.BERANDA) View.VISIBLE else View.GONE
        tabPetaContainer.visibility = if (tab == HomeTab.PETA) View.VISIBLE else View.GONE
        tabLaporanContainer.visibility = if (tab == HomeTab.LAPORAN) View.VISIBLE else View.GONE
        tabProfilContainer.visibility = if (tab == HomeTab.PROFIL) View.VISIBLE else View.GONE
        updateBottomNavSelection(tab)
        homeScrollView.scrollTo(0, 0)

        when (tab) {
            HomeTab.LAPORAN -> renderFilteredReports()
            HomeTab.PETA -> mapController.onTabOpened()
            else -> Unit
        }
    }

    private fun updateBottomNavSelection(activeTab: HomeTab) {
        liquidNavSelectedIndex = when (activeTab) {
            HomeTab.BERANDA -> 0
            HomeTab.PETA -> 1
            HomeTab.LAPORAN -> 2
            HomeTab.PROFIL -> 3
        }
    }

    private fun loadRemoteHomeData() {
        isReportsOffline = false
        renderHomeState(HomeContentState.Loading)

        lifecycleScope.launch {
            val profileDeferred = async { repository.fetchProfile() }
            val categoriesDeferred = async { repository.fetchCategories() }
            val reportsDeferred = async { repository.fetchReports() }

            val profileRes = profileDeferred.await()
            val categoriesRes = categoriesDeferred.await()
            val reportsRes = reportsDeferred.await()

            if (profileRes is ApiResult.Unauthorized ||
                categoriesRes is ApiResult.Unauthorized ||
                reportsRes is ApiResult.Unauthorized
            ) {
                handleUnauthorized()
                return@launch
            }

            if (profileRes is ApiResult.Success) {
                sessionHandler.updateUserProfile(profileRes.data)
                renderProfileMetadata()
            }

            if (categoriesRes is ApiResult.Success) {
                cachedCategories = categoriesRes.data
                refreshCategoryFilterSpinner()
            } else if (cachedCategories.isEmpty()) {
                cachedCategories = defaultCategoriesFallback()
                refreshCategoryFilterSpinner()
            }

            when (reportsRes) {
                is ApiResult.Success -> {
                    isReportsOffline = false
                    val state = ReportFilterHelper.buildReadyState(
                        reports = reportsRes.data.items,
                        totalServer = reportsRes.data.total,
                    )
                    renderHomeState(state)
                }

                is ApiResult.ValidationError -> {
                    isReportsOffline = false
                    renderHomeState(HomeContentState.Error(reportsRes.message))
                }
                is ApiResult.Unauthorized -> handleUnauthorized()
                is ApiResult.Failure -> {
                    isReportsOffline = true
                    val fallback = defaultShowcaseReports()
                    renderHomeState(ReportFilterHelper.buildReadyState(fallback, totalServer = fallback.size))
                }
            }
        }
    }

    private fun refreshCategoryFilterSpinner() {
        val names = buildList {
            add(getString(R.string.reports_filter_category_all))
            val allCats = (cachedCategories.map { it.nama } + cachedReports.map { it.kategori })
                .filter { it.isNotBlank() }
                .distinct()
                .sorted()
            addAll(allCats)
        }
        isBindingCategorySpinner = true
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_item, names).apply {
            setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        }
        spinnerFilterCategory.adapter = adapter
        val idx = activeCategoryFilter?.let { current -> names.indexOfFirst { it.equals(current, true) } } ?: 0
        spinnerFilterCategory.setSelection(idx.coerceAtLeast(0), false)
        isBindingCategorySpinner = false
    }

    private fun handleUnauthorized() {
        sessionHandler.clearToken()
        cachedReports = emptyList()
        cachedCategories = emptyList()
        showLoginScreen(getString(R.string.auth_session_expired))
    }

    private fun renderHomeState(state: HomeContentState) {
        currentHomeState = state
        when (state) {
            HomeContentState.Loading -> {
                homeLoadingPanel.visibility = View.VISIBLE
                homeErrorPanel.visibility = View.GONE
                homeEmptyPanel.visibility = View.GONE
                recentReportsContainer.visibility = View.GONE
                seeAllReportsButton.visibility = View.GONE
                renderFilteredReports()
            }

            HomeContentState.Empty -> {
                cachedReports = emptyList()
                renderSummary(RingkasanLaporan())
                homeLoadingPanel.visibility = View.GONE
                homeErrorPanel.visibility = View.GONE
                homeEmptyPanel.visibility = View.VISIBLE
                recentReportsContainer.visibility = View.GONE
                seeAllReportsButton.visibility = View.GONE
                refreshCategoryFilterSpinner()
                renderFilteredReports()
            }

            is HomeContentState.Ready -> {
                cachedReports = state.allReports
                renderSummary(state.summary)
                homeLoadingPanel.visibility = View.GONE
                homeErrorPanel.visibility = View.GONE
                homeEmptyPanel.visibility = View.GONE
                recentReportsContainer.visibility = View.VISIBLE
                seeAllReportsButton.visibility = View.VISIBLE
                laporanAdapter.renderCompactCards(recentReportsContainer, state.recentReports)
                refreshCategoryFilterSpinner()
                renderFilteredReports()
                mapController.updateReports(state.allReports)
            }

            is HomeContentState.Error -> {
                homeLoadingPanel.visibility = View.GONE
                homeErrorPanel.visibility = View.VISIBLE
                homeEmptyPanel.visibility = View.GONE
                recentReportsContainer.visibility = View.GONE
                homeErrorMessage.text = state.message
                homeRetryButton.requestFocus()
                renderFilteredReports()
            }
        }
    }

    private fun renderSummary(summary: RingkasanLaporan) {
        SiagaMotion.rollInt(summaryWaitingCount, summary.menunggu)
        SiagaMotion.rollInt(summaryNeedInfoCount, summary.perluInfo)
        SiagaMotion.rollInt(profilStatTotalCount, summary.total)
        SiagaMotion.rollInt(profilStatResolvedCount, summary.selesai)

        if (isStaffAccount()) {
            monitoringAdminPanel.visibility = View.VISIBLE
            monitoringNeedInfoPill.text = "Perlu Info: ${summary.perluInfo}"
            monitoringVerifiedPill.text = "Terverifikasi: ${summary.diverifikasi}"
            monitoringRejectedPill.text = "Ditolak: ${summary.ditolak}"
            monitoringCategoryBreakdownText.text = if (summary.perKategori.isEmpty()) {
                "Belum ada kategori tercatat."
            } else {
                summary.perKategori.entries.joinToString(" | ") { "${it.key}: ${it.value}" }
            }
        } else {
            monitoringAdminPanel.visibility = View.GONE
        }
    }

    private fun renderFilteredReports() {
        (allReportsContainer.parent as? ViewGroup)?.let { SiagaMotion.beginSmoothReflow(it) }
        laporanOfflineBanner.visibility = if (isReportsOffline) View.VISIBLE else View.GONE

        when (val state = currentHomeState) {
            HomeContentState.Loading -> {
                laporanSearchAndFilterGroup.visibility = View.VISIBLE
                laporanLoadingPanel.visibility = View.VISIBLE
                laporanEmptyPanel.visibility = View.GONE
                laporanErrorPanel.visibility = View.GONE
                reportsEmptyText.visibility = View.GONE
                allReportsContainer.visibility = View.GONE
                return
            }

            HomeContentState.Empty -> {
                laporanSearchAndFilterGroup.visibility = View.GONE
                laporanLoadingPanel.visibility = View.GONE
                laporanEmptyPanel.visibility = View.VISIBLE
                laporanErrorPanel.visibility = View.GONE
                reportsEmptyText.visibility = View.GONE
                allReportsContainer.visibility = View.GONE
                return
            }

            is HomeContentState.Error -> {
                laporanSearchAndFilterGroup.visibility = View.GONE
                laporanLoadingPanel.visibility = View.GONE
                laporanEmptyPanel.visibility = View.GONE
                laporanErrorPanel.visibility = View.VISIBLE
                laporanErrorSubtitle.text = state.message.ifBlank { getString(R.string.reports_error_state_desc) }
                reportsEmptyText.visibility = View.GONE
                allReportsContainer.visibility = View.GONE
                return
            }

            is HomeContentState.Ready -> {
                laporanSearchAndFilterGroup.visibility = View.VISIBLE
                laporanLoadingPanel.visibility = View.GONE
                laporanEmptyPanel.visibility = View.GONE
                laporanErrorPanel.visibility = View.GONE
            }
        }

        val query = reportsSearchInput.text?.toString().orEmpty()
        val filtered = ReportFilterHelper.filterReports(
            reports = cachedReports,
            statusFilter = activeStatusFilter,
            query = query,
            categoryFilter = activeCategoryFilter,
            periodFilter = activePeriodFilter,
        )
        if (filtered.isEmpty()) {
            reportsEmptyText.visibility = View.VISIBLE
            allReportsContainer.visibility = View.GONE
        } else {
            reportsEmptyText.visibility = View.GONE
            allReportsContainer.visibility = View.VISIBLE
            laporanAdapter.renderDetailCards(allReportsContainer, filtered)
        }
    }

    private fun defaultCategoriesFallback(): List<KategoriLaporan> = listOf(
        KategoriLaporan(1L, "Banjir"),
        KategoriLaporan(2L, "Gempa Bumi"),
        KategoriLaporan(3L, "Tanah Longsor"),
        KategoriLaporan(4L, "Pohon Tumbang"),
        KategoriLaporan(5L, "Kebakaran"),
    )

    private fun defaultShowcaseReports(): List<Laporan> = listOf(
        Laporan(
            id = 101L,
            noLaporan = "LPM-2026-001",
            judul = "Banjir Genangan 1",
            deskripsi = "Genangan air di badan jalan akibat curah hujan tinggi dan saluran drainase meluap.",
            kategori = "Banjir",
            lokasi = "Jl. Sudirman No. 45, Jakarta Selatan",
            status = StatusLaporan.MENUNGGU,
            tanggal = "2 jam lalu",
            idKategori = 1L,
            lintang = -6.2246,
            bujur = 106.8096,
            waktuKejadian = "2 jam lalu",
        ),
        Laporan(
            id = 102L,
            noLaporan = "LPM-2026-002",
            judul = "Pohon Tumbang M",
            deskripsi = "Pohon tumbang menutup sebagian lajur jalan dan membutuhkan evakuasi petugas lapangan.",
            kategori = "Pohon Tumbang",
            lokasi = "Jl. Melati Raya, Bandung",
            status = StatusLaporan.DIPROSES,
            tanggal = "5 jam lalu",
            idKategori = 4L,
            lintang = -6.9147,
            bujur = 107.6098,
            waktuKejadian = "5 jam lalu",
        ),
        Laporan(
            id = 103L,
            noLaporan = "LPM-2026-003",
            judul = "Kebakaran Lahan Kosong",
            deskripsi = "Titik api di lahan kosong telah dipadamkan dan didinginkan oleh tim pemadam.",
            kategori = "Kebakaran",
            lokasi = "Kec. Sukmajaya, Depok",
            status = StatusLaporan.SELESAI,
            tanggal = "1 hari lalu",
            idKategori = 5L,
            lintang = -6.4025,
            bujur = 106.8353,
            waktuKejadian = "1 hari lalu",
        ),
        Laporan(
            id = 104L,
            noLaporan = "LPM-2026-004",
            judul = "Drainase Meluap",
            deskripsi = "Saluran air meluap di persimpangan utama saat hujan deras berlangsung.",
            kategori = "Banjir",
            lokasi = "Kel. Tebet Barat, Jakarta Selatan",
            status = StatusLaporan.MENUNGGU,
            tanggal = "2 hari lalu",
            idKategori = 1L,
            lintang = -6.2341,
            bujur = 106.8492,
            waktuKejadian = "2 hari lalu",
        ),
        Laporan(
            id = 105L,
            noLaporan = "LPM-2026-005",
            judul = "Retakan Tebing Pemukiman",
            deskripsi = "Mohon kirimkan foto tambahan kondisi tebing untuk verifikasi lanjutan.",
            kategori = "Tanah Longsor",
            lokasi = "Kec. Lembang, Bandung Barat",
            status = StatusLaporan.PERLU_INFO,
            tanggal = "3 hari lalu",
            idKategori = 3L,
            lintang = -6.8117,
            bujur = 107.6175,
            waktuKejadian = "3 hari lalu",
        ),
        Laporan(
            id = 106L,
            noLaporan = "LPM-2026-006",
            judul = "Longsor Tebing Jalan Raya",
            deskripsi = "Material longsor menutup sebagian bahu jalan raya dan telah diverifikasi petugas.",
            kategori = "Tanah Longsor",
            lokasi = "Kec. Cisarua, Kab. Bogor",
            status = StatusLaporan.DIVERIFIKASI,
            tanggal = "12 Mei 2024",
            idKategori = 3L,
            lintang = -6.6789,
            bujur = 106.9296,
            waktuKejadian = "2 hari lalu",
        ),
    )

    private fun openInformasiCuacaActivity() {
        informasiCuacaLauncher.launch(Intent(this, InformasiCuacaActivity::class.java))
    }

    private fun openTitikRawanTerdekatActivity() {
        val coords = bmkgController.currentCoordinatesOrNull()
        val intent = Intent(this, TitikRawanTerdekatActivity::class.java).apply {
            putExtra(
                TitikRawanTerdekatActivity.EXTRA_HAZARD_ZONES,
                ArrayList(mapController.currentVerifiedHazards()),
            )
            putExtra(
                TitikRawanTerdekatActivity.EXTRA_EVAC_POINTS,
                ArrayList(mapController.currentEvakuasiPoints()),
            )
            if (coords != null) {
                putExtra(TitikRawanTerdekatActivity.EXTRA_USER_LAT, coords.first)
                putExtra(TitikRawanTerdekatActivity.EXTRA_USER_LON, coords.second)
            }
        }
        startActivity(intent)
    }

    private fun openPeringatanDiniActivity() {
        val coords = bmkgController.currentCoordinatesOrNull()
        val intent = Intent(this, PeringatanDiniActivity::class.java).apply {
            putExtra(
                PeringatanDiniActivity.EXTRA_WARNINGS,
                ArrayList(bmkgController.currentEvaluatedWarnings()),
            )
            putExtra(
                PeringatanDiniActivity.EXTRA_GUEST_MODE,
                isGuestMode || sessionHandler.readToken().isNullOrBlank(),
            )
            if (coords != null) {
                putExtra(PeringatanDiniActivity.EXTRA_LAT, coords.first)
                putExtra(PeringatanDiniActivity.EXTRA_LON, coords.second)
            }
        }
        peringatanDiniLauncher.launch(intent)
    }

    private fun openInformasiEvakuasiActivity(overrideLat: Double? = null, overrideLon: Double? = null) {
        val coords = if (overrideLat != null && overrideLon != null) {
            overrideLat to overrideLon
        } else {
            bmkgController.currentCoordinatesOrNull()
        }
        val intent = Intent(this, InformasiEvakuasiActivity::class.java).apply {
            putExtra(
                InformasiEvakuasiActivity.EXTRA_EVAC_POINTS,
                ArrayList(mapController.currentEvakuasiPoints()),
            )
            putExtra(
                InformasiEvakuasiActivity.EXTRA_HAZARD_ZONES,
                ArrayList(mapController.currentVerifiedHazards()),
            )
            putExtra(
                InformasiEvakuasiActivity.EXTRA_GUEST_MODE,
                isGuestMode || sessionHandler.readToken().isNullOrBlank(),
            )
            if (coords != null) {
                putExtra(InformasiEvakuasiActivity.EXTRA_USER_LAT, coords.first)
                putExtra(InformasiEvakuasiActivity.EXTRA_USER_LON, coords.second)
            }
        }
        startActivity(intent)
    }

    private fun openCreateReportDialog(preselectedCategory: String? = null) {
        val intent = Intent(this, BuatLaporanActivity::class.java).apply {
            putExtra(BuatLaporanActivity.EXTRA_GUEST_MODE, isGuestMode || sessionHandler.readToken().isNullOrBlank())
            bmkgController.currentCoordinatesOrNull()?.let { (lat, lon) ->
                putExtra(BuatLaporanActivity.EXTRA_INIT_LAT, lat)
                putExtra(BuatLaporanActivity.EXTRA_INIT_LON, lon)
            }
            preselectedCategory?.let {
                putExtra(BuatLaporanActivity.EXTRA_PRESELECTED_CATEGORY, it)
            }
        }
        createReportLauncher.launch(intent)
    }

    private fun openEditReportActivity(report: Laporan) {
        val intent = Intent(this, UbahLaporanActivity::class.java).apply {
            putExtra(UbahLaporanActivity.EXTRA_REPORT_ID, report.id)
            putExtra(UbahLaporanActivity.EXTRA_CATEGORY_ID, report.idKategori)
            putExtra(UbahLaporanActivity.EXTRA_CATEGORY_NAME, report.kategori)
            putExtra(UbahLaporanActivity.EXTRA_TITLE, report.judul)
            putExtra(UbahLaporanActivity.EXTRA_DESC, report.deskripsi)
            putExtra(UbahLaporanActivity.EXTRA_LOCATION, report.lokasi)
            putExtra(
                UbahLaporanActivity.EXTRA_GUEST_MODE,
                isGuestMode || sessionHandler.readToken().isNullOrBlank() || report.id in 101L..199L,
            )
            report.lintang?.let { putExtra(UbahLaporanActivity.EXTRA_LAT, it) }
            report.bujur?.let { putExtra(UbahLaporanActivity.EXTRA_LON, it) }
            report.waktuKejadian?.let { putExtra(UbahLaporanActivity.EXTRA_INCIDENT_TIME, it) }
            putStringArrayListExtra(UbahLaporanActivity.EXTRA_PHOTO_URLS, ArrayList(report.fotoUrls))
        }
        editReportLauncher.launch(intent)
    }

    private fun openReportDetailDialog(
        summaryReport: Laporan,
        sharedView: View? = null,
        isReadOnlyPublic: Boolean = false,
    ) {
        val intent = Intent(this, DetailLaporanActivity::class.java).apply {
            putExtra(Config.EXTRA_LAPORAN, summaryReport)
            putExtra(
                DetailLaporanActivity.EXTRA_GUEST_MODE,
                isGuestMode || sessionHandler.readToken().isNullOrBlank(),
            )
            putExtra(DetailLaporanActivity.EXTRA_READ_ONLY_PUBLIC, isReadOnlyPublic)
        }
        SiagaMotion.launchWithSharedElement(
            activity = this,
            intent = intent,
            sharedView = sharedView,
            transitionName = "report_shared_${summaryReport.id}",
            launcher = detailReportLauncher,
        )
    }

    private fun openEditProfileDialog() {
        val current = sessionHandler.readUserProfile() ?: Pengguna(
            id = 0L,
            nama = profileReporterName.text.toString(),
            email = profileReporterEmail.text.toString(),
            noHp = profileReporterPhone.text.toString(),
            peran = if (isGuestMode) "tamu" else ROLE_MASYARAKAT,
        )
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_edit_profil, null)
        val nameInput = view.findViewById<EditText>(R.id.inputEditProfileName)
        val phoneInput = view.findViewById<EditText>(R.id.inputEditProfilePhone)
        val errView = view.findViewById<TextView>(R.id.editProfileError)

        nameInput.setText(current.nama)
        phoneInput.setText(current.noHp.orEmpty())

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.profil_menu_edit)
            .setView(view)
            .setNegativeButton(R.string.form_btn_cancel, null)
            .setPositiveButton("Simpan", null)
            .create()

        dialog.setOnShowListener {
            val saveBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            saveBtn.setOnClickListener {
                val nama = nameInput.text.toString().trim()
                val noHp = phoneInput.text.toString().trim().takeIf { it.isNotEmpty() }
                if (nama.length < 2) {
                    errView.visibility = View.VISIBLE
                    errView.setText(R.string.error_auth_name_required)
                    return@setOnClickListener
                }
                errView.visibility = View.GONE
                if (isGuestMode || sessionHandler.readToken().isNullOrBlank()) {
                    profileReporterName.text = nama
                    if (!noHp.isNullOrBlank()) profileReporterPhone.text = noHp
                    dialog.dismiss()
                    return@setOnClickListener
                }
                saveBtn.isEnabled = false
                lifecycleScope.launch {
                    val res = repository.updateProfile(nama, noHp)
                    saveBtn.isEnabled = true
                    when (res) {
                        is ApiResult.Success -> {
                            sessionHandler.updateUserProfile(res.data)
                            renderProfileMetadata()
                            dialog.dismiss()
                        }

                        is ApiResult.Unauthorized -> {
                            dialog.dismiss()
                            handleUnauthorized()
                        }

                        is ApiResult.ValidationError -> {
                            errView.visibility = View.VISIBLE
                            errView.text = res.fields.values.flatten().firstOrNull() ?: res.message
                        }

                        is ApiResult.Failure -> {
                            errView.visibility = View.VISIBLE
                            errView.text = res.message
                        }
                    }
                }
            }
        }
        dialog.show()
    }

    private fun confirmDeleteReport(report: Laporan, onConfirmed: (() -> Unit)? = null) {
        val confirmView = LayoutInflater.from(this).inflate(R.layout.dialog_hapus_laporan, null)
        val descView = confirmView.findViewById<TextView>(R.id.deleteConfirmDescText)
        val cancelBtn = confirmView.findViewById<MaterialButton>(R.id.btnDeleteCancel)
        val confirmBtn = confirmView.findViewById<MaterialButton>(R.id.btnDeleteConfirm)

        descView.text = getString(R.string.delete_confirm_desc, report.judul)

        val confirmDialog = AlertDialog.Builder(this)
            .setView(confirmView)
            .create()
        confirmDialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        cancelBtn.setOnClickListener { confirmDialog.dismiss() }
        confirmBtn.setOnClickListener {
            confirmDialog.dismiss()
            onConfirmed?.invoke()
            performOptimisticDeleteWithUndo(report)
        }
        confirmDialog.show()
    }

    private fun performOptimisticDeleteWithUndo(report: Laporan) {
        val prevAll = cachedReports.toList()
        val prevGuest = localGuestReports.toList()

        localGuestReports.removeAll { it.id == report.id }
        val remaining = prevAll.filterNot { it.id == report.id }
        renderHomeState(ReportFilterHelper.buildReadyState(remaining, totalServer = remaining.size))

        var undone = false
        val snackbar = Snackbar.make(authenticatedShell, R.string.delete_snackbar_msg, Snackbar.LENGTH_LONG)
            .setAnchorView(bottomNav)
            .setBackgroundTint(ContextCompat.getColor(this, R.color.lapormas_offline_banner_bg))
            .setTextColor(ContextCompat.getColor(this, R.color.white))
            .setActionTextColor(ContextCompat.getColor(this, R.color.lapormas_offline_action))
            .setAction(R.string.delete_snackbar_undo) {
                undone = true
                localGuestReports.clear()
                localGuestReports.addAll(prevGuest)
                renderHomeState(ReportFilterHelper.buildReadyState(prevAll, totalServer = prevAll.size))
            }

        snackbar.addCallback(
            object : Snackbar.Callback() {
                override fun onDismissed(transientBottomBar: Snackbar?, event: Int) {
                    if (undone) return
                    val isRemoteReport = !isGuestMode &&
                        report.id !in 101L..199L &&
                        !sessionHandler.readToken().isNullOrBlank()
                    if (!isRemoteReport) return
                    lifecycleScope.launch {
                        when (val delRes = repository.deleteReport(report.id)) {
                            is ApiResult.Success -> loadRemoteHomeData()
                            is ApiResult.Unauthorized -> handleUnauthorized()
                            is ApiResult.ValidationError,
                            is ApiResult.Failure -> {
                                localGuestReports.clear()
                                localGuestReports.addAll(prevGuest)
                                renderHomeState(ReportFilterHelper.buildReadyState(prevAll, totalServer = prevAll.size))
                            }
                        }
                    }
                }
            },
        )
        snackbar.show()
    }

    private fun openChangePasswordDialog() {
        val intent = Intent(this, UbahKataSandiActivity::class.java).apply {
            putExtra(
                UbahKataSandiActivity.EXTRA_GUEST_MODE,
                isGuestMode || sessionHandler.readToken().isNullOrBlank(),
            )
        }
        changePasswordLauncher.launch(intent)
    }

    private fun openAboutScreen() {
        val intent = Intent(this, AboutActivity::class.java).apply {
            putExtra(Config.EXTRA_GUEST_MODE, isGuestMode)
        }
        aboutLauncher.launch(intent)
    }

    private fun openManageCategoriesDialog() {
        val labels = cachedCategories.map {
            val state = if (it.aktif) "Aktif" else "Nonaktif"
            "${it.nama} ($state)"
        }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle(R.string.profile_btn_manage_categories)
            .setItems(labels) { _, which ->
                val cat = cachedCategories[which]
                openUpsertCategoryDialog(existing = cat)
            }
            .setNeutralButton("Tambah Kategori") { _, _ ->
                openUpsertCategoryDialog(existing = null)
            }
            .setPositiveButton(R.string.detail_btn_close, null)
            .show()
    }

    private fun openUpsertCategoryDialog(existing: KategoriLaporan?) {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).roundToInt()
            setPadding(pad, pad, pad, pad)
        }
        val nameInput = EditText(this).apply {
            hint = "Nama kategori bencana"
            minHeight = (48 * resources.displayMetrics.density).roundToInt()
            setText(existing?.nama.orEmpty())
        }
        val descInput = EditText(this).apply {
            hint = "Keterangan (opsional)"
            minHeight = (48 * resources.displayMetrics.density).roundToInt()
            setText(existing?.keterangan.orEmpty())
        }
        val activeSwitch = SwitchMaterial(this).apply {
            text = "Kategori aktif digunakan pada form laporan"
            isChecked = existing?.aktif ?: true
            minHeight = (48 * resources.displayMetrics.density).roundToInt()
        }
        container.addView(nameInput)
        container.addView(descInput)
        container.addView(activeSwitch)

        AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Tambah Kategori" else "Ubah Kategori")
            .setView(container)
            .setNegativeButton(R.string.form_btn_cancel, null)
            .setPositiveButton("Simpan") { _, _ ->
                val nama = nameInput.text.toString().trim()
                if (nama.isNotEmpty()) {
                    lifecycleScope.launch {
                        val res = if (existing == null) {
                            repository.adminCreateCategory(nama, descInput.text.toString(), activeSwitch.isChecked)
                        } else {
                            repository.adminUpdateCategory(existing.id, nama, descInput.text.toString(), activeSwitch.isChecked)
                        }
                        if (res is ApiResult.Success) {
                            loadRemoteHomeData()
                        }
                    }
                }
            }
            .show()
    }

    private fun openManageUsersDialog() {
        lifecycleScope.launch {
            val res = repository.adminFetchUsers()
            when (res) {
                is ApiResult.Success -> {
                    val users = res.data
                    if (users.isEmpty()) {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle(R.string.profile_btn_manage_users)
                            .setMessage("Belum ada data pengguna dari server.")
                            .setPositiveButton(R.string.detail_btn_close, null)
                            .show()
                        return@launch
                    }
                    val labels = users.map {
                        val state = if (it.aktif) "Aktif" else "Nonaktif"
                        "${it.nama} (${it.peran} | $state)"
                    }.toTypedArray()
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle(R.string.profile_btn_manage_users)
                        .setItems(labels) { _, which ->
                            openEditUserRoleDialog(users[which])
                        }
                        .setPositiveButton(R.string.detail_btn_close, null)
                        .show()
                }

                is ApiResult.Unauthorized -> handleUnauthorized()
                is ApiResult.Failure -> {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle(R.string.profile_btn_manage_users)
                        .setMessage(res.message)
                        .setPositiveButton(R.string.detail_btn_close, null)
                        .show()
                }

                else -> Unit
            }
        }
    }

    private fun openEditUserRoleDialog(user: Pengguna) {
        val roles = arrayOf(ROLE_MASYARAKAT, ROLE_PETUGAS, ROLE_ADMIN)
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = (20 * resources.displayMetrics.density).roundToInt()
            setPadding(pad, pad, pad, pad)
        }
        val roleSpinner = Spinner(this).apply {
            minimumHeight = (48 * resources.displayMetrics.density).roundToInt()
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_item, roles).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            setSelection(roles.indexOf(user.peran.lowercase()).coerceAtLeast(0))
        }
        val activeSwitch = SwitchMaterial(this).apply {
            text = "Akun aktif"
            isChecked = user.aktif
            minHeight = (48 * resources.displayMetrics.density).roundToInt()
        }
        container.addView(roleSpinner)
        container.addView(activeSwitch)

        AlertDialog.Builder(this)
            .setTitle("${user.nama} (${user.email})")
            .setView(container)
            .setNegativeButton(R.string.form_btn_cancel, null)
            .setPositiveButton("Simpan") { _, _ ->
                val pickedRole = roleSpinner.selectedItem?.toString() ?: user.peran
                lifecycleScope.launch {
                    repository.adminUpdateUser(user.id, pickedRole, activeSwitch.isChecked)
                }
            }
            .show()
    }

    private fun performLogout() {
        if (isGuestMode) {
            showLoginScreen(errorMessage = null)
            return
        }
        logoutButton.isEnabled = false
        lifecycleScope.launch {
            repository.logout()
            sessionHandler.clearToken()
            startActivity(Intent(this@MainActivity, SplashActivity::class.java))
            finish()
        }
    }

    companion object {
        const val EXTRA_DESTINATION = Config.EXTRA_DESTINATION
        private const val ROLE_MASYARAKAT = "masyarakat"
        private const val ROLE_PETUGAS = "petugas"
        private const val ROLE_ADMIN = "admin"
    }
}
