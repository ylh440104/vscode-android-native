package dev.ylh.vscode

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.ui.VsApp

class MainActivity : ComponentActivity() {

    private lateinit var state: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        state = AppState(this)
        setContent {
            VsApp(state)
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    state.inputDialog != null -> state.inputDialog = null
                    state.confirmDialog != null -> state.confirmDialog = null
                    state.aboutVisible -> state.aboutVisible = false
                    state.paletteVisible -> state.hidePalette()
                    state.settingsVisible -> state.settingsVisible = false
                    state.panelVisible -> state.togglePanel()
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (event.isCtrlPressed) {
            when (keyCode) {
                KeyEvent.KEYCODE_S -> {
                    state.statusMessage = state.saveActive()
                    return true
                }
                KeyEvent.KEYCODE_P -> {
                    state.showPalette()
                    return true
                }
                KeyEvent.KEYCODE_B -> {
                    state.toggleSidebar()
                    return true
                }
                KeyEvent.KEYCODE_J -> {
                    state.togglePanel()
                    return true
                }
                KeyEvent.KEYCODE_W -> {
                    state.close(state.activeIndex)
                    return true
                }
                KeyEvent.KEYCODE_F -> {
                    state.openFind()
                    return true
                }
                KeyEvent.KEYCODE_N -> {
                    state.newFile(state.workspace.root)
                    return true
                }
            }
        }
        return super.onKeyDown(keyCode, event)
    }

    override fun onPause() {
        super.onPause()
        state.persist()
    }
}
