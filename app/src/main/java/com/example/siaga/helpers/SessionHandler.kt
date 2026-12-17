package com.example.siaga.helpers

import android.content.Context
import com.example.siaga.models.LocationSource
import com.example.siaga.models.Pengguna
import com.example.siaga.models.PeringatanDini
import com.example.siaga.models.PreferensiNotifikasi
import com.example.siaga.models.ResolvedLokasi
import com.example.siaga.models.TitikEvakuasi
import com.example.siaga.models.TitikRawan
import com.example.siaga.models.WeatherDiskCache
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class SessionHandler(context: Context) : SessionTokenSource, WeatherDiskCache {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    override fun readToken(): String? = prefs.getString(KEY_TOKEN, null)

    fun getToken(): String? = readToken()

    fun saveSession(token: String, pengguna: Pengguna) {
        prefs.edit()
            .putString(KEY_TOKEN, token)
            .putLong(KEY_USER_ID, pengguna.id)
            .putString(KEY_REPORTER_NAME, pengguna.nama)
            .putString(KEY_REPORTER_EMAIL, pengguna.email)
            .putString(KEY_REPORTER_PHONE, pengguna.noHp)
            .putString(KEY_REPORTER_ROLE, pengguna.peran)
            .putString(KEY_REPORTER_AVATAR, pengguna.fotoProfil)
            .apply()
    }

    fun updateUser(pengguna: Pengguna) = updateUserProfile(pengguna)

    fun updateUserProfile(pengguna: Pengguna) {
        prefs.edit()
            .putLong(KEY_USER_ID, pengguna.id)
            .putString(KEY_REPORTER_NAME, pengguna.nama)
            .putString(KEY_REPORTER_EMAIL, pengguna.email)
            .putString(KEY_REPORTER_PHONE, pengguna.noHp)
            .putString(KEY_REPORTER_ROLE, pengguna.peran)
            .putString(KEY_REPORTER_AVATAR, pengguna.fotoProfil)
            .apply()
    }

    fun getUser(): Pengguna? = readUserProfile()

    fun getUserId(): Long = readUserProfile()?.id ?: 0L

    fun readUserProfile(): Pengguna? {
        val nama = prefs.getString(KEY_REPORTER_NAME, null) ?: return null
        val email = prefs.getString(KEY_REPORTER_EMAIL, null) ?: return null
        return Pengguna(
            id = prefs.getLong(KEY_USER_ID, 0L),
            nama = nama,
            email = email,
            noHp = prefs.getString(KEY_REPORTER_PHONE, null),
            peran = prefs.getString(KEY_REPORTER_ROLE, "masyarakat") ?: "masyarakat",
            fotoProfil = prefs.getString(KEY_REPORTER_AVATAR, null),
        )
    }

    fun readReporterName(): String? = prefs.getString(KEY_REPORTER_NAME, null)

    fun readBaseUrl(): String {
        val saved = prefs.getString(KEY_BASE_URL, null)
        val normalized = normalizeBaseUrl(saved ?: Config.BASE_URL)
        if (normalized == STALE_DEFAULT_BASE_URL) {
            prefs.edit().remove(KEY_BASE_URL).apply()
            return Config.BASE_URL
        }
        return normalized
    }

    fun saveBaseUrl(rawUrl: String): String {
        val normalized = normalizeBaseUrl(rawUrl)
        prefs.edit().putString(KEY_BASE_URL, normalized).apply()
        return normalized
    }

    fun saveBmkgLokasi(lokasi: ResolvedLokasi) {
        prefs.edit()
            .putString(KEY_BMKG_ADM4, lokasi.adm4)
            .putString(KEY_BMKG_PROV, lokasi.provinsi)
            .putString(KEY_BMKG_KOTKAB, lokasi.kotkab)
            .putString(KEY_BMKG_KEC, lokasi.kecamatan)
            .putString(KEY_BMKG_DESA, lokasi.desa)
            .putString(KEY_BMKG_SOURCE, lokasi.source.name)
            .apply {
                if (lokasi.latitude != null && lokasi.longitude != null) {
                    putString(KEY_BMKG_LAT, lokasi.latitude.toString())
                    putString(KEY_BMKG_LON, lokasi.longitude.toString())
                }
            }
            .apply()
    }

    fun readBmkgLokasi(): ResolvedLokasi {
        val adm4 = prefs.getString(KEY_BMKG_ADM4, null)?.takeIf { it.isNotBlank() }
            ?: return Config.DEFAULT_LOKASI
        val sourceRaw = prefs.getString(KEY_BMKG_SOURCE, null)
        val source = LocationSource.entries.firstOrNull { it.name == sourceRaw } ?: LocationSource.DEFAULT
        return ResolvedLokasi(
            adm4 = adm4,
            provinsi = prefs.getString(KEY_BMKG_PROV, null).orEmpty(),
            kotkab = prefs.getString(KEY_BMKG_KOTKAB, null).orEmpty(),
            kecamatan = prefs.getString(KEY_BMKG_KEC, null).orEmpty(),
            desa = prefs.getString(KEY_BMKG_DESA, null).orEmpty(),
            latitude = prefs.getString(KEY_BMKG_LAT, null)?.toDoubleOrNull(),
            longitude = prefs.getString(KEY_BMKG_LON, null)?.toDoubleOrNull(),
            source = source,
        )
    }

    override fun readWeatherJson(adm4: String): Pair<String, Long>? {
        val rawJson = prefs.getString("$KEY_WEATHER_JSON_PREFIX$adm4", null) ?: return null
        val savedAt = prefs.getLong("$KEY_WEATHER_TIME_PREFIX$adm4", 0L)
        if (savedAt <= 0L) return null
        return rawJson to savedAt
    }

    override fun writeWeatherJson(adm4: String, rawJson: String, savedAtMillis: Long) {
        prefs.edit()
            .putString("$KEY_WEATHER_JSON_PREFIX$adm4", rawJson)
            .putLong("$KEY_WEATHER_TIME_PREFIX$adm4", savedAtMillis)
            .apply()
    }

    fun savePreferensiNotifikasi(pref: PreferensiNotifikasi) {
        prefs.edit().putString(KEY_NOTIF_PREFS, gson.toJson(pref)).apply()
    }

    fun readPreferensiNotifikasi(): PreferensiNotifikasi {
        val raw = prefs.getString(KEY_NOTIF_PREFS, null) ?: return PreferensiNotifikasi()
        return try {
            gson.fromJson(raw, PreferensiNotifikasi::class.java) ?: PreferensiNotifikasi()
        } catch (_: Exception) {
            PreferensiNotifikasi()
        }
    }

    fun readNotifiedWarningIds(): Set<String> =
        prefs.getStringSet(KEY_NOTIFIED_WARNINGS, emptySet()) ?: emptySet()

    fun markWarningNotified(id: String) {
        val next = (readNotifiedWarningIds() + id).toList().takeLast(50).toSet()
        prefs.edit().putStringSet(KEY_NOTIFIED_WARNINGS, next).apply()
    }

    fun readLocalTitikRawan(): List<TitikRawan> = readJsonList(KEY_LOCAL_RAWAN)

    fun saveLocalTitikRawan(items: List<TitikRawan>) {
        prefs.edit().putString(KEY_LOCAL_RAWAN, gson.toJson(items)).apply()
    }

    fun readLocalEvakuasi(): List<TitikEvakuasi> = readJsonList(KEY_LOCAL_EVAKUASI)

    fun saveLocalEvakuasi(items: List<TitikEvakuasi>) {
        prefs.edit().putString(KEY_LOCAL_EVAKUASI, gson.toJson(items)).apply()
    }

    fun readLocalPeringatan(): List<PeringatanDini> = readJsonList(KEY_LOCAL_PERINGATAN)

    fun saveLocalPeringatan(items: List<PeringatanDini>) {
        prefs.edit().putString(KEY_LOCAL_PERINGATAN, gson.toJson(items)).apply()
    }

    fun isReducedMotionPreferred(): Boolean = prefs.getBoolean(KEY_REDUCED_MOTION, false)

    fun setReducedMotionPreferred(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCED_MOTION, enabled).apply()
    }

    private inline fun <reified T> readJsonList(key: String): List<T> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val type = object : TypeToken<List<T>>() {}.type
            gson.fromJson<List<T>>(raw, type) ?: emptyList()
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun removeUser() = clearToken()

    fun clearToken() {
        prefs.edit()
            .remove(KEY_TOKEN)
            .remove(KEY_USER_ID)
            .remove(KEY_REPORTER_NAME)
            .remove(KEY_REPORTER_EMAIL)
            .remove(KEY_REPORTER_PHONE)
            .remove(KEY_REPORTER_ROLE)
            .remove(KEY_REPORTER_AVATAR)
            .apply()
    }

    companion object {
        const val DEFAULT_EMULATOR_BASE_URL = Config.BASE_URL
        private const val STALE_DEFAULT_BASE_URL = "http://10.0.0.127:8000/api/"
        private const val PREFS_NAME = "siaga_session_prefs"
        private const val KEY_TOKEN = "sanctum_token"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_REPORTER_NAME = "reporter_name"
        private const val KEY_REPORTER_EMAIL = "reporter_email"
        private const val KEY_REPORTER_PHONE = "reporter_phone"
        private const val KEY_REPORTER_ROLE = "reporter_role"
        private const val KEY_REPORTER_AVATAR = "reporter_avatar"
        private const val KEY_BASE_URL = "api_base_url"
        private const val KEY_BMKG_ADM4 = "bmkg_adm4"
        private const val KEY_BMKG_PROV = "bmkg_prov"
        private const val KEY_BMKG_KOTKAB = "bmkg_kotkab"
        private const val KEY_BMKG_KEC = "bmkg_kec"
        private const val KEY_BMKG_DESA = "bmkg_desa"
        private const val KEY_BMKG_LAT = "bmkg_lat"
        private const val KEY_BMKG_LON = "bmkg_lon"
        private const val KEY_BMKG_SOURCE = "bmkg_source"
        private const val KEY_WEATHER_JSON_PREFIX = "weather_cache_json_"
        private const val KEY_WEATHER_TIME_PREFIX = "weather_cache_time_"
        private const val KEY_NOTIF_PREFS = "notif_preferences_json"
        private const val KEY_NOTIFIED_WARNINGS = "notified_warning_ids"
        private const val KEY_LOCAL_RAWAN = "local_titik_rawan_json"
        private const val KEY_LOCAL_EVAKUASI = "local_evakuasi_json"
        private const val KEY_LOCAL_PERINGATAN = "local_peringatan_json"
        private const val KEY_REDUCED_MOTION = "accessibility_reduced_motion"

        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return Config.BASE_URL
            val withScheme = if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                trimmed
            } else {
                "http://$trimmed"
            }
            val withApi = if (withScheme.endsWith("/api") || withScheme.endsWith("/api/")) {
                withScheme
            } else {
                "${withScheme.trimEnd('/')}/api"
            }
            return if (withApi.endsWith("/")) withApi else "$withApi/"
        }
    }
}
