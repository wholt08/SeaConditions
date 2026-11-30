package dev.billy.seaconditions

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.billy.seaconditions.ui.DashboardScreen
import dev.billy.seaconditions.ui.SeaConditionsTheme
import dev.billy.seaconditions.ui.SeaConditionsViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SeaConditionsTheme {
                val vm: SeaConditionsViewModel = viewModel()
                DashboardScreen(vm = vm)
            }
        }
    }
}
