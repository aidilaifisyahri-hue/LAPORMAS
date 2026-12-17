package com.example.siaga.activities

import android.Manifest
import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.siaga.R
import com.example.siaga.helpers.BuatLaporanInput
import com.example.siaga.helpers.BuatLaporanValidator
import com.example.siaga.helpers.Config
import com.example.siaga.helpers.GpsLocationManager
import com.example.siaga.helpers.PhotoCompressionHelper
import com.example.siaga.helpers.SessionHandler
import com.example.siaga.helpers.SiagaMotion
import com.example.siaga.helpers.ValidationErrorCode
import com.example.siaga.models.ApiResult
import com.example.siaga.models.KategoriLaporan
import com.example.siaga.services.BmkgRepository
import com.example.siaga.services.SiagaRemoteRepository
import com.example.siaga.views.SiagaDisasterMapView
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

class UbahLaporanActivity : AppCompatActivity() {

    private data class JenisRowSlot(
        val id: Long,
        val name: String,
        val card: View,
        val iconBox: View,
        val icon: ImageView,
        val label: TextView,
    )

    private sealed interface EditPhotoItem {
        data class RemotePhoto(val rawUrl: String) : EditPhotoItem
        data class UriPhoto(val uri: Uri) : EditPhotoItem
        data class FilePhoto(val file: File) : EditPhotoItem
    }

    private lateinit var sessionHandler: SessionHandler
    private lateinit var repository: SiagaRemoteRepository
    private lateinit var bmkgRepository: BmkgRepository
    private lateinit var gpsManager: GpsLocationManager

    private lateinit var ubahTopBar: View
    private lateinit var ubahBottomBar: View
    private lateinit var btnUbahBack: ImageButton
    private lateinit var ubahJudulInput: EditText
    private lateinit var ubahJudulErrorRow: View
    private lateinit var ubahJudulErrorText: TextView
    private lateinit var ubahDeskripsiInput: EditText
    private lateinit var ubahDeskripsiErrorText: TextView
    private lateinit var ubahDeskripsiCounter: TextView
    private lateinit var ubahTanggalBox: View
    private lateinit var ubahTanggalValue: TextView
    private lateinit var ubahWaktuBox: View
    private lateinit var ubahWaktuValue: TextView
    private lateinit var ubahMapPreview: SiagaDisasterMapView
    private lateinit var btnUbahUseGps: MaterialButton
    private lateinit var btnUbahPickMap: MaterialButton
    private lateinit var ubahAlamatInput: EditText
    private lateinit var ubahAlamatErrorText: TextView
    private lateinit var ubahCoordsDetectedText: TextView
    private lateinit var btnUbahCamera: View
    private lateinit var btnUbahGallery: View
    private lateinit var ubahPhotoThumbScroll: HorizontalScrollView
    private lateinit var ubahPhotoThumbRow: LinearLayout
    private lateinit var btnUbahCancel: MaterialButton
    private lateinit var btnUbahSubmit: MaterialButton

    private lateinit var jenisSlots: List<JenisRowSlot>
    private var reportId: Long = -1L
    private var selectedCategoryId: Long = 1L
    private var selectedCategoryName: String = "Banjir"
    private var availableCategories: List<KategoriLaporan> = emptyList()
    private var selectedLat: Double = DEFAULT_LAT
    private var selectedLon: Double = DEFAULT_LON
    private val selectedCalendar: Calendar = Calendar.getInstance()
    private val photoItems: MutableList<EditPhotoItem> = mutableListOf()

