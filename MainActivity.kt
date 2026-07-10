package ir.samaenergy.chromin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.viewModels
import ir.samaenergy.chromin.ui.screens.MainScreen
import ir.samaenergy.chromin.ui.screens.MainViewModel
import ir.samaenergy.chromin.ui.theme.ChrominTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels {
        MainViewModel.factory((application as ChrominApplication).repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            ChrominTheme {
                MainScreen(viewModel)
            }
        }
    }
}
