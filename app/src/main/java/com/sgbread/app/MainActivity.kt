package com.sgbread.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.rememberNavController
import com.sgbread.app.audio.rememberAudioManager
import com.sgbread.app.navigation.SgbNavGraph
import com.sgbread.app.progress.ProgressViewModel
import com.sgbread.app.screens.splash.SplashScreen
import com.sgbread.app.ui.theme.SgbReadTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Covers the brief window between process cold-start and the first Compose frame;
        // must be called before super.onCreate(). Theme.SgbRead.Splash (manifest) hands the
        // activity back to the normal Theme.SgbRead as soon as this exits.
        installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SgbReadApp(onLoadingFinished = { enableImmersiveMode() })
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        // A swipe from the screen edge can transiently reveal the system bars again;
        // re-hide them once the window regains focus rather than leaving them shown.
        if (hasFocus) {
            enableImmersiveMode()
        }
    }
}

@Composable
private fun SgbReadApp(onLoadingFinished: () -> Unit) {
    SgbReadTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            // The app's own themed loading screen (logo + farm colors) is the true
            // "finishes loading" moment this app has -- immersive mode switches on right
            // as it hands off to the real navigation graph.
            var showSplash by remember { mutableStateOf(true) }

            if (showSplash) {
                SplashScreen(
                    onFinished = {
                        onLoadingFinished()
                        showSplash = false
                    }
                )
                return@Surface
            }

            val navController = rememberNavController()
            val progressViewModel: ProgressViewModel = viewModel()
            val audioManager = rememberAudioManager()

            // Stops all audio the moment the learner leaves the app entirely -- system Home
            // button, app switch, incoming call, etc. -- which in-composition dispose
            // effects (StopAudioOnDispose) can't catch since nothing leaves composition then.
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, audioManager) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP) {
                        audioManager.stopAllAudio()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            SgbNavGraph(
                navController = navController,
                progressViewModel = progressViewModel,
                audio = audioManager
            )
        }
    }
}
