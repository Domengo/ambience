package com.example

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.animation.core.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.*
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import android.app.WallpaperManager
import android.content.ComponentName
import android.content.Context
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import android.media.AudioFormat
import android.media.AudioTrack
import android.content.Intent
import android.speech.RecognizerIntent
import android.app.Activity
import android.app.Application
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import coil.compose.AsyncImage
import coil.request.ImageRequest
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class HearthViewModel(application: Application) : AndroidViewModel(application) {
    private val prefs = application.getSharedPreferences("hearth_prefs", android.content.Context.MODE_PRIVATE)

    var fireVol by mutableFloatStateOf(prefs.getFloat("fireVol", 0.8f))
        private set
    var rainVol by mutableFloatStateOf(prefs.getFloat("rainVol", 0.4f))
        private set
    var windVol by mutableFloatStateOf(prefs.getFloat("windVol", 0.2f))
        private set

    var isMuted by mutableStateOf(prefs.getBoolean("isMuted", false))
        private set
    var isPlaying by mutableStateOf(false)
        private set

    private var audioTrack: AudioTrack? = null
    private var audioThread: Thread? = null
    @Volatile private var running = false

    fun updateFireVol(v: Float) {
        fireVol = v
        prefs.edit().putFloat("fireVol", v).apply()
    }

    fun updateRainVol(v: Float) {
        rainVol = v
        prefs.edit().putFloat("rainVol", v).apply()
    }

    fun updateWindVol(v: Float) {
        windVol = v
        prefs.edit().putFloat("windVol", v).apply()
    }

    fun toggleMute() {
         isMuted = !isMuted
         prefs.edit().putBoolean("isMuted", isMuted).apply()
    }

    fun togglePlay() {
        if (isPlaying) stopPlaying() else startPlaying()
    }

    fun startPlaying() {
        if (isPlaying) return
        isPlaying = true
        running = true
        
        val sampleRate = 44100
        val minSize = AudioTrack.getMinBufferSize(sampleRate, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT)
        if (minSize <= 0) return
        
        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                android.media.AudioAttributes.Builder()
                    .setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                    .setContentType(android.media.AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minSize)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            
        audioTrack?.play()
        
        audioThread = Thread {
            val buffer = ShortArray(minSize)
            var brown = 0f
            var pink = 0f
            var windPhase = 0.0
            val rand = java.util.Random()
            
            while (running) {
                if (isMuted) {
                    buffer.fill(0)
                } else {
                    for (i in buffer.indices) {
                        val white = rand.nextFloat() * 2f - 1f
                        pink = (0.99f * pink + 0.01f * white).coerceIn(-1f, 1f)
                        val fireWhite = rand.nextFloat() * 2f - 1f
                        brown = (0.9f * brown + 0.1f * fireWhite).coerceIn(-1f, 1f)
                        
                        val windMod = Math.sin(windPhase) * 0.5 + 0.5
                        windPhase += 0.0001
                        val wind = (pink * windMod).toFloat()

                        val mixed = (pink * rainVol * 0.5f + brown * fireVol * 0.8f + wind * windVol * 0.6f).coerceIn(-1f, 1f) * 0.5f
                        buffer[i] = (mixed * Short.MAX_VALUE * 0.4f).toInt().toShort()
                    }
                }
                try {
                    audioTrack?.write(buffer, 0, buffer.size)
                } catch (e: Exception) {
                    break
                }
            }
        }
        audioThread?.start()
    }

    fun stopPlaying() {
        if (!isPlaying) return
        isPlaying = false
        running = false
        audioThread?.join(1000)
        audioThread = null
        audioTrack?.stop()
        audioTrack?.release()
        audioTrack = null
    }

    override fun onCleared() {
        super.onCleared()
        stopPlaying()
    }
}

data class Environment(
    val id: String,
    val title: String,
    val imageUrl: String,
    val isPremium: Boolean,
    val contentDescription: String
)

