package dev.commitnews

import com.intellij.DynamicBundle
import org.jetbrains.annotations.Nls
import org.jetbrains.annotations.PropertyKey

private const val BUNDLE = "messages.CommitNewsBundle"

/** 메뉴와 설정 화면에 쓰는 글자. 뉴스 문구는 여기가 아니라 headlines 리소스에 둔다. */
object CommitNewsBundle {
    private val bundle = DynamicBundle(CommitNewsBundle::class.java, BUNDLE)

    fun message(@PropertyKey(resourceBundle = BUNDLE) key: String, vararg params: Any): @Nls String =
        bundle.getMessage(key, *params)
}
