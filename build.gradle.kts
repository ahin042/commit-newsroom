import org.apache.tools.ant.filters.ReplaceTokens
import org.jetbrains.intellij.platform.gradle.IntelliJPlatformType
import org.jetbrains.intellij.platform.gradle.TestFrameworkType
import org.jetbrains.kotlin.gradle.dsl.JvmDefaultMode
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
        // 플랫폼 인터페이스의 기본 메서드를 우리 클래스에 다시 만들어 넣지 않는다. 사용 중단된 메서드까지 딸려 오기 때문이다.
        jvmDefault = JvmDefaultMode.NO_COMPATIBILITY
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

    // 열쇠와 토큰은 저장소에 두지 않는다. 준비 방법은 docs/publishing.md에 있다.
    providers.gradleProperty("commitNewsroomSigningDir").orNull?.let { directory ->
        signing {
            certificateChainFile = file("$directory/chain.crt")
            privateKeyFile = file("$directory/private.pem")
            password = providers.environmentVariable("PRIVATE_KEY_PASSWORD")
        }
    }

    publishing {
        token = providers.environmentVariable("PUBLISH_TOKEN")
    }

    pluginVerification {
        ides {
            // 최소 지원 버전의 다른 IDE와 최신 버전을 함께 확인한다.
            create(IntelliJPlatformType.WebStorm, "2025.3.4")
            create(IntelliJPlatformType.IntellijIdea, "2026.3.2")
        }
    }
}

// 본 코드의 생성자가 바뀌어도 테스트를 다시 컴파일하지 않아 NoSuchMethodError가 나는 일이 있어 매번 전부 컴파일한다.
tasks.compileTestKotlin {
    incremental = false
}

tasks.processResources {
    val tokens = mapOf("pluginName" to pluginName.get())
    inputs.properties(tokens)
    filteringCharset = "UTF-8"
    // MIT 라이선스는 사본마다 전문을 함께 넣어야 한다.
    from("LICENSE") { into("META-INF") }
    filesMatching("messages/*.properties") {
        filter<ReplaceTokens>("tokens" to tokens)
    }
}