val environments = listOf(
    Environment(
        "midnight_cabin",
        "Midnight Cabin",
        "https://lh3.googleusercontent.com/aida-public/AB6AXuBDgiucCWaGXhDhiVuJSZZAIlzeWqxFK41RCtKkXZLEEzJaboK5C2K6hIDMP96Su6KdQ2qasmrbEm4nJh_V2Xna3XdNbk0XDUlvB5yuIHx0TMRPyhoB3VMU15lXZGj1NimdFfSw2IgacRNasbjLtBGjetaIIa_0mFEPFCrJueUpgXmxE1YL2jddFRr4gkv2pJMFfkCWH6H5KHaEmW_8oEfARC3xdmErDGtbY1LfrW145xMOvLKcqld6KJKFWyAZbPVbFK2CloCknDA",
        false, "A dimly lit, cozy wooden cabin interior at night."
    ),
    Environment(
        "rainy_window",
        "Rainy Window",
        "https://lh3.googleusercontent.com/aida-public/AB6AXuD547vL4Su3yB9Dh67b_dHpXesBe7D0tKtO4Wp7xVc_WxhSEhL4tyST02XXhvrJAjY4xt5_hEHIyRlwrbjoP9fS6_Z06ssSbuvmUHQJoi8R1H4fNklRYwrymjPccGHVcuKvbYlUMB1rWiIJGOCayUx31yy7LuXtlamRsnkp6WDFfbYRINrPEiu1_8yOvLgddJ7WLxtopfBPNnCYpOosrhXVy2zojOQZowIhO-B8W1R6kGJSeebxYLOnp-SXPBQTHk5UKqq3ZpYQe64",
        false, "A close-up view through a rain-streaked glass window pane."
    ),
    Environment(
        "thunderstorm_kyoto",
        "Thunderstorm in Kyoto",
        "https://lh3.googleusercontent.com/aida-public/AB6AXuA7aIuvqTGtm8XQ6qDTok4FOaz69U3qBCFLi5OSwY643EYpjdKUKTCpf6Vj-OuDt6hZU4_mgBF6dk_K3MvTuLOVyU4exCmncuGJcP7JXUvzLVbYUZwVJ77dpzWgqENKnz-oFcRaiT0LeA0h_ih30BrIydIpyPtVi1_OF3m7_jFzUBMvmX2ZAFHBco3ThV6nKVjKqQpKZy2gP8AvsOnTGpQ54dnFXMq7k8A_ZSCCyZ2bT-dCLGPqignUeOCBKqDS-MrDCORm_UGE7is",
        true, "A dark, moody view of a traditional Japanese garden during a heavy thunderstorm."
    ),
    Environment(
        "autumn_woods",
        "Autumn Woods",
        "https://lh3.googleusercontent.com/aida-public/AB6AXuCAU19jnrRTQdGhLQwfcxtzGe1V7ZTz6jgmK0BCk4FcqxusAbmWicnwfswkwwQeNXe9e7jX7QH1vBImHyghHZFYq6wbLttnXSF656ATl7jDOLNDCnFVPlL3Bk8lMGljpVZGypkiPlAYImiJx-V7yx8-F0nzp3AZllH-_6tps0TZnzLVNPUbhx6XIXPnwRifTIpnr362qzQq8HGHGnBDQPUDlPAHmpNztYDzB46Siqqd4kxX1-cwztz3Dd9uchfcqT87oS4birLldps",
        false, "A dense, fog-filled autumn forest path strewn with fallen leaves."
    )
)

@Composable
fun NavPill(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    val bgColor = MaterialTheme.colorScheme.surface
    val iconColor = MaterialTheme.colorScheme.onPrimary
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(8.dp)
    ) {
        Box(modifier = Modifier.size(48.dp).background(bgColor, RoundedCornerShape(24.dp)), contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = label, tint = iconColor)
        }
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
    }
}

