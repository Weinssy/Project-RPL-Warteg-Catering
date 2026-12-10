package com.wartegpaksanam.app.core.network

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.Response

/**
 * Menyisipkan header `Authorization: Bearer <token>` untuk seluruh endpoint admin
 * (kecuali `/api/admin/auth/login`) dan memicu [onUnauthorized] saat server mengembalikan HTTP 401.
 */
class AuthInterceptor(
    private val tokenProvider: () -> String?,
    private val onUnauthorized: suspend () -> Unit
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val encodedPath = originalRequest.url.encodedPath
        val apiRelativePath = extractApiRelativePath(encodedPath)

        val isAdminEndpoint = apiRelativePath == "/api/admin" ||
            apiRelativePath.startsWith("/api/admin/")
        val isLoginEndpoint = apiRelativePath == "/api/admin/auth/login"

        val requestBuilder = originalRequest.newBuilder()

        if (isAdminEndpoint && !isLoginEndpoint) {
            val token = tokenProvider()?.trim()?.takeIf { it.isNotEmpty() }
            if (token != null) {
                requestBuilder.header("Authorization", "Bearer $token")
            }
        } else if (isLoginEndpoint) {
            // Pastikan endpoint login selalu membawa identifikasi Android dan tidak membawa token kedaluwarsa.
            if (originalRequest.header("X-Client-Platform").isNullOrBlank()) {
                requestBuilder.header("X-Client-Platform", "android")
            }
            requestBuilder.removeHeader("Authorization")
        }

        val response = chain.proceed(requestBuilder.build())

        if (isAdminEndpoint && !isLoginEndpoint && response.code == 401) {
            runBlocking(Dispatchers.IO) {
                onUnauthorized()
            }
        }

        return response
    }

    companion object {
        internal fun extractApiRelativePath(encodedPath: String): String {
            val idx = encodedPath.indexOf("/api/")
            return if (idx >= 0) encodedPath.substring(idx) else encodedPath
        }
    }
}
