package net.rohitpatil.nowtuned

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.drawable.AnimatedImageDrawable
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.util.Base64
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.sp
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.rohitpatil.nowtuned.data.local.SyncSettingsStore
import net.rohitpatil.nowtuned.data.model.MusicPlaybackState
import net.rohitpatil.nowtuned.data.model.MusicState
import net.rohitpatil.nowtuned.data.model.SyncStatus
import net.rohitpatil.nowtuned.data.repository.IMusicStateRepository
import net.rohitpatil.nowtuned.ui.theme.CharcoalBlack
import net.rohitpatil.nowtuned.ui.theme.Gray300
import net.rohitpatil.nowtuned.ui.theme.Gray400
import net.rohitpatil.nowtuned.ui.theme.Green400
import net.rohitpatil.nowtuned.ui.theme.LightGreen
import net.rohitpatil.nowtuned.ui.theme.LightGreenTint
import net.rohitpatil.nowtuned.ui.theme.NowTunedTheme
import net.rohitpatil.nowtuned.ui.theme.OrangeWeb
import java.net.URL
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var repository: IMusicStateRepository

    @Inject
    lateinit var settingsStore: SyncSettingsStore

    private var permissionGranted by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        permissionGranted = isNotificationServiceEnabled()

        setContent {
            NowTunedTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NowTunedScreen(
                        isPermissionGranted = permissionGranted,
                        onRequestPermission = { openNotificationSettings() },
                        currentMusicState = repository.currentMusicState.collectAsState(null).value,
                        syncStatus = repository.syncStatus.collectAsState(SyncStatus.IDLE).value,
                        settingsStore = settingsStore,
                        repository = repository
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh the permission state when returning from system Settings
        // (single setContent — the Compose state above drives recomposition).
        permissionGranted = isNotificationServiceEnabled()
    }

    private fun isNotificationServiceEnabled(): Boolean {
        val listeners = Settings.Secure.getString(
            contentResolver,
            "enabled_notification_listeners"
        ) ?: return false

        return listeners.contains(packageName)
    }

    private fun openNotificationSettings() {
        startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
    }
}

@Composable
fun NowTunedScreen(
    isPermissionGranted: Boolean,
    onRequestPermission: () -> Unit,
    currentMusicState: MusicState?,
    syncStatus: SyncStatus,
    settingsStore: SyncSettingsStore,
    repository: IMusicStateRepository
) {
    var showSettings by remember { mutableStateOf(false) }

    // The extension's light-green tinted background fills the whole
    // music-display screen; settings/permission screens stay charcoal.
    val screenBackground =
        if (!showSettings && isPermissionGranted) LightGreenTint else CharcoalBlack

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(screenBackground)
            .statusBarsPadding()
            .padding(16.dp)
    ) {
        // Same gear affordance as the extension popup button:
        // gray icon on a translucent black circle, top-right.
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.CenterEnd
        ) {
            IconButton(
                onClick = { showSettings = !showSettings },
                modifier = Modifier.background(
                    color = Color.Black.copy(alpha = 0.3f),
                    shape = CircleShape
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Sync settings",
                    tint = if (showSettings) Color.White else Gray300,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (showSettings) {
            SyncSettingsForm(
                settingsStore = settingsStore,
                repository = repository
            )
        } else if (!isPermissionGranted) {
            PermissionScreen(onRequestPermission = onRequestPermission)
        } else {
            NowPlayingScreen(
                currentMusicState = currentMusicState,
                syncStatus = syncStatus
            )
        }
    }
}

@Composable
fun PermissionScreen(onRequestPermission: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = "Permission needed",
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(64.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Permission Required",
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Enable notification access to track YouTube Music playback",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = onRequestPermission,
            colors = ButtonDefaults.buttonColors(
                containerColor = LightGreen,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(6.dp)
        ) {
            Text("Open Settings", fontWeight = FontWeight.SemiBold)
        }
    }
}

private val GrayscaleFilter = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0f) }
)

/**
 * Header label reflecting the sync state reported by the repository;
 * sync problems take precedence over the playing/paused label.
 * Mirrors the Chrome extension popup.
 */