@Composable
fun HearthApp(viewModel: HearthViewModel = viewModel()) {
    val navController = rememberNavController()
    var appTimerMinutes by remember { mutableIntStateOf(0) }
    var showTimerModal by remember { mutableStateOf(false) }
    var showMixModal by remember { mutableStateOf(false) }

    LaunchedEffect(appTimerMinutes, viewModel.isPlaying) {
        if (appTimerMinutes > 0 && viewModel.isPlaying) {
            while (appTimerMinutes > 0) {
                delay(60000)
                appTimerMinutes--
            }
            viewModel.stopPlaying()
            navController.popBackStack("home", inclusive = false)
        }
    }

    val context = LocalContext.current
    Box(modifier = Modifier.fillMaxSize()) {
        NavHost(navController = navController, startDestination = "home", modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
            composable("home") {
                HomeScreen(
                    onNavigateToPlayer = { env ->
                        context.getSharedPreferences("hearth_prefs", Context.MODE_PRIVATE).edit().putString("active_env_id", env.id).apply()
                        viewModel.startPlaying()
                        navController.navigate("player/${env.id}")
                    },
                    onNavigateToPaywall = { env -> navController.navigate("paywall/${env.id}") },
                    onOpenTimer = { showTimerModal = true },
                    onOpenMix = { showMixModal = true }
                )
            }
            composable("player/{envId}") { backStackEntry ->
                val envId = backStackEntry.arguments?.getString("envId")
                val env = environments.find { it.id == envId } ?: environments.first()
                PlayerScreen(
                    env = env,
                    onBack = { navController.popBackStack() },
                    appIsPlaying = viewModel.isPlaying,
                    onTogglePlay = { viewModel.togglePlay() },
                    appTimerMinutes = appTimerMinutes,
                    onOpenTimer = { showTimerModal = true },
                    onOpenMix = { showMixModal = true },
                    isMuted = viewModel.isMuted,
                    onToggleMute = { viewModel.toggleMute() }
                )
            }
            dialog("paywall/{envId}") { backStackEntry ->
                val envId = backStackEntry.arguments?.getString("envId")
                val env = environments.find { it.id == envId } ?: environments.first()
                PremiumPaywallModal(env = env, onBack = { navController.popBackStack() })
            }
        }

        if (showTimerModal) {
            SleepTimerModal(
                currentMinutes = appTimerMinutes,
                onSetTimer = { 
                    appTimerMinutes = it
                    showTimerModal = false
                },
                onCancel = { showTimerModal = false }
            )
        }
        if (showMixModal) {
            MixModal(
                fireVol = viewModel.fireVol,
                onFireVolChange = { viewModel.updateFireVol(it) },
                rainVol = viewModel.rainVol,
                onRainVolChange = { viewModel.updateRainVol(it) },
                windVol = viewModel.windVol,
                onWindVolChange = { viewModel.updateWindVol(it) },
                onCancel = { showMixModal = false }
            )
        }
    }
}

@Composable
fun HomeScreen(
    onNavigateToPlayer: (Environment) -> Unit,
    onNavigateToPaywall: (Environment) -> Unit,
    onOpenTimer: () -> Unit,
    onOpenMix: () -> Unit
) {
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val results = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spokenText = results?.getOrNull(0)?.lowercase() ?: ""
            
            val matchedEnv = environments.find { 
                spokenText.contains(it.title.lowercase().split(" ").first()) || 
                spokenText.contains(it.id.split("_").first()) 
            }
            if (matchedEnv != null) {
                 if (matchedEnv.isPremium) onNavigateToPaywall(matchedEnv) else onNavigateToPlayer(matchedEnv)
            } else {
                 coroutineScope.launch { snackbarHostState.showSnackbar("Couldn't find an atmosphere matching: \"$spokenText\"") }
            }
        }
    }

    val startVoiceSearch = {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Say an atmosphere (e.g., 'Rainy Window')")
            }
            speechRecognizerLauncher.launch(intent)
        } catch (e: Exception) {
            coroutineScope.launch { snackbarHostState.showSnackbar("Voice search not available on this device") }
        }
    }

    Box(modifier = Modifier.fillMaxSize().noiseOverlay()) {
        Column(modifier = Modifier.fillMaxSize().systemBarsPadding().padding(16.dp)) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Good Evening.",
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Text(
                        text = "Ready for your nightly retreat?",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                Row {
                    Box(
                        modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                            .border(1.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
                            .clickable {
                                val intent = Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                                    putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT, ComponentName(context, HearthWallpaperService::class.java))
                                }
                                context.startActivity(intent)
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Wallpaper, contentDescription = "Set Wallpaper", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(24.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Box(
                        modifier = Modifier.size(48.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                            .border(1.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp))
                            .clickable { startVoiceSearch() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = "Voice Search", tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(24.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Bottom) {
                Text("THE MANTLE", style = MaterialTheme.typography.bodyMedium.copy(letterSpacing = 2.sp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("3 Atmospheres", style = MaterialTheme.typography.bodyMedium.copy(fontStyle = androidx.compose.ui.text.font.FontStyle.Italic, fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.tertiary)
            }
            
            Spacer(modifier = Modifier.height(16.dp))

            androidx.compose.foundation.lazy.LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                itemsIndexed(environments) { _, env ->
                    EnvironmentCard(
                        env = env,
                        modifier = Modifier.clickable {
                            if (env.isPremium) onNavigateToPaywall(env) else onNavigateToPlayer(env)
                        }
                    )
                }
            }
            
            // Bottom Navbar from design
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primary.copy(alpha=0.5f), RoundedCornerShape(32.dp))
                        .border(1.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(32.dp))
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            NavPill(icon = Icons.Default.Timer, label = "Sleep", onClick = onOpenTimer)
                            Spacer(modifier = Modifier.width(8.dp))
                            NavPill(icon = Icons.Default.Settings, label = "Mix", onClick = onOpenMix)
                        }
                        
                        Button(
                            onClick = {
                                val env = environments.first()
                                if (env.isPremium) onNavigateToPaywall(env) else onNavigateToPlayer(env)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.tertiary,
                                contentColor = MaterialTheme.colorScheme.background
                            ),
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.height(56.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Play", style = MaterialTheme.typography.labelLarge)
                                Spacer(modifier = Modifier.width(8.dp))
                                Icon(Icons.Default.PlayArrow, contentDescription = null)
                            }
                        }
                    }
                }
            }
        }
        SnackbarHost(hostState = snackbarHostState, modifier = Modifier.align(Alignment.BottomCenter).systemBarsPadding())
    }
}

@Composable
fun EnvironmentCard(env: Environment, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth().height(160.dp)
            .clip(RoundedCornerShape(16.dp))
    ) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(env.imageUrl).crossfade(true).build(),
            contentDescription = env.contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.2f), Color.Black.copy(alpha = 0.8f))
        )))
        
        Row(modifier = Modifier.align(Alignment.BottomStart).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(8.dp).background(MaterialTheme.colorScheme.tertiary, RoundedCornerShape(4.dp)))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(env.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
                Text(env.contentDescription, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimary.copy(alpha=0.8f), maxLines = 1)
            }
        }
        
        if (env.isPremium) {
            Box(modifier = Modifier.align(Alignment.TopEnd).padding(16.dp).clip(RoundedCornerShape(16.dp)).background(MaterialTheme.colorScheme.surface.copy(alpha=0.8f)).border(1.dp, Color.White.copy(alpha=0.1f), RoundedCornerShape(16.dp)).padding(8.dp)) {
                Icon(Icons.Default.Lock, contentDescription = "Premium", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
            }
        }
    }
}

