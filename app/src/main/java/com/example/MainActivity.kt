package com.example

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.ui.FocusViewModel
import com.example.ui.navigation.FocusFloatApp
import com.example.ui.theme.FocusFloatTheme

class MainActivity : ComponentActivity() {
    private val viewModel: FocusViewModel by viewModels { FocusViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            FocusFloatTheme {
                FocusFloatApp(viewModel = viewModel)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val app = application as? FocusFloatApplication
        val isSoundPlaying = app?.container?.soundAlertManager?.isPlaying?.value == true
        if (isSoundPlaying && event.action == KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                KeyEvent.KEYCODE_VOLUME_UP,
                KeyEvent.KEYCODE_VOLUME_DOWN,
                KeyEvent.KEYCODE_VOLUME_MUTE, -> {
                    viewModel.stopSound(this)
                    return true
                }
                KeyEvent.KEYCODE_POWER -> {
                    viewModel.stopSound(this)
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }
}
