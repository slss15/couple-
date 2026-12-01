package com.qimingnan.couple.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 间距必须落在 4/8 栅格上（token 集：0/2/4/8/12/16/24/32）。
 *
 * 为什么要有这条：AI 写界面最常见的问题之一就是「间距不受约束」——随手 6dp、10dp、14dp，
 * 单看每屏都还行，拼在一起就没有节奏。这个仓库前几轮就清出过 6/10/14dp 各若干处。
 *
 * 规则：
 * - 只看 [Arrangement.spacedBy] 和 [Modifier.padding] 的参数（这两处才是"间距"）；
 * - 跳过含算术表达式的（如 `inset + 72.dp` 是给 FAB 预留的空间，不是节奏）；
 * - 跳过 ≥ 40dp 的（那是预留区/最大高度这类布局尺寸，不是间距）；
 * - 其余字面量必须等于某个 token 值，否则报错并给出文件行号。
 */
class SpacingGridTest {

    private val allowed = setOf(0, 2, 4, 8, 12, 16, 24, 32)

    @Test fun spacingUsesGridTokens() {
        val root = listOf(File("src/main/java"), File("app/src/main/java"))
            .firstOrNull { it.isDirectory }
            ?: error("找不到源码目录（工作目录：${File(".").absolutePath}）")
        val offenders = mutableListOf<String>()
        root.walkTopDown()
            .filter { it.isFile && it.extension == "kt" && it.path.replace('\\', '/').contains("/ui/") }
            .forEach { file ->
                val text = file.readText()
                for (call in listOf("spacedBy(", "padding(")) {
                    var idx = text.indexOf(call)
                    while (idx >= 0) {
                        val open = text.indexOf('(', idx)
                        var depth = 0
                        var end = open
                        while (end < text.length) {
                            when (text[end]) {
                                '(' -> depth++
                                ')' -> { depth--; if (depth == 0) break }
                            }
                            end++
                        }
                        val body = text.substring(open + 1, end)
                        val line = text.substring(0, idx).count { it == '\n' } + 1
                        val computed = body.contains('+')
                        Regex("""(\d+)\.dp""").findAll(body).forEach { m ->
                            val v = m.groupValues[1].toInt()
                            if (!computed && v < 40 && v !in allowed) {
                                offenders += "${file.name}:$line  ${call}…${body.replace(Regex("\\s+"), " ").trim().take(50)})  [${v}dp]"
                            }
                        }
                        idx = text.indexOf(call, end)
                    }
                }
            }
        assertTrue(
            "间距不在 4/8 栅格上（用 t.spacing.*，允许 0/2/4/8/12/16/24/32）：\n" + offenders.joinToString("\n"),
            offenders.isEmpty(),
        )
    }
}
