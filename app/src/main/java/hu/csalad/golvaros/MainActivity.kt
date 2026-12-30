package hu.csalad.golvaros

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.activity.viewModels
import hu.csalad.golvaros.ui.GolvarosRoot
import hu.csalad.golvaros.ui.GolvarosTheme
import hu.csalad.golvaros.ui.UpdateHost

class MainActivity : ComponentActivity() {
    private val game: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dark = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = dark, navigationBarStyle = dark)
        setContent {
            GolvarosTheme(game.shownLook) {
                GolvarosRoot(game)
                UpdateHost()
            }
        }
    }
}
