package dev.commitnews.git

import com.intellij.openapi.project.Project
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.util.concurrency.annotations.RequiresBackgroundThread
import git4idea.commands.Git
import git4idea.commands.GitCommand
import git4idea.commands.GitLineHandler

/** IDE에 설정된 Git으로 명령을 실행한다. */
class IdeGitRunner(private val project: Project, private val root: VirtualFile) : GitRunner {

    @RequiresBackgroundThread
    override fun run(command: GitRead, vararg arguments: String): String? {
        val handler = GitLineHandler(project, root, command.gitCommand, command.config).apply {
            addParameters(*arguments)
            val (name, value) = GitRead.NO_LOCKS
            addCustomEnvironmentVariable(name, value)
            // Git이 없거나 실패해도 알림이나 입력 창을 띄우지 않는다.
            setPreValidateExecutable(false)
            setEnableInteractiveCallbacks(false)
            setSilent(true)
            setStdoutSuppressed(true)
            setStderrSuppressed(true)
        }
        val result = Git.getInstance().runCommand(handler)
        return if (result.success()) result.outputAsJoinedString else null
    }

    private val GitRead.gitCommand: GitCommand
        get() = when (this) {
            GitRead.STATUS -> GitCommand.STATUS
            GitRead.DIFF -> GitCommand.DIFF
            GitRead.REFLOG -> GitCommand.REF_LOG
            GitRead.REV_PARSE -> GitCommand.REV_PARSE
            GitRead.REV_LIST -> GitCommand.REV_LIST
        }
}
