package com.example.siaga.models

import com.google.gson.annotations.SerializedName
import java.io.Serializable

data class Pengguna(
    val id: Long,
    val nama: String,
    val email: String,
    val noHp: String? = null,
    val peran: String = "masyarakat",
    val aktif: Boolean = true,
    val fotoProfil: String? = null,
) : Serializable

data class LoginRequestBody(
    @SerializedName("email") val email: String,
    @SerializedName("kata_sandi") val kataSandi: String,
    @SerializedName("device_name") val deviceName: String = "android",
    @SerializedName("nama_perangkat") val namaPerangkat: String = "android",
)

data class RegisterRequestBody(
    @SerializedName("nama") val nama: String,
    @SerializedName("email") val email: String,
    @SerializedName("no_hp") val noHp: String? = null,
    @SerializedName("kata_sandi") val kataSandi: String,
    @SerializedName("kata_sandi_confirmation") val kataSandiConfirmation: String,
    @SerializedName("device_name") val deviceName: String = "android",
    @SerializedName("nama_perangkat") val namaPerangkat: String = "android",
)

data class UpdateProfileRequestBody(
    @SerializedName("nama") val nama: String,
    @SerializedName("no_hp") val noHp: String? = null,
)

data class ChangePasswordRequestBody(
    @SerializedName("kata_sandi_lama") val kataSandiLama: String,
    @SerializedName("kata_sandi_baru") val kataSandiBaru: String,
    @SerializedName("kata_sandi_baru_confirmation") val kataSandiBaruConfirmation: String,
)

data class ForgotPasswordRequestBody(
    @SerializedName("email") val email: String,
)

data class AdminUserUpdateRequestBody(
    @SerializedName("peran") val peran: String? = null,
    @SerializedName("aktif") val aktif: Boolean? = null,
)

data class AuthDataDto(
    @SerializedName("token") val token: String? = null,
    @SerializedName("pengguna") val pengguna: PenggunaDto,
    @SerializedName("memerlukan_login") val memerlukanLogin: Boolean? = null,
)

data class PenggunaDto(
    @SerializedName("id_pengguna") val idPengguna: Long,
    @SerializedName("nama") val nama: String,
    @SerializedName("email") val email: String,
    @SerializedName("no_hp") val noHp: String? = null,
    @SerializedName("peran") val peran: String = "masyarakat",
    @SerializedName(value = "url_foto_profil", alternate = ["foto_profil"]) val fotoProfil: String? = null,
    @SerializedName("aktif") val aktif: Boolean = true,
)

data class PenggunaPageDto(
    @SerializedName(value = "data", alternate = ["items"]) val items: List<PenggunaDto> = emptyList(),
    @SerializedName("current_page") val currentPage: Int = 1,
    @SerializedName("last_page") val lastPage: Int = 1,
    @SerializedName("per_page") val perPage: Int = 15,
    @SerializedName("total") val total: Int = 0,
)

data class AktorDto(
    @SerializedName("id_pengguna") val idPengguna: Long? = null,
    @SerializedName("nama") val nama: String? = null,
    @SerializedName("peran") val peran: String? = null,
)

fun PenggunaDto.toDomain(): Pengguna = Pengguna(
    id = idPengguna,
    nama = nama,
    email = email,
    noHp = noHp,
    peran = peran,
    aktif = aktif,
    fotoProfil = fotoProfil,
)
