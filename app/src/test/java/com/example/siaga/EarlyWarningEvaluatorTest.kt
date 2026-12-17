package com.example.siaga

import com.example.siaga.helpers.EarlyWarningEvaluator
import com.example.siaga.models.CuacaWilayah
import com.example.siaga.models.GempaInfo
import com.example.siaga.models.LocationSource
import com.example.siaga.models.PeringatanDini
import com.example.siaga.models.PrakiraanSlot
import com.example.siaga.models.PreferensiNotifikasi
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.models.TingkatPeringatan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EarlyWarningEvaluatorTest {

    private val kemayoran = ResolvedLokasi(
        adm4 = "31.71.03.1001",
        provinsi = "DKI Jakarta",
        kotkab = "Kota Adm. Jakarta Pusat",
        kecamatan = "Kemayoran",
        desa = "Kemayoran",
        latitude = -6.1647,
        longitude = 106.8453,
        source = LocationSource.GPS,
    )

    @Test
    fun evaluate_generatesTsunamiAwasAndExtremeWeatherSiagaAndAdminBulletins() {
        val gempa = GempaInfo(
            tanggal = "03 Des 2026",
            jam = "01:00 WIB",
            dateTimeIso = "2026-12-03T01:00:00+07:00",
            lintang = "6.50 LS",
            bujur = "105.20 BT",
            latitude = -6.50,
            longitude = 105.20,
            magnitude = 7.1,
            magnitudeText = "7.1",
            kedalaman = "10 km",
            wilayah = "Selat Sunda",
            potensi = "Berpotensi tsunami untuk wilayah pesisir",
            dirasakan = null,
            shakemapFile = null,
        )
        val stormSlot = PrakiraanSlot(
            utcDatetime = "2026-12-03 03:00:00",
            localDatetime = "2026-12-03 10:00:00",
            dayLabel = "03 Des",
            hourLabel = "10:00 WIB",
            tempC = 26,
            humidityPct = 92,
            weatherDesc = "Hujan Petir",
            weatherCode = 95,
            windSpeedKmh = 38.0,
            windFrom = "W",
            cloudCoverPct = 95,
            visibilityText = "4 km",
        )
        val cuaca = CuacaWilayah(
            adm4 = "31.71.03.1001",
            provinsi = "DKI Jakarta",
            kotkab = "Kota Adm. Jakarta Pusat",
            kecamatan = "Kemayoran",
            desa = "Kemayoran",
            timezone = "Asia/Jakarta",
            analysisDate = null,
            currentSlot = stormSlot,
            upcomingSlots = emptyList(),
        )
        val adminWarning = PeringatanDini(
            id = "adm-1",
            jenisBahaya = "Luapan Kali",
            wilayahSasaran = "Kemayoran, Jakarta Pusat",
            tingkat = TingkatPeringatan.SIAGA,
            pesan = "Debit sungai meningkat.",
            saranKewaspadaan = "Pantau ketinggian air.",
            masaBerlaku = "Hingga malam ini",
            sumber = "Admin SIAGA",
            isOtomatis = false,
            aktif = true,
            dibatalkan = false,
        )

        val warnings = EarlyWarningEvaluator.evaluate(cuaca, gempa, listOf(adminWarning), kemayoran)
        assertEquals(3, warnings.size)
        assertEquals(TingkatPeringatan.AWAS, warnings.first().tingkat)
        assertTrue(warnings.any { it.jenisBahaya.contains("Cuaca Ekstrem") && it.tingkat == TingkatPeringatan.SIAGA })
    }

    @Test
    fun filterForPreferences_preservesCriticalAwasOverride_evenWhenMutedAndOutOfRegion() {
        val tsunami = PeringatanDini(
            id = "bmkg-gempa-tsunami",
            jenisBahaya = "Gempa M 7.2 dan Potensi Tsunami",
            wilayahSasaran = "Maluku Tengah",
            tingkat = TingkatPeringatan.AWAS,
            pesan = "Potensi tsunami.",
            saranKewaspadaan = "Menjauh dari pantai.",
            masaBerlaku = "Segera",
            sumber = "Otomatis dari BMKG TEWS",
            isOtomatis = true,
        )
        val distantRain = PeringatanDini(
            id = "bmkg-cuaca-far",
            jenisBahaya = "Cuaca Ekstrem",
            wilayahSasaran = "Jayapura",
            tingkat = TingkatPeringatan.SIAGA,
            pesan = "Hujan petir di Jayapura.",
            saranKewaspadaan = "Waspada.",
            masaBerlaku = "12:00",
            sumber = "Otomatis dari BMKG Prakiraan",
            isOtomatis = true,
        )

        val mutedPrefs = PreferensiNotifikasi(
            gempa = false,
            cuacaEkstrem = false,
            banjirLongsor = false,
            peringatanAdmin = false,
            hanyaWilayahSaya = true,
        )

        val evaluated = EarlyWarningEvaluator.filterForPreferences(
            warnings = listOf(tsunami, distantRain),
            preferences = mutedPrefs,
            userLokasi = kemayoran,
        )

        assertEquals(1, evaluated.size)
        assertEquals("bmkg-gempa-tsunami", evaluated.first().warning.id)
        assertTrue(evaluated.first().isSafetyOverride)

        // When prefs enable local scope and weather, distant region still stays filtered out for non-AWAS.
        val regionalWeatherPrefs = PreferensiNotifikasi(cuacaEkstrem = true, hanyaWilayahSaya = true)
        val filteredWeather = EarlyWarningEvaluator.filterForPreferences(
            warnings = listOf(distantRain),
            preferences = regionalWeatherPrefs,
            userLokasi = kemayoran,
        )
        assertFalse(filteredWeather.any { it.warning.id == "bmkg-cuaca-far" })
    }
}
