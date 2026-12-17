package com.example.siaga.activities

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updateMargins
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.siaga.R
import com.example.siaga.adapters.LaporanAdapter
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.PhotoCompressionHelper
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.models.ApiResult
import com.example.siaga.models.Laporan
import com.example.siaga.models.RiwayatStatus
import com.example.siaga.models.StatusLaporan
import com.example.siaga.models.Tanggapan
import com.example.siaga.services.BmkgRepository
import com.example.siaga.services.SiagaRemoteRepository
import com.example.siaga.views.SiagaDisasterMapView
import com.example.siaga.views.SiagaMapPin
import com.example.siaga.views.ZoomableImageView
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

class DetailLaporanActivity : AppCompatActivity() {

    private data class TimelineDisplayStep(
        val title: String,
        val meta: String,
        val note: String,
        val nodeState: TimelineNodeState,
    )

    private enum class TimelineNodeState {
        DONE,
        NEED_INFO,
        ACTIVE_PROCESS,
        REJECTED,
        UPCOMING,
    }

    private lateinit var sessionHandler: SessionHandler
    private lateinit var repository: SiagaRemoteRepository
    private lateinit var bmkgRepository: BmkgRepository

    private lateinit var detailRoot: View
    private lateinit var detailTopBar: View
    private lateinit var detailScrollView: ScrollView
    private lateinit var detailBottomActionBar: View
    private lateinit var btnDetailBack: ImageButton
    private lateinit var btnDetailMore: ImageButton
    private lateinit var detailLoadingRow: View
    private lateinit var detailErrorBanner: TextView

    private lateinit var detailNeedInfoCard: View
    private lateinit var detailNeedInfoNote: TextView
    private lateinit var btnDetailNeedInfoComplete: MaterialButton

    private lateinit var detailPhotoSliderSection: View
    private lateinit var detailPhotoPager: HorizontalScrollView
    private lateinit var detailPhotosContainer: LinearLayout
    private lateinit var detailPhotoEmptyState: View
    private lateinit var detailPhotoFallbackThumb: ImageView
    private lateinit var detailPhotoDotsContainer: LinearLayout
    private lateinit var detailPhotoPrivacyNote: View

    private lateinit var detailHeaderSection: LinearLayout
    private lateinit var detailStatusCategoryRow: LinearLayout
    private lateinit var detailReportTitle: TextView
    private lateinit var detailStatusPill: View
    private lateinit var detailStatusIcon: ImageView
    private lateinit var detailReportStatus: TextView
    private lateinit var detailCategoryIcon: ImageView
    private lateinit var detailCategoryCode: TextView

    private lateinit var detailRejectedCard: View
    private lateinit var detailRejectedBadgeText: TextView
    private lateinit var detailRejectedExplanation: TextView

    private lateinit var detailTimeRow: View
    private lateinit var detailMetaDivider1: View
    private lateinit var detailReportTime: TextView
    private lateinit var detailReportLocation: TextView
    private lateinit var detailCoordsRow: View
    private lateinit var detailMapPreview: SiagaDisasterMapView
    private lateinit var detailOpenMapButton: View
    private lateinit var detailReportDate: TextView
    private lateinit var detailReportDesc: TextView

    private lateinit var detailAddDocSection: View
    private lateinit var detailToggleDocBtn: MaterialButton
    private lateinit var detailAddDocPrivacyRow: View
    private lateinit var detailDocPanel: View
    private lateinit var detailDocNoteInput: EditText
    private lateinit var btnPickDetailDocPhotos: MaterialButton
    private lateinit var detailDocPhotosPreview: TextView
    private lateinit var detailSendDocButton: MaterialButton

    private lateinit var detailTimelineContainer: LinearLayout
    private lateinit var detailCommentsContainer: LinearLayout
    private lateinit var detailCommentsEmpty: TextView
    private lateinit var detailCommentComposerCard: View
    private lateinit var detailCommentInput: EditText
    private lateinit var detailCommentError: TextView
    private lateinit var detailSendCommentButton: MaterialButton

    private lateinit var detailAdminPanel: View
    private lateinit var detailAdminNoteInput: EditText
    private lateinit var detailAdminPickOfficerBtn: MaterialButton
    private lateinit var detailAdminVerifyBtn: MaterialButton
    private lateinit var detailAdminNeedInfoBtn: MaterialButton
    private lateinit var detailAdminProcessBtn: MaterialButton
    private lateinit var detailAdminResolveBtn: MaterialButton
    private lateinit var detailAdminRejectBtn: MaterialButton
    private lateinit var detailCreateNewBtn: MaterialButton

    private lateinit var currentReport: Laporan
    private var isGuestMode: Boolean = false
    private var isShowcaseReport: Boolean = false
    private var isReadOnlyPublic: Boolean = false
    private var hasMutated: Boolean = false
    private var docPhotoUris: List<Uri> = emptyList()
    private var assignedOfficerId: Long? = null
    private var activePhotoIndex: Int = 0

