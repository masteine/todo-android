package dev.maksym.todo

import android.app.Application
import dev.maksym.todo.di.AppContainer

class TodoApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