// Noise Modifier
fun Modifier.noiseOverlay() = this.drawWithCache {
    onDrawWithContent {
        drawContent()
        drawRect(
            color = Color.Black.copy(alpha = 0.03f),
            blendMode = BlendMode.ColorDodge
        )
    }
}

@Composable
fun PlayerScreen(
    env: Environment, 
    onBack: () -> Unit,
    appIsPlaying: Boolean,
    onTogglePlay: () -> Unit,
    appTimerMinutes: Int,
    onOpenTimer: () -> Unit,
    onOpenMix: () -> Unit,
    isMuted: Boolean,
    onToggleMute: () -> Unit
) {
    var showOsd by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    
    val animatableScale = remember { Animatable(1f) }
    LaunchedEffect(appIsPlaying) {
        if (appIsPlaying) {
            while(isActive) {
                animatableScale.animateTo(1.1f, tween(20000, easing = LinearEasing))
                animatableScale.animateTo(1f, tween(20000, easing = LinearEasing))
            }
        } else {
            animatableScale.stop()
        }
    }

    LaunchedEffect(showOsd) {
        if (showOsd) {
            delay(3000)
            showOsd = false
        }
    }

    Box(modifier = Modifier.fillMaxSize().clickable { showOsd = !showOsd }.noiseOverlay()) {
        AsyncImage(
            model = ImageRequest.Builder(LocalContext.current).data(env.imageUrl).crossfade(true).build(),
            contentDescription = env.contentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().graphicsLayer {
                scaleX = animatableScale.value
                scaleY = animatableScale.value
            }
        )
        
        if (appTimerMinutes > 0 && !showOsd) {
           Row(modifier = Modifier.align(Alignment.TopStart).systemBarsPadding().padding(32.dp), verticalAlignment = Alignment.CenterVertically) {
               Icon(Icons.Default.Timer, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(24.dp))
               Spacer(modifier = Modifier.width(8.dp))
               Text("$appTimerMinutes m", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimary)
           }
        }

        if (showOsd) {
            Box(modifier = Modifier.align(Alignment.TopStart).systemBarsPadding().padding(16.dp)) {
                IconButton(onClick = onBack, modifier = Modifier.background(Color.Black.copy(alpha=0.5f), RoundedCornerShape(24.dp))) {
                    Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Back", modifier = Modifier.graphicsLayer { rotationZ = -90f }, tint = Color.White)
                }
            }
            Box(modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xFF0D1812).copy(alpha = 0.8f)).systemBarsPadding().padding(24.dp)) {
                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                    val playIcon = if (appIsPlaying) Icons.Default.Pause else Icons.Default.PlayArrow
                    OsdPill(playIcon, onClick = onTogglePlay)
                    OsdPill(if (isMuted) Icons.Default.VolumeOff else Icons.Default.VolumeUp, onClick = onToggleMute)
                    OsdPill(Icons.Default.Timer, onClick = onOpenTimer)
                    OsdPill(Icons.Default.Settings, onClick = onOpenMix)
                }
            }
        }
    }
}

