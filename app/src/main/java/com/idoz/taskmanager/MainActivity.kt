package com.idoz.taskmanager

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.idoz.taskmanager.ui.backup.BackupScreen
import com.idoz.taskmanager.ui.backup.BackupViewModel
import com.idoz.taskmanager.ui.create.CreateTaskScreen
import com.idoz.taskmanager.ui.create.CreateTaskViewModel
import com.idoz.taskmanager.ui.home.HomeScreen
import com.idoz.taskmanager.ui.home.HomeViewModel
import com.idoz.taskmanager.ui.tasks.TaskListScreen
import com.idoz.taskmanager.ui.tasks.TaskListViewModel
import com.idoz.taskmanager.ui.theme.TaskManagerTheme

/**
 * Navigation par état : une pile d'écrans encodée en texte (sauvegardable telle quelle),
 * ex. "HOME/TASKS/EDIT:3".
 */
private object Nav {
    const val HOME = "HOME"
    const val CREATE = "CREATE"
    const val TASKS = "TASKS"
    const val BACKUP = "BACKUP"
    fun edit(id: Long) = "EDIT:$id"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as TaskManagerApp).repository
        val version = packageManager.getPackageInfo(packageName, 0).versionName ?: "?"
        val factory = viewModelFactory {
            initializer { HomeViewModel(repository) }
            initializer { CreateTaskViewModel(repository) }
            initializer { TaskListViewModel(repository) }
            initializer { BackupViewModel(repository, version) }
        }
        setContent {
            TaskManagerTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    var stack by rememberSaveable { mutableStateOf(Nav.HOME) }
                    val screen = stack.substringAfterLast('/')
                    val home: HomeViewModel = viewModel(factory = factory)
                    val form: CreateTaskViewModel = viewModel(factory = factory)
                    val tasks: TaskListViewModel = viewModel(factory = factory)
                    val backup: BackupViewModel = viewModel(factory = factory)

                    fun push(s: String) {
                        stack = "$stack/$s"
                    }
                    fun pop() {
                        stack = stack.substringBeforeLast('/', Nav.HOME)
                    }
                    fun openEdit(id: Long) {
                        form.startEdit(id) // formulaire pré-rempli
                        push(Nav.edit(id))
                    }

                    if (screen != Nav.HOME) BackHandler { pop() }
                    // Après une recréation de l'activité, le formulaire de modification est rechargé.
                    LaunchedEffect(screen) {
                        val id = screen.removePrefix("EDIT:").toLongOrNull()
                        if (screen.startsWith("EDIT:") && id != null && form.state.value.editingId != id) form.startEdit(id)
                    }
                    when {
                        screen == Nav.HOME -> HomeScreen(
                            home,
                            onCreateTask = {
                                form.reset() // formulaire neuf à chaque ouverture
                                push(Nav.CREATE)
                            },
                            onOpenTasks = {
                                tasks.reset()
                                push(Nav.TASKS)
                            },
                            onOpenBackup = {
                                backup.reset()
                                push(Nav.BACKUP)
                            },
                            onEditTask = ::openEdit,
                        )
                        screen == Nav.CREATE || screen.startsWith("EDIT:") -> CreateTaskScreen(
                            viewModel = form,
                            onBack = ::pop,
                            onSaved = ::pop,
                        )
                        screen == Nav.TASKS -> TaskListScreen(
                            tasks,
                            onBack = ::pop,
                            onOpenTask = ::openEdit,
                            onCreateTask = {
                                form.reset()
                                push(Nav.CREATE) // après l'enregistrement, retour à « Mes tâches »
                            },
                        )
                        screen == Nav.BACKUP -> BackupScreen(backup, onBack = ::pop)
                    }
                }
            }
        }
    }
}