    private val photoPickerLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(3),
    ) { uris ->
        docPhotoUris = uris.take(3)
        detailDocPhotosPreview.text = if (docPhotoUris.isEmpty()) {
            getString(R.string.form_photos_empty)
        } else {
            "${docPhotoUris.size} foto tambahan dipilih."
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_detail_laporan)

        sessionHandler = SessionHandler(this)
        repository = SiagaRemoteRepository(sessionHandler)
        bmkgRepository = BmkgRepository()

        val passed = readPassedReport()
        if (passed == null) {
            finish()
            return
        }
        currentReport = passed
        isGuestMode = intent.getBooleanExtra(EXTRA_GUEST_MODE, false)
        isShowcaseReport = currentReport.id in 101L..199L
        val ownerId = currentReport.idPengguna
        val currentUid = sessionHandler.getUserId()
        isReadOnlyPublic = intent.getBooleanExtra(EXTRA_READ_ONLY_PUBLIC, false) ||
            (ownerId != null && ownerId != currentUid && !isStaffAccount())

        bindViews()
        SiagaMotion.bindIncomingSharedElement(this, detailReportTitle)
        applyWindowInsets()
        setupListeners()
        bindReport(currentReport)

        if (!isGuestMode && !isShowcaseReport && !isReadOnlyPublic && !sessionHandler.readToken().isNullOrBlank()) {
            refreshDetail()
        }
    }

    @Suppress("DEPRECATION")
    private fun readPassedReport(): Laporan? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getSerializableExtra(Config.EXTRA_LAPORAN, Laporan::class.java)
        } else {
            intent.getSerializableExtra(Config.EXTRA_LAPORAN) as? Laporan
        }
    }

    private fun bindViews() {
        detailRoot = findViewById(R.id.detailRoot)
        detailTopBar = findViewById(R.id.detailTopBar)
        detailScrollView = findViewById(R.id.detailScrollView)
        detailBottomActionBar = findViewById(R.id.detailBottomActionBar)
        btnDetailBack = findViewById(R.id.btnDetailBack)
        btnDetailMore = findViewById(R.id.btnDetailMore)
        detailLoadingRow = findViewById(R.id.detailLoadingRow)
        detailErrorBanner = findViewById(R.id.detailErrorBanner)

        detailNeedInfoCard = findViewById(R.id.detailNeedInfoCard)
        detailNeedInfoNote = findViewById(R.id.detailNeedInfoNote)
        btnDetailNeedInfoComplete = findViewById(R.id.btnDetailNeedInfoComplete)

        detailPhotoSliderSection = findViewById(R.id.detailPhotoSliderSection)
        detailPhotoPager = findViewById(R.id.detailPhotoPager)
        detailPhotosContainer = findViewById(R.id.detailPhotosContainer)
        detailPhotoEmptyState = findViewById(R.id.detailPhotoEmptyState)
        detailPhotoFallbackThumb = findViewById(R.id.detailPhotoFallbackThumb)
        detailPhotoDotsContainer = findViewById(R.id.detailPhotoDotsContainer)
        detailPhotoPrivacyNote = findViewById(R.id.detailPhotoPrivacyNote)

        detailHeaderSection = findViewById(R.id.detailHeaderSection)
        detailStatusCategoryRow = findViewById(R.id.detailStatusCategoryRow)
        detailReportTitle = findViewById(R.id.detailReportTitle)
        detailStatusPill = findViewById(R.id.detailStatusPill)
        detailStatusIcon = findViewById(R.id.detailStatusIcon)
        detailReportStatus = findViewById(R.id.detailReportStatus)
        detailCategoryIcon = findViewById(R.id.detailCategoryIcon)
        detailCategoryCode = findViewById(R.id.detailCategoryCode)

        detailRejectedCard = findViewById(R.id.detailRejectedCard)
        detailRejectedBadgeText = findViewById(R.id.detailRejectedBadgeText)
        detailRejectedExplanation = findViewById(R.id.detailRejectedExplanation)

        detailTimeRow = findViewById(R.id.detailTimeRow)
        detailMetaDivider1 = findViewById(R.id.detailMetaDivider1)
        detailReportTime = findViewById(R.id.detailReportTime)
        detailReportLocation = findViewById(R.id.detailReportLocation)
        detailCoordsRow = findViewById(R.id.detailCoordsRow)
        detailMapPreview = findViewById(R.id.detailMapPreview)
        detailOpenMapButton = findViewById(R.id.detailOpenMapButton)
        detailReportDate = findViewById(R.id.detailReportDate)
        detailReportDesc = findViewById(R.id.detailReportDesc)

        detailAddDocSection = findViewById(R.id.detailAddDocSection)
        detailToggleDocBtn = findViewById(R.id.detailToggleDocBtn)
        detailAddDocPrivacyRow = findViewById(R.id.detailAddDocPrivacyRow)
        detailDocPanel = findViewById(R.id.detailDocPanel)
        detailDocNoteInput = findViewById(R.id.detailDocNoteInput)
        btnPickDetailDocPhotos = findViewById(R.id.btnPickDetailDocPhotos)
        detailDocPhotosPreview = findViewById(R.id.detailDocPhotosPreview)
        detailSendDocButton = findViewById(R.id.detailSendDocButton)

        detailTimelineContainer = findViewById(R.id.detailTimelineContainer)
        detailCommentsContainer = findViewById(R.id.detailCommentsContainer)
        detailCommentsEmpty = findViewById(R.id.detailCommentsEmpty)
        detailCommentComposerCard = findViewById(R.id.detailCommentComposerCard)
        detailCommentInput = findViewById(R.id.detailCommentInput)
        detailCommentError = findViewById(R.id.detailCommentError)
        detailSendCommentButton = findViewById(R.id.detailSendCommentButton)

        detailAdminPanel = findViewById(R.id.detailAdminPanel)
        detailAdminNoteInput = findViewById(R.id.detailAdminNoteInput)
        detailAdminPickOfficerBtn = findViewById(R.id.detailAdminPickOfficerBtn)
        detailAdminVerifyBtn = findViewById(R.id.detailAdminVerifyBtn)
        detailAdminNeedInfoBtn = findViewById(R.id.detailAdminNeedInfoBtn)
        detailAdminProcessBtn = findViewById(R.id.detailAdminProcessBtn)
        detailAdminResolveBtn = findViewById(R.id.detailAdminResolveBtn)
        detailAdminRejectBtn = findViewById(R.id.detailAdminRejectBtn)
        detailCreateNewBtn = findViewById(R.id.detailCreateNewBtn)
    }

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(detailRoot) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.ime())
            detailTopBar.updatePadding(top = bars.top)
            detailBottomActionBar.updatePadding(bottom = bars.bottom)
            val scrollBottom = if (detailBottomActionBar.visibility == View.VISIBLE) 0 else bars.bottom
            detailScrollView.updatePadding(bottom = scrollBottom)
            insets
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupListeners() {
        btnDetailBack.setOnClickListener { finishWithMutationIfAny() }
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    finishWithMutationIfAny()
                }
            },
        )

        btnDetailMore.setOnClickListener { anchor ->
            val popup = PopupMenu(this, anchor)
            if (!isGuestMode && !isShowcaseReport && !sessionHandler.readToken().isNullOrBlank()) {
                popup.menu.add(0, MENU_REFRESH, 0, R.string.detail_menu_refresh)
            }
            if (canEditOrDeleteCurrentReport()) {
                popup.menu.add(0, MENU_EDIT, 1, R.string.detail_menu_edit)
                popup.menu.add(0, MENU_DELETE, 2, R.string.detail_menu_delete)
            }
            if (popup.menu.size() == 0) {
                popup.menu.add(0, MENU_CLOSE, 0, R.string.detail_btn_close)
            }
            popup.setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    MENU_REFRESH -> {
                        refreshDetail()
                        true
                    }
                    MENU_EDIT -> {
                        returnActionResult(ACTION_EDIT_REPORT)
                        true
                    }
                    MENU_DELETE -> {
                        returnActionResult(ACTION_DELETE_REPORT)
                        true
                    }
                    else -> {
                        finishWithMutationIfAny()
                        true
                    }
                }
            }
            popup.show()
        }

        btnDetailNeedInfoComplete.setOnClickListener {
            detailAddDocSection.visibility = View.VISIBLE
            SiagaMotion.toggleSpringAccordion(
                sceneRoot = detailScrollView,
                contentView = detailDocPanel,
                chevronView = null,
                expanded = true,
            )
            detailScrollView.post {
                detailScrollView.smoothScrollTo(0, detailAddDocSection.top)
                detailDocNoteInput.requestFocus()
            }
        }

        detailToggleDocBtn.setOnClickListener {
            val nextExpanded = detailDocPanel.visibility != View.VISIBLE
            SiagaMotion.toggleSpringAccordion(
                sceneRoot = detailScrollView,
                contentView = detailDocPanel,
                chevronView = null,
                expanded = nextExpanded,
            )
        }

        btnPickDetailDocPhotos.setOnClickListener {
            photoPickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }

        detailSendDocButton.setOnClickListener { submitDocumentation() }
        detailSendCommentButton.setOnClickListener { submitComment() }

        detailAdminPickOfficerBtn.setOnClickListener { loadAndPickOfficer() }
        detailAdminVerifyBtn.setOnClickListener { submitAdminStatus(StatusLaporan.DIVERIFIKASI, 0) }
        detailAdminNeedInfoBtn.setOnClickListener { submitAdminStatus(StatusLaporan.PERLU_INFO, 3) }
        detailAdminProcessBtn.setOnClickListener { submitAdminStatus(StatusLaporan.DIPROSES, 0) }
        detailAdminResolveBtn.setOnClickListener { submitAdminStatus(StatusLaporan.SELESAI, 0) }
        detailAdminRejectBtn.setOnClickListener { submitAdminStatus(StatusLaporan.DITOLAK, 5) }

        detailCreateNewBtn.setOnClickListener {
            val resultIntent = Intent().apply {
                putExtra(EXTRA_ACTION, ACTION_CREATE_NEW_REPORT)
                putExtra(Config.EXTRA_PRESELECTED_CATEGORY, currentReport.kategori)
            }
            setResult(RESULT_OK, resultIntent)
            finish()
        }

        // Prevent horizontal drag inside mini map preview from being intercepted awkwardly by ScrollView.
        detailMapPreview.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> v.parent?.requestDisallowInterceptTouchEvent(true)
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> v.parent?.requestDisallowInterceptTouchEvent(false)
            }
            false
        }

        // Snap horizontal photo carousel cleanly to page boundaries and keep indicator dots synced.
        detailPhotoPager.setOnScrollChangeListener { _, scrollX, _, _, _ ->
            val pageWidth = detailPhotoPager.width
            if (pageWidth > 0 && currentReport.fotoUrls.size > 1) {
                val index = ((scrollX + pageWidth / 2f) / pageWidth).toInt()
                    .coerceIn(0, currentReport.fotoUrls.lastIndex)
                if (index != activePhotoIndex) {
                    activePhotoIndex = index
                    renderPhotoDots(currentReport.fotoUrls.size, activePhotoIndex)
                }
            }
        }
        detailPhotoPager.setOnTouchListener { _, event ->
            if (event.actionMasked == MotionEvent.ACTION_UP || event.actionMasked == MotionEvent.ACTION_CANCEL) {
                val pageWidth = detailPhotoPager.width
                if (pageWidth > 0 && currentReport.fotoUrls.size > 1) {
                    val targetPage = ((detailPhotoPager.scrollX + pageWidth / 2f) / pageWidth).toInt()
                        .coerceIn(0, currentReport.fotoUrls.lastIndex)
                    detailPhotoPager.post {
                        detailPhotoPager.smoothScrollTo(targetPage * pageWidth, 0)
                    }
                }
            }
            false
        }
    }

    private fun currentUserRole(): String =
        sessionHandler.readUserProfile()?.peran?.trim()?.lowercase().orEmpty().ifBlank { "masyarakat" }

    private fun isStaffAccount(): Boolean {
        val role = currentUserRole()
        return !isGuestMode && (role == "admin" || role == "petugas")
    }

    private fun canEditOrDeleteCurrentReport(): Boolean =
        !isReadOnlyPublic && currentReport.status == StatusLaporan.MENUNGGU && !isStaffAccount()

    private fun bindReport(report: Laporan) {
        currentReport = report
        val staff = isStaffAccount() && !isReadOnlyPublic
        val isRejected = report.status == StatusLaporan.DITOLAK
        val isNeedInfo = report.status == StatusLaporan.PERLU_INFO
        val density = resources.displayMetrics.density

        detailReportTitle.text = report.judul
        LaporanAdapter.bindStatusBadge(
            context = this,
            badge = detailReportStatus,
            status = report.status,
            pillContainer = detailStatusPill,
            statusIcon = detailStatusIcon,
        )
        if (isNeedInfo) {
            detailReportStatus.setText(R.string.detail_need_info_status_label)
            detailReportStatus.setTextColor(ContextCompat.getColor(this, R.color.lapormas_need_info_card_fg))
            detailStatusIcon.setImageResource(R.drawable.ic_info_circle_filled_teal)
        }
        detailCategoryIcon.setImageResource(LaporanAdapter.resolveLaporanSayaIconRes(report.kategori))
        detailCategoryCode.text = "${report.kategori} \u00B7 ${report.noLaporan}"

        btnDetailMore.visibility = if (
            !isReadOnlyPublic && (
                canEditOrDeleteCurrentReport() ||
                    (!isGuestMode && !isShowcaseReport && !sessionHandler.readToken().isNullOrBlank())
                )
        ) {
            View.VISIBLE
        } else {
            View.GONE
        }

        if (isNeedInfo && !staff && !isReadOnlyPublic) {
            detailNeedInfoCard.visibility = View.VISIBLE
            detailNeedInfoNote.text = extractAdminStatusNote(
                report = report,
                targetStatus = StatusLaporan.PERLU_INFO,
                fallbackRes = R.string.detail_need_info_banner_fallback,
            )
        } else {
            detailNeedInfoCard.visibility = View.GONE
        }

        (detailPhotoSliderSection.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
            val horizontalPx = if (isNeedInfo) (16 * density).roundToInt() else 0
            lp.marginStart = horizontalPx
            lp.marginEnd = horizontalPx
            lp.topMargin = if (isNeedInfo) (14 * density).roundToInt() else 0
            detailPhotoSliderSection.layoutParams = lp
        }
        if (isNeedInfo) {
            detailPhotoSliderSection.setBackgroundResource(R.drawable.bg_lapormas_card)
            detailPhotoSliderSection.clipToOutline = true
        } else {
            detailPhotoSliderSection.background = null
            detailPhotoSliderSection.clipToOutline = false
        }
        detailPhotoPrivacyNote.visibility = if (isNeedInfo) View.VISIBLE else View.GONE

        applyHeaderStatusOrder(isNeedInfo = isNeedInfo, density = density)

        if (isRejected) {
            detailRejectedCard.visibility = View.VISIBLE
            val rejectionNote = extractAdminStatusNote(
                report = report,
                targetStatus = StatusLaporan.DITOLAK,
                fallbackRes = R.string.detail_rejected_fallback_reason,
            )
            detailRejectedBadgeText.text = getString(R.string.detail_rejected_badge_default)
            detailRejectedExplanation.text = rejectionNote
        } else {
            detailRejectedCard.visibility = View.GONE
        }

        if (report.waktuKejadian.isNullOrBlank()) {
            detailTimeRow.visibility = View.GONE
            detailMetaDivider1.visibility = View.GONE
        } else {
            detailTimeRow.visibility = View.VISIBLE
            detailMetaDivider1.visibility = View.VISIBLE
            detailReportTime.text = report.waktuKejadian
        }

        detailReportLocation.text = report.lokasi
        detailReportDate.text = report.tanggal
        detailReportDesc.text = report.deskripsi

        if (report.lintang != null && report.bujur != null) {
            detailCoordsRow.visibility = View.VISIBLE
            detailMapPreview.setPins(
                listOf(
                    SiagaMapPin.IncidentPin(
                        reportId = report.id,
                        title = report.judul,
                        category = report.kategori,
                        status = report.status,
                        locationName = report.lokasi,
                        latitude = report.lintang,
                        longitude = report.bujur,
                    ),
                ),
                selectedKey = "incident_${report.id}",
            )
            detailMapPreview.focusOnCoordinate(report.lintang, report.bujur, zoom = 9.5f)
            detailOpenMapButton.setOnClickListener {
                val resultIntent = Intent().apply {
                    putExtra(EXTRA_ACTION, ACTION_OPEN_MAP)
                    putExtra(EXTRA_MAP_LAT, report.lintang)
                    putExtra(EXTRA_MAP_LON, report.bujur)
                    putExtra(EXTRA_REPORT_ID, report.id)
                }
                setResult(RESULT_OK, resultIntent)
                finish()
            }
        } else {
            detailCoordsRow.visibility = View.GONE
        }

        renderPhotos(report)

        val showAddDocByDefault = !isReadOnlyPublic && !staff && !isGuestMode && !isNeedInfo &&
            report.status != StatusLaporan.SELESAI &&
            report.status != StatusLaporan.DITOLAK
        detailAddDocSection.visibility = if (showAddDocByDefault) View.VISIBLE else View.GONE
        detailToggleDocBtn.visibility = if (isNeedInfo || isReadOnlyPublic) View.GONE else View.VISIBLE
        detailAddDocPrivacyRow.visibility = if (isNeedInfo || isReadOnlyPublic) View.GONE else View.VISIBLE
        if (!showAddDocByDefault) {
            detailDocPanel.visibility = View.GONE
        }

        detailCommentComposerCard.visibility = if (isReadOnlyPublic || isGuestMode) View.GONE else View.VISIBLE
        detailAdminPanel.visibility = if (staff && !isReadOnlyPublic) View.VISIBLE else View.GONE
        detailBottomActionBar.visibility = if (isRejected && !staff && !isReadOnlyPublic) View.VISIBLE else View.GONE
        detailBottomActionBar.post { ViewCompat.requestApplyInsets(detailRoot) }

        renderTimeline(report)
        renderComments(report)
    }

    private fun applyHeaderStatusOrder(isNeedInfo: Boolean, density: Float) {
        val currentParent = detailStatusPill.parent as? ViewGroup
        if (isNeedInfo) {
            if (currentParent !== detailHeaderSection) {
                currentParent?.removeView(detailStatusPill)
                detailHeaderSection.addView(detailStatusPill, 0)
            }
            (detailStatusPill.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                lp.bottomMargin = (10 * density).roundToInt()
                detailStatusPill.layoutParams = lp
            }
            (detailCategoryIcon.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.marginStart = 0
                detailCategoryIcon.layoutParams = lp
            }
        } else {
            if (currentParent !== detailStatusCategoryRow) {
                currentParent?.removeView(detailStatusPill)
                detailStatusCategoryRow.addView(detailStatusPill, 0)
            }
            (detailStatusPill.layoutParams as? LinearLayout.LayoutParams)?.let { lp ->
                lp.bottomMargin = 0
                detailStatusPill.layoutParams = lp
            }
            (detailCategoryIcon.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                lp.marginStart = (12 * density).roundToInt()
                detailCategoryIcon.layoutParams = lp
            }
        }
    }

    private fun extractAdminStatusNote(
        report: Laporan,
        targetStatus: StatusLaporan,
        @StringRes fallbackRes: Int,
    ): String {
        val fromHistory = report.riwayat
            .lastOrNull { StatusLaporan.dari(it.statusBaru) == targetStatus }
            ?.catatan
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        if (fromHistory != null) return fromHistory

        val fromAdminComment = report.tanggapan
            .lastOrNull { it.pemberiPeran.equals("admin", ignoreCase = true) || it.pemberiPeran.equals("petugas", ignoreCase = true) }
            ?.isi
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        return fromAdminComment ?: getString(fallbackRes)
    }

    private fun renderPhotos(report: Laporan) {
        val urls = report.fotoUrls
        detailPhotosContainer.removeAllViews()
        activePhotoIndex = 0

        if (urls.isEmpty()) {
            detailPhotoEmptyState.visibility = View.VISIBLE
            detailPhotoFallbackThumb.setImageResource(LaporanAdapter.resolveCategoryThumbRes(report.kategori))
            detailPhotoDotsContainer.visibility = View.GONE
            return
        }

        detailPhotoEmptyState.visibility = View.GONE
        if (urls.size > 1) {
            detailPhotoDotsContainer.visibility = View.VISIBLE
            renderPhotoDots(urls.size, 0)
        } else {
            detailPhotoDotsContainer.visibility = View.GONE
        }

        val origin = sessionHandler.readBaseUrl().removeSuffix("/api/").removeSuffix("/api")
        val density = resources.displayMetrics.density
        val pageWidth = resources.displayMetrics.widthPixels

        urls.forEachIndexed { index, raw ->
            val fullUrl = if (raw.startsWith("http://") || raw.startsWith("https://")) {
                raw
            } else {
                val clean = raw.trimStart('/')
                if (clean.startsWith("storage/")) "$origin/$clean" else "$origin/storage/$clean"
            }
            val slide = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(pageWidth, LinearLayout.LayoutParams.MATCH_PARENT)
                scaleType = ImageView.ScaleType.CENTER_CROP
                setBackgroundColor(ContextCompat.getColor(this@DetailLaporanActivity, R.color.lapormas_icon_box_bg))
                setImageResource(LaporanAdapter.resolveCategoryThumbRes(report.kategori))
                contentDescription = getString(R.string.detail_photo_counter_format, index + 1, urls.size)
            }
            detailPhotosContainer.addView(slide)

            lifecycleScope.launch {
                val imgRes = bmkgRepository.fetchImageWithMeta(fullUrl)
                if (imgRes is ApiResult.Success) {
                    val bmp = BitmapFactory.decodeByteArray(imgRes.data.first, 0, imgRes.data.first.size)
                    if (bmp != null) {
                        slide.setImageBitmap(bmp)
                        slide.setOnClickListener {
                            val zoomView = ZoomableImageView(this@DetailLaporanActivity).apply {
                                setImageBitmap(bmp)
                                minimumHeight = (300 * density).roundToInt()
                            }
                            AlertDialog.Builder(this@DetailLaporanActivity)
                                .setTitle(R.string.detail_photos_label)
                                .setView(zoomView)
                                .setPositiveButton(R.string.detail_btn_close, null)
                                .show()
                        }
                    }
                }
            }
        }
    }

    private fun renderPhotoDots(count: Int, activeIndex: Int) {
        detailPhotoDotsContainer.removeAllViews()
        val density = resources.displayMetrics.density
        for (i in 0 until count) {
            val isActive = i == activeIndex
            val size = ((if (isActive) 8 else 6) * density).roundToInt()
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(size, size).apply {
                    if (i > 0) marginStart = (6 * density).roundToInt()
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (isActive) 0xFFFFFFFF.toInt() else 0x88FFFFFF.toInt())
                }
            }
            detailPhotoDotsContainer.addView(dot)
        }
    }

    private fun renderTimeline(report: Laporan) {
        detailTimelineContainer.removeAllViews()
        val steps = buildTimelineSteps(report)
        val inflater = LayoutInflater.from(this)

        steps.forEachIndexed { index, step ->
            val row = inflater.inflate(R.layout.item_detail_timeline_step, detailTimelineContainer, false)
            val icon = row.findViewById<ImageView>(R.id.timelineNodeIcon)
            val connector = row.findViewById<View>(R.id.timelineConnectorLine)
            val contentCol = row.findViewById<View>(R.id.timelineContentCol)
            val titleView = row.findViewById<TextView>(R.id.timelineStepTitle)
            val metaView = row.findViewById<TextView>(R.id.timelineStepMeta)
            val noteView = row.findViewById<TextView>(R.id.timelineStepNote)
            val quoteBox = row.findViewById<View>(R.id.timelineQuoteBox)
            val quoteText = row.findViewById<TextView>(R.id.timelineQuoteText)

            titleView.text = step.title
            metaView.text = step.meta
            noteView.text = step.note

            when (step.nodeState) {
                TimelineNodeState.DONE -> {
                    icon.setImageResource(R.drawable.ic_check_circle_green)
                    titleView.setTextColor(ContextCompat.getColor(this, R.color.lapormas_ink_primary))
                    connector.setBackgroundColor(ContextCompat.getColor(this, R.color.lapormas_detail_timeline_done))
                }
                TimelineNodeState.NEED_INFO -> {
                    icon.setImageResource(R.drawable.ic_info_circle_filled_teal)
                    titleView.setTextColor(ContextCompat.getColor(this, R.color.lapormas_need_info_card_fg))
                    connector.setBackgroundColor(ContextCompat.getColor(this, R.color.lapormas_detail_timeline_muted))
                }
                TimelineNodeState.ACTIVE_PROCESS -> {
                    icon.setImageResource(R.drawable.ic_badge_wrench)
                    titleView.setTextColor(ContextCompat.getColor(this, R.color.lapormas_badge_process_fg))
                    connector.setBackgroundColor(ContextCompat.getColor(this, R.color.lapormas_detail_timeline_active))
                }
                TimelineNodeState.REJECTED -> {
                    icon.setImageResource(R.drawable.ic_close_circle_red)
                    titleView.setTextColor(ContextCompat.getColor(this, R.color.lapormas_detail_rejected_fg))
                    connector.setBackgroundColor(ContextCompat.getColor(this, R.color.lapormas_detail_timeline_muted))
                }
                TimelineNodeState.UPCOMING -> {
                    icon.setImageResource(R.drawable.ic_timeline_ring_muted)
                    titleView.setTextColor(ContextCompat.getColor(this, R.color.lapormas_ink_muted))
                    connector.setBackgroundColor(ContextCompat.getColor(this, R.color.lapormas_detail_timeline_muted))
                }
            }

            if (step.meta.isBlank()) {
                metaView.visibility = View.GONE
            } else {
                metaView.visibility = View.VISIBLE
            }
            if (step.nodeState == TimelineNodeState.NEED_INFO && step.note.isNotBlank()) {
                val trimmed = step.note.trim().trim('"')
                quoteBox.visibility = View.VISIBLE
                quoteText.text = "\"$trimmed\""
                noteView.visibility = View.GONE
            } else {
                quoteBox.visibility = View.GONE
                noteView.visibility = if (step.note.isBlank()) View.GONE else View.VISIBLE
            }

            val isLast = index == steps.lastIndex
            connector.visibility = if (isLast) View.INVISIBLE else View.VISIBLE
            if (isLast) {
                contentCol.updatePadding(bottom = 0)
            }
            detailTimelineContainer.addView(row)
        }
    }

    private fun buildTimelineSteps(report: Laporan): List<TimelineDisplayStep> {
        val result = mutableListOf<TimelineDisplayStep>()
        if (report.riwayat.isNotEmpty()) {
            report.riwayat.forEachIndexed { idx, item ->
                val mappedStatus = StatusLaporan.dari(item.statusBaru)
                val isLast = idx == report.riwayat.lastIndex
                val title = resolveTimelineStepTitle(
                    mappedStatus = mappedStatus,
                    isFirstRejectedEntry = idx == 0 && report.status == StatusLaporan.DITOLAK,
                )
                val actorSuffix = item.olehNama?.takeIf { it.isNotBlank() }
                    ?: item.olehPeran?.replaceFirstChar { it.uppercase() }
                val meta = if (actorSuffix != null) {
                    "${item.dibuatPada} \u00B7 $actorSuffix"
                } else {
                    item.dibuatPada
                }
                val nodeState = when {
                    mappedStatus == StatusLaporan.DITOLAK -> TimelineNodeState.REJECTED
                    mappedStatus == StatusLaporan.PERLU_INFO -> TimelineNodeState.NEED_INFO
                    isLast && mappedStatus == StatusLaporan.DIPROSES -> TimelineNodeState.ACTIVE_PROCESS
                    else -> TimelineNodeState.DONE
                }
                val defaultNote = when (mappedStatus) {
                    StatusLaporan.MENUNGGU -> getString(R.string.detail_submitted_note)
                    StatusLaporan.PERLU_INFO -> extractAdminStatusNote(
                        report = report,
                        targetStatus = StatusLaporan.PERLU_INFO,
                        fallbackRes = R.string.detail_need_info_banner_fallback,
                    )
                    else -> ""
                }
                result += TimelineDisplayStep(
                    title = title,
                    meta = meta,
                    note = item.catatan?.takeIf { it.isNotBlank() } ?: defaultNote,
                    nodeState = nodeState,
                )
            }
            appendUpcomingMilestones(result, report.status)
            return result
        }

        // Honest summary timeline when backend does not include riwayat_status entries.
        result += TimelineDisplayStep(
            title = if (report.status == StatusLaporan.DITOLAK) {
                getString(R.string.detail_submitted_label)
            } else {
                StatusLaporan.MENUNGGU.label
            },
            meta = report.tanggal,
            note = getString(R.string.detail_submitted_note),
            nodeState = TimelineNodeState.DONE,
        )
        if (report.status != StatusLaporan.MENUNGGU) {
            val state = when (report.status) {
                StatusLaporan.DITOLAK -> TimelineNodeState.REJECTED
                StatusLaporan.PERLU_INFO -> TimelineNodeState.NEED_INFO
                StatusLaporan.DIPROSES -> TimelineNodeState.ACTIVE_PROCESS
                else -> TimelineNodeState.DONE
            }
            val title = resolveTimelineStepTitle(mappedStatus = report.status, isFirstRejectedEntry = false)
            val stepNote = if (report.status == StatusLaporan.PERLU_INFO) {
                extractAdminStatusNote(
                    report = report,
                    targetStatus = StatusLaporan.PERLU_INFO,
                    fallbackRes = R.string.detail_need_info_banner_fallback,
                )
            } else {
                ""
            }
            result += TimelineDisplayStep(
                title = title,
                meta = report.tanggal,
                note = stepNote,
                nodeState = state,
            )
        }
        appendUpcomingMilestones(result, report.status)
        return result
    }

    private fun resolveTimelineStepTitle(
        mappedStatus: StatusLaporan,
        isFirstRejectedEntry: Boolean,
    ): String = when {
        mappedStatus == StatusLaporan.DITOLAK -> getString(R.string.detail_rejected_by_admin)
        isFirstRejectedEntry -> getString(R.string.detail_submitted_label)
        mappedStatus == StatusLaporan.PERLU_INFO -> getString(R.string.detail_need_info_status_label)
        else -> mappedStatus.label
    }

    private fun appendUpcomingMilestones(
        target: MutableList<TimelineDisplayStep>,
        currentStatus: StatusLaporan,
    ) {
        if (currentStatus == StatusLaporan.PERLU_INFO) {
            listOf(StatusLaporan.DIVERIFIKASI, StatusLaporan.DIPROSES, StatusLaporan.SELESAI).forEach { next ->
                target += TimelineDisplayStep(
                    title = next.label,
                    meta = "",
                    note = "",
                    nodeState = TimelineNodeState.UPCOMING,
                )
            }
        } else if (currentStatus != StatusLaporan.SELESAI && currentStatus != StatusLaporan.DITOLAK) {
            target += TimelineDisplayStep(
                title = StatusLaporan.SELESAI.label,
                meta = "",
                note = getString(R.string.detail_waiting_resolution),
                nodeState = TimelineNodeState.UPCOMING,
            )
        }
    }

    private fun renderComments(report: Laporan) {
        detailCommentsContainer.removeAllViews()
        if (report.tanggapan.isEmpty()) {
            detailCommentsEmpty.visibility = View.VISIBLE
            return
        }
        detailCommentsEmpty.visibility = View.GONE
        val inflater = LayoutInflater.from(this)
        for (item in report.tanggapan) {
            val card = inflater.inflate(R.layout.item_detail_comment_card, detailCommentsContainer, false)
            val icon = card.findViewById<ImageView>(R.id.commentActorIcon)
            val nameView = card.findViewById<TextView>(R.id.commentActorName)
            val timeView = card.findViewById<TextView>(R.id.commentTimestamp)
            val bodyView = card.findViewById<TextView>(R.id.commentBodyText)

            val roleLower = item.pemberiPeran?.trim()?.lowercase().orEmpty()
            val displayName = when {
                !item.pemberiNama.isNullOrBlank() -> item.pemberiNama
                roleLower == "admin" -> "Admin"
                roleLower == "petugas" -> "Petugas Lapangan"
                else -> "Pelapor"
            }
            icon.setImageResource(
                if (roleLower == "admin") R.drawable.ic_lapormas_logo_mark else R.drawable.ic_person_group_blue,
            )
            nameView.text = displayName
            timeView.text = item.dibuatPada
            bodyView.text = item.isi
            detailCommentsContainer.addView(card)
        }
    }

    private fun refreshDetail() {
        detailLoadingRow.visibility = View.VISIBLE
        detailErrorBanner.visibility = View.GONE
        lifecycleScope.launch {
            val res = repository.fetchReportDetail(currentReport.id)
            detailLoadingRow.visibility = View.GONE
            when (res) {
                is ApiResult.Success -> bindReport(res.data)
                is ApiResult.Unauthorized -> {
                    setResult(RESULT_UNAUTHORIZED)
                    finish()
                }
                is ApiResult.ValidationError -> {
                    detailErrorBanner.visibility = View.VISIBLE
                    detailErrorBanner.text = res.message
                }
                is ApiResult.Failure -> {
                    detailErrorBanner.visibility = View.VISIBLE
                    detailErrorBanner.text = res.message
                }
            }
        }
    }

    private fun submitComment() {
        val content = detailCommentInput.text.toString().trim()
        if (content.length < 3) {
            detailCommentError.visibility = View.VISIBLE
            detailCommentError.setText(R.string.detail_comment_min_error)
            return
        }
        detailCommentError.visibility = View.GONE

        if (isGuestMode || isShowcaseReport || sessionHandler.readToken().isNullOrBlank()) {
            val profile = sessionHandler.readUserProfile()
            val localComment = Tanggapan(
                id = System.currentTimeMillis(),
                isi = content,
                dibuatPada = "Baru saja",
                pemberiNama = profile?.nama?.takeIf { it.isNotBlank() } ?: "Pelapor",
                pemberiPeran = currentUserRole(),
            )
            detailCommentInput.text?.clear()
            hasMutated = true
            bindReport(currentReport.copy(tanggapan = currentReport.tanggapan + localComment))
            return
        }

        SiagaMotion.morphButtonLoading(detailSendCommentButton, getString(R.string.auth_loading_text))
        lifecycleScope.launch {
            val res = repository.addComment(currentReport.id, content)
            when (res) {
                is ApiResult.Success -> {
                    detailCommentInput.text?.clear()
                    hasMutated = true
                    SiagaMotion.morphButtonSuccess(detailSendCommentButton, getString(R.string.motion_cta_success_sent)) {
                        SiagaMotion.morphButtonErrorReset(detailSendCommentButton)
                        refreshDetail()
                    }
                }
                is ApiResult.Unauthorized -> {
                    SiagaMotion.morphButtonErrorReset(detailSendCommentButton)
                    setResult(RESULT_UNAUTHORIZED)
                    finish()
                }
                is ApiResult.ValidationError -> {
                    SiagaMotion.morphButtonErrorReset(detailSendCommentButton)
                    detailCommentError.visibility = View.VISIBLE
                    detailCommentError.text = res.fields.values.flatten().firstOrNull() ?: res.message
                }
                is ApiResult.Failure -> {
                    SiagaMotion.morphButtonErrorReset(detailSendCommentButton)
                    detailCommentError.visibility = View.VISIBLE
                    detailCommentError.text = res.message
                }
            }
        }
    }

    private fun submitDocumentation() {
        val note = detailDocNoteInput.text.toString().trim()
        if (note.length < 3 && docPhotoUris.isEmpty()) {
            detailErrorBanner.visibility = View.VISIBLE
            detailErrorBanner.text = "Isi keterangan atau pilih minimal 1 foto tambahan."
            return
        }
        if (isGuestMode || isShowcaseReport || sessionHandler.readToken().isNullOrBlank()) {
            if (isShowcaseReport) {
                val updatedHistory = currentReport.riwayat + RiwayatStatus(
                    id = System.currentTimeMillis(),
                    statusLama = currentReport.status.nilai,
                    statusBaru = StatusLaporan.MENUNGGU.nilai,
                    catatan = note.ifBlank { "Pelapor melengkapi informasi & foto tambahan." },
                    dibuatPada = "Baru saja",
                    olehNama = "Pelapor (Demo)",
                    olehPeran = "masyarakat",
                )
                val updatedPhotos = (currentReport.fotoUrls + docPhotoUris.map { it.toString() }).distinct()
                val updatedReport = currentReport.copy(
                    status = StatusLaporan.MENUNGGU,
                    fotoUrls = updatedPhotos,
                    riwayat = updatedHistory,
                )
                detailDocNoteInput.text?.clear()
                docPhotoUris = emptyList()
                detailDocPhotosPreview.setText(R.string.form_photos_empty)
                detailDocPanel.visibility = View.GONE
                hasMutated = true
                bindReport(updatedReport)
            } else {
                detailErrorBanner.visibility = View.VISIBLE
                detailErrorBanner.text = "Masuk ke akun untuk mengirim dokumentasi tambahan."
            }
            return
        }
        detailErrorBanner.visibility = View.GONE
        SiagaMotion.morphButtonLoading(detailSendDocButton, getString(R.string.auth_loading_text))

        lifecycleScope.launch {
            var files: List<File> = emptyList()
            try {
                if (docPhotoUris.isNotEmpty()) {
                    files = PhotoCompressionHelper.compressUris(this@DetailLaporanActivity, docPhotoUris, 3)
                }
                val docRes = repository.addDocumentation(
                    reportId = currentReport.id,
                    note = note.ifBlank { "Dokumentasi tambahan pelapor" },
                    photoFiles = files,
                )
                when (docRes) {
                    is ApiResult.Success -> {
                        detailDocNoteInput.text?.clear()
                        docPhotoUris = emptyList()
                        detailDocPhotosPreview.setText(R.string.form_photos_empty)
                        hasMutated = true
                        SiagaMotion.morphButtonSuccess(detailSendDocButton, getString(R.string.motion_cta_success_sent)) {
                            SiagaMotion.morphButtonErrorReset(detailSendDocButton)
                            detailDocPanel.visibility = View.GONE
                            bindReport(docRes.data)
                        }
                    }
                    is ApiResult.Failure -> {
                        if (docRes.isEndpointMissing && note.length >= 3) {
                            repository.addComment(currentReport.id, "[Info Tambahan] $note")
                            detailDocNoteInput.text?.clear()
                            hasMutated = true
                            SiagaMotion.morphButtonSuccess(detailSendDocButton, getString(R.string.motion_cta_success_sent)) {
                                SiagaMotion.morphButtonErrorReset(detailSendDocButton)
                                detailDocPanel.visibility = View.GONE
                                refreshDetail()
                            }
                        } else {
                            SiagaMotion.morphButtonErrorReset(detailSendDocButton)
                            detailErrorBanner.visibility = View.VISIBLE
                            detailErrorBanner.text = docRes.message
                        }
                    }
                    is ApiResult.Unauthorized -> {
                        SiagaMotion.morphButtonErrorReset(detailSendDocButton)
                        setResult(RESULT_UNAUTHORIZED)
                        finish()
                    }
                    is ApiResult.ValidationError -> {
                        SiagaMotion.morphButtonErrorReset(detailSendDocButton)
                        detailErrorBanner.visibility = View.VISIBLE
                        detailErrorBanner.text = docRes.message
                    }
                }
            } finally {
                PhotoCompressionHelper.cleanupFiles(files)
            }
        }
    }

    private fun loadAndPickOfficer() {
        detailAdminPickOfficerBtn.isEnabled = false
        lifecycleScope.launch {
            val res = repository.adminFetchUsers()
            detailAdminPickOfficerBtn.isEnabled = true
            if (res is ApiResult.Success) {
                val officers = res.data.filter { it.peran.equals("petugas", ignoreCase = true) && it.aktif }
                if (officers.isEmpty()) {
                    detailErrorBanner.visibility = View.VISIBLE
                    detailErrorBanner.text = "Belum ada akun petugas aktif."
                } else {
                    val labels = officers.map { "${it.nama} (${it.email})" }.toTypedArray()
                    AlertDialog.Builder(this@DetailLaporanActivity)
                        .setTitle(R.string.detail_admin_btn_pick_officer)
                        .setItems(labels) { _, which ->
                            assignedOfficerId = officers[which].id
                            detailAdminPickOfficerBtn.text = "Petugas: ${officers[which].nama}"
                        }
                        .show()
                }
            } else {
                detailErrorBanner.visibility = View.VISIBLE
                detailErrorBanner.text = (res as? ApiResult.Failure)?.message ?: "Daftar petugas tidak tersedia."
            }
        }
    }

    private fun submitAdminStatus(targetStatus: StatusLaporan, requireReasonMin: Int) {
        val note = detailAdminNoteInput.text.toString().trim()
        if (requireReasonMin > 0 && note.length < requireReasonMin) {
            detailErrorBanner.visibility = View.VISIBLE
            detailErrorBanner.text =
                "Alasan/catatan minimal $requireReasonMin karakter wajib diisi untuk ${targetStatus.label}."
            return
        }
        detailErrorBanner.visibility = View.GONE
        detailLoadingRow.visibility = View.VISIBLE
        lifecycleScope.launch {
            val res = repository.adminUpdateReportStatus(
                reportId = currentReport.id,
                status = targetStatus,
                note = note.takeIf { it.isNotEmpty() },
                rejectionReason = if (targetStatus == StatusLaporan.DITOLAK) note else null,
                assignedOfficerId = assignedOfficerId,
            )
            detailLoadingRow.visibility = View.GONE
            when (res) {
                is ApiResult.Success -> {
                    detailAdminNoteInput.text?.clear()
                    hasMutated = true
                    bindReport(res.data)
                }
                is ApiResult.Unauthorized -> {
                    setResult(RESULT_UNAUTHORIZED)
                    finish()
                }
                is ApiResult.ValidationError -> {
                    detailErrorBanner.visibility = View.VISIBLE
                    detailErrorBanner.text = res.fields.values.flatten().firstOrNull() ?: res.message
                }
                is ApiResult.Failure -> {
                    detailErrorBanner.visibility = View.VISIBLE
                    detailErrorBanner.text = res.message
                }
            }
        }
    }

    private fun returnActionResult(action: String) {
        val resultIntent = Intent().apply {
            putExtra(EXTRA_ACTION, action)
            putExtra(Config.EXTRA_LAPORAN, currentReport)
        }
        setResult(RESULT_OK, resultIntent)
        finish()
    }

    private fun finishWithMutationIfAny() {
        if (hasMutated) {
            val resultIntent = Intent().apply {
                putExtra(EXTRA_ACTION, ACTION_REFRESH_HOME)
                putExtra(Config.EXTRA_LAPORAN, currentReport)
            }
            setResult(RESULT_OK, resultIntent)
        }
        finish()
    }

    companion object {
        const val EXTRA_GUEST_MODE = "extra_detail_guest_mode"
        const val EXTRA_READ_ONLY_PUBLIC = "extra_detail_read_only_public"
        const val EXTRA_ACTION = "extra_detail_action"
        const val EXTRA_MAP_LAT = "extra_detail_map_lat"
        const val EXTRA_MAP_LON = "extra_detail_map_lon"
        const val EXTRA_REPORT_ID = "extra_detail_report_id"

        const val ACTION_OPEN_MAP = "action_open_map"
        const val ACTION_EDIT_REPORT = "action_edit_report"
        const val ACTION_DELETE_REPORT = "action_delete_report"
        const val ACTION_CREATE_NEW_REPORT = "action_create_new_report"
        const val ACTION_REFRESH_HOME = "action_refresh_home"

        const val RESULT_UNAUTHORIZED = 401

        private const val MENU_REFRESH = 1
        private const val MENU_EDIT = 2
        private const val MENU_DELETE = 3
        private const val MENU_CLOSE = 4
    }
}