@Composable
fun OsdPill(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val bgColor = MaterialTheme.colorScheme.surface
    val iconColor = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = modifier.size(64.dp).clip(RoundedCornerShape(32.dp)).background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(28.dp))
    }
}

@Composable
fun SleepTimerModal(currentMinutes: Int, onSetTimer: (Int) -> Unit, onCancel: () -> Unit) {
    var minutes by remember { mutableIntStateOf(currentMinutes) }
    
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0D1812).copy(alpha = 0.9f)).clickable(onClick = onCancel), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable(enabled = false) {}.padding(24.dp)) {
            Box(
                modifier = Modifier.size(240.dp).border(4.dp, MaterialTheme.colorScheme.surface, RoundedCornerShape(120.dp)),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("$minutes", style = MaterialTheme.typography.displayLarge.copy(fontSize = 64.sp), color = MaterialTheme.colorScheme.onPrimary)
                    Text("Minutes", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onPrimary)
                }
            }
            Spacer(modifier = Modifier.height(24.dp))
            Slider(
                value = minutes.toFloat(),
                onValueChange = { minutes = it.toInt() },
                valueRange = 0f..120f,
                steps = 7,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(32.dp))
            Button(
                onClick = { onSetTimer(minutes) },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text("Start Timer", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
            Spacer(modifier = Modifier.height(16.dp))
            TextButton(
                onClick = onCancel,
                modifier = Modifier.fillMaxWidth().height(56.dp),
                shape = RoundedCornerShape(28.dp)
            ) {
                Text("Cancel", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
            }
        }
    }
}

@Composable
fun PremiumPaywallModal(env: Environment, onBack: () -> Unit) {
    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.primary)) {
        Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current).data(env.imageUrl).crossfade(true).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(modifier = Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, MaterialTheme.colorScheme.primary))))
            IconButton(onClick = onBack, modifier = Modifier.systemBarsPadding().padding(16.dp).background(Color.Black.copy(alpha=0.5f), RoundedCornerShape(24.dp))) {
                Icon(Icons.Default.KeyboardArrowUp, contentDescription = "Back", modifier = Modifier.graphicsLayer { rotationZ = -90f }, tint = Color.White)
            }
        }
        Column(modifier = Modifier.fillMaxWidth().systemBarsPadding().padding(32.dp), verticalArrangement = Arrangement.Center) {
            Text("Unlock the Full Library.", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.tertiary)
            Spacer(modifier = Modifier.height(24.dp))
            BenefitsList()
            Spacer(modifier = Modifier.height(32.dp))
            
            Button(
                onClick = { onBack() },
                modifier = Modifier.fillMaxWidth().height(64.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)
            ) {
                Text("Start 7-Day Free Trial", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun BenefitsList() {
    Column {
        Text("• 50+ Exclusive Environments", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
        Spacer(modifier = Modifier.height(16.dp))
        Text("• High Fidelity Audio", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
        Spacer(modifier = Modifier.height(16.dp))
        Text("• No Interruptions", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onPrimary)
    }
}

@Composable
fun MixModal(
    fireVol: Float, onFireVolChange: (Float) -> Unit,
    rainVol: Float, onRainVolChange: (Float) -> Unit,
    windVol: Float, onWindVolChange: (Float) -> Unit,
    onCancel: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0D1812).copy(alpha = 0.9f)).clickable(onClick = onCancel), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.fillMaxWidth(0.9f).background(MaterialTheme.colorScheme.surface, RoundedCornerShape(24.dp)).clickable(enabled=false){}.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Atmosphere Mix", style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.onPrimary)
            Spacer(modifier = Modifier.height(32.dp))
            
            AudioSliderRow("Fireplace", fireVol) { onFireVolChange(it) }
            Spacer(modifier = Modifier.height(16.dp))
            AudioSliderRow("Rain", rainVol) { onRainVolChange(it) }
            Spacer(modifier = Modifier.height(16.dp))
            AudioSliderRow("Wind", windVol) { onWindVolChange(it) }
            
            Spacer(modifier = Modifier.height(32.dp))
            Button(onClick = onCancel, shape = RoundedCornerShape(28.dp), modifier = Modifier.height(56.dp).fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary)) {
                Text("Save Mix", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

@Composable
fun AudioSliderRow(label: String, value: Float, onValueChange: (Float) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Slider(value = value, onValueChange = onValueChange)
    }
}
