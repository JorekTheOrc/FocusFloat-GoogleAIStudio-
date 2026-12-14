package com.example

import android.os.Bundle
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
}