internal fun syncStatusLabel(status: SyncStatus, isPlaying: Boolean): String =
    when (status) {
        SyncStatus.PRIVATE -> "🔒 Private session"
        SyncStatus.SYNCING -> "🔄 Syncing…"
        SyncStatus.FAILED -> "⚠️ Sync failed"
        SyncStatus.NOT_CONFIGURED -> "🔒 Set sync token"
        SyncStatus.IDLE -> if (isPlaying) "🎶 Vibes on!" else "💤 Offline"
        SyncStatus.SYNCED -> if (isPlaying) "Synced" else "💤 Offline"
    }

/** Pulsing, glowing dot shown while live-syncing to the sync server. */
@Composable
private fun GlowDot(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "liveGlow")
    val pulse by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowPulse"
    )
    Box(modifier = modifier.size(16.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .size((8 + 6 * pulse).dp)
                .clip(CircleShape)
                .background(color.copy(alpha = 0.35f * pulse))
        )
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Now-playing view mirroring the extension popup: light-green tinted
 * full-screen background, status line, full-width square artwork, then a
 * headphones thumb beside title/artist/album. Artwork and title go
 * grayscale when paused, like the popup's `grayscale` classes.
 */
@Composable
fun NowPlayingScreen(
    currentMusicState: MusicState?,
    syncStatus: SyncStatus = SyncStatus.IDLE
) {
    if (currentMusicState == null) {
        OfflineScreen()
        return
    }

    val isPlaying = currentMusicState.playbackState == MusicPlaybackState.PLAYING
    val artwork = rememberArtworkImage(
        currentMusicState.metadata.artwork.lastOrNull()?.src
    )

    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp)
        ) {
            val headerColor = when (syncStatus) {
                SyncStatus.PRIVATE,
                SyncStatus.SYNCING,
                SyncStatus.FAILED,
                SyncStatus.NOT_CONFIGURED -> OrangeWeb

                SyncStatus.IDLE,
                SyncStatus.SYNCED -> if (isPlaying) LightGreen else Gray300
            }
            val showGlow = syncStatus == SyncStatus.SYNCING ||
                (syncStatus == SyncStatus.SYNCED && isPlaying)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                if (showGlow) {
                    GlowDot(color = headerColor)
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(
                    text = syncStatusLabel(syncStatus, isPlaying),
                    color = headerColor,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.05f)),
                contentAlignment = Alignment.Center
            ) {
                if (artwork != null) {
                    Image(
                        bitmap = artwork,
                        contentDescription = "Album Art",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop,
                        colorFilter = if (isPlaying) null else GrayscaleFilter
                    )
                } else {
                    Image(
                        painter = painterResource(R.drawable.still_headphones),
                        contentDescription = null,
                        modifier = Modifier
                            .size(96.dp)
                            .background(Color.Transparent),
                        alpha = 0.5f,
                        colorFilter = GrayscaleFilter
                    )
                }
            }

            Row(modifier = Modifier.padding(top = 16.dp)) {
                HeadphonesArt(
                    isPlaying = isPlaying,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = currentMusicState.metadata.title,
                        color = if (isPlaying) Color.White else Gray300,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(vertical = 8.dp)
                    )
                    Text(
                        text = currentMusicState.metadata.artist,
                        color = Gray300,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                    if (currentMusicState.metadata.album.isNotBlank()) {
                        Text(
                            text = currentMusicState.metadata.album,
                            color = Gray300,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun OfflineScreen() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(R.drawable.offline_now_tuned),
            contentDescription = "Offline Now Tuned",
            modifier = Modifier.size(128.dp),
            colorFilter = GrayscaleFilter
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "💤 Now Tuned - is Offline",
            color = Gray300,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "Play something on YouTube Music",
            color = Gray400,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
    }
}

/**
 * Mirrors the extension's two-state headphones image: the animated
 * `headphones.gif` (bouncing) while playing, the static
 * `still-headphones.png` otherwise. Compose's [Image] can't animate GIFs,
 * so the playing state uses [AnimatedImageDrawable] via [AndroidView]
 * (API 28+; older APIs fall back to the static image).
 */
@Composable
private fun HeadphonesArt(isPlaying: Boolean, modifier: Modifier = Modifier) {
    if (isPlaying && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        AndroidView(
            factory = { ctx ->
                ImageView(ctx).apply {
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    try {
                        val source = ImageDecoder.createSource(
                            ctx.resources, R.drawable.headphones_gif
                        )
                        val drawable = ImageDecoder.decodeDrawable(source)
                        setImageDrawable(drawable)
                        (drawable as? AnimatedImageDrawable)?.apply {
                            repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                            start()
                        }
                    } catch (e: Exception) {
                        setImageResource(R.drawable.still_headphones)
                    }
                }
            },
            onRelease = { view ->
                (view.drawable as? AnimatedImageDrawable)?.stop()
            },
            modifier = modifier
        )
    } else {
        Image(
            painter = painterResource(R.drawable.still_headphones),
            contentDescription = "headphones animation",
            modifier = modifier,
            colorFilter = if (isPlaying) null else GrayscaleFilter
        )
    }
}

/** Loads artwork from a `data:` URI (shared by the Android client) or an http(s) URL. */
@Composable
private fun rememberArtworkImage(src: String?): ImageBitmap? {
    var bitmap by remember(src) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(src) {
        bitmap = if (src.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) { loadArtworkBitmap(src) }
        }
    }
    return bitmap?.asImageBitmap()
}

private fun loadArtworkBitmap(src: String): Bitmap? = try {
    if (src.startsWith("data:image")) {
        val bytes = Base64.decode(src.substringAfter(","), Base64.DEFAULT)
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
    } else {
        URL(src).openStream().use { BitmapFactory.decodeStream(it) }
    }
} catch (e: Exception) {
    null
}

@Composable
fun SyncSettingsForm(
    settingsStore: SyncSettingsStore,
    repository: IMusicStateRepository
) {
    var serverUrl by remember { mutableStateOf(settingsStore.serverUrl) }
    var token by remember { mutableStateOf(settingsStore.token ?: "") }
    var saved by remember { mutableStateOf(false) }
    var privateSession by remember { mutableStateOf(settingsStore.privateSession) }
    var enablingPrivate by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    // Extension popup inputs: white 10% fill, gray-300 labels,
    // light-green focus ring.
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = LightGreen,
        unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
        focusedContainerColor = Color.White.copy(alpha = 0.10f),
        unfocusedContainerColor = Color.White.copy(alpha = 0.10f),
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedLabelColor = LightGreen,
        unfocusedLabelColor = Gray300,
        focusedPlaceholderColor = Gray400,
        unfocusedPlaceholderColor = Gray400,
        cursorColor = LightGreen
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Center
    ) {
        // Applies immediately (not via Save): enabling first deletes the
        // current state from the sync server (see repository); the switch
        // is disabled while that delete is in flight.
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Private listening session",
                color = Gray300,
                fontSize = 12.sp,
                modifier = Modifier.weight(1f)
            )
            Switch(
                checked = privateSession,
                onCheckedChange = { enable ->
                    privateSession = enable
                    saved = false
                    if (enable) {
                        enablingPrivate = true
                        scope.launch {
                            repository.enablePrivateSession()
                            enablingPrivate = false
                        }
                    } else {
                        repository.disablePrivateSession()
                    }
                },
                enabled = !enablingPrivate,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = LightGreen,
                    checkedThumbColor = Color.Black,
                    uncheckedTrackColor = Color.White.copy(alpha = 0.10f),
                    uncheckedThumbColor = Gray300,
                    uncheckedBorderColor = Gray400
                )
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = if (enablingPrivate) {
                "Deleting current state from sync server…"
            } else {
                "When on, nothing is synced. Turning on deletes the current state from the server."
            },
            fontSize = 10.sp,
            color = Gray400
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = serverUrl,
            onValueChange = {
                serverUrl = it
                saved = false
            },
            label = { Text("Sync server URL") },
            singleLine = true,
            colors = fieldColors,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "Clear + Save to use the build-time default",
            fontSize = 10.sp,
            color = Gray400
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = token,
            onValueChange = {
                token = it
                saved = false
            },
            label = { Text("Sync token") },
            placeholder = { Text("Paste sync token") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            colors = fieldColors,
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = {
                settingsStore.save(serverUrl = serverUrl, token = token)
                serverUrl = settingsStore.serverUrl
                saved = true
            },
            colors = ButtonDefaults.buttonColors(
                containerColor = LightGreen,
                contentColor = Color.Black
            ),
            shape = RoundedCornerShape(4.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "Save",
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (saved) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Saved",
                color = Green400,
                fontSize = 12.sp
            )
        }
    }
}
