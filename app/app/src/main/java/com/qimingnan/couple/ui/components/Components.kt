package com.qimingnan.couple.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.qimingnan.couple.theme.LocalCoupleTokens

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, loading: Boolean = false) {
    val t = LocalCoupleTokens.current
    Button(
        onClick = onClick,
        enabled = enabled && !loading,
        shape = t.shapes.pill,
        modifier = modifier.fillMaxWidth().heightIn(min = t.spacing.minTouchTarget),
        colors = ButtonDefaults.buttonColors(containerColor = t.colors.primary, contentColor = t.colors.onPrimary),
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(t.spacing.lg),
                color = t.colors.onPrimary,
                strokeWidth = t.spacing.xxs,
            )
        } else {
            Text(text, style = t.typography.label)
        }
    }
}

@Composable
fun SecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, danger: Boolean = false) {
    val t = LocalCoupleTokens.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        shape = t.shapes.pill,
        modifier = modifier.fillMaxWidth().heightIn(min = t.spacing.minTouchTarget),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (danger) t.colors.error else t.colors.primary),
    ) { Text(text, style = t.typography.label) }
}

@Composable
fun LinkButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val t = LocalCoupleTokens.current
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = t.spacing.minTouchTarget)) {
        Text(text, style = t.typography.label, color = t.colors.primary)
    }
}

@Composable
fun CoupleTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    password: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
    singleLine: Boolean = true,
    enabled: Boolean = true,
) {
    val t = LocalCoupleTokens.current
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label, style = t.typography.body) },
        singleLine = singleLine,
        enabled = enabled,
        shape = t.shapes.medium,
        visualTransformation = if (password) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = if (password) KeyboardType.Password else keyboardType),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
fun SectionCard(title: String?, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val t = LocalCoupleTokens.current
    Surface(
        color = t.colors.surfaceContainer,
        contentColor = t.colors.onSurface,
        shape = t.shapes.large,
        // 发丝描边：linepuppy 浅色里 surfaceContainer(#FFF1EC) 和 background(#FFF8F6)
        // 只差 4% 亮度，不加边卡片会糊在背景上、失去"这是一张卡"的读法。
        // 10% 的 outline 在两个模式下都只是隐约一道，不抢内容。
        border = BorderStroke(1.dp, t.colors.outline.copy(alpha = 0.10f)),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(t.spacing.lg), verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
            if (title != null) Text(title, style = t.typography.title, color = t.colors.onSurface)
            content()
        }
    }
}

enum class BannerKind { Info, Success, Error, Warning }

/**
 * StatusBanner 淡染底的不透明度。
 *
 * 14% 时浅色主题的 error 文字压在自己的染色上只有 4.42:1（WCAG AA 要 4.5），10% 是 4.71:1。
 * 抽成常量是为了让 ThemeSeedsTest 直接读它——否则测试里写死一个数，改了组件测试也不会发现。
 */
internal const val BANNER_TINT_ALPHA = 0.10f

@Composable
fun StatusBanner(text: String, kind: BannerKind, modifier: Modifier = Modifier) {
    val t = LocalCoupleTokens.current
    // 语义色直接铺满整条太压：warning 在浅色主题里是深芥末黄，一整块实心在奶油底上很跳，
    // 反而比它要提醒的内容更抢眼。改成淡染底 + 语义色文字，层级更轻。
    // 透明度取 10%：14% 时浅色主题的 error 文字压在自己的染色上只有 4.42:1（AA 要 4.5），
    // 10% 是 4.71:1，仍能看出「这是一条有颜色的横幅」。
    val (bg, fg) = when (kind) {
        BannerKind.Info -> t.colors.secondaryContainer to t.colors.onSecondaryContainer
        BannerKind.Success -> t.colors.success.copy(alpha = BANNER_TINT_ALPHA) to t.colors.success
        BannerKind.Error -> t.colors.error.copy(alpha = BANNER_TINT_ALPHA) to t.colors.error
        BannerKind.Warning -> t.colors.warning.copy(alpha = BANNER_TINT_ALPHA) to t.colors.warning
    }
    Surface(color = bg, contentColor = fg, shape = t.shapes.medium, modifier = modifier.fillMaxWidth()) {
        Text(text, style = t.typography.body, modifier = Modifier.padding(t.spacing.md))
    }
}

/**
 * 空状态：图标 + 标题 + 说明（+ 可选动作）。
 *
 * 之前四个页面各写一套：动态有图标没对齐、聊天干脆没图标、经期用 title+caption、
 * 定时消息用 title+body，图标尺寸 24 / 40 / 无 三种。同一件事四种长相，
 * 收敛到这里——顺带把「空状态必须有视觉锚点」这条约束固化下来。
 */
@Composable
fun EmptyState(
    title: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    action: (@Composable () -> Unit)? = null,
) {
    val t = LocalCoupleTokens.current
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = t.spacing.xl, vertical = t.spacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = t.colors.onSurfaceVariant, modifier = Modifier.size(40.dp))
        }
        Text(title, style = t.typography.title, color = t.colors.onSurface, textAlign = TextAlign.Center)
        if (description != null) {
            Text(
                description,
                style = t.typography.body,
                color = t.colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        action?.invoke()
    }
}

@Composable
fun KeyValueRow(key: String, value: String) {
    val t = LocalCoupleTokens.current
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.md)) {
        Text(key, style = t.typography.caption, color = t.colors.onSurfaceVariant, modifier = Modifier.weight(0.35f))
        Text(value, style = t.typography.body, color = t.colors.onSurface, modifier = Modifier.weight(0.65f))
    }
}

@Composable
fun StatusDot(color: Color) {
    val t = LocalCoupleTokens.current
    Box(Modifier.size(t.spacing.sm + t.spacing.xxs).background(color, CircleShape))
}

@Composable
fun FullScreenLoading() {
    val t = LocalCoupleTokens.current
    Box(Modifier.fillMaxSize().background(t.colors.background), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = t.colors.primary)
    }
}
