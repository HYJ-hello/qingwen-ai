package com.qingwen.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.qingwen.ai.ui.QingwenRoot
import com.qingwen.ai.ui.theme.QingwenTheme

class MainActivity : ComponentActivity() {
    private val viewModel: QingwenViewModel by viewModels { QingwenViewModel.Factory(application) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            QingwenTheme {
                QingwenRoot(viewModel)
            }
        }
    }
}
