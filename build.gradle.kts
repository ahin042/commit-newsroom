import org.apache.tools.ant.filters.ReplaceTokens
import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.kotlin.gradle.dsl.KotlinVersion

plugins {
    id("org.jetbrains.kotlin.jvm")
    id("org.jetbrains.intellij.platform")
}

val pluginName = providers.gradleProperty("pluginName")
val pluginId = providers.gradleProperty("pluginId")

group = "dev.commitnews"
version = providers.gradleProperty("pluginVersion").get()

dependencies {
    testImplementation("junit:junit:4.13.2")

    intellijPlatform {
        intellijIdea(providers.gradleProperty("platformVersion"))
        bundledPlugin("Git4Idea")
        testFramework(TestFrameworkType.Platform)
    }
}

kotlin {
    compilerOptions {
        // 2025.3에 들어 있는 Kotlin 표준 라이브러리(2.2.20)에 맞춘다.
        languageVersion = KotlinVersion.KOTLIN_2_2
        apiVersion = KotlinVersion.KOTLIN_2_2
    }
}

intellijPlatform {
    // 설정 화면이 하나뿐이라 빌드 때마다 IDE를 띄워 검색 색인을 만들지 않는다.
    buildSearchableOptions = false

    pluginConfiguration {
        id = pluginId
        name = pluginName
        version = project.version.toString()

        ideaVersion {
            sinceBuild = providers.gradleProperty("pluginSinceBuild")
        }
    }

    pluginVerification {
        ides {
            // 최소 지원 버전의 다른 IDE와 최신 버전을 함께 확인한다.
            create(IntelliJPlatformType.WebStorm, "2025.3.4")
            create(IntelliJPlatformType.IntellijIdea, "2026.3.2")
        }
    }
}

tasks.processResources {
    val tokens = mapOf("pluginName" to pluginName.get())
    inputs.properties(tokens)
    filteringCharset = "UTF-8"
    filesMatching("messages/*.properties") {
        filter<ReplaceTokens>("tokens" to tokens)
    }
}
