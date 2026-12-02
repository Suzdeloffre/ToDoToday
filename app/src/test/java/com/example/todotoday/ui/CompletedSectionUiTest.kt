package com.example.todotoday.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.example.todotoday.data.model.Category
import com.example.todotoday.data.model.Priority
import com.example.todotoday.data.model.Task
import com.example.todotoday.ui.home.TaskListView
import com.example.todotoday.ui.home.TaskMatrixView
import com.example.todotoday.ui.theme.ToDoTodayTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class, qualifiers = "w411dp-h2400dp")
class CompletedSectionUiTest {
    @get:Rule val rule = createComposeRule()

    @Test fun matrixShowsTerminees_withCompletedTask() { // A-01, A-16
        val active = Task(id = 1, title = "Active task", categoryId = 1, priority = Priority.URGENT.name)
        val done = Task(id = 2, title = "Done task", categoryId = 1, isCompleted = true, completedDate = "2026-12-02")
        rule.setContent {
            ToDoTodayTheme {
                TaskMatrixView(
                    tasks = listOf(active), completedTasks = listOf(done),
                    categories = Category.defaults(),
                    onToggleComplete = {}, onEdit = {}, onDelete = {}
                )
            }
        }
        rule.onNodeWithText("Terminées").assertIsDisplayed()
        rule.onNodeWithText("Done task").assertIsDisplayed()
        rule.onNodeWithText("Active task").assertIsDisplayed()
    }

    @Test fun listShowsTerminees_withCompletedTask() { // A-01, A-15
        val active = Task(id = 1, title = "Active task", categoryId = 1, priority = Priority.URGENT.name)
        val done = Task(id = 2, title = "Done task", categoryId = 1, isCompleted = true, completedDate = "2026-12-02")
        rule.setContent {
            ToDoTodayTheme {
                TaskListView(
                    tasks = listOf(active), completedTasks = listOf(done),
                    categories = Category.defaults(),
                    onToggleComplete = {}, onEdit = {}, onDelete = {}, onSaveOrder = {}
                )
            }
        }
        rule.onNodeWithText("Terminées").assertIsDisplayed()
        rule.onNodeWithText("Done task").assertIsDisplayed()
        rule.onNodeWithText("Active task").assertIsDisplayed()
    }
}
