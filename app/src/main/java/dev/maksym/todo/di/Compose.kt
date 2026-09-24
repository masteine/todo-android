package dev.maksym.todo.di

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import dev.maksym.todo.TodoApp

@Composable
fun rememberAppContainer(): AppContainer {
    val context = LocalContext.current
    return (context.applicationContext as TodoApp).container
}
