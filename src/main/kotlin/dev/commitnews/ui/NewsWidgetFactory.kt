package dev.commitnews.ui

import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.StatusBarWidget
import com.intellij.openapi.wm.StatusBarWidgetFactory
import dev.commitnews.CommitNewsBundle
import kotlinx.coroutines.CoroutineScope

class NewsWidgetFactory : StatusBarWidgetFactory {
    override fun getId(): String = NewsWidget.ID
    override fun getDisplayName(): String = CommitNewsBundle.message("plugin.name")
    override fun createWidget(project: Project, scope: CoroutineScope): StatusBarWidget = NewsWidget(project, scope)
}
