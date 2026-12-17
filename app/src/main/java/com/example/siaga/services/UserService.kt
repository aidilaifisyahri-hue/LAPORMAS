package com.example.siaga.services

import com.example.siaga.models.ApiEnvelope
import com.example.siaga.models.AuthDataDto
import com.example.siaga.models.ChangePasswordRequestBody
import com.example.siaga.models.DefaultResponse
import com.example.siaga.models.ForgotPasswordRequestBody
import com.example.siaga.models.LoginRequestBody
import com.example.siaga.models.PenggunaDto
import com.example.siaga.models.RegisterRequestBody
import com.example.siaga.models.UpdateProfileRequestBody
import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.Part

interface UserService {

    @POST("auth/login")
    suspend fun login(@Body body: LoginRequestBody): Response<ApiEnvelope<AuthDataDto>>

    @POST("auth/register")
    suspend fun register(@Body body: RegisterRequestBody): Response<ApiEnvelope<AuthDataDto>>

    @POST("auth/logout")
    suspend fun logout(): Response<DefaultResponse>

    @GET("profil")
    suspend fun profil(): Response<ApiEnvelope<PenggunaDto>>

    @PATCH("profil")
    suspend fun updateProfil(@Body body: UpdateProfileRequestBody): Response<ApiEnvelope<PenggunaDto>>

    @Multipart
    @POST("profil")
    suspend fun updateProfilFoto(
        @Part("_method") methodOverride: RequestBody,
        @Part fotoProfil: MultipartBody.Part,
    ): Response<ApiEnvelope<PenggunaDto>>

    @POST("profil/password")
    suspend fun ubahKataSandi(@Body body: ChangePasswordRequestBody): Response<DefaultResponse>

    @POST("lupa-password")
    suspend fun lupaKataSandi(@Body body: ForgotPasswordRequestBody): Response<DefaultResponse>
}
