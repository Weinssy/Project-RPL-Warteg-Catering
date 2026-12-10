package com.wartegpaksanam.app.core.network

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.Response
import java.io.IOException
import java.util.Locale

/**
 * Mengganti skema, host, port, serta mempertahankan segmen path dasar dari [baseUrlProvider]
 * secara dinamis per-request tanpa perlu membuat ulang instance OkHttpClient atau Retrofit.
 */
class DynamicBaseUrlInterceptor(
    private val baseUrlProvider: () -> String
) : Interceptor {

    override fun intercept(chain: Interceptor.Chain): Response {
        val originalRequest = chain.request()
        val rawBaseUrl = baseUrlProvider().trim()
        val targetBase = parseHttpUrl(rawBaseUrl)
            ?: throw IOException("Alamat server tidak valid: '$rawBaseUrl'.")

        val originalUrl = originalRequest.url
        val rebuiltUrl = rewriteUrl(originalUrl, targetBase)

        val updatedRequest = originalRequest.newBuilder()
            .url(rebuiltUrl)
            .build()

        return chain.proceed(updatedRequest)
    }

    companion object {
        fun parseHttpUrl(rawUrl: String): HttpUrl? {
            val trimmed = rawUrl.trim().trimEnd('/')
            if (trimmed.isEmpty()) return null
            val withScheme = if (
                trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true)
            ) {
                trimmed
            } else {
                val lower = trimmed.lowercase(Locale.ROOT)
                val isLocal = lower.startsWith("localhost") ||
                    lower.startsWith("127.0.0.1") ||
                    lower.startsWith("10.0.2.2") ||
                    lower.startsWith("192.168.") ||
                    lower.startsWith("10.")
                if (isLocal) "http://$trimmed" else "https://$trimmed"
            }
            return withScheme.toHttpUrlOrNull()
        }

        fun normalizeBaseUrl(rawUrl: String, fallbackUrl: String): String {
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) {
                return parseHttpUrl(fallbackUrl)?.toString()?.trimEnd('/')
                    ?: fallbackUrl.trim().trimEnd('/')
            }
            val parsed = parseHttpUrl(trimmed)
                ?: throw IllegalArgumentException("URL server tidak valid: $rawUrl")
            return parsed.toString().trimEnd('/')
        }

        fun isValidBaseUrl(rawUrl: String): Boolean {
            return rawUrl.isNotBlank() && parseHttpUrl(rawUrl) != null
        }

        fun rewriteUrl(originalUrl: HttpUrl, targetBase: HttpUrl): HttpUrl {
            val baseSegments = targetBase.encodedPathSegments.filter { it.isNotEmpty() }
            val requestSegments = originalUrl.encodedPathSegments

            val builder = originalUrl.newBuilder()
                .scheme(targetBase.scheme)
                .host(targetBase.host)
                .port(targetBase.port)
                .encodedPath("/")

            for (segment in baseSegments) {
                builder.addEncodedPathSegment(segment)
            }

            for ((index, segment) in requestSegments.withIndex()) {
                if (segment.isNotEmpty()) {
                    builder.addEncodedPathSegment(segment)
                } else if (requestSegments.size > 1 && index == requestSegments.lastIndex) {
                    builder.addEncodedPathSegment("")
                }
            }

            return builder.build()
        }
    }
}
