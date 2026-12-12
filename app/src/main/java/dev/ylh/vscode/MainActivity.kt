package dev.ylh.vscode

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.ui.VsApp

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val state = AppState(this)
        setContent {
            VsApp(state)
        }
    }
}
