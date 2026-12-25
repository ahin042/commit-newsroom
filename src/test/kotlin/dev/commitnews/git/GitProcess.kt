package dev.commitnews.git

import java.nio.file.Path

private val commandNames = mapOf(
    GitRead.STATUS to "status",
    GitRead.DIFF to "diff",
    GitRead.REFLOG to "reflog",
    GitRead.REV_PARSE to "rev-parse",
    GitRead.REV_LIST to "rev-list",
)

/** IDE 없이 Git을 직접 실행하는 테스트용 실행기. */
internal fun processRunner(root: Path) = GitRunner { command, arguments ->
    val config = command.config.flatMap { listOf("-c", it) }.toTypedArray()
    runGit(root, *config, commandNames.getValue(command), *arguments)
}

/** 개발자 컴퓨터의 Git 설정에 영향받지 않게 실행한다. 실패하면 null. */
internal fun runGit(directory: Path, vararg arguments: String, optionalLocks: Boolean = false): String? {
    val process = ProcessBuilder("git", *arguments).directory(directory.toFile()).apply {
        redirectError(ProcessBuilder.Redirect.DISCARD)
        environment() += mapOf(
            "GIT_CONFIG_GLOBAL" to "/dev/null",
            "GIT_CONFIG_NOSYSTEM" to "1",
            "GIT_OPTIONAL_LOCKS" to if (optionalLocks) "1" else "0",
            "GIT_AUTHOR_NAME" to "test",
            "GIT_AUTHOR_EMAIL" to "test@example.com",
            "GIT_COMMITTER_NAME" to "test",
            "GIT_COMMITTER_EMAIL" to "test@example.com",
        )
    }.start()
    val output = process.inputStream.readAllBytes().toString(Charsets.UTF_8)
    return if (process.waitFor() == 0) output else null
}
