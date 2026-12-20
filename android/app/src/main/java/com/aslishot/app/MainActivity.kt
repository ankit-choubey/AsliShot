package com.aslishot.app

import com.aslishot.app.evidence.ClaimSummary
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.aslishot.app.ui.InspectionViewModel
import com.aslishot.app.ui.screens.DeviceScreen
import com.aslishot.app.ui.screens.HomeScreen
import com.aslishot.app.ui.screens.InspectScreen
import com.aslishot.app.ui.screens.LabScreen
import com.aslishot.app.ui.screens.ReceiptScreen
import com.aslishot.app.ui.screens.UploadScreen
import com.aslishot.app.ui.theme.AsliShotTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val inspection: InspectionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val container = (application as AsliShotApp).container
        setContent { AsliShotTheme { AppNav(container, inspection) } }
    }

    override fun onStop() {
        // Safety: the torch must never stay on when the app leaves the screen (V4 rule 7).
        (application as AsliShotApp).container.camera.torchOffNow()
        super.onStop()
    }
}

@Composable
private fun AppNav(container: AppContainer, vm: InspectionViewModel) {
    val nav = rememberNavController()
    NavHost(
        navController = nav, startDestination = "home",
        enterTransition = { fadeIn(tween(260)) + slideInHorizontally(tween(260)) { it / 8 } },
        exitTransition = { fadeOut(tween(160)) },
        popEnterTransition = { fadeIn(tween(260)) },
        popExitTransition = { fadeOut(tween(160)) + slideOutHorizontally(tween(260)) { it / 8 } },
    ) {
        composable("home") {
            val claims by produceState<List<ClaimSummary>?>(null, it) { value = withContext(Dispatchers.IO) { container.claims.list() } }
            HomeScreen(
                container, claims,
                onStart = { vm.reset(); nav.navigate("inspect") },
                onOpen = { id -> nav.navigate("receipt/$id") },
                onDevice = { nav.navigate("device") },
                onLab = { nav.navigate("lab") },
                onUpload = { nav.navigate("upload") },
            )
        }
        composable("inspect") {
            InspectScreen(container, vm,
                onExit = { nav.popBackStack("home", inclusive = false) },
                onOpenReceipt = { id -> nav.navigate("receipt/$id") { popUpTo("home") } })
        }
        composable("receipt/{id}") { entry ->
            ReceiptScreen(container, entry.arguments?.getString("id").orEmpty(), onBack = { nav.popBackStack() })
        }
        composable("upload") { UploadScreen(container, onBack = { nav.popBackStack() }) }
        composable("device") { DeviceScreen(container, onBack = { nav.popBackStack() }) }
        composable("lab") { LabScreen(container, onBack = { nav.popBackStack() }) }
    }
}

object BuildConfigInfo {
    fun versionName(context: Context): String = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "unknown"
    }.getOrDefault("unknown")
}
