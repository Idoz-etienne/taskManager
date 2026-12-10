package com.idoz.taskmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.idoz.taskmanager.ui.create.CreateTaskScreen
import com.idoz.taskmanager.ui.create.CreateTaskViewModel
import com.idoz.taskmanager.ui.home.HomeScreen
import com.idoz.taskmanager.ui.home.HomeViewModel
import com.idoz.taskmanager.ui.theme.TaskManagerTheme

private enum class Screen { HOME, CREATE }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as TaskManagerApp).repository
        val factory = viewModelFactory {
            initializer { HomeViewModel(repository) }
            initializer { CreateTaskViewModel(repository) }
        }
        setContent {
            TaskManagerTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    // Deux écrans : une navigation par état suffit pour l'incrément 1.
                    var screen by rememberSaveable { mutableStateOf(Screen.HOME) }
                    val home: HomeViewModel = viewModel(factory = factory)
                    val create: CreateTaskViewModel = viewModel(factory = factory)
                    when (screen) {
                        Screen.HOME -> HomeScreen(home, onCreateTask = {
                            create.reset() // formulaire neuf à chaque ouverture
                            screen = Screen.CREATE
                        })
                        Screen.CREATE -> {
                            BackHandler { screen = Screen.HOME }
                            CreateTaskScreen(
                                viewModel = create,
                                onBack = { screen = Screen.HOME },
                                onSaved = { screen = Screen.HOME },
                            )
                        }
                    }
                }
            }
        }
    }
}
