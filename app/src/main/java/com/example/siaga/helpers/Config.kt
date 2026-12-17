package com.example.siaga.helpers

import com.example.siaga.models.LocationSource
import com.example.siaga.models.ResolvedLokasi

class Config {
    companion object {
        const val SPLASH_SCREEN_DELAY: Long = 450L
        const val BASE_URL: String = "http://192.168.108.199:8000/api/"

        const val BMKG_WEATHER_BASE_URL: String = "https://api.bmkg.go.id/"
        const val BMKG_TEWS_BASE_URL: String = "https://data.bmkg.go.id/DataMKG/TEWS/"
        const val BMKG_IMAGE_BASE_URL: String = "https://inderaja.bmkg.go.id/"
        const val WILAYAH_BASE_URL: String = "https://wilayah.id/api/"
        const val NOMINATIM_BASE_URL: String = "https://nominatim.openstreetmap.org/"
        const val PETABENCANA_BASE_URL: String = "https://data.petabencana.id/"
        const val USGS_BASE_URL: String = "https://earthquake.usgs.gov/fdsnws/event/1/"
        const val OPEN_METEO_BASE_URL: String = "https://api.open-meteo.com/v1/"
        const val RAINVIEWER_BASE_URL: String = "https://api.rainviewer.com/public/"
        const val OSM_TILE_BASE_URL: String = "https://tile.openstreetmap.org/"

        const val DEFAULT_BMKG_ADM4: String = "31.71.03.1001"
        const val RADAR_RAIN_URL: String = "https://inderaja.bmkg.go.id/IMAGE/HIMA/H08_RP_Indonesia.png"
        const val RADAR_CLOUD_URL: String = "https://inderaja.bmkg.go.id/IMAGE/HIMA/H08_EH_Indonesia.png"

        val DEFAULT_LOKASI = ResolvedLokasi(
            adm4 = DEFAULT_BMKG_ADM4,
            provinsi = "DKI Jakarta",
            kotkab = "Kota Adm. Jakarta Pusat",
            kecamatan = "Kemayoran",
            desa = "Kemayoran",
            latitude = -6.164721,
            longitude = 106.845384,
            source = LocationSource.DEFAULT,
        )

        const val EXTRA_LAPORAN: String = "SEND_LAPORAN"
        const val EXTRA_DESTINATION: String = "extra_destination"
        const val EXTRA_GUEST_MODE: String = "extra_guest_mode"
        const val EXTRA_INIT_EMAIL: String = "extra_init_email"
        const val EXTRA_INIT_LAT: String = "extra_init_lat"
        const val EXTRA_INIT_LON: String = "extra_init_lon"
        const val EXTRA_PRESELECTED_CATEGORY: String = "extra_preselected_category"
        const val EXTRA_OPEN_WARNING: String = "extra_open_warning"
        const val EXTRA_OPEN_CREATE_REPORT: String = "extra_open_create_report"
        const val EXTRA_DEVELOPER_PROFILE: String = "extra_developer_profile"
        const val EXTRA_ABOUT_ADMIN_ACTION: String = "extra_about_admin_action"
        const val EXTRA_FROM_SPLASH_MORPH: String = "extra_from_splash_morph"
        const val TRANSITION_HERO_CARD: String = "lapormas_hero_card"
    }
}
