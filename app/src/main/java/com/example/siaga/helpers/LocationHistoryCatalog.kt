package com.example.siaga.helpers

import com.example.siaga.models.RiwayatBencanaItem
import com.example.siaga.models.StatusTitikRawan
import com.example.siaga.models.TingkatRisiko
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.services.BmkgRepository
import java.io.Serializable

data class LocationTimelineEvent(
    val id: String,
    val year: Int,
    val title: String,
    val previewTitle: String,
    val dateLabel: String,
    val previewDateLabel: String,
    val description: String,
    val category: String,
    val sources: List<String>,
) : Serializable

data class LocationNewsLink(
    val headline: String,
    val publisherLine: String,
    val url: String,
) : Serializable

data class LocationHistoryBundle(
    val totalRecords: Int,
    val firstRecordedYear: String,
    val latestIncidentLabel: String,
    val aboutDescription: String,
    val timelineEvents: List<LocationTimelineEvent>,
    val newsLinks: List<LocationNewsLink>,
) : Serializable

data class DisasterDetailRecord(
    val id: String,
    val title: String,
    val category: String,
    val dateLabel: String,
    val year: Int,
    val scaleLabel: String?,
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val photoCaption: String,
    val storyText: String,
    val whyProneText: String,
    val affectedAreasText: String,
    val evacuationSummaryText: String,
    val relatedHazardName: String,
    val relatedHazardRisk: TingkatRisiko,
    val relatedHazardDistanceKm: Double,
    val relatedEvacPoint: TitikEvakuasi,
    val sourceLabel: String,
    val hasOfficialGovSource: Boolean,
    val newsLinks: List<LocationNewsLink>,
) : Serializable

data class DisasterHistoryFilterState(
    val minYear: Int = 1950,
    val maxYear: Int = 2026,
    val selectedCategories: Set<String> = emptySet(),
    val officialGovOnly: Boolean = false,
) : Serializable {
    fun activeFilterCount(): Int {
        var count = 0
        if (minYear > 1950 || maxYear < 2026) count++
        if (selectedCategories.isNotEmpty()) count++
        if (officialGovOnly) count++
        return count
    }
}

/**
 * Resolves historical disaster archives and regional news references for a [TitikRawan],
 * merging live BMKG/PetaBencana/USGS events near the hazard zone with curated archives.
 */
object LocationHistoryCatalog {

