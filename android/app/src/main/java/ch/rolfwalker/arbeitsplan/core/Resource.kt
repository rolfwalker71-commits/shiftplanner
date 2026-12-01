package ch.rolfwalker.arbeitsplan.core

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.CancellationException
import kotlinx.serialization.KSerializer

/** One API resource with last-known-good fallback, so every screen works offline. */
class Resource<T>(
    val path: String,
    val query: Map<String, String> = emptyMap(),
    private val serializer: KSerializer<T>,
) {
    var value by mutableStateOf<T?>(null)
        private set
    var isLoading by mutableStateOf(false)
        private set
    var errorMessage by mutableStateOf<String?>(null)
        private set

    /** True when [value] came from the disk cache because the network failed. */
    var isOffline by mutableStateOf(false)
        private set

    private val cacheKey = path + "?" + query.toSortedMap().entries.joinToString("&") { "${it.key}=${it.value}" }

    init {
        DiskCache.read(cacheKey)?.let { (text, _) ->
            runCatching { Api.decode(text, serializer) }.getOrNull()?.let {
                value = it
                isOffline = true
            }
        }
    }

    suspend fun load() {
        isLoading = true
        try {
            val text = Api.get(path, query)
            val v = Api.decode(text, serializer)
            DiskCache.write(cacheKey, text)
            value = v
            errorMessage = null
            isOffline = false
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = e.message ?: e.toString()
            if (value != null) isOffline = true
        } finally {
            isLoading = false
        }
    }
}

@Composable
fun <T> rememberResource(
    path: String,
    serializer: KSerializer<T>,
    query: Map<String, String> = emptyMap(),
): Resource<T> = remember(path, query) { Resource(path, query, serializer) }

/** Runs [action] once on every resume of the screen. */
@Composable
fun OnResume(key: Any?, action: suspend () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val current by rememberUpdatedState(action)
    LaunchedEffect(owner, key) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) { current() }
    }
}
