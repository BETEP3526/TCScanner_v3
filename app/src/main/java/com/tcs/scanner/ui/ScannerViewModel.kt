package com.tcs.scanner.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.tcs.scanner.data.models.Task
import com.tcs.scanner.data.models.TaskItem
import com.tcs.scanner.data.repository.TaskRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TaskRepository(application)
    private val tag = "ScannerViewModel"

    private val _tasks = MutableStateFlow<List<Task>>(emptyList())
    val tasks: StateFlow<List<Task>> = _tasks.asStateFlow()

    private val _currentTask = MutableStateFlow<Task?>(null)
    val currentTask: StateFlow<Task?> = _currentTask.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    init {
        loadTasks()
    }

    fun loadTasks() {
        viewModelScope.launch {
            _isLoading.value = true
            try {
                _tasks.value = repository.loadAllTasks()
                Log.d(tag, "📂 Загружено заданий: ${_tasks.value.size}")
            } catch (e: Exception) {
                Log.e(tag, "Ошибка загрузки заданий", e)
            } finally {
                _isLoading.value = false
            }
        }
    }

    fun saveFolderUri(uri: String) {
        repository.saveFolderUri(uri)
        loadTasks()
    }

    fun openTask(fileName: String) {
        viewModelScope.launch {
            _currentTask.value = _tasks.value.find { it.fileName == fileName }
            if (_currentTask.value == null) {
                Log.w(tag, "⚠️ Задание не найдено: $fileName")
            }
        }
    }

    fun closeTask() {
        _currentTask.value?.let { repository.saveProgress(it) }
        _currentTask.value = null
        loadTasks()
    }

    fun updateProgress(updatedItems: List<TaskItem>) {
        _currentTask.value?.let { task ->
            val updated = task.copy(items = updatedItems)
            repository.saveProgress(updated)
            _currentTask.value = updated
        }
    }

    fun completeTask(finalItems: List<TaskItem>, onReport: (Task) -> Unit) {
        _currentTask.value?.let { task ->
            val completed = task.copy(items = finalItems)
            onReport(completed)
            repository.saveProgress(completed)
            _currentTask.value = null
            loadTasks()
        }
    }

    fun resetProgress(fileName: String) {
        repository.clearProgress(fileName)
        loadTasks()
    }

    fun saveCurrentProgress() {
        _currentTask.value?.let {
            repository.saveProgress(it)
            Log.d(tag, "💾 Автосохранение прогресса")
        }
    }
}