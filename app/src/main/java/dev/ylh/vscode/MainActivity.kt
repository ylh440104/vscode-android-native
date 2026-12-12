package dev.ylh.vscode

import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import dev.ylh.vscode.model.AppState
import dev.ylh.vscode.ui.VsApp
import java.io.File

class MainActivity : ComponentActivity() {

    private lateinit var state: AppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashHandler()
        Log.i("VSCodeStartup", "onCreate begin")
        val started = System.currentTimeMillis()
        state = AppState(this)
        Log.i("VSCodeStartup", "state ready in " + (System.currentTimeMillis() - started) + "ms")
        setContent {
            Log.i("VSCodeStartup", "first composition")
            VsApp(state)
            Log.i("VSCodeStartup", "composition body done")
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    state.inputDialog != null -> state.inputDialog = null
                    state.confirmDialog != null -> state.confirmDialog = null
                    state.aboutVisible -> state.aboutVisible = false
                    state.paletteVisible -> state.hidePalette()
                    state.settingsVisible -> state.settingsVisible = false
                    state.zenMode -> state.toggleZen()
                    state.panelVisible -> state.togglePanel()
                    else -> {
                        isEnabled = false
                        onBackPressedDispatcher.onBackPressed()
                    }
                }
            }
        })
    }

    private fun installCrashHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                val file = File(filesDir, "crash.log")
                file.writeText(
                    "time=" + System.currentTimeMillis() + "\n" + Log.getStackTraceString(throwable)
                )
            }
            Log.e("VSCodeCrash", "uncaught", throwable)
            previous?.uncaughtException(thread, throwable)
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_ESCAPE) {
            when {
                state.paletteVisible -> {
                    state.hidePalette()
                    return true
                }
                state.quickPick != null -> {
                    state.hideQuickPick()
                    return true
                }
                state.findVisible -> {
                    state.findVisible = false
                    return true
                }
                state.zenMode -> {
                    state.toggleZen()
                    return true
                }
            }
        }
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
                KeyEvent.KEYCODE_G -> {
                    state.goToLine()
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
