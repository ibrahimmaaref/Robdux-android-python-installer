package com.robdux.ps4installer

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.robdux.ps4installer.ui.InstallerScreen
import com.robdux.ps4installer.ui.InstallerViewModel
import com.robdux.ps4installer.ui.theme.RobduxTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            RobduxTheme {
                val installerViewModel: InstallerViewModel = viewModel()
                InstallerScreen(viewModel = installerViewModel)
            }
        }
    }
}