    private val locationPermLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { grants ->
            val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
                grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true ||
                ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                fetchGpsIntoForm()
            } else {
                btnUbahUseGps.isEnabled = true
                btnUbahUseGps.setText(R.string.form_btn_use_my_gps)
                ubahAlamatErrorText.visibility = View.VISIBLE
                ubahAlamatErrorText.setText(R.string.gps_fill_report_unavailable)
            }
        }

    private val galleryLauncher =
        registerForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS)) { uris ->
            if (uris.isEmpty()) return@registerForActivityResult
            for (uri in uris) {
                if (photoItems.size >= MAX_PHOTOS) break
                val alreadyExists = photoItems.any { it is EditPhotoItem.UriPhoto && it.uri == uri }
                if (!alreadyExists) {
                    photoItems.add(EditPhotoItem.UriPhoto(uri))
                }
            }
            renderPhotoThumbnails()
        }

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
            if (bitmap == null || photoItems.size >= MAX_PHOTOS) return@registerForActivityResult
            val saved = saveCameraBitmap(bitmap) ?: return@registerForActivityResult
            photoItems.add(EditPhotoItem.FilePhoto(saved))
            renderPhotoThumbnails()
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_ubah_laporan)

        sessionHandler = SessionHandler(this)
        repository = SiagaRemoteRepository(sessionHandler)
        bmkgRepository = BmkgRepository(weatherDiskCache = sessionHandler)
        gpsManager = GpsLocationManager(this)

        bindViews()
        applyEdgeInsets()
        bindJenisGrid()
        populateInitialReportData()
        loadCategoriesFromServerIfPossible()
        initMapPreview()
        bindActions()
        renderPhotoThumbnails()
    }

    private fun bindViews() {
        ubahTopBar = findViewById(R.id.ubahTopBar)
        ubahBottomBar = findViewById(R.id.ubahBottomBar)
        btnUbahBack = findViewById(R.id.btnUbahBack)
        ubahJudulInput = findViewById(R.id.ubahJudulInput)
        ubahJudulErrorRow = findViewById(R.id.ubahJudulErrorRow)
        ubahJudulErrorText = findViewById(R.id.ubahJudulErrorText)
        ubahDeskripsiInput = findViewById(R.id.ubahDeskripsiInput)
        ubahDeskripsiErrorText = findViewById(R.id.ubahDeskripsiErrorText)
        ubahDeskripsiCounter = findViewById(R.id.ubahDeskripsiCounter)
        ubahTanggalBox = findViewById(R.id.ubahTanggalBox)
        ubahTanggalValue = findViewById(R.id.ubahTanggalValue)
        ubahWaktuBox = findViewById(R.id.ubahWaktuBox)
        ubahWaktuValue = findViewById(R.id.ubahWaktuValue)
        ubahMapPreview = findViewById(R.id.ubahMapPreview)
        btnUbahUseGps = findViewById(R.id.btnUbahUseGps)
        btnUbahPickMap = findViewById(R.id.btnUbahPickMap)
        ubahAlamatInput = findViewById(R.id.ubahAlamatInput)
        ubahAlamatErrorText = findViewById(R.id.ubahAlamatErrorText)
        ubahCoordsDetectedText = findViewById(R.id.ubahCoordsDetectedText)
        btnUbahCamera = findViewById(R.id.btnUbahCamera)
        btnUbahGallery = findViewById(R.id.btnUbahGallery)
        ubahPhotoThumbScroll = findViewById(R.id.ubahPhotoThumbScroll)
        ubahPhotoThumbRow = findViewById(R.id.ubahPhotoThumbRow)
        btnUbahCancel = findViewById(R.id.btnUbahCancel)
        btnUbahSubmit = findViewById(R.id.btnUbahSubmit)
    }

    private fun applyEdgeInsets() {
        val topBaseLeft = ubahTopBar.paddingLeft
        val topBaseTop = ubahTopBar.paddingTop
        val topBaseRight = ubahTopBar.paddingRight
        val bottomBaseBottom = ubahBottomBar.paddingBottom
        val root = findViewById<View>(R.id.ubahLaporanRoot)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            ubahTopBar.updatePadding(
                left = topBaseLeft + bars.left,
                top = topBaseTop + bars.top,
                right = topBaseRight + bars.right,
            )
            ubahBottomBar.updatePadding(
                left = ubahBottomBar.paddingLeft,
                right = ubahBottomBar.paddingRight,
                bottom = bottomBaseBottom + bars.bottom,
            )
            insets
        }
    }

    private fun bindJenisGrid() {
        jenisSlots = listOf(
            JenisRowSlot(1L, "Banjir", findViewById(R.id.ubahCardBanjir), findViewById(R.id.ubahBoxBanjir), findViewById(R.id.ubahIconBanjir), findViewById(R.id.ubahLabelBanjir)),
            JenisRowSlot(2L, "Gempa Bumi", findViewById(R.id.ubahCardGempa), findViewById(R.id.ubahBoxGempa), findViewById(R.id.ubahIconGempa), findViewById(R.id.ubahLabelGempa)),
            JenisRowSlot(3L, "Tanah Longsor", findViewById(R.id.ubahCardLongsor), findViewById(R.id.ubahBoxLongsor), findViewById(R.id.ubahIconLongsor), findViewById(R.id.ubahLabelLongsor)),
            JenisRowSlot(4L, "Kebakaran", findViewById(R.id.ubahCardKebakaran), findViewById(R.id.ubahBoxKebakaran), findViewById(R.id.ubahIconKebakaran), findViewById(R.id.ubahLabelKebakaran)),
            JenisRowSlot(5L, "Angin Puting Beliung", findViewById(R.id.ubahCardAngin), findViewById(R.id.ubahBoxAngin), findViewById(R.id.ubahIconAngin), findViewById(R.id.ubahLabelAngin)),
            JenisRowSlot(6L, "Erupsi Gunung Api", findViewById(R.id.ubahCardErupsi), findViewById(R.id.ubahBoxErupsi), findViewById(R.id.ubahIconErupsi), findViewById(R.id.ubahLabelErupsi)),
            JenisRowSlot(7L, "Lainnya", findViewById(R.id.ubahCardLainnya), findViewById(R.id.ubahBoxLainnya), findViewById(R.id.ubahIconLainnya), findViewById(R.id.ubahLabelLainnya)),
        )

        jenisSlots.forEach { slot ->
            slot.card.setOnClickListener {
                selectJenisSlot(slot.name, slot.id)
            }
        }
    }

    private fun selectJenisSlot(name: String, fallbackId: Long = 1L) {
        val matched = jenisSlots.firstOrNull {
            it.name.equals(name, ignoreCase = true) || name.lowercase().contains(it.name.lowercase())
        } ?: jenisSlots.firstOrNull { it.id == fallbackId } ?: jenisSlots.last()

        selectedCategoryName = matched.name
        selectedCategoryId = resolveMatchingServerCategoryId(matched.name) ?: matched.id

        val whiteColor = ContextCompat.getColor(this, R.color.white)
        val primaryInk = ContextCompat.getColor(this, R.color.lapormas_ink_primary)
        val blueInk = ContextCompat.getColor(this, R.color.lapormas_brand_blue)

        jenisSlots.forEach { slot ->
            val selected = slot.name == matched.name
            slot.card.setBackgroundResource(
                if (selected) R.drawable.bg_ubah_jenis_selected else R.drawable.bg_ubah_jenis_unselected,
            )
            slot.iconBox.setBackgroundResource(
                if (selected) R.drawable.bg_ubah_jenis_icon_selected else R.drawable.bg_ubah_jenis_icon_unselected,
            )
            slot.icon.setColorFilter(if (selected) whiteColor else blueInk)
            slot.label.setTextColor(if (selected) whiteColor else primaryInk)
            slot.label.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    private fun resolveMatchingServerCategoryId(label: String): Long? {
        return availableCategories.firstOrNull {
            it.nama.equals(label, ignoreCase = true) ||
                it.nama.contains(label, ignoreCase = true) ||
                label.contains(it.nama, ignoreCase = true)
        }?.id
    }

    private fun loadCategoriesFromServerIfPossible() {
        if (sessionHandler.readToken().isNullOrBlank()) return
        lifecycleScope.launch {
            val res = repository.fetchCategories()
            if (res is ApiResult.Success && res.data.isNotEmpty()) {
                availableCategories = res.data
                selectedCategoryId = resolveMatchingServerCategoryId(selectedCategoryName)
                    ?: selectedCategoryId
            }
        }
    }

    private fun populateInitialReportData() {
        reportId = intent.getLongExtra(EXTRA_REPORT_ID, -1L)
        val initCatId = intent.getLongExtra(EXTRA_CATEGORY_ID, 1L).takeIf { it > 0L } ?: 1L
        val initCatName = intent.getStringExtra(EXTRA_CATEGORY_NAME).orEmpty().ifBlank { "Banjir" }
        selectJenisSlot(initCatName, initCatId)

        val initTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty()
        ubahJudulInput.setText(initTitle)

        val initDesc = intent.getStringExtra(EXTRA_DESC).orEmpty()
        ubahDeskripsiInput.setText(initDesc)
        ubahDeskripsiCounter.text = "${initDesc.length}/500"

        val initLocation = intent.getStringExtra(EXTRA_LOCATION).orEmpty()
        ubahAlamatInput.setText(initLocation)

        val latExtra = intent.getDoubleExtra(EXTRA_LAT, Double.NaN)
        val lonExtra = intent.getDoubleExtra(EXTRA_LON, Double.NaN)
        if (!latExtra.isNaN() && !lonExtra.isNaN()) {
            selectedLat = latExtra
            selectedLon = lonExtra
        }

        val rawTime = intent.getStringExtra(EXTRA_INCIDENT_TIME).orEmpty().trim()
        applyInitialDateTime(rawTime)

        val rawPhotos = intent.getStringArrayListExtra(EXTRA_PHOTO_URLS).orEmpty()
        rawPhotos.take(MAX_PHOTOS).forEach { raw ->
            val trimmed = raw.trim()
            if (trimmed.isNotEmpty()) {
                photoItems.add(EditPhotoItem.RemotePhoto(trimmed))
            }
        }
    }

    private fun applyInitialDateTime(raw: String) {
        if (raw.isNotEmpty()) {
            val patterns = listOf(
                "yyyy-MM-dd HH:mm",
                "yyyy-MM-dd HH:mm:ss",
                "dd/MM/yyyy hh:mm a",
                "dd/MM/yyyy HH:mm",
            )
            for (pattern in patterns) {
                try {
                    val parsed = SimpleDateFormat(pattern, Locale.US).parse(raw)
                    if (parsed != null) {
                        selectedCalendar.time = parsed
                        renderDateAndTime()
                        return
                    }
                } catch (_: Exception) {
                    // Try next date format.
                }
            }
        }
        renderDateAndTime()
    }

    private fun renderDateAndTime() {
        val dateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
        ubahTanggalValue.text = dateFmt.format(selectedCalendar.time)
        ubahWaktuValue.text = timeFmt.format(selectedCalendar.time)
    }

    private fun initMapPreview() {
        updateMapAndCoords(selectedLat, selectedLon)
        ubahMapPreview.onCoordinatePicked = { lat, lon ->
            updateMapAndCoords(lat, lon)
        }
    }

    private fun updateMapAndCoords(lat: Double, lon: Double) {
        selectedLat = lat
        selectedLon = lon
        ubahMapPreview.setCoordinatePickMode(enabled = true, initialPoint = lat to lon)
        ubahMapPreview.focusOnCoordinate(lat, lon, zoom = 11f)
        ubahCoordsDetectedText.text = getString(R.string.form_coords_detected_format, lat, lon)
    }

    private fun bindActions() {
        btnUbahBack.setOnClickListener { finish() }
        btnUbahCancel.setOnClickListener { finish() }

        ubahJudulInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (!s.isNullOrBlank()) {
                        ubahJudulInput.setBackgroundResource(R.drawable.bg_buat_input)
                        ubahJudulErrorRow.visibility = View.GONE
                    }
                }
            },
        )

        ubahDeskripsiInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    val len = s?.length ?: 0
                    ubahDeskripsiCounter.text = "$len/500"
                    if (len >= BuatLaporanValidator.MIN_DESCRIPTION_LENGTH) {
                        ubahDeskripsiInput.setBackgroundResource(R.drawable.bg_buat_input)
                        ubahDeskripsiErrorText.visibility = View.INVISIBLE
                    }
                }
            },
        )

        ubahAlamatInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (!s.isNullOrBlank()) {
                        ubahAlamatInput.setBackgroundResource(R.drawable.bg_buat_input)
                        ubahAlamatErrorText.visibility = View.GONE
                    }
                }
            },
        )

        ubahTanggalBox.setOnClickListener {
            DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    selectedCalendar.set(Calendar.YEAR, year)
                    selectedCalendar.set(Calendar.MONTH, month)
                    selectedCalendar.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    renderDateAndTime()
                },
                selectedCalendar.get(Calendar.YEAR),
                selectedCalendar.get(Calendar.MONTH),
                selectedCalendar.get(Calendar.DAY_OF_MONTH),
            ).show()
        }

        ubahWaktuBox.setOnClickListener {
            TimePickerDialog(
                this,
                { _, hourOfDay, minute ->
                    selectedCalendar.set(Calendar.HOUR_OF_DAY, hourOfDay)
                    selectedCalendar.set(Calendar.MINUTE, minute)
                    renderDateAndTime()
                },
                selectedCalendar.get(Calendar.HOUR_OF_DAY),
                selectedCalendar.get(Calendar.MINUTE),
                false,
            ).show()
        }

        btnUbahUseGps.setOnClickListener {
            if (!gpsManager.hasLocationPermission()) {
                btnUbahUseGps.isEnabled = false
                btnUbahUseGps.setText(R.string.gps_fill_report_fetching)
                locationPermLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION,
                    ),
                )
            } else {
                fetchGpsIntoForm()
            }
        }

        btnUbahPickMap.setOnClickListener { openFullCoordinatePicker() }

        btnUbahCamera.setOnClickListener {
            if (photoItems.size >= MAX_PHOTOS) return@setOnClickListener
            cameraLauncher.launch(null)
        }

        btnUbahGallery.setOnClickListener {
            if (photoItems.size >= MAX_PHOTOS) return@setOnClickListener
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }

        btnUbahSubmit.setOnClickListener { submitUpdateForm() }
    }

    private fun fetchGpsIntoForm() {
        btnUbahUseGps.isEnabled = false
        btnUbahUseGps.setText(R.string.gps_fill_report_fetching)
        val cached = gpsManager.readBestLastKnown()
        if (cached != null) {
            applyGpsCoordinates(cached.latitude, cached.longitude)
            return
        }
        gpsManager.requestSingleFix(
            onLocation = { snapshot ->
                applyGpsCoordinates(snapshot.latitude, snapshot.longitude)
            },
            onUnavailable = {
                btnUbahUseGps.isEnabled = true
                btnUbahUseGps.setText(R.string.form_btn_use_my_gps)
                ubahAlamatErrorText.visibility = View.VISIBLE
                ubahAlamatErrorText.setText(R.string.gps_fill_report_unavailable)
            },
        )
    }

    private fun applyGpsCoordinates(lat: Double, lon: Double) {
        updateMapAndCoords(lat, lon)
        lifecycleScope.launch {
            val hints = gpsManager.reverseGeocodeAndroid(lat, lon)
                ?: bmkgRepository.reverseGeocodeNominatim(lat, lon)
            btnUbahUseGps.isEnabled = true
            btnUbahUseGps.setText(R.string.form_btn_use_my_gps)
            val readable = hints?.readableAddress?.takeIf { it.isNotBlank() }
            if (readable != null) {
                ubahAlamatInput.setText(readable)
            }
        }
    }

    private fun openFullCoordinatePicker() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_pilih_koordinat, null)
        val mapView = view.findViewById<SiagaDisasterMapView>(R.id.pickCoordMapView)
        val preview = view.findViewById<TextView>(R.id.pickCoordPreview)
        val btnZoomOut = view.findViewById<MaterialButton>(R.id.btnPickZoomOut)
        val btnZoomIn = view.findViewById<MaterialButton>(R.id.btnPickZoomIn)

        var chosen = selectedLat to selectedLon
        mapView.setCoordinatePickMode(enabled = true, initialPoint = chosen)
        mapView.focusOnCoordinate(chosen.first, chosen.second, zoom = 11f)
        preview.text = String.format(Locale.US, "Koordinat dipilih: %.5f, %.5f", chosen.first, chosen.second)
        mapView.onCoordinatePicked = { lat, lon ->
            chosen = lat to lon
            preview.text = String.format(Locale.US, "Koordinat dipilih: %.5f, %.5f", lat, lon)
        }
        btnZoomIn.setOnClickListener { mapView.zoomIn() }
        btnZoomOut.setOnClickListener { mapView.zoomOut() }

        AlertDialog.Builder(this)
            .setTitle(R.string.map_pick_title)
            .setView(view)
            .setNegativeButton(R.string.form_btn_cancel, null)
            .setPositiveButton("Gunakan Titik Ini") { _, _ ->
                updateMapAndCoords(chosen.first, chosen.second)
                if (ubahAlamatInput.text.isNullOrBlank()) {
                    ubahAlamatInput.setText(
                        String.format(Locale.US, "Titik Peta (%.4f, %.4f)", chosen.first, chosen.second),
                    )
                }
            }
            .show()
    }

    private fun saveCameraBitmap(bitmap: Bitmap): File? {
        return try {
            val out = File(cacheDir, "ubah_cam_${System.currentTimeMillis()}.jpg")
            FileOutputStream(out).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            }
            out
        } catch (_: Exception) {
            null
        }
    }

    private fun renderPhotoThumbnails() {
        ubahPhotoThumbRow.removeAllViews()
        if (photoItems.isEmpty()) {
            ubahPhotoThumbScroll.visibility = View.GONE
            return
        }
        ubahPhotoThumbScroll.visibility = View.VISIBLE
        val density = resources.displayMetrics.density
        val sizePx = (86 * density).roundToInt()
        val gapPx = (10 * density).roundToInt()
        val badgeSizePx = (22 * density).roundToInt()
        val marginPx = (5 * density).roundToInt()
        val origin = sessionHandler.readBaseUrl().removeSuffix("/api/").removeSuffix("/api")

        photoItems.forEachIndexed { index, item ->
            val card = MaterialCardView(this).apply {
                radius = 10 * density
                cardElevation = 0f
                strokeWidth = 0
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                    marginEnd = gapPx
                }
            }
            val container = FrameLayout(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
            }
            val image = ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT,
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                contentDescription = "Foto bukti laporan ${index + 1}"
                when (item) {
                    is EditPhotoItem.UriPhoto -> setImageURI(item.uri)
                    is EditPhotoItem.FilePhoto -> {
                        val bmp = BitmapFactory.decodeFile(item.file.absolutePath)
                        if (bmp != null) setImageBitmap(bmp)
                    }
                    is EditPhotoItem.RemotePhoto -> {
                        setImageResource(R.drawable.ic_thumb_banjir)
                        val raw = item.rawUrl
                        val fullUrl = if (raw.startsWith("http://") || raw.startsWith("https://")) {
                            raw
                        } else {
                            val clean = raw.trimStart('/')
                            if (clean.startsWith("storage/")) "$origin/$clean" else "$origin/storage/$clean"
                        }
                        lifecycleScope.launch {
                            val res = bmkgRepository.fetchImageWithMeta(fullUrl)
                            if (res is ApiResult.Success) {
                                val bmp = BitmapFactory.decodeByteArray(res.data.first, 0, res.data.first.size)
                                if (bmp != null) setImageBitmap(bmp)
                            }
                        }
                    }
                }
            }
            val removeBtn = FrameLayout(this).apply {
                layoutParams = FrameLayout.LayoutParams(badgeSizePx, badgeSizePx).apply {
                    gravity = Gravity.TOP or Gravity.END
                    topMargin = marginPx
                    marginEnd = marginPx
                }
                setBackgroundResource(R.drawable.bg_buat_remove_badge)
                isClickable = true
                isFocusable = true
                contentDescription = "Hapus foto ${index + 1}"
                val pad = (5 * density).roundToInt()
                setPadding(pad, pad, pad, pad)
                addView(
                    ImageView(this@UbahLaporanActivity).apply {
                        setImageResource(R.drawable.ic_close_small)
                    },
                )
                setOnClickListener {
                    photoItems.removeAt(index)
                    renderPhotoThumbnails()
                }
            }
            container.addView(image)
            container.addView(removeBtn)
            card.addView(container)
            ubahPhotoThumbRow.addView(card)
        }
    }

    private fun submitUpdateForm() {
        val category = KategoriLaporan(id = selectedCategoryId, nama = selectedCategoryName)
        val serverTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(selectedCalendar.time)
        val input = BuatLaporanInput(
            judul = ubahJudulInput.text.toString(),
            kategori = category,
            lokasi = ubahAlamatInput.text.toString(),
            deskripsi = ubahDeskripsiInput.text.toString(),
            latitude = selectedLat,
            longitude = selectedLon,
            incidentTime = serverTime,
        )

        val errors = BuatLaporanValidator.validate(input)
        applyValidationErrors(errors)
        if (errors.isNotEmpty()) return

        val hasToken = !sessionHandler.readToken().isNullOrBlank()
        val localOnly = intent.getBooleanExtra(EXTRA_GUEST_MODE, false) || !hasToken || reportId in 101L..199L || reportId <= 0L
        if (localOnly) {
            returnUpdatedResult(
                title = input.judul.trim(),
                categoryName = selectedCategoryName,
                categoryId = selectedCategoryId,
                location = input.lokasi.trim(),
                desc = input.deskripsi.trim(),
                lat = selectedLat,
                lon = selectedLon,
                displayTime = "${ubahTanggalValue.text} ${ubahWaktuValue.text}",
            )
            return
        }

        SiagaMotion.morphButtonLoading(btnUbahSubmit, getString(R.string.edit_report_saving))

        lifecycleScope.launch {
            var compressedFiles: List<File> = emptyList()
            try {
                val retained = photoItems.filterIsInstance<EditPhotoItem.RemotePhoto>().map { it.rawUrl }
                val uriList = photoItems.filterIsInstance<EditPhotoItem.UriPhoto>().map { it.uri }
                val cameraFiles = photoItems.filterIsInstance<EditPhotoItem.FilePhoto>().map { it.file }
                if (uriList.isNotEmpty()) {
                    compressedFiles = PhotoCompressionHelper.compressUris(
                        this@UbahLaporanActivity,
                        uriList,
                        MAX_PHOTOS,
                    )
                }
                if (availableCategories.isEmpty()) {
                    val catRes = repository.fetchCategories()
                    if (catRes is ApiResult.Success && catRes.data.isNotEmpty()) {
                        availableCategories = catRes.data
                    }
                }
                val resolvedCategoryId = resolveMatchingServerCategoryId(selectedCategoryName) ?: selectedCategoryId
                selectedCategoryId = resolvedCategoryId
                val res = repository.updateReport(
                    reportId = reportId,
                    categoryId = resolvedCategoryId,
                    title = input.judul,
                    description = input.deskripsi,
                    location = input.lokasi,
                    latitude = selectedLat,
                    longitude = selectedLon,
                    incidentTime = serverTime,
                    retainedPhotos = retained,
                    newPhotoFiles = (compressedFiles + cameraFiles).take(MAX_PHOTOS),
                )
                when (res) {
                    is ApiResult.Success -> {
                        SiagaMotion.morphButtonSuccess(btnUbahSubmit, getString(R.string.motion_cta_success_saved)) {
                            returnUpdatedResult(
                                title = res.data.judul,
                                categoryName = res.data.kategori,
                                categoryId = res.data.idKategori,
                                location = res.data.lokasi,
                                desc = res.data.deskripsi,
                                lat = res.data.lintang ?: selectedLat,
                                lon = res.data.bujur ?: selectedLon,
                                displayTime = res.data.waktuKejadian ?: "${ubahTanggalValue.text} ${ubahWaktuValue.text}",
                            )
                        }
                    }
                    is ApiResult.ValidationError -> {
                        SiagaMotion.morphButtonErrorReset(btnUbahSubmit, getString(R.string.edit_report_btn_save))
                        res.fields[BuatLaporanValidator.FIELD_TITLE]?.firstOrNull()?.let { msg ->
                            ubahJudulInput.setBackgroundResource(R.drawable.bg_buat_input_error)
                            ubahJudulErrorRow.visibility = View.VISIBLE
                            ubahJudulErrorText.text = msg
                        }
                        res.fields[BuatLaporanValidator.FIELD_LOCATION]?.firstOrNull()?.let { msg ->
                            ubahAlamatInput.setBackgroundResource(R.drawable.bg_buat_input_error)
                            ubahAlamatErrorText.visibility = View.VISIBLE
                            ubahAlamatErrorText.text = msg
                        }
                        res.fields[BuatLaporanValidator.FIELD_DESCRIPTION]?.firstOrNull()?.let { msg ->
                            ubahDeskripsiInput.setBackgroundResource(R.drawable.bg_buat_input_error)
                            ubahDeskripsiErrorText.visibility = View.VISIBLE
                            ubahDeskripsiErrorText.text = msg
                        }
                    }
                    is ApiResult.Unauthorized -> {
                        SiagaMotion.morphButtonErrorReset(btnUbahSubmit, getString(R.string.edit_report_btn_save))
                        setResult(RESULT_UNAUTHORIZED)
                        finish()
                    }
                    is ApiResult.Failure -> {
                        SiagaMotion.morphButtonErrorReset(btnUbahSubmit, getString(R.string.edit_report_btn_save))
                        ubahDeskripsiErrorText.visibility = View.VISIBLE
                        ubahDeskripsiErrorText.text = res.message
                    }
                }
            } finally {
                PhotoCompressionHelper.cleanupFiles(compressedFiles)
            }
        }
    }

    private fun returnUpdatedResult(
        title: String,
        categoryName: String,
        categoryId: Long,
        location: String,
        desc: String,
        lat: Double,
        lon: Double,
        displayTime: String,
    ) {
        val resultIntent = Intent().apply {
            putExtra(EXTRA_REPORT_ID, reportId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_CATEGORY_NAME, categoryName)
            putExtra(EXTRA_CATEGORY_ID, categoryId)
            putExtra(EXTRA_LOCATION, location)
            putExtra(EXTRA_DESC, desc)
            putExtra(EXTRA_LAT, lat)
            putExtra(EXTRA_LON, lon)
            putExtra(EXTRA_INCIDENT_TIME, displayTime)
        }
        setResult(Activity.RESULT_OK, resultIntent)
        finish()
    }

    private fun applyValidationErrors(errors: Map<String, ValidationErrorCode>) {
        val titleErr = errors[BuatLaporanValidator.FIELD_TITLE]
        if (titleErr != null) {
            ubahJudulInput.setBackgroundResource(R.drawable.bg_buat_input_error)
            ubahJudulErrorRow.visibility = View.VISIBLE
            ubahJudulErrorText.text = when (titleErr) {
                ValidationErrorCode.TITLE_REQUIRED -> getString(R.string.form_error_title_empty)
                else -> getString(R.string.error_title_max)
            }
        } else {
            ubahJudulInput.setBackgroundResource(R.drawable.bg_buat_input)
            ubahJudulErrorRow.visibility = View.GONE
        }

        val descErr = errors[BuatLaporanValidator.FIELD_DESCRIPTION]
        if (descErr != null) {
            ubahDeskripsiInput.setBackgroundResource(R.drawable.bg_buat_input_error)
            ubahDeskripsiErrorText.visibility = View.VISIBLE
            ubahDeskripsiErrorText.setText(R.string.error_desc_min)
        } else {
            ubahDeskripsiInput.setBackgroundResource(R.drawable.bg_buat_input)
            ubahDeskripsiErrorText.visibility = View.INVISIBLE
        }

        val locErr = errors[BuatLaporanValidator.FIELD_LOCATION]
        if (locErr != null) {
            ubahAlamatInput.setBackgroundResource(R.drawable.bg_buat_input_error)
            ubahAlamatErrorText.visibility = View.VISIBLE
            ubahAlamatErrorText.text = when (locErr) {
                ValidationErrorCode.LOCATION_REQUIRED -> getString(R.string.error_location_required)
                else -> getString(R.string.error_location_max)
            }
        } else {
            ubahAlamatInput.setBackgroundResource(R.drawable.bg_buat_input)
            ubahAlamatErrorText.visibility = View.GONE
        }
    }

    companion object {
        const val EXTRA_REPORT_ID = "extra_report_id"
        const val EXTRA_CATEGORY_ID = "extra_category_id"
        const val EXTRA_CATEGORY_NAME = "extra_category_name"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_DESC = "extra_desc"
        const val EXTRA_LOCATION = "extra_location"
        const val EXTRA_LAT = "extra_lat"
        const val EXTRA_LON = "extra_lon"
        const val EXTRA_INCIDENT_TIME = "extra_incident_time"
        const val EXTRA_PHOTO_URLS = "extra_photo_urls"
        const val EXTRA_GUEST_MODE = Config.EXTRA_GUEST_MODE

        const val RESULT_UNAUTHORIZED = 401
        private const val MAX_PHOTOS = 3
        private const val DEFAULT_LAT = -6.9175
        private const val DEFAULT_LON = 107.6191
    }
}
