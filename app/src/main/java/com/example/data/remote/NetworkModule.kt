package com.example.data.remote

import com.example.BuildConfig
import com.example.domain.logic.ModeratorPermission
import com.example.domain.model.AccountStatus
import com.example.domain.model.PlanTier
import com.example.domain.model.UserRole
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.JsonReader
import com.squareup.moshi.JsonWriter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {

    private const val DEFAULT_LIVE_WORKER_URL = "https://250660.fleearnworkspace.workers.dev/"

    @Volatile
    var currentBearerToken: String? = null

    fun isUsingPlaceholderBackend(): Boolean {
        val url = BuildConfig.FLEEARN_API_BASE_URL.trim()
        return url.isBlank() ||
            url.contains("example.workers.dev", ignoreCase = true) ||
            url.contains("PLACEHOLDER", ignoreCase = true)
    }

    fun isClientKeyMissing(): Boolean {
        val key = BuildConfig.FLEEARN_APP_CLIENT_KEY.trim()
        return key.isBlank() ||
            key == "FLEEARN_APP_CLIENT_KEY_PLACEHOLDER" ||
            key == "your_fleearn_app_client_key_here" ||
            key == "dummy"
    }

    fun normalizedBaseUrl(): String {
        val configured = BuildConfig.FLEEARN_API_BASE_URL.trim()
        val rawBase = if (
            configured.isBlank() ||
            configured.equals("https://api.fleearn.com", ignoreCase = true) ||
            configured.contains("fleearn-original", ignoreCase = true) ||
            configured.contains("example.workers.dev", ignoreCase = true) ||
            configured.contains("PLACEHOLDER", ignoreCase = true)
        ) {
            DEFAULT_LIVE_WORKER_URL
        } else {
            configured
        }
        val withHttps = when {
            rawBase.startsWith("https://", ignoreCase = true) -> rawBase
            rawBase.startsWith("http://", ignoreCase = true) -> "https://${rawBase.substring(7)}"
            else -> "https://$rawBase"
        }
        val withTrailingSlash = if (withHttps.endsWith("/")) withHttps else "$withHttps/"
        return if (withTrailingSlash.toHttpUrlOrNull() != null) {
            withTrailingSlash
        } else {
            DEFAULT_LIVE_WORKER_URL
        }
    }

    private fun <E : Enum<E>> resilientEnumAdapter(
        values: List<E>,
        fallback: E
    ): JsonAdapter<E> = object : JsonAdapter<E>() {
        override fun fromJson(reader: JsonReader): E {
            if (reader.peek() == JsonReader.Token.NULL) {
                reader.nextNull<Any?>()
                return fallback
            }
            if (reader.peek() != JsonReader.Token.STRING) {
                reader.skipValue()
                return fallback
            }
            val raw = reader.nextString().trim().uppercase()
            return values.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: fallback
        }

        override fun toJson(writer: JsonWriter, value: E?) {
            if (value == null) writer.nullValue() else writer.value(value.name)
        }
    }

    private val moderatorPermissionListAdapter = object : JsonAdapter<List<ModeratorPermission>>() {
        override fun fromJson(reader: JsonReader): List<ModeratorPermission> {
            if (reader.peek() == JsonReader.Token.NULL) {
                reader.nextNull<Any?>()
                return emptyList()
            }
            if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
                reader.skipValue()
                return emptyList()
            }
            val list = mutableListOf<ModeratorPermission>()
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() == JsonReader.Token.STRING) {
                    val raw = reader.nextString().trim().uppercase()
                    ModeratorPermission.entries.firstOrNull { it.name == raw }?.let(list::add)
                } else {
                    reader.skipValue()
                }
            }
            reader.endArray()
            return list
        }

        override fun toJson(writer: JsonWriter, value: List<ModeratorPermission>?) {
            writer.beginArray()
            value?.forEach { writer.value(it.name) }
            writer.endArray()
        }
    }

    private val stringListAdapter = object : JsonAdapter<List<String>>() {
        override fun fromJson(reader: JsonReader): List<String> {
            if (reader.peek() == JsonReader.Token.NULL) {
                reader.nextNull<Any?>()
                return emptyList()
            }
            if (reader.peek() != JsonReader.Token.BEGIN_ARRAY) {
                reader.skipValue()
                return emptyList()
            }
            val list = mutableListOf<String>()
            reader.beginArray()
            while (reader.hasNext()) {
                if (reader.peek() == JsonReader.Token.STRING) {
                    list.add(reader.nextString())
                } else {
                    reader.skipValue()
                }
            }
            reader.endArray()
            return list
        }

        override fun toJson(writer: JsonWriter, value: List<String>?) {
            writer.beginArray()
            value?.forEach { writer.value(it) }
            writer.endArray()
        }
    }

    private val unitAdapter = object : JsonAdapter<Unit>() {
        override fun fromJson(reader: JsonReader) {
            reader.skipValue()
        }

        override fun toJson(writer: JsonWriter, value: Unit?) {
            writer.nullValue()
        }
    }

    fun createMoshi(): Moshi = Moshi.Builder()
        .add(Unit::class.java, unitAdapter)
        .add(UserRole::class.java, resilientEnumAdapter(UserRole.entries, UserRole.USER))
        .add(PlanTier::class.java, resilientEnumAdapter(PlanTier.entries, PlanTier.NONE))
        .add(AccountStatus::class.java, resilientEnumAdapter(AccountStatus.entries, AccountStatus.ACTIVE))
        .add(
            Types.newParameterizedType(List::class.java, ModeratorPermission::class.java),
            moderatorPermissionListAdapter
        )
        .add(
            Types.newParameterizedType(List::class.java, String::class.java),
            stringListAdapter
        )
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val moshi: Moshi = createMoshi()

    private val authInterceptor = Interceptor { chain ->
        val clientKey = BuildConfig.FLEEARN_APP_CLIENT_KEY.trim().takeIf {
            it.isNotBlank() && it != "FLEEARN_APP_CLIENT_KEY_PLACEHOLDER" && it != "your_fleearn_app_client_key_here" && it != "dummy"
        }.orEmpty()

        val builder = chain.request().newBuilder()
            .addHeader("X-Fleearn-Client-Key", clientKey)
            .addHeader("Accept", "application/json")
        currentBearerToken?.takeIf { it.isNotBlank() }?.let { token ->
            builder.addHeader("Authorization", "Bearer $token")
        }
        chain.proceed(builder.build())
    }

    private val okHttpClient: OkHttpClient by lazy {
        val logger = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        OkHttpClient.Builder()
            .addInterceptor(authInterceptor)
            .addInterceptor(logger)
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(25, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Clean client without app auth headers for external S3 presigned R2 PUT requests.
     */
    val cleanBinaryHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(25, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    val apiService: FleearnApiService by lazy {
        Retrofit.Builder()
            .baseUrl(normalizedBaseUrl())
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(FleearnApiService::class.java)
    }
}
