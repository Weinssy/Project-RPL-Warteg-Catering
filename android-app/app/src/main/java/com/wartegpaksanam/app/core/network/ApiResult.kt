package com.wartegpaksanam.app.core.network

import com.wartegpaksanam.app.data.model.ApiErrorResponse
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import okhttp3.MediaType
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import retrofit2.Response
import java.io.File
import java.io.IOException
import java.net.SocketTimeoutException
import java.util.Locale

@OptIn(ExperimentalSerializationApi::class)
fun defaultWartegJson(): Json = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
}

sealed interface ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>
    data class Error(
        val message: String,
        val httpCode: Int? = null,
        val isUnauthorized: Boolean = httpCode == 401,
        val isForbidden: Boolean = httpCode == 403,
        val cause: Throwable? = null
    ) : ApiResult<Nothing>
}

inline fun <T, R> ApiResult<T>.map(transform: (T) -> R): ApiResult<R> = when (this) {
    is ApiResult.Success -> ApiResult.Success(transform(data))
    is ApiResult.Error -> this
}

fun <T> ApiResult<T>.getOrNull(): T? = (this as? ApiResult.Success)?.data

suspend inline fun <Dto, Domain> safeApiCall(
    json: Json,
    crossinline call: suspend () -> Response<Dto>,
    crossinline isOk: (Dto) -> Boolean = { true },
    crossinline errorMessage: (Dto) -> String? = { null },
    crossinline transform: (Dto) -> Domain
): ApiResult<Domain> {
    return try {
        val response = call()
        if (response.isSuccessful) {
            val body = response.body()
                ?: return ApiResult.Error(
                    message = "Respons server kosong.",
                    httpCode = response.code()
                )
            if (!isOk(body)) {
                val msg = errorMessage(body)?.takeIf { it.isNotBlank() }
                    ?: "Permintaan tidak dapat diproses oleh server."
                return ApiResult.Error(
                    message = msg,
                    httpCode = response.code()
                )
            }
            ApiResult.Success(transform(body))
        } else {
            val rawError = response.errorBody()?.string()
            val parsedMessage = parseApiErrorMessage(json, rawError)
            val fallbackMessage = when (response.code()) {
                401 -> "Sesi login tidak valid atau telah berakhir."
                403 -> "Akses ditolak. Fitur ini khusus untuk Owner."
                404 -> "Data yang diminta tidak ditemukan."
                in 500..599 -> "Terjadi gangguan pada server (${response.code()}). Coba beberapa saat lagi."
                else -> "Permintaan gagal diproses (${response.code()})."
            }
            ApiResult.Error(
                message = parsedMessage ?: fallbackMessage,
                httpCode = response.code()
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: SocketTimeoutException) {
        ApiResult.Error(
            message = "Waktu koneksi ke server habis. Silakan coba lagi.",
            cause = e
        )
    } catch (e: IOException) {
        ApiResult.Error(
            message = "Gagal terhubung ke server. Periksa koneksi internet atau alamat server.",
            cause = e
        )
    } catch (e: SerializationException) {
        ApiResult.Error(
            message = "Format data dari server tidak sesuai.",
            cause = e
        )
    } catch (t: Throwable) {
        ApiResult.Error(
            message = t.message?.takeIf { it.isNotBlank() } ?: "Terjadi kesalahan yang tidak terduga.",
            cause = t
        )
    }
}

fun parseApiErrorMessage(json: Json, rawBody: String?): String? {
    val trimmed = rawBody?.trim().orEmpty()
    if (trimmed.isEmpty()) return null
    return runCatching {
        json.decodeFromString(ApiErrorResponse.serializer(), trimmed)
            .pesan
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }.getOrNull()
}

internal fun File.toImageMultipartPart(partName: String = "file"): MultipartBody.Part {
    val mediaType = detectImageMediaType(this)
    val requestBody = asRequestBody(mediaType)
    return MultipartBody.Part.createFormData(partName, name, requestBody)
}

internal fun detectImageMediaType(file: File): MediaType {
    return when (file.extension.lowercase(Locale.ROOT)) {
        "png" -> "image/png".toMediaType()
        "webp" -> "image/webp".toMediaType()
        else -> "image/jpeg".toMediaType()
    }
}