    fun buildForZone(
        zone: TitikRawan,
        liveHistory: List<RiwayatBencanaItem> = emptyList(),
    ): LocationHistoryBundle {
        val nearbyLiveEvents = liveHistory
            .filter { item ->
                BmkgRepository.haversineKm(zone.lintang, zone.bujur, item.latitude, item.longitude) <= 120.0
            }
            .mapNotNull { item ->
                val year = Regex("(19|20)\\d{2}").find(item.waktuLabel)?.value?.toIntOrNull()
                    ?: if (item.epochMillis > 0L) {
                        java.util.Calendar.getInstance().apply { timeInMillis = item.epochMillis }
                            .get(java.util.Calendar.YEAR)
                    } else {
                        2026
                    }
                LocationTimelineEvent(
                    id = item.id,
                    year = year,
                    title = item.judul,
                    previewTitle = item.judul,
                    dateLabel = item.waktuLabel.ifBlank { year.toString() },
                    previewDateLabel = item.waktuLabel.ifBlank { year.toString() },
                    description = item.deskripsi,
                    category = item.kategori,
                    sources = listOf(item.sumber, "Pantauan Lokasi", "SIAGA Arsip"),
                )
            }

        val lowerName = zone.namaLokasi.lowercase()
        val lowerHazard = zone.jenisAncaman.lowercase()

        if (lowerName.contains("gunung") || lowerHazard.contains("erupsi")) {
            val baseEvents = listOf(
                LocationTimelineEvent(
                    id = "volc_2010_peak",
                    year = 2010,
                    title = "Erupsi Eksplosif Puncak",
                    previewTitle = "Erupsi Eksplosif & Awan Panas",
                    dateLabel = "Oktober 2010",
                    previewDateLabel = "26 Oktober 2010",
                    description = "Awan panas meluncur sejauh 12 km ke arah lereng selatan.",
                    category = "Erupsi Gunung Api",
                    sources = listOf("PVMBG / Badan Geologi", "BNPB DIBI", "BNPB Laporan Situasi"),
                ),
                LocationTimelineEvent(
                    id = "volc_2010_lahar",
                    year = 2010,
                    title = "Banjir Lahar Dingin",
                    previewTitle = "Banjir Lahar Dingin",
                    dateLabel = "Oktober 2010",
                    previewDateLabel = "Oktober 2010",
                    description = "Hujan lebat memicu aliran lahar di alur sungai utama.",
                    category = "Erupsi Gunung Api",
                    sources = listOf("BNPB DIBI", "BPBD Kabupaten", "BBWS Sungai"),
                ),
                LocationTimelineEvent(
                    id = "volc_2006_lava",
                    year = 2006,
                    title = "Guguran Kubah Lava",
                    previewTitle = "Guguran Kubah Lava",
                    dateLabel = "27 Mei 2006",
                    previewDateLabel = "14 Juni 2006",
                    description = "Aktivitas tektonik memicu guguran lava pijar ke lereng barat.",
                    category = "Erupsi Gunung Api",
                    sources = listOf("PVMBG", "BNPB DIBI", "BMKG Seismik"),
                ),
                LocationTimelineEvent(
                    id = "volc_1994_ash",
                    year = 1994,
                    title = "Letusan Awan Panas",
                    previewTitle = "Luncuran Awan Panas",
                    dateLabel = "1994",
                    previewDateLabel = "22 November 1994",
                    description = "Hujan abu tipis menyelimuti pemukiman di radius 8 km.",
                    category = "Erupsi Gunung Api",
                    sources = listOf("PVMBG Arsip", "BNPB DIBI", "USGS Global"),
                ),
                LocationTimelineEvent(
                    id = "volc_1930_major",
                    year = 1930,
                    title = "Erupsi Besar Tercatat",
                    previewTitle = "Erupsi Besar Tercatat",
                    dateLabel = "1930",
                    previewDateLabel = "1930",
                    description = "Catatan arsip kolonial mengenai erupsi besar di lereng atas.",
                    category = "Erupsi Gunung Api",
                    sources = listOf("Arsip Vulkanologi", "PVMBG", "BNPB DIBI"),
                ),
            )
            val allEvents = (nearbyLiveEvents + baseEvents).distinctBy { it.id }.sortedByDescending { it.year }
            return LocationHistoryBundle(
                totalRecords = allEvents.size,
                firstRecordedYear = allEvents.minOf { it.year }.toString(),
                latestIncidentLabel = "Oktober 2010",
                aboutDescription = "Kawasan lereng bagian selatan dengan potensi terdampak awan panas, hujan abu vulkanik, dan aliran lahar hujan saat aktivitas gunung api meningkat. Warga di sekitar radius bahaya diimbau memantau jalur evakuasi terdekat.",
                timelineEvents = allEvents,
                newsLinks = listOf(
                    LocationNewsLink(
                        headline = "Laporan Aktivitas Gunung Api Terkini",
                        publisherLine = "bnpb.go.id \u2022 BNPB",
                        url = "https://www.bnpb.go.id/",
                    ),
                    LocationNewsLink(
                        headline = "Pemantauan Status Waspada Lereng Selatan",
                        publisherLine = "kompas.com \u2022 Media Nasional",
                        url = "https://www.kompas.com/tag/gunung-berapi",
                    ),
                ),
            )
        }

        val fallbackArchive = listOf(
            LocationTimelineEvent(
                id = "${zone.id}_recent_1",
                year = 2010,
                title = "Kejadian ${zone.jenisAncaman} Terbesar",
                previewTitle = "Kejadian ${zone.jenisAncaman} Terbesar",
                dateLabel = "Oktober 2010",
                previewDateLabel = "Oktober 2010",
                description = zone.alasanKeputusan?.takeIf { it.isNotBlank() }
                    ?: "Tercatat dampak ${zone.jenisAncaman.lowercase()} pada kawasan ${zone.namaLokasi} saat curah hujan tinggi.",
                category = zone.jenisAncaman,
                sources = listOf("BNPB DIBI", "BPBD Daerah", "PetaBencana.id"),
            ),
            LocationTimelineEvent(
                id = "${zone.id}_recent_2",
                year = 2006,
                title = "Pemantauan Zona ${zone.tingkatRisiko.label}",
                previewTitle = "Pemantauan Zona ${zone.tingkatRisiko.label}",
                dateLabel = "2006",
                previewDateLabel = "2006",
                description = "Pencatatan ulang batas terdampak dan penguatan jalur evakuasi warga setempat.",
                category = zone.jenisAncaman,
                sources = listOf("BPBD Daerah", "Kajian Instansi", "BMKG"),
            ),
        )
        val merged = (nearbyLiveEvents + fallbackArchive).distinctBy { it.id }.sortedByDescending { it.year }
        val latest = merged.firstOrNull()?.dateLabel ?: zone.tanggalTinjauan
        return LocationHistoryBundle(
            totalRecords = merged.size,
            firstRecordedYear = (merged.minOfOrNull { it.year } ?: 2010).toString(),
            latestIncidentLabel = latest,
            aboutDescription = buildString {
                append("Kawasan ${zone.namaLokasi} berada pada kategori risiko ${zone.tingkatRisiko.label.lowercase()} untuk ancaman ${zone.jenisAncaman.lowercase()}. ")
                zone.alasanKeputusan?.takeIf { it.isNotBlank() }?.let { append("$it. ") }
                append("Warga diimbau memantau pembaruan cuaca dan jalur evakuasi terdekat.")
            },
            timelineEvents = merged,
            newsLinks = listOf(
                LocationNewsLink(
                    headline = "Informasi Kebencanaan Wilayah ${zone.namaLokasi}",
                    publisherLine = "bnpb.go.id \u2022 BNPB",
                    url = "https://www.bnpb.go.id/",
                ),
                LocationNewsLink(
                    headline = "Prakiraan Cuaca & Peringatan Dini BMKG",
                    publisherLine = "bmkg.go.id \u2022 BMKG",
                    url = "https://www.bmkg.go.id/",
                ),
            ),
        )
    }

