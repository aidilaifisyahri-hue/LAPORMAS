package com.example.siaga.models

import com.google.gson.annotations.SerializedName

data class ApiEnvelope<T>(
    @SerializedName(value = "success", alternate = ["sukses"]) val sukses: Boolean = false,
    @SerializedName(value = "message", alternate = ["pesan"]) val pesan: String? = null,
    @SerializedName("data") val data: T? = null,
    @SerializedName(value = "errors", alternate = ["kesalahan"]) val kesalahan: Map<String, List<String>>? = null,
)

typealias DefaultResponse = ApiEnvelope<Any?>

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T, val message: String? = null) : ApiResult<T>
    data class ValidationError(
        val message: String,
        val fields: Map<String, List<String>>,
    ) : ApiResult<Nothing>

    data class Unauthorized(val message: String) : ApiResult<Nothing>
    data class Failure(val message: String, val httpCode: Int? = null) : ApiResult<Nothing> {
        val isEndpointMissing: Boolean get() = httpCode == 404 || httpCode == 405
    }
}

data class AuthSessionResult(
    val token: String,
    val pengguna: Pengguna,
)

data class LaporanListPage(
    val items: List<Laporan>,
    val total: Int,
)
