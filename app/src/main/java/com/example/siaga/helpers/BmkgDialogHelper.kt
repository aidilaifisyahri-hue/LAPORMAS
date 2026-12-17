package com.example.siaga.helpers

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.view.LayoutInflater
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.LifecycleCoroutineScope
import com.example.siaga.R
import com.example.siaga.models.ApiResult
import com.example.siaga.models.LocationSource
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.models.WilayahItem
import com.example.siaga.services.BmkgRepository
import com.example.siaga.views.ZoomableImageView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * Shared interactive dialogs for BMKG/Wilayah selection and Weather Radar / Shakemap viewing
 * so both `BmkgDashboardController` and `InformasiCuacaActivity` reuse one canonical flow.
 */
object BmkgDialogHelper {

    fun showRadarDialog(
        activity: AppCompatActivity,
        scope: LifecycleCoroutineScope,
        repository: BmkgRepository,
        initialUrl: String,
        showRadarModeTabs: Boolean,
        titleRes: Int,
        latitude: Double? = null,
        longitude: Double? = null,
        startOnLiveRadar: Boolean = false,
    ) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_radar_cuaca, null)
        val chipGroup = view.findViewById<ChipGroup>(R.id.radarModeChipGroup)
        val zoomImage = view.findViewById<ZoomableImageView>(R.id.radarZoomImage)
        val loadingOverlay = view.findViewById<View>(R.id.radarLoadingOverlay)
        val errorOverlay = view.findViewById<View>(R.id.radarErrorOverlay)
        val errorText = view.findViewById<TextView>(R.id.radarErrorText)
        val btnRetry = view.findViewById<MaterialButton>(R.id.btnRadarRetry)
        val btnZoomOut = view.findViewById<MaterialButton>(R.id.btnRadarZoomOut)
        val btnZoomIn = view.findViewById<MaterialButton>(R.id.btnRadarZoomIn)
        val btnReset = view.findViewById<MaterialButton>(R.id.btnRadarResetZoom)
        val tsLabel = view.findViewById<TextView>(R.id.radarTimestampLabel)
        val noteView = view.findViewById<TextView>(R.id.radarLimitationNote)

        chipGroup.visibility = if (showRadarModeTabs) View.VISIBLE else View.GONE
        if (!showRadarModeTabs) {
            noteView.text =
                "Peta tingkat guncangan (MMI) resmi dari BMKG TEWS. Cubit atau geser untuk memperbesar area terdampak."
        }

        var selectedModeId = when {
            !showRadarModeTabs -> R.id.chipRadarRain
            startOnLiveRadar -> R.id.chipRadarLive
            initialUrl == BmkgRepository.RADAR_CLOUD_URL -> R.id.chipRadarCloud
            else -> R.id.chipRadarRain
        }
        if (showRadarModeTabs) {
            chipGroup.check(selectedModeId)
        }

        fun showImageError(message: String) {
            loadingOverlay.visibility = View.GONE
            errorOverlay.visibility = View.VISIBLE
            errorText.text = message
        }

        fun loadSelectedRadar() {
            loadingOverlay.visibility = View.VISIBLE
            errorOverlay.visibility = View.GONE
            scope.launch {
                if (showRadarModeTabs && selectedModeId == R.id.chipRadarLive) {
                    val lat = latitude ?: Config.DEFAULT_LOKASI.latitude ?: -6.164721
                    val lon = longitude ?: Config.DEFAULT_LOKASI.longitude ?: 106.845384
                    when (val tileRes = repository.fetchRainViewerLiveTile(lat, lon, zoom = 5)) {
                        is ApiResult.Success -> {
                            val info = tileRes.data
                            val osmDeferred = async { repository.fetchImageWithMeta(info.osmTileUrl) }
                            val radarDeferred = async { repository.fetchImageWithMeta(info.radarTileUrl) }
                            val osmRes = osmDeferred.await()
                            val radarRes = radarDeferred.await()

                            if (radarRes is ApiResult.Success) {
                                val radarBytes = radarRes.data.first
                                val radarBmp = BitmapFactory.decodeByteArray(radarBytes, 0, radarBytes.size)
                                val osmBmp = if (osmRes is ApiResult.Success) {
                                    BitmapFactory.decodeByteArray(osmRes.data.first, 0, osmRes.data.first.size)
                                } else {
                                    null
                                }
                                loadingOverlay.visibility = View.GONE
                                val finalBmp = combineTileAndRadar(osmBmp, radarBmp)
                                if (finalBmp != null) {
                                    zoomImage.setImageBitmap(finalBmp)
                                    tsLabel.text = info.updatedLabel
                                    noteView.text =
                                        "Radar hujan real-time RainViewer dipadukan peta OSM sekitar koordinat terpilih. Cubit untuk memperbesar."
                                } else {
                                    showImageError("Gagal merender citra radar RainViewer.")
                                }
                            } else {
                                showImageError((radarRes as? ApiResult.Failure)?.message ?: "Gagal memuat tile radar RainViewer.")
                            }
                        }

                        is ApiResult.Failure -> showImageError(tileRes.message)
                        else -> showImageError("Indeks radar RainViewer tidak tersedia saat ini.")
                    }
                    return@launch
                }

                val targetUrl = if (!showRadarModeTabs) {
                    initialUrl
                } else if (selectedModeId == R.id.chipRadarCloud) {
                    BmkgRepository.RADAR_CLOUD_URL
                } else {
                    BmkgRepository.RADAR_RAIN_URL
                }

                when (val res = repository.fetchImageWithMeta(targetUrl)) {
                    is ApiResult.Success -> {
                        val bytes = res.data.first
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        loadingOverlay.visibility = View.GONE
                        if (bitmap != null) {
                            zoomImage.setImageBitmap(bitmap)
                            val mod = res.data.second ?: "Data terkini BMKG"
                            tsLabel.text = "Pembaruan citra: $mod"
                            if (showRadarModeTabs) {
                                noteView.setText(R.string.radar_limitation_note)
                            }
                        } else {
                            showImageError("Gagal menampilkan format gambar BMKG.")
                        }
                    }

                    is ApiResult.Failure -> showImageError(res.message)
                    else -> showImageError("Citra BMKG tidak tersedia saat ini.")
                }
            }
        }

        chipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val nextId = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            if (nextId != selectedModeId) {
                selectedModeId = nextId
                loadSelectedRadar()
            }
        }

        btnRetry.setOnClickListener { loadSelectedRadar() }
        btnZoomIn.setOnClickListener { zoomImage.zoomIn() }
        btnZoomOut.setOnClickListener { zoomImage.zoomOut() }
        btnReset.setOnClickListener { zoomImage.resetZoom() }

        val dialog = AlertDialog.Builder(activity)
            .setTitle(titleRes)
            .setView(view)
            .setPositiveButton(R.string.detail_btn_close, null)
            .create()
        SiagaMotion.showDialogAsymmetric(dialog)

        loadSelectedRadar()
    }

    private fun combineTileAndRadar(osmBase: Bitmap?, radarOverlay: Bitmap?): Bitmap? {
        if (radarOverlay == null) return osmBase
        if (osmBase == null) return radarOverlay
        val width = maxOf(osmBase.width, radarOverlay.width)
        val height = maxOf(osmBase.height, radarOverlay.height)
        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val baseScaled = Bitmap.createScaledBitmap(osmBase, width, height, true)
        val radarScaled = Bitmap.createScaledBitmap(radarOverlay, width, height, true)
        canvas.drawBitmap(baseScaled, 0f, 0f, null)
        val overlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { alpha = 215 }
        canvas.drawBitmap(radarScaled, 0f, 0f, overlayPaint)
        return output
    }

    fun showRegionPickerDialog(
        activity: AppCompatActivity,
        scope: LifecycleCoroutineScope,
        repository: BmkgRepository,
        currentLokasi: ResolvedLokasi,
        fallbackLat: Double?,
        fallbackLon: Double?,
        onApplied: (ResolvedLokasi) -> Unit,
    ) {
        val view = LayoutInflater.from(activity).inflate(R.layout.dialog_pilih_wilayah, null)
        val statusText = view.findViewById<TextView>(R.id.pickerStatusText)
        val spProv = view.findViewById<Spinner>(R.id.spinnerProvince)
        val spRegency = view.findViewById<Spinner>(R.id.spinnerRegency)
        val spDistrict = view.findViewById<Spinner>(R.id.spinnerDistrict)
        val spVillage = view.findViewById<Spinner>(R.id.spinnerVillage)

        fun bindSpinner(spinner: Spinner, items: List<WilayahItem>) {
            val adapter = ArrayAdapter(activity, android.R.layout.simple_spinner_item, items).apply {
                setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            }
            spinner.adapter = adapter
        }

        val dialog = AlertDialog.Builder(activity)
            .setTitle(R.string.picker_region_title)
            .setView(view)
            .setNegativeButton(R.string.form_btn_cancel, null)
            .setPositiveButton(R.string.picker_region_apply, null)
            .create()

        dialog.setOnShowListener {
            val applyBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            applyBtn.isEnabled = false

            fun loadVillagesFor(districtCode: String) {
                statusText.visibility = View.VISIBLE
                statusText.setText(R.string.picker_region_loading)
                applyBtn.isEnabled = false
                scope.launch {
                    when (val res = repository.fetchVillages(districtCode)) {
                        is ApiResult.Success -> {
                            statusText.visibility = View.GONE
                            bindSpinner(spVillage, res.data)
                            applyBtn.isEnabled = res.data.isNotEmpty()
                        }

                        is ApiResult.Failure -> {
                            statusText.visibility = View.VISIBLE
                            statusText.text = res.message
                        }

                        else -> Unit
                    }
                }
            }

            fun loadDistrictsFor(regencyCode: String) {
                statusText.visibility = View.VISIBLE
                statusText.setText(R.string.picker_region_loading)
                applyBtn.isEnabled = false
                scope.launch {
                    when (val res = repository.fetchDistricts(regencyCode)) {
                        is ApiResult.Success -> {
                            bindSpinner(spDistrict, res.data)
                            res.data.firstOrNull()?.let { loadVillagesFor(it.code) }
                        }

                        is ApiResult.Failure -> {
                            statusText.visibility = View.VISIBLE
                            statusText.text = res.message
                        }

                        else -> Unit
                    }
                }
            }

            fun loadRegenciesFor(provinceCode: String) {
                statusText.visibility = View.VISIBLE
                statusText.setText(R.string.picker_region_loading)
                applyBtn.isEnabled = false
                scope.launch {
                    when (val res = repository.fetchRegencies(provinceCode)) {
                        is ApiResult.Success -> {
                            bindSpinner(spRegency, res.data)
                            res.data.firstOrNull()?.let { loadDistrictsFor(it.code) }
                        }

                        is ApiResult.Failure -> {
                            statusText.visibility = View.VISIBLE
                            statusText.text = res.message
                        }

                        else -> Unit
                    }
                }
            }

            spProv.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    (spProv.selectedItem as? WilayahItem)?.let { loadRegenciesFor(it.code) }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
            spRegency.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    (spRegency.selectedItem as? WilayahItem)?.let { loadDistrictsFor(it.code) }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }
            spDistrict.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                    (spDistrict.selectedItem as? WilayahItem)?.let { loadVillagesFor(it.code) }
                }

                override fun onNothingSelected(parent: AdapterView<*>?) = Unit
            }

            statusText.visibility = View.VISIBLE
            statusText.setText(R.string.picker_region_loading)
            scope.launch {
                when (val provRes = repository.fetchProvinces()) {
                    is ApiResult.Success -> {
                        bindSpinner(spProv, provRes.data)
                        val matchIdx = provRes.data.indexOfFirst {
                            BmkgRepository.normalizeRegionName(it.name) ==
                                BmkgRepository.normalizeRegionName(currentLokasi.provinsi)
                        }
                        if (matchIdx > 0) {
                            spProv.setSelection(matchIdx, false)
                            loadRegenciesFor(provRes.data[matchIdx].code)
                        }
                    }

                    is ApiResult.Failure -> {
                        statusText.visibility = View.VISIBLE
                        statusText.text = provRes.message
                    }

                    else -> Unit
                }
            }

            applyBtn.setOnClickListener {
                val prov = spProv.selectedItem as? WilayahItem ?: return@setOnClickListener
                val regency = spRegency.selectedItem as? WilayahItem ?: return@setOnClickListener
                val district = spDistrict.selectedItem as? WilayahItem ?: return@setOnClickListener
                val village = spVillage.selectedItem as? WilayahItem ?: return@setOnClickListener

                val resolved = ResolvedLokasi(
                    adm4 = village.code,
                    provinsi = prov.name,
                    kotkab = regency.name,
                    kecamatan = district.name,
                    desa = village.name,
                    latitude = fallbackLat,
                    longitude = fallbackLon,
                    source = LocationSource.MANUAL,
                )
                onApplied(resolved)
                dialog.dismiss()
            }
        }
        SiagaMotion.showDialogAsymmetric(dialog)
    }
}
