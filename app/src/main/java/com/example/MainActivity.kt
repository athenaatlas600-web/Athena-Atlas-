package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.views.ShadowMusicScreen
import com.example.ui.views.ShadowMusicViewModel

class MainActivity : ComponentActivity() {

    private lateinit var model: ShadowMusicViewModel

    // Handle runtime permissions for local device file scanning
    private val requestPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            model.scanDeviceMusic(this)
        } else {
            model.triggerNotification(
                "ACCESS DENIED",
                "Matrix denied scan permission. Synthesizing offline templates only.",
                "E"
            )
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            MyApplicationTheme {
                // Initialize Viewmodel
                val viewModel: ShadowMusicViewModel = viewModel()
                model = viewModel

                Scaffold(
                    modifier = Modifier.fillMaxSize()
                ) { innerPadding ->
                    ShadowMusicScreen(
                        viewModel = viewModel,
                        onPermissionRequired = { requestStoragePermission() }
                    )
                }
            }
        }
    }

    private fun requestStoragePermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            model.scanDeviceMusic(this)
        } else {
            requestPermissionLauncher.launch(permission)
        }
    }
}
