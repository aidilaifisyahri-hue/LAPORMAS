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

class BuatLaporanActivity : AppCompatActivity() {

    private data class JenisCardSlot(
        val id: Long,
        val name: String,
        val card: View,
        val iconBox: View,
        val label: TextView,
    )

    private lateinit var sessionHandler: SessionHandler
    private lateinit var repository: SiagaRemoteRepository
    private lateinit var bmkgRepository: BmkgRepository
    private lateinit var gpsManager: GpsLocationManager

    private lateinit var buatTopBar: View
    private lateinit var buatBottomBar: View
    private lateinit var btnBuatBack: ImageButton
    private lateinit var buatJudulInput: EditText
    private lateinit var buatJudulErrorRow: View
    private lateinit var buatJudulErrorText: TextView
    private lateinit var buatDeskripsiInput: EditText
    private lateinit var buatDeskripsiErrorText: TextView
    private lateinit var buatDeskripsiCounter: TextView
    private lateinit var btnBuatTimeNow: View
    private lateinit var buatTanggalValue: TextView
    private lateinit var buatWaktuValue: TextView
    private lateinit var buatMapPreview: SiagaDisasterMapView
    private lateinit var btnBuatUseGps: MaterialButton
    private lateinit var btnBuatPickMap: MaterialButton
    private lateinit var buatAlamatInput: EditText
    private lateinit var buatAlamatErrorText: TextView
    private lateinit var buatCoordsDetectedText: TextView
    private lateinit var btnBuatCamera: View
    private lateinit var btnBuatGallery: View
    private lateinit var buatPhotoThumbScroll: HorizontalScrollView
    private lateinit var buatPhotoThumbRow: LinearLayout
    private lateinit var btnBuatSubmit: MaterialButton

    private lateinit var jenisSlots: List<JenisCardSlot>
    private var selectedCategoryName: String = "Banjir"
    private var selectedCategoryId: Long = 1L
    private var availableCategories: List<KategoriLaporan> = emptyList()

    private val selectedCalendar: Calendar = Calendar.getInstance()
    private var selectedLat: Double = DEFAULT_LAT
    private var selectedLon: Double = DEFAULT_LON

    private sealed class PickedPhoto {
        data class UriPhoto(val uri: Uri) : PickedPhoto()
        data class FilePhoto(val file: File) : PickedPhoto()
    }

    private val pickedPhotos: MutableList<PickedPhoto> = mutableListOf()

