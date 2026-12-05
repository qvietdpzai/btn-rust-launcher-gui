package dev.btn.rustlauncher.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.btn.rustlauncher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private const val RELEASES_URL =
    "https://api.github.com/repos/qvietdpzai/btn-rust-launcher-gui/releases?per_page=5"
private const val USER_AGENT = "btn-rust-launcher-android"
private const val ACCEPT_GITHUB_JSON = "application/vnd.github+json"
private const val NETWORK_TIMEOUT_MS = 10_000

data class ReleaseAsset(
    val name: String,
    val size: Long
)

data class Release(
    val tagName: String,
    val name: String,
    val publishedAt: String,
    val htmlUrl: String,
    val prerelease: Boolean,
    val assets: List<ReleaseAsset>
)

private sealed interface ReleasesUiState {
    object Loading : ReleasesUiState
    data class Error(val message: String) : ReleasesUiState
    data class Content(val releases: List<Release>) : ReleasesUiState
    object Empty : ReleasesUiState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReleasesScreen(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var reloadKey by remember { mutableIntStateOf(0) }
    var uiState by remember { mutableStateOf<ReleasesUiState>(ReleasesUiState.Loading) }

    LaunchedEffect(reloadKey) {
        uiState = ReleasesUiState.Loading
        val result = withContext(Dispatchers.IO) { runCatching { fetchReleases() } }
        uiState = result.fold(
            onSuccess = { releases ->
                if (releases.isEmpty()) ReleasesUiState.Empty
                else ReleasesUiState.Content(releases)
            },
            onFailure = { throwable ->
                val message = throwable.message?.takeIf { it.isNotBlank() }
                    ?: throwable.javaClass.simpleName
                ReleasesUiState.Error(message)
            }
        )
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.title_releases)) },
                actions = {
                    IconButton(onClick = { reloadKey++ }) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = stringResource(R.string.action_refresh)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            when (val state = uiState) {
                is ReleasesUiState.Loading -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center)
                )
                is ReleasesUiState.Error -> Column(
                    modifier = Modifier.align(Alignment.Center).padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.error_releases),
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(onClick = { reloadKey++ }) {
                        Text(stringResource(R.string.action_retry))
                    }
                }
                is ReleasesUiState.Empty -> Text(
                    text = stringResource(R.string.state_empty_releases),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(24.dp)
                )
                is ReleasesUiState.Content -> LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.releases) { release ->
                        ReleaseCard(release = release, onOpen = { openUrl(context, release.htmlUrl) })
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseCard(release: Release, onOpen: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Text(
                text = release.tagName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (release.name.isNotBlank()) {
                Text(
                    text = release.name,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = release.publishedAt,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (release.assets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                for (asset in release.assets) {
                    val sizeMb = String.format(Locale.US, "%.1f", asset.size / 1_000_000.0)
                    Text(
                        text = stringResource(R.string.asset_row, asset.name, sizeMb),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpen)
                            .padding(vertical = 4.dp)
                    )
                }
            }
        }
    }
}

private fun openUrl(context: Context, url: String) {
    if (url.isBlank()) return
    runCatching {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    }
}

private fun fetchReleases(): List<Release> {
    val connection = URL(RELEASES_URL).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "GET"
        connection.connectTimeout = NETWORK_TIMEOUT_MS
        connection.readTimeout = NETWORK_TIMEOUT_MS
        connection.setRequestProperty("User-Agent", USER_AGENT)
        connection.setRequestProperty("Accept", ACCEPT_GITHUB_JSON)

        val responseCode = connection.responseCode
        if (responseCode !in 200..299) {
            throw IOException("HTTP $responseCode")
        }
        val body = connection.inputStream.use { it.readBytes() }.toString(Charsets.UTF_8)
        return parseReleases(JSONArray(body))
    } finally {
        connection.disconnect()
    }
}

private fun parseReleases(array: JSONArray): List<Release> {
    val out = ArrayList<Release>(array.length())
    for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val publishedAt = obj.optString("published_at", "").take(10)
        val assetsArray = obj.optJSONArray("assets")
        val assets = ArrayList<ReleaseAsset>()
        if (assetsArray != null) {
            for (j in 0 until assetsArray.length()) {
                val assetObj = assetsArray.optJSONObject(j) ?: continue
                assets.add(
                    ReleaseAsset(
                        name = assetObj.optString("name", ""),
                        size = assetObj.optLong("size", 0L)
                    )
                )
            }
        }
        out.add(
            Release(
                tagName = obj.optString("tag_name", ""),
                name = obj.optString("name", ""),
                publishedAt = publishedAt,
                htmlUrl = obj.optString("html_url", ""),
                prerelease = obj.optBoolean("prerelease", false),
                assets = assets
            )
        )
    }
    return out
}