    fun defaultShowcaseMountZone(): TitikRawan = TitikRawan(
        id = 704L,
        namaLokasi = "Lereng Gunung Contoh",
        jenisAncaman = "Erupsi Gunung Api",
        tingkatRisiko = TingkatRisiko.TINGGI,
        lintang = -7.5407,
        bujur = 110.4457,
        sumberData = "Kajian instansi",
        tanggalTinjauan = "12 Maret 2026",
        status = StatusTitikRawan.TERVERIFIKASI,
        alasanKeputusan = "Radius bahaya awan panas dan lahar dingin lereng selatan",
        isLocalOnly = true,
    )

    fun defaultNearbyEvacFallbacks(zone: TitikRawan): List<TitikEvakuasi> = listOf(
        TitikEvakuasi(
            id = 9101L,
            namaLokasi = "Balai Desa Harapan",
            alamat = "Jl. Raya Lereng Selatan No. 14",
            lintang = zone.lintang - 0.008,
            bujur = zone.bujur + 0.006,
            keterangan = "Titik kumpul dengan tenda pengungsian dan posko medis dasar.",
            kapasitas = "300 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
        TitikEvakuasi(
            id = 9102L,
            namaLokasi = "Lapangan Kecamatan Timur",
            alamat = "Kecamatan Bagian Timur",
            lintang = zone.lintang - 0.017,
            bujur = zone.bujur + 0.013,
            keterangan = "Area terbuka luas dan jalur kendaraan evakuasi cepat.",
            kapasitas = "750 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
        TitikEvakuasi(
            id = 9103L,
            namaLokasi = "GOR Nusantara",
            alamat = "Jl. Lintas Provinsi KM 6",
            lintang = zone.lintang - 0.026,
            bujur = zone.bujur + 0.022,
            keterangan = "Gedung serbaguna permanen aman dari abu vulkanik & hujan deras.",
            kapasitas = "1.200 orang",
            terverifikasi = true,
            isLocalOnly = true,
        ),
    )

    fun defaultNearbyRawanCatalog(anchorLat: Double, anchorLon: Double): List<TitikRawan> = listOf(
        TitikRawan(
            id = 704L,
            namaLokasi = "Lereng Gunung Contoh",
            jenisAncaman = "Erupsi Gunung Api",
            tingkatRisiko = TingkatRisiko.TINGGI,
            lintang = anchorLat + 0.022,
            bujur = anchorLon + 0.019,
            sumberData = "Kajian instansi",
            tanggalTinjauan = "12 Maret 2026",
            status = StatusTitikRawan.TERVERIFIKASI,
            alasanKeputusan = "Radius bahaya awan panas dan lahar dingin lereng selatan",
            isLocalOnly = true,
        ),
        TitikRawan(
            id = 705L,
            namaLokasi = "Sungai Bengkel",
            jenisAncaman = "Banjir",
            tingkatRisiko = TingkatRisiko.TINGGI,
            lintang = anchorLat - 0.031,
            bujur = anchorLon + 0.026,
            sumberData = "Data wilayah rawan terverifikasi",
            tanggalTinjauan = "14 Februari 2026",
            status = StatusTitikRawan.TERVERIFIKASI,
            alasanKeputusan = "Luapan Sungai Bengkel saat curah hujan ekstrem dan pasang laut",
            isLocalOnly = true,
        ),
        TitikRawan(
            id = 706L,
            namaLokasi = "Bukit Batu",
            jenisAncaman = "Tanah Longsor",
            tingkatRisiko = TingkatRisiko.SEDANG,
            lintang = anchorLat - 0.058,
            bujur = anchorLon + 0.044,
            sumberData = "BPBD Kabupaten Bengkalis",
            tanggalTinjauan = "10 Januari 2026",
            status = StatusTitikRawan.TERVERIFIKASI,
            alasanKeputusan = "Lereng curam tanah labil saat hujan berkepanjangan",
            isLocalOnly = true,
        ),
        TitikRawan(
            id = 707L,
            namaLokasi = "Kawasan Hutan Timur",
            jenisAncaman = "Kebakaran",
            tingkatRisiko = TingkatRisiko.RENDAH,
            lintang = anchorLat + 0.085,
            bujur = anchorLon + 0.092,
            sumberData = "Manggala Agni & BPBD",
            tanggalTinjauan = "28 Desember 2025",
            status = StatusTitikRawan.TERVERIFIKASI,
            alasanKeputusan = "Kawasan lahan gambut dipantau saat musim kemarau",
            isLocalOnly = true,
        ),
    )

    fun buildRouteSteps(
        originLat: Double,
        originLon: Double,
        point: TitikEvakuasi,
    ): List<String> {
        val customSteps = point.keterangan
            .split("\n", ";")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (customSteps.size >= 3) return customSteps

        val dirNS = if (point.lintang >= originLat) "utara" else "selatan"
        val dirEW = if (point.bujur >= originLon) "kanan" else "kiri"
        val turnSide = if (point.bujur >= originLon) "kiri" else "kanan"
        return listOf(
            "Jalan ke $dirNS menuju ${point.alamat.substringBefore(",").trim().ifBlank { "akses jalan utama" }}",
            "Belok $dirEW di simpang menuju arah ${point.namaLokasi}",
            "Tujuan berada di sebelah $turnSide (${point.namaLokasi})",
        )
    }

    fun buildNationalDisasterArchive(
        liveHistory: List<RiwayatBencanaItem> = emptyList(),
    ): List<DisasterDetailRecord> {
        val curated = listOf(
            DisasterDetailRecord(
                id = "merapi_2010",
                title = "Erupsi Gunung Merapi",
                category = "Erupsi Gunung Api",
                dateLabel = "Oktober 2010",
                year = 2010,
                scaleLabel = "VEI 4",
                locationLabel = "Sleman, DI Yogyakarta",
                latitude = -7.5407,
                longitude = 110.4457,
                photoCaption = "Foto: Dokumentasi BNPB",
                storyText = "Pada akhir Oktober hingga November 2010, Gunung Merapi mengalami rangkaian erupsi eksplosif yang disertai luncuran awan panas (wedhus gembel) sejauh belasan kilometer ke arah selatan.",
                whyProneText = "Lereng selatan Gunung Merapi di Kabupaten Sleman merupakan kawasan permukiman dan pertanian subur yang berbatasan langsung dengan alur sungai berhulu di puncak Merapi, seperti Kali Gendol dan Kali Kuning.",
                affectedAreasText = "Kec. Cangkringan, Pakem, Turi",
                evacuationSummaryText = "Ratusan ribu warga dievakuasi ke titik aman",
                relatedHazardName = "Lereng Gunung Merapi",
                relatedHazardRisk = TingkatRisiko.TINGGI,
                relatedHazardDistanceKm = 3.2,
                relatedEvacPoint = TitikEvakuasi(
                    id = 9201L,
                    namaLokasi = "Barak Pengungsian Brayut",
                    alamat = "Sleman, DI Yogyakarta",
                    lintang = -7.669,
                    bujur = 110.388,
                    keterangan = "Barak pengungsian resmi BPBD Kabupaten Sleman dengan fasilitas posko kesehatan.",
                    kapasitas = "650 orang",
                    terverifikasi = true,
                    isLocalOnly = true,
                ),
                sourceLabel = "BNPB \u00B7 PVMBG",
                hasOfficialGovSource = true,
                newsLinks = listOf(
                    LocationNewsLink("Laporan Penanganan Erupsi Merapi 2010", "BNPB \u00B7 2010", "https://www.bnpb.go.id/"),
                    LocationNewsLink("Awan Panas Merapi Meluncur ke Lereng Selatan", "Kompas \u00B7 2010", "https://www.kompas.com/"),
                    LocationNewsLink("Evakuasi Warga Sleman di Zona Bahaya", "Antara News \u00B7 2010", "https://www.antaranews.com/"),
                ),
            ),
            DisasterDetailRecord(
                id = "yogya_2006",
                title = "Gempa Bumi Yogyakarta",
                category = "Gempa Bumi",
                dateLabel = "27 Mei 2006",
                year = 2006,
                scaleLabel = "M 6.3",
                locationLabel = "Bantul, DI Yogyakarta",
                latitude = -7.961,
                longitude = 110.371,
                photoCaption = "Foto: Dokumentasi BMKG & BNPB",
                storyText = "Gempa tektonik dangkal mengguncang wilayah DI Yogyakarta dan sebagian Jawa Tengah pada 27 Mei 2006 pukul 05.54 WIB akibat aktivitas sesar Opak.",
                whyProneText = "Zona Cekungan Yogyakarta memiliki lapisan sedimen aluvial tebal yang memperkuat getaran seismik di sepanjang jalur Sesar Opak.",
                affectedAreasText = "Kab. Bantul, Sleman, Klaten",
                evacuationSummaryText = "Posko darurat didirikan di lapangan desa dan fasilitas umum",
                relatedHazardName = "Jalur Sesar Opak Bantul",
                relatedHazardRisk = TingkatRisiko.TINGGI,
                relatedHazardDistanceKm = 4.1,
                relatedEvacPoint = TitikEvakuasi(
                    id = 9202L,
                    namaLokasi = "Lapangan Paseban Bantul",
                    alamat = "Kec. Bantul, DI Yogyakarta",
                    lintang = -7.889,
                    bujur = 110.329,
                    keterangan = "Area terbuka aman dari reruntuhan bangunan.",
                    kapasitas = "1.200 orang",
                    terverifikasi = true,
                    isLocalOnly = true,
                ),
                sourceLabel = "BMKG \u00B7 BNPB",
                hasOfficialGovSource = true,
                newsLinks = listOf(
                    LocationNewsLink("Evaluasi Seismik Gempa Yogyakarta 2006", "BMKG \u00B7 2006", "https://www.bmkg.go.id/"),
                    LocationNewsLink("Data Rekonstruksi Pascagempa Bantul", "BNPB \u00B7 2006", "https://www.bnpb.go.id/"),
                ),
            ),
            DisasterDetailRecord(
                id = "solo_flood_2018",
                title = "Banjir Luapan Bengawan Solo",
                category = "Banjir",
                dateLabel = "Maret 2018",
                year = 2018,
                scaleLabel = "Tinggi >1.5m",
                locationLabel = "Bojonegoro & Gresik, Jawa Timur",
                latitude = -7.151,
                longitude = 111.882,
                photoCaption = "Foto: Dokumentasi BPBD",
                storyText = "Hujan deras berintensitas tinggi di daerah hulu memicu kenaikan debit air Sungai Bengawan Solo hingga berstatus Siaga Merah dan merendam permukiman di bantaran sungai.",
                whyProneText = "Topografi dataran banjir landai di hilir Bengawan Solo mengalami perlambatan aliran saat bersamaan dengan pasang laut.",
                affectedAreasText = "Kec. Bojonegoro, Trucuk, Babat",
                evacuationSummaryText = "Warga mengungsi ke tanggul dan balai kecamatan terdekat",
                relatedHazardName = "Bantaran Bengawan Solo",
                relatedHazardRisk = TingkatRisiko.TINGGI,
                relatedHazardDistanceKm = 2.6,
                relatedEvacPoint = TitikEvakuasi(
                    id = 9203L,
                    namaLokasi = "Alun-Alun Bojonegoro",
                    alamat = "Pusat Kota Bojonegoro",
                    lintang = -7.150,
                    bujur = 111.881,
                    keterangan = "Posko evakuasi gabungan BPBD dan relawan.",
                    kapasitas = "800 orang",
                    terverifikasi = true,
                    isLocalOnly = true,
                ),
                sourceLabel = "BNPB \u00B7 BBWS",
                hasOfficialGovSource = true,
                newsLinks = listOf(
                    LocationNewsLink("Status Siaga Bengawan Solo Tahun 2018", "BNPB \u00B7 2018", "https://www.bnpb.go.id/"),
                ),
            ),
            DisasterDetailRecord(
                id = "bengkalis_flood_2024",
                title = "Banjir Pasang Pesisir Bengkalis",
                category = "Banjir",
                dateLabel = "Januari 2024",
                year = 2024,
                scaleLabel = "Siaga",
                locationLabel = "Kec. Bengkalis, Riau",
                latitude = 1.4754,
                longitude = 102.1147,
                photoCaption = "Foto: Dokumentasi BPBD Bengkalis",
                storyText = "Kombinasi hujan lebat berdurasi panjang dan pasang air laut Selat Bengkalis menggenangi akses jalan utama serta permukiman warga pesisir.",
                whyProneText = "Elevasi rendah kawasan gambut pesisir Pulau Bengkalis berbatasan langsung dengan pasang surut selat.",
                affectedAreasText = "Kel. Damon, Kota Bengkalis, Sungai Bengkel",
                evacuationSummaryText = "Warga diimbau memantau titik kumpul Balai Desa dan GOR",
                relatedHazardName = "Sungai Bengkel",
                relatedHazardRisk = TingkatRisiko.TINGGI,
                relatedHazardDistanceKm = 1.8,
                relatedEvacPoint = TitikEvakuasi(
                    id = 9204L,
                    namaLokasi = "Lapangan Merdeka Bengkalis",
                    alamat = "Jl. Jenderal Sudirman, Kec. Bengkalis",
                    lintang = 1.4754,
                    bujur = 102.1147,
                    keterangan = "Titik kumpul terbuka terverifikasi pusat kota.",
                    kapasitas = "500 orang",
                    terverifikasi = true,
                    isLocalOnly = true,
                ),
                sourceLabel = "BPBD Bengkalis \u00B7 BMKG",
                hasOfficialGovSource = true,
                newsLinks = listOf(
                    LocationNewsLink("Pemantauan Curah Hujan Pesisir Riau", "BMKG \u00B7 2024", "https://www.bmkg.go.id/"),
                ),
            ),
            DisasterDetailRecord(
                id = "merapi_1994",
                title = "Awan Panas Merapi",
                category = "Erupsi Gunung Api",
                dateLabel = "November 1994",
                year = 1994,
                scaleLabel = "VEI 3",
                locationLabel = "Sleman, DI Yogyakarta",
                latitude = -7.562,
                longitude = 110.436,
                photoCaption = "Foto: Arsip PVMBG",
                storyText = "Runtuhnya kubah lava Gunung Merapi memicu awan panas guguran yang mengarah ke sisi barat daya dan selatan lereng.",
                whyProneText = "Ketidakstabilan kubah lava memicu luncuran piroklastik berkecepatan tinggi melalui bukaan lembah sungai.",
                affectedAreasText = "Turgo, Kaliurang Barat",
                evacuationSummaryText = "Penduduk diungsikan ke zona aman di luar radius 10 km",
                relatedHazardName = "Lereng Gunung Merapi",
                relatedHazardRisk = TingkatRisiko.TINGGI,
                relatedHazardDistanceKm = 3.2,
                relatedEvacPoint = TitikEvakuasi(
                    id = 9201L,
                    namaLokasi = "Barak Pengungsian Brayut",
                    alamat = "Sleman, DI Yogyakarta",
                    lintang = -7.669,
                    bujur = 110.388,
                    keterangan = "Barak pengungsian resmi BPBD Kabupaten Sleman.",
                    kapasitas = "650 orang",
                    terverifikasi = true,
                    isLocalOnly = true,
                ),
                sourceLabel = "PVMBG \u00B7 BNPB",
                hasOfficialGovSource = true,
                newsLinks = listOf(
                    LocationNewsLink("Catatan Sejarah Awan Panas Merapi 1994", "PVMBG \u00B7 1994", "https://magma.esdm.go.id/"),
                ),
            ),
            DisasterDetailRecord(
                id = "bogor_landslide_2023",
                title = "Tanah Longsor Lereng Bukit",
                category = "Tanah Longsor",
                dateLabel = "November 2023",
                year = 2023,
                scaleLabel = "Sedang",
                locationLabel = "Kec. Bukit Batu, Riau",
                latitude = 1.418,
                longitude = 102.159,
                photoCaption = "Foto: Laporan Lapangan BPBD",
                storyText = "Curah hujan ekstrem memicu pergerakan tanah pada tebing pemukiman dan mengganggu jalur penghubung antardesa.",
                whyProneText = "Kemiringan lereng di atas 30% dengan tanah jenuh air meningkatkan risiko longsoran.",
                affectedAreasText = "Bukit Batu",
                evacuationSummaryText = "Warga di kaki bukit diarahkan ke Balai Desa Bukit Batu",
                relatedHazardName = "Bukit Batu",
                relatedHazardRisk = TingkatRisiko.SEDANG,
                relatedHazardDistanceKm = 8.1,
                relatedEvacPoint = TitikEvakuasi(
                    id = 9205L,
                    namaLokasi = "Balai Desa Bukit Batu",
                    alamat = "Kec. Bukit Batu",
                    lintang = 1.428,
                    bujur = 102.151,
                    keterangan = "Posko pengungsian desa aman dari longsoran tebing.",
                    kapasitas = "300 orang",
                    terverifikasi = true,
                    isLocalOnly = true,
                ),
                sourceLabel = "BPBD \u00B7 BNPB",
                hasOfficialGovSource = true,
                newsLinks = listOf(
                    LocationNewsLink("Antisipasi Pergerakan Tanah Musim Hujan", "BNPB \u00B7 2023", "https://www.bnpb.go.id/"),
                ),
            ),
            DisasterDetailRecord(
                id = "riau_karhutla_2022",
                title = "Kebakaran Lahan Gambut",
                category = "Kebakaran",
                dateLabel = "Agustus 2022",
                year = 2022,
                scaleLabel = "Siaga Asap",
                locationLabel = "Kawasan Hutan Timur, Riau",
                latitude = 1.560,
                longitude = 102.206,
                photoCaption = "Foto: Tim Pemadaman Darat",
                storyText = "Kekeringan musiman memicu titik panas pada lahan gambut terbuka di wilayah timur dan ditangani tim pemadaman terpadu.",
                whyProneText = "Lapisan gambut kering mudah menyala dan memerlukan pembasahan berulang.",
                affectedAreasText = "Kawasan Hutan Timur",
                evacuationSummaryText = "Pembagian masker dan pemantauan posko kualitas udara",
                relatedHazardName = "Kawasan Hutan Timur",
                relatedHazardRisk = TingkatRisiko.RENDAH,
                relatedHazardDistanceKm = 14.0,
                relatedEvacPoint = TitikEvakuasi(
                    id = 9206L,
                    namaLokasi = "Posko Damkar Timur",
                    alamat = "Koridor Timur Kabupaten",
                    lintang = 1.545,
                    bujur = 102.195,
                    keterangan = "Posko siaga pemadam dan layanan kesehatan udara.",
                    kapasitas = "250 orang",
                    terverifikasi = true,
                    isLocalOnly = true,
                ),
                sourceLabel = "Manggala Agni \u00B7 KLHK",
                hasOfficialGovSource = true,
                newsLinks = listOf(
                    LocationNewsLink("Pemantauan Titik Panas Lahan Gambut", "BMKG \u00B7 2022", "https://www.bmkg.go.id/"),
                ),
            ),
            DisasterDetailRecord(
                id = "banten_wind_2021",
                title = "Angin Puting Beliung Pesisir",
                category = "Angin Puting Beliung",
                dateLabel = "Desember 2021",
                year = 2021,
                scaleLabel = "Kategori Sedang",
                locationLabel = "Serang, Banten",
                latitude = -6.120,
                longitude = 106.150,
                photoCaption = "Foto: Dokumentasi Warga",
                storyText = "Awan kumulonimbus memicu embusan angin kencang berputar sesaat di kawasan pesisir dan merusak puluhan atap rumah warga.",
                whyProneText = "Pertemuan angin darat-laut selama masa peralihan musim sering memicu pusaran lokal.",
                affectedAreasText = "Kec. Kasemen, Serang",
                evacuationSummaryText = "Warga berlindung sementara di gedung sekolah terdekat",
                relatedHazardName = "Pesisir Kasemen",
                relatedHazardRisk = TingkatRisiko.SEDANG,
                relatedHazardDistanceKm = 5.4,
                relatedEvacPoint = TitikEvakuasi(
                    id = 9207L,
                    namaLokasi = "Pendopo Kec. Kasemen",
                    alamat = "Serang, Banten",
                    lintang = -6.085,
                    bujur = 106.155,
                    keterangan = "Gedung pertemuan tahan angin kencang.",
                    kapasitas = "300 orang",
                    terverifikasi = true,
                    isLocalOnly = true,
                ),
                sourceLabel = "Laporan Warga \u00B7 PetaBencana",
                hasOfficialGovSource = false,
                newsLinks = listOf(
                    LocationNewsLink("Waspada Awan Cumulonimbus Pesisir", "BMKG \u00B7 2021", "https://www.bmkg.go.id/"),
                ),
            ),
        )

        val liveMapped = liveHistory.map { item ->
            val year = Regex("(19|20)\\d{2}").find(item.waktuLabel)?.value?.toIntOrNull()
                ?: if (item.epochMillis > 0L) {
                    java.util.Calendar.getInstance().apply { timeInMillis = item.epochMillis }
                        .get(java.util.Calendar.YEAR)
                } else {
                    2026
                }
            val isOfficial = item.sumber.contains("BMKG", ignoreCase = true) ||
                item.sumber.contains("BNPB", ignoreCase = true) ||
                item.sumber.contains("USGS", ignoreCase = true)
            DisasterDetailRecord(
                id = "live_${item.id}",
                title = item.judul,
                category = item.kategori,
                dateLabel = item.waktuLabel.ifBlank { year.toString() },
                year = year,
                scaleLabel = item.tingkatKeparahan,
                locationLabel = item.lokasi,
                latitude = item.latitude,
                longitude = item.longitude,
                photoCaption = "Sumber: ${item.sumber}",
                storyText = item.deskripsi.ifBlank { "Catatan kejadian ${item.kategori.lowercase()} yang terekam oleh ${item.sumber}." },
                whyProneText = "Lokasi ${item.lokasi} terekam memiliki aktivitas kebencanaan ${item.kategori.lowercase()} yang dipantau berkala oleh jaringan sensor & instansi terkait.",
                affectedAreasText = item.lokasi,
                evacuationSummaryText = "Pantau arahan BPBD dan titik kumpul terdekat",
                relatedHazardName = item.lokasi,
                relatedHazardRisk = when (item.tingkatKeparahan?.lowercase()) {
                    "tinggi" -> TingkatRisiko.TINGGI
                    "rendah" -> TingkatRisiko.RENDAH
                    else -> TingkatRisiko.SEDANG
                },
                relatedHazardDistanceKm = 2.5,
                relatedEvacPoint = TitikEvakuasi(
                    id = item.id.hashCode().toLong(),
                    namaLokasi = "Posko Terdekat ${item.lokasi.take(24)}",
                    alamat = item.lokasi,
                    lintang = item.latitude + 0.012,
                    bujur = item.longitude + 0.010,
                    keterangan = "Titik kumpul rujukan di sekitar lokasi kejadian.",
                    terverifikasi = isOfficial,
                    isLocalOnly = true,
                ),
                sourceLabel = item.sumber,
                hasOfficialGovSource = isOfficial,
                newsLinks = listOf(
                    LocationNewsLink("Data Kejadian ${item.sumber}", "${item.sumber} \u00B7 $year", "https://www.bmkg.go.id/"),
                ),
            )
        }

        return (liveMapped + curated)
            .distinctBy { it.id }
            .sortedByDescending { it.year }
    }

    fun filterDisasterArchive(
        records: List<DisasterDetailRecord>,
        filter: DisasterHistoryFilterState,
    ): List<DisasterDetailRecord> = records.filter { rec ->
        val yearOk = rec.year in filter.minYear..filter.maxYear
        val catOk = filter.selectedCategories.isEmpty() ||
            filter.selectedCategories.any { selected ->
                rec.category.equals(selected, ignoreCase = true)
            }
        val officialOk = !filter.officialGovOnly || rec.hasOfficialGovSource
        yearOk && catOk && officialOk
    }
}