    private val locationPermLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { result ->
        val granted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            fetchGpsIntoForm()
        } else {
            btnBuatUseGps.isEnabled = true
            btnBuatUseGps.setText(R.string.form_btn_use_my_gps)
        }
    }

    private val galleryLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MAX_PHOTOS),
    ) { uris ->
        for (uri in uris) {
            if (pickedPhotos.size >= MAX_PHOTOS) break
            pickedPhotos.add(PickedPhoto.UriPhoto(uri))
        }
        renderPhotoThumbnails()
    }

    private val cameraLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicturePreview(),
    ) { bitmap ->
        if (bitmap != null && pickedPhotos.size < MAX_PHOTOS) {
            val saved = saveCameraBitmapToCache(bitmap)
            if (saved != null) {
                pickedPhotos.add(PickedPhoto.FilePhoto(saved))
                renderPhotoThumbnails()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_buat_laporan)

        sessionHandler = SessionHandler(this)
        repository = SiagaRemoteRepository(sessionHandler)
        bmkgRepository = BmkgRepository(weatherDiskCache = sessionHandler)
        gpsManager = GpsLocationManager(this)

        selectedLat = intent.getDoubleExtra(EXTRA_INIT_LAT, DEFAULT_LAT)
        selectedLon = intent.getDoubleExtra(EXTRA_INIT_LON, DEFAULT_LON)
        intent.getStringExtra(EXTRA_PRESELECTED_CATEGORY)?.takeIf { it.isNotBlank() }?.let {
            selectedCategoryName = it
        }

        bindViews()
        applyEdgeInsets()
        initJenisCards()
        initTimeDefaults()
        initMapPreview()
        bindActions()
        loadCategoriesFromServerIfPossible()
    }

    private fun bindViews() {
        buatTopBar = findViewById(R.id.buatTopBar)
        buatBottomBar = findViewById(R.id.buatBottomBar)
        btnBuatBack = findViewById(R.id.btnBuatBack)
        buatJudulInput = findViewById(R.id.buatJudulInput)
        buatJudulErrorRow = findViewById(R.id.buatJudulErrorRow)
        buatJudulErrorText = findViewById(R.id.buatJudulErrorText)
        buatDeskripsiInput = findViewById(R.id.buatDeskripsiInput)
        buatDeskripsiErrorText = findViewById(R.id.buatDeskripsiErrorText)
        buatDeskripsiCounter = findViewById(R.id.buatDeskripsiCounter)
        btnBuatTimeNow = findViewById(R.id.btnBuatTimeNow)
        buatTanggalValue = findViewById(R.id.buatTanggalValue)
        buatWaktuValue = findViewById(R.id.buatWaktuValue)
        buatMapPreview = findViewById(R.id.buatMapPreview)
        btnBuatUseGps = findViewById(R.id.btnBuatUseGps)
        btnBuatPickMap = findViewById(R.id.btnBuatPickMap)
        buatAlamatInput = findViewById(R.id.buatAlamatInput)
        buatAlamatErrorText = findViewById(R.id.buatAlamatErrorText)
        buatCoordsDetectedText = findViewById(R.id.buatCoordsDetectedText)
        btnBuatCamera = findViewById(R.id.btnBuatCamera)
        btnBuatGallery = findViewById(R.id.btnBuatGallery)
        buatPhotoThumbScroll = findViewById(R.id.buatPhotoThumbScroll)
        buatPhotoThumbRow = findViewById(R.id.buatPhotoThumbRow)
        btnBuatSubmit = findViewById(R.id.btnBuatSubmit)
    }

    private fun applyEdgeInsets() {
        val root = findViewById<View>(R.id.buatLaporanRoot)
        val topBaseTop = buatTopBar.paddingTop
        val topBaseLeft = buatTopBar.paddingLeft
        val topBaseRight = buatTopBar.paddingRight
        val botBaseBottom = buatBottomBar.paddingBottom
        val botBaseLeft = buatBottomBar.paddingLeft
        val botBaseRight = buatBottomBar.paddingRight

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            buatTopBar.updatePadding(
                left = topBaseLeft + bars.left,
                top = topBaseTop + bars.top,
                right = topBaseRight + bars.right,
            )
            buatBottomBar.updatePadding(
                left = botBaseLeft + bars.left,
                right = botBaseRight + bars.right,
                bottom = botBaseBottom + bars.bottom,
            )
            insets
        }
    }

    private fun initJenisCards() {
        jenisSlots = listOf(
            JenisCardSlot(1L, getString(R.string.form_jenis_banjir), findViewById(R.id.cardJenisBanjir), findViewById(R.id.boxJenisBanjir), findViewById(R.id.labelJenisBanjir)),
            JenisCardSlot(2L, getString(R.string.form_jenis_gempa), findViewById(R.id.cardJenisGempa), findViewById(R.id.boxJenisGempa), findViewById(R.id.labelJenisGempa)),
            JenisCardSlot(3L, getString(R.string.form_jenis_longsor), findViewById(R.id.cardJenisLongsor), findViewById(R.id.boxJenisLongsor), findViewById(R.id.labelJenisLongsor)),
            JenisCardSlot(4L, getString(R.string.form_jenis_kebakaran), findViewById(R.id.cardJenisKebakaran), findViewById(R.id.boxJenisKebakaran), findViewById(R.id.labelJenisKebakaran)),
            JenisCardSlot(5L, getString(R.string.form_jenis_angin), findViewById(R.id.cardJenisAngin), findViewById(R.id.boxJenisAngin), findViewById(R.id.labelJenisAngin)),
            JenisCardSlot(6L, getString(R.string.form_jenis_erupsi), findViewById(R.id.cardJenisErupsi), findViewById(R.id.boxJenisErupsi), findViewById(R.id.labelJenisErupsi)),
            JenisCardSlot(7L, getString(R.string.form_jenis_lainnya), findViewById(R.id.cardJenisLainnya), findViewById(R.id.boxJenisLainnya), findViewById(R.id.labelJenisLainnya)),
        )

        for (slot in jenisSlots) {
            slot.card.setOnClickListener {
                selectJenis(slot.name)
            }
        }
        selectJenis(selectedCategoryName)
    }

    private fun selectJenis(name: String) {
        selectedCategoryName = name
        val activeBlue = ContextCompat.getColor(this, R.color.lapormas_brand_blue)
        val normalInk = ContextCompat.getColor(this, R.color.lapormas_ink_primary)

        for (slot in jenisSlots) {
            val selected = slot.name.equals(name, ignoreCase = true)
            slot.card.setBackgroundResource(
                if (selected) R.drawable.bg_buat_jenis_selected else R.drawable.bg_buat_jenis_unselected,
            )
            slot.iconBox.setBackgroundResource(
                if (selected) R.drawable.bg_buat_jenis_icon_selected else R.drawable.bg_buat_jenis_icon_unselected,
            )
            slot.label.setTextColor(if (selected) activeBlue else normalInk)
            slot.label.setTypeface(null, if (selected) Typeface.BOLD else Typeface.NORMAL)
            if (selected) {
                selectedCategoryId = resolveMatchingServerCategoryId(slot.name) ?: slot.id
            }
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
                    ?: availableCategories.first().id
            }
        }
    }

    private fun initTimeDefaults() {
        selectedCalendar.timeInMillis = System.currentTimeMillis()
        renderDateAndTime()
    }

    private fun renderDateAndTime() {
        val dateFmt = SimpleDateFormat("dd/MM/yyyy", Locale.US)
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
        buatTanggalValue.text = dateFmt.format(selectedCalendar.time)
        buatWaktuValue.text = timeFmt.format(selectedCalendar.time)
    }

    private fun initMapPreview() {
        updateMapAndCoords(selectedLat, selectedLon)
        buatMapPreview.onCoordinatePicked = { lat, lon ->
            updateMapAndCoords(lat, lon)
        }
    }

    private fun updateMapAndCoords(lat: Double, lon: Double) {
        selectedLat = lat
        selectedLon = lon
        buatMapPreview.setCoordinatePickMode(enabled = true, initialPoint = lat to lon)
        buatMapPreview.focusOnCoordinate(lat, lon, zoom = 11f)
        buatCoordsDetectedText.text = getString(R.string.form_coords_detected_format, lat, lon)
    }

    private fun bindActions() {
        btnBuatBack.setOnClickListener { finish() }

        buatJudulInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (!s.isNullOrBlank()) {
                        buatJudulInput.setBackgroundResource(R.drawable.bg_buat_input)
                        buatJudulErrorRow.visibility = View.GONE
                    }
                }
            },
        )

        buatDeskripsiInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    val len = s?.length ?: 0
                    buatDeskripsiCounter.text = "$len/500"
                    if (len >= BuatLaporanValidator.MIN_DESCRIPTION_LENGTH) {
                        buatDeskripsiInput.setBackgroundResource(R.drawable.bg_buat_input)
                        buatDeskripsiErrorText.visibility = View.INVISIBLE
                    }
                }
            },
        )

        buatAlamatInput.addTextChangedListener(
            object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
                override fun afterTextChanged(s: Editable?) {
                    if (!s.isNullOrBlank()) {
                        buatAlamatInput.setBackgroundResource(R.drawable.bg_buat_input)
                        buatAlamatErrorText.visibility = View.GONE
                    }
                }
            },
        )

        btnBuatTimeNow.setOnClickListener { initTimeDefaults() }

        buatTanggalValue.setOnClickListener {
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

        buatWaktuValue.setOnClickListener {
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

        btnBuatUseGps.setOnClickListener {
            if (!gpsManager.hasLocationPermission()) {
                btnBuatUseGps.isEnabled = false
                btnBuatUseGps.setText(R.string.gps_fill_report_fetching)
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

        btnBuatPickMap.setOnClickListener { openFullCoordinatePicker() }

        btnBuatCamera.setOnClickListener {
            if (pickedPhotos.size >= MAX_PHOTOS) return@setOnClickListener
            cameraLauncher.launch(null)
        }

        btnBuatGallery.setOnClickListener {
            if (pickedPhotos.size >= MAX_PHOTOS) return@setOnClickListener
            galleryLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        }

        btnBuatSubmit.setOnClickListener { submitReportForm() }
    }

    private fun fetchGpsIntoForm() {
        btnBuatUseGps.isEnabled = false
        btnBuatUseGps.setText(R.string.gps_fill_report_fetching)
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
                btnBuatUseGps.isEnabled = true
                btnBuatUseGps.setText(R.string.form_btn_use_my_gps)
                buatAlamatErrorText.visibility = View.VISIBLE
                buatAlamatErrorText.setText(R.string.gps_fill_report_unavailable)
            },
        )
    }

    private fun applyGpsCoordinates(lat: Double, lon: Double) {
        updateMapAndCoords(lat, lon)
        lifecycleScope.launch {
            val hints = gpsManager.reverseGeocodeAndroid(lat, lon)
                ?: bmkgRepository.reverseGeocodeNominatim(lat, lon)
            btnBuatUseGps.isEnabled = true
            btnBuatUseGps.setText(R.string.form_btn_use_my_gps)
            val readable = hints?.readableAddress?.takeIf { it.isNotBlank() }
            if (readable != null) {
                buatAlamatInput.setText(readable.take(255))
            } else if (buatAlamatInput.text.isNullOrBlank()) {
                buatAlamatInput.setText(String.format(Locale.US, "Lokasi GPS (%.4f, %.4f)", lat, lon))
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
                if (buatAlamatInput.text.isNullOrBlank()) {
                    buatAlamatInput.setText(
                        String.format(Locale.US, "Titik Peta (%.4f, %.4f)", chosen.first, chosen.second),
                    )
                }
            }
            .show()
    }

    private fun saveCameraBitmapToCache(bitmap: Bitmap): File? {
        return try {
            val out = File(cacheDir, "cam_${System.currentTimeMillis()}.jpg")
            FileOutputStream(out).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, stream)
            }
            out
        } catch (_: Exception) {
            null
        }
    }

    private fun renderPhotoThumbnails() {
        buatPhotoThumbRow.removeAllViews()
        if (pickedPhotos.isEmpty()) {
            buatPhotoThumbScroll.visibility = View.GONE
            return
        }
        buatPhotoThumbScroll.visibility = View.VISIBLE
        val density = resources.displayMetrics.density
        val sizePx = (86 * density).roundToInt()
        val gapPx = (10 * density).roundToInt()
        val badgeSizePx = (22 * density).roundToInt()
        val marginPx = (5 * density).roundToInt()

        pickedPhotos.forEachIndexed { index, item ->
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
                    is PickedPhoto.UriPhoto -> setImageURI(item.uri)
                    is PickedPhoto.FilePhoto -> {
                        val bmp = BitmapFactory.decodeFile(item.file.absolutePath)
                        if (bmp != null) setImageBitmap(bmp)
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
                    ImageView(this@BuatLaporanActivity).apply {
                        setImageResource(R.drawable.ic_close_small)
                    },
                )
                setOnClickListener {
                    pickedPhotos.removeAt(index)
                    renderPhotoThumbnails()
                }
            }
            container.addView(image)
            container.addView(removeBtn)
            card.addView(container)
            buatPhotoThumbRow.addView(card)
        }
    }

    private fun submitReportForm() {
        val category = KategoriLaporan(id = selectedCategoryId, nama = selectedCategoryName)
        val serverTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(selectedCalendar.time)
        val input = BuatLaporanInput(
            judul = buatJudulInput.text.toString(),
            kategori = category,
            lokasi = buatAlamatInput.text.toString(),
            deskripsi = buatDeskripsiInput.text.toString(),
            latitude = selectedLat,
            longitude = selectedLon,
            incidentTime = serverTime,
        )

        val errors = BuatLaporanValidator.validate(input)
        applyValidationErrors(errors)
        if (errors.isNotEmpty()) return

        val hasToken = !sessionHandler.readToken().isNullOrBlank()
        val guestMode = intent.getBooleanExtra(EXTRA_GUEST_MODE, false) || !hasToken
        if (guestMode) {
            val resultIntent = Intent().apply {
                putExtra(EXTRA_RESULT_TITLE, input.judul.trim())
                putExtra(EXTRA_RESULT_CATEGORY, selectedCategoryName)
                putExtra(EXTRA_RESULT_LOCATION, input.lokasi.trim())
                putExtra(EXTRA_RESULT_DESC, input.deskripsi.trim())
                putExtra(EXTRA_RESULT_LAT, selectedLat)
                putExtra(EXTRA_RESULT_LON, selectedLon)
                putExtra(EXTRA_RESULT_TIME, "${buatTanggalValue.text} ${buatWaktuValue.text}")
            }
            setResult(Activity.RESULT_OK, resultIntent)
            finish()
            return
        }

        SiagaMotion.morphButtonLoading(btnBuatSubmit, getString(R.string.form_submitting))

        lifecycleScope.launch {
            var compressedFiles: List<File> = emptyList()
            try {
                val uriList = pickedPhotos.filterIsInstance<PickedPhoto.UriPhoto>().map { it.uri }
                val cameraFiles = pickedPhotos.filterIsInstance<PickedPhoto.FilePhoto>().map { it.file }
                if (uriList.isNotEmpty()) {
                    compressedFiles = PhotoCompressionHelper.compressUris(
                        this@BuatLaporanActivity,
                        uriList,
                        maxCount = MAX_PHOTOS,
                    )
                }
                val uploadFiles = (compressedFiles + cameraFiles).take(MAX_PHOTOS)
                if (availableCategories.isEmpty()) {
                    val catRes = repository.fetchCategories()
                    if (catRes is ApiResult.Success && catRes.data.isNotEmpty()) {
                        availableCategories = catRes.data
                    }
                }
                val resolvedCategoryId = resolveMatchingServerCategoryId(selectedCategoryName) ?: selectedCategoryId
                selectedCategoryId = resolvedCategoryId
                val res = repository.createReport(
                    categoryId = resolvedCategoryId,
                    title = input.judul,
                    description = input.deskripsi,
                    location = input.lokasi,
                    latitude = selectedLat,
                    longitude = selectedLon,
                    incidentTime = serverTime,
                    photoFiles = uploadFiles,
                )

                when (res) {
                    is ApiResult.Success -> {
                        SiagaMotion.morphButtonSuccess(btnBuatSubmit, getString(R.string.motion_cta_success_sent)) {
                            setResult(Activity.RESULT_OK)
                            finish()
                        }
                    }
                    is ApiResult.ValidationError -> {
                        SiagaMotion.morphButtonErrorReset(btnBuatSubmit, getString(R.string.form_btn_submit))
                        res.fields[BuatLaporanValidator.FIELD_TITLE]?.firstOrNull()?.let { msg ->
                            buatJudulInput.setBackgroundResource(R.drawable.bg_buat_input_error)
                            buatJudulErrorRow.visibility = View.VISIBLE
                            buatJudulErrorText.text = msg
                        }
                        res.fields[BuatLaporanValidator.FIELD_LOCATION]?.firstOrNull()?.let { msg ->
                            buatAlamatInput.setBackgroundResource(R.drawable.bg_buat_input_error)
                            buatAlamatErrorText.visibility = View.VISIBLE
                            buatAlamatErrorText.text = msg
                        }
                        res.fields[BuatLaporanValidator.FIELD_DESCRIPTION]?.firstOrNull()?.let { msg ->
                            buatDeskripsiInput.setBackgroundResource(R.drawable.bg_buat_input_error)
                            buatDeskripsiErrorText.visibility = View.VISIBLE
                            buatDeskripsiErrorText.text = msg
                        }
                    }
                    is ApiResult.Unauthorized -> {
                        SiagaMotion.morphButtonErrorReset(btnBuatSubmit, getString(R.string.form_btn_submit))
                        setResult(RESULT_UNAUTHORIZED)
                        finish()
                    }
                    is ApiResult.Failure -> {
                        SiagaMotion.morphButtonErrorReset(btnBuatSubmit, getString(R.string.form_btn_submit))
                        buatDeskripsiErrorText.visibility = View.VISIBLE
                        buatDeskripsiErrorText.text = res.message
                    }
                }
            } finally {
                PhotoCompressionHelper.cleanupFiles(compressedFiles)
            }
        }
    }

    private fun applyValidationErrors(errors: Map<String, ValidationErrorCode>) {
        val titleErr = errors[BuatLaporanValidator.FIELD_TITLE]
        if (titleErr != null) {
            buatJudulInput.setBackgroundResource(R.drawable.bg_buat_input_error)
            buatJudulErrorRow.visibility = View.VISIBLE
            buatJudulErrorText.text = when (titleErr) {
                ValidationErrorCode.TITLE_REQUIRED -> getString(R.string.form_error_title_empty)
                else -> getString(R.string.error_title_max)
            }
        } else {
            buatJudulInput.setBackgroundResource(R.drawable.bg_buat_input)
            buatJudulErrorRow.visibility = View.GONE
        }

        val descErr = errors[BuatLaporanValidator.FIELD_DESCRIPTION]
        if (descErr != null) {
            buatDeskripsiInput.setBackgroundResource(R.drawable.bg_buat_input_error)
            buatDeskripsiErrorText.visibility = View.VISIBLE
            buatDeskripsiErrorText.setText(R.string.error_desc_min)
        } else {
            buatDeskripsiInput.setBackgroundResource(R.drawable.bg_buat_input)
            buatDeskripsiErrorText.visibility = View.INVISIBLE
        }

        val locErr = errors[BuatLaporanValidator.FIELD_LOCATION]
        if (locErr != null) {
            buatAlamatInput.setBackgroundResource(R.drawable.bg_buat_input_error)
            buatAlamatErrorText.visibility = View.VISIBLE
            buatAlamatErrorText.text = when (locErr) {
                ValidationErrorCode.LOCATION_REQUIRED -> getString(R.string.error_location_required)
                else -> getString(R.string.error_location_max)
            }
        } else {
            buatAlamatInput.setBackgroundResource(R.drawable.bg_buat_input)
            buatAlamatErrorText.visibility = View.GONE
        }
    }

    companion object {
        const val EXTRA_GUEST_MODE = Config.EXTRA_GUEST_MODE
        const val EXTRA_INIT_LAT = Config.EXTRA_INIT_LAT
        const val EXTRA_INIT_LON = Config.EXTRA_INIT_LON
        const val EXTRA_PRESELECTED_CATEGORY = Config.EXTRA_PRESELECTED_CATEGORY

        const val EXTRA_RESULT_TITLE = "extra_result_title"
        const val EXTRA_RESULT_CATEGORY = "extra_result_category"
        const val EXTRA_RESULT_LOCATION = "extra_result_location"
        const val EXTRA_RESULT_DESC = "extra_result_desc"
        const val EXTRA_RESULT_LAT = "extra_result_lat"
        const val EXTRA_RESULT_LON = "extra_result_lon"
        const val EXTRA_RESULT_TIME = "extra_result_time"

        const val RESULT_UNAUTHORIZED = 401
        private const val MAX_PHOTOS = 3
        private const val DEFAULT_LAT = -6.9175
        private const val DEFAULT_LON = 107.6191
    }
}
