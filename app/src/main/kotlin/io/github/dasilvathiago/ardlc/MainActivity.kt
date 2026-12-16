package io.github.dasilvathiago.ardlc

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.dasilvathiago.ardlc.control.AcController
import io.github.dasilvathiago.ardlc.ui.AppTheme
import io.github.dasilvathiago.ardlc.ui.GuidedTest
import io.github.dasilvathiago.ardlc.ui.MainScreen
import kotlinx.coroutines.flow.collectLatest

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val controller = (application as ArApp).controller
        setContent { AppTheme { AppRoot(controller) } }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppRoot(c: AcController) {
    val ui by c.state.collectAsStateWithLifecycle()
    var guideOpen by rememberSaveable { mutableStateOf(!ui.settings.guidedTestDone) }
    val snackbar = remember { SnackbarHostState() }

    // Só o erro mais recente aparece; um novo substitui o anterior.
    LaunchedEffect(c) { c.errors.collectLatest { snackbar.showSnackbar(it, withDismissAction = true) } }

    Scaffold(
        topBar = {
            if (!guideOpen) TopAppBar(title = { Text(stringResource(R.string.app_name)) })
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        if (guideOpen) {
            GuidedTest(ui, c, padding) {
                c.setGuidedTestDone(true)
                guideOpen = false
            }
        } else {
            MainScreen(ui, c, padding) { guideOpen = true }
        }
    }
}
