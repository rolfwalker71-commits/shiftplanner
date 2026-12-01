package ch.rolfwalker.arbeitsplan.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import ch.rolfwalker.arbeitsplan.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Call
import okhttp3.Callback
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

val ApiJson = Json {
    ignoreUnknownKeys = true
    coerceInputValues = true
    explicitNulls = false
    isLenient = true
}

sealed class ApiException(message: String) : Exception(message) {
    class Unauthorized : ApiException("Anmeldung erforderlich.")
    class Offline : ApiException("Keine Verbindung zum Server.")
    class NoServer : ApiException("Server-Adresse fehlt. Unter Mehr › Einstellungen eintragen.")
    class Http(val code: Int, message: String) : ApiException(message)
    class Decoding(detail: String) : ApiException("Unerwartete Antwort: $detail")
}

/**
 * Talks to the schichtklar backend. Auth is the `schichtklar_session` cookie: sent from
 * [Prefs.sessionCookie] and captured from `Set-Cookie`, so app, widgets and workers share one
 * credential. The server address is configurable because the backend is self-hosted.
 */
object Api {
    const val COOKIE = "schichtklar_session"

    /** Emitted on 401 - the UI logs out. */
    val sessionExpired = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Configured server, or null when nothing usable is stored yet. */
    val baseUrl: HttpUrl?
        get() = Prefs.serverUrl.ifBlank { BuildConfig.API_BASE_URL }.trimEnd('/').toHttpUrlOrNull()

    val isConfigured: Boolean get() = baseUrl != null

    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .addInterceptor { chain ->
            val b = chain.request().newBuilder()
                .header("User-Agent", "androidShiftplanner/${BuildConfig.VERSION_NAME} (Android)")
            if (chain.request().url.host == baseUrl?.host) Prefs.sessionCookie?.let { b.header("Cookie", "$COOKIE=$it") }
            val resp = chain.proceed(b.build())
            resp.headers("Set-Cookie").firstOrNull { it.startsWith("$COOKIE=") }?.let { c ->
                val v = c.substringAfter("=").substringBefore(";")
                Prefs.sessionCookie = v.ifEmpty { null }
            }
            resp
        }
        .build()

    fun url(path: String, query: Map<String, String> = emptyMap()): HttpUrl {
        val base = baseUrl ?: throw ApiException.NoServer()
        val b = base.newBuilder().addPathSegments(path.trimStart('/'))
        query.toSortedMap().forEach { (k, v) -> b.addQueryParameter(k, v) }
        return b.build()
    }

    /** Relative upload path ("/uploads/x.png") → absolute URL. */
    fun absolute(pathOrUrl: String?): String? = when {
        pathOrUrl.isNullOrBlank() -> null
        pathOrUrl.startsWith("http") -> pathOrUrl
        else -> baseUrl?.resolve(pathOrUrl)?.toString()
    }

    private suspend fun Call.await(): Response = suspendCancellableCoroutine { cont ->
        enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) { if (cont.isActive) cont.resumeWithException(e) }
            override fun onResponse(call: Call, response: Response) { cont.resume(response) }
        })
        cont.invokeOnCancellation { runCatching { cancel() } }
    }

    /** Raw request; returns the body text. Throws [ApiException]. */
    suspend fun send(
        method: String,
        path: String,
        query: Map<String, String> = emptyMap(),
        body: JsonElement? = null,
    ): String {
        val rb = body?.let {
            ApiJson.encodeToString(JsonElement.serializer(), it).toRequestBody("application/json".toMediaType())
        }
        val req = Request.Builder()
            .url(url(path, query))
            .method(method, rb ?: if (method == "GET") null else "".toRequestBody())
            .build()
        return execute(req, method, path)
    }

    private suspend fun execute(req: Request, method: String, path: String): String {
        val resp = try {
            client.newCall(req).await()
        } catch (e: IOException) {
            throw ApiException.Offline()
        }
        resp.use { r ->
            val text = withContext(Dispatchers.IO) { r.body.string() }
            when {
                r.isSuccessful -> return text
                r.code == 401 -> { sessionExpired.tryEmit(Unit); throw ApiException.Unauthorized() }
                else -> {
                    val msg = runCatching {
                        ApiJson.parseToJsonElement(text).jsonObject["error"]?.jsonPrimitive?.contentOrNull
                    }.getOrNull()
                    throw ApiException.Http(r.code, msg ?: "Fehler ${r.code} bei $method /$path")
                }
            }
        }
    }

    /** Multipart upload, used by the plan import. */
    suspend fun upload(path: String, fields: Map<String, String>, fileName: String, bytes: ByteArray): String {
        val body = MultipartBody.Builder().setType(MultipartBody.FORM).apply {
            fields.forEach { (k, v) -> addFormDataPart(k, v) }
            addFormDataPart("file", fileName, bytes.toRequestBody("application/pdf".toMediaType()))
        }.build()
        return execute(Request.Builder().url(url(path)).post(body).build(), "POST", path)
    }

    suspend fun get(path: String, query: Map<String, String> = emptyMap()) = send("GET", path, query)

    /** The backend answers with plain JSON, without a `{data: …}` envelope. */
    fun <T> decode(text: String, serializer: KSerializer<T>): T = try {
        ApiJson.decodeFromString(serializer, text)
    } catch (e: Exception) {
        throw ApiException.Decoding(e.message ?: e.toString())
    }

    suspend fun <T> fetch(path: String, serializer: KSerializer<T>, query: Map<String, String> = emptyMap()): T =
        decode(get(path, query), serializer)

    suspend fun <T> post(path: String, serializer: KSerializer<T>, body: JsonElement? = null): T =
        decode(send("POST", path, body = body), serializer)
}

/** Last-known-good responses as offline fallback (like the PWA service worker). */
object DiskCache {
    private lateinit var dir: File

    fun init(context: Context) {
        dir = File(context.cacheDir, "api").apply { mkdirs() }
    }

    private fun file(key: String): File {
        val h = MessageDigest.getInstance("SHA-1").digest(key.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(dir, h)
    }

    fun read(key: String): Pair<String, Long>? = runCatching {
        val f = file(key)
        if (f.exists()) f.readText() to f.lastModified() else null
    }.getOrNull()

    fun write(key: String, text: String) { runCatching { file(key).writeText(text) } }

    fun clear() { runCatching { dir.listFiles()?.forEach { it.delete() } } }
}

/** Shift illustrations as bitmaps for widgets and notifications (cached on disk). */
object Art {
    private lateinit var dir: File

    fun init(context: Context) {
        dir = File(context.filesDir, "art").apply { mkdirs() }
    }

    private fun name(typeId: String) = "$typeId.png"

    fun cached(typeId: String): Bitmap? =
        File(dir, name(typeId)).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    suspend fun get(type: ShiftType): Bitmap? {
        cached(type.id)?.let { return it }
        val url = type.imageUrl ?: return null
        return withContext(Dispatchers.IO) {
            runCatching {
                Api.client.newCall(Request.Builder().url(url).build()).execute().use { r ->
                    if (!r.isSuccessful) return@runCatching null
                    val bytes = r.body.bytes()
                    File(dir, name(type.id)).writeBytes(bytes)
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                }
            }.getOrNull()
        }
    }

    fun clear() { runCatching { dir.listFiles()?.forEach { it.delete() } } }
}
