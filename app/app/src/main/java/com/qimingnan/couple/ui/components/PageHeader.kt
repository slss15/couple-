package com.qimingnan.couple.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.qimingnan.couple.theme.LocalCoupleTokens

/**
 * 全站统一的二级页页头。
 *
 * 为什么要有这个：之前 7 个页面各写各的——返回键有的 48dp、有的默认、有的干脆是文字「返回」；
 * 标题字号有的 headline、有的 title；聊天/定时消息带浅色条，其余是平底；内边距从 xs 到 sm 不等。
 * 同一件事七种做法，跨屏看起来就不像一个 App。这里收敛成一处：
 *
 * - 返回键固定 48dp 命中区，图标左缘落在内容 16dp 上；
 * - 标题统一 headline，单行省略，永远不会把右侧动作挤出去；
 * - [tinted] 只给需要和内容分隔的页面（聊天、定时消息）用；
 * - [subtitle]/[leading] 留给聊天那种「在线状态」的特殊标题。
 */
@Composable
fun PageHeader(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    tinted: Boolean = false,
    subtitle: String? = null,
    subtitleColor: Color = Color.Unspecified,
    leading: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val t = LocalCoupleTokens.current
    val content: @Composable () -> Unit = {
        Row(
            Modifier.fillMaxWidth().padding(
                // 有返回键时让图标左缘落在内容的 16dp 上（IconButton 自带 12dp 内边距）；
                // 没有返回键时标题自己对齐 16dp。
                start = if (onBack != null) t.spacing.xs else t.spacing.lg,
                end = t.spacing.lg,
                top = t.spacing.xs,
                bottom = t.spacing.xs,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.size(t.spacing.minTouchTarget)) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "返回",
                        tint = t.colors.onSurface,
                    )
                }
            }
            leading?.invoke()
            // weight(fill = false) + 后面的 Spacer(weight)：Row 先量非加权子项（动作区），
            // 标题拿剩下的宽度；字号放大到 1.3x 时是标题出省略号，而不是把动作挤出去。
            Column(Modifier.weight(1f, fill = false)) {
                Text(
                    title,
                    style = t.typography.headline,
                    color = t.colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = t.typography.caption,
                        color = if (subtitleColor == Color.Unspecified) t.colors.onSurfaceVariant else subtitleColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            actions()
        }
    }
    if (tinted) {
        Surface(color = t.colors.surfaceContainer, contentColor = t.colors.onSurface, modifier = modifier) { content() }
    } else {
        Box(modifier) { content() }
    }
}
