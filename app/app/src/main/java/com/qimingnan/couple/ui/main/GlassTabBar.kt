package com.qimingnan.couple.ui.main

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.qimingnan.couple.data.settings.GlassStyle
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.haze
import dev.chrisbanes.haze.hazeChild
import com.qimingnan.couple.theme.LocalCoupleTokens

/** 底栏与二级页浮层共用的圆角：30dp 比 shapes.large(20) 更「胶囊」，比 pill 更方。 */
private val GlassShape = RoundedCornerShape(30.dp)

@Composable
fun GlassNavigationBar(
    style: GlassStyle,
    /** 真实背景模糊的状态：内容侧用 Modifier.haze(state) 登记，这里用 hazeChild 取模糊结果。 */
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    /** 底栏项数；与 onDragSelect 一起启用「按住横向滑动选择」。 */
    itemCount: Int = 0,
    onDragSelect: ((Int) -> Unit)? = null,
    content: @Composable RowScope.() -> Unit,
) {
    val t = LocalCoupleTokens.current
    // 滑动选择的回调每次重组都是新 lambda；用 rememberUpdatedState + remember 固定引用，
    // 否则 pointerInput 会因 key 变化在手势中途重启，滑到一半就断了。
    val latestSelect = rememberUpdatedState(onDragSelect)
    val swipeSelect: (Int) -> Unit = remember { { index: Int -> latestSelect.value?.invoke(index) } }
    Box(
        modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        GlassSurface(
            style = style,
            hazeState = hazeState,
            modifier = Modifier.fillMaxWidth().then(
                if (itemCount > 1) Modifier.tabBarSwipe(itemCount, swipeSelect) else Modifier,
            ),
            shape = GlassShape,
        ) {
            NavigationBar(
                modifier = Modifier.fillMaxWidth(),
                containerColor = t.colors.surface.copy(alpha = 0f),
                contentColor = t.colors.onSurface,
                tonalElevation = 0.dp,
                windowInsets = WindowInsets(0, 0, 0, 0),
                content = content,
            )
        }
    }
}

@Composable
fun SecondaryTabOverlay(
    menu: SecondaryTabMenu,
    style: GlassStyle,
    hazeState: HazeState,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val t = LocalCoupleTokens.current
    GlassSurface(
        style = style,
        hazeState = hazeState,
        modifier = modifier.fillMaxWidth().heightIn(min = 108.dp),
        shape = GlassShape,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(horizontal = t.spacing.lg, vertical = t.spacing.md),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("左右拖动 · 松手切换", style = t.typography.caption, color = t.colors.onSurfaceVariant)
                Spacer(Modifier.weight(1f))
                Text("${menu.selectedIndex + 1}/${menu.items.size}", style = t.typography.caption, color = t.colors.primary)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                menu.items.forEachIndexed { index, item ->
                    val selected = index == menu.selectedIndex
                    val scale by animateFloatAsState(if (selected) 1f else 0.96f, label = "secondary-tab-scale")
                    Surface(
                        onClick = { onSelect(index) },
                        modifier = Modifier.weight(1f).height(58.dp).graphicsLayer { scaleX = scale; scaleY = scale },
                        shape = t.shapes.large,
                        // 未选中态靠底色分层，不靠整圈描边：深色主题里 surface 和 background 同色，
                        // 半透明底等于没有，只剩一圈发亮的边，正好是刚去掉的那种「白圈」。
                        color = if (selected) t.colors.primaryContainer.copy(alpha = 0.92f) else t.colors.surfaceContainer.copy(alpha = 0.72f),
                        contentColor = if (selected) t.colors.onPrimaryContainer else t.colors.onSurfaceVariant,
                        border = if (selected) BorderStroke(1.dp, t.colors.primary.copy(alpha = 0.28f)) else null,
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(vertical = t.spacing.sm),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(item.icon, contentDescription = null, modifier = Modifier.size(22.dp))
                            Text(item.label, style = t.typography.caption)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GlassSurface(
    style: GlassStyle,
    hazeState: HazeState,
    modifier: Modifier,
    shape: Shape,
    content: @Composable () -> Unit,
) {
    val t = LocalCoupleTokens.current
    val isLiquid = style == GlassStyle.Liquid
    // 只有液态玻璃才建动画：静态毛玻璃不需要每帧跑高光。
    val transition = if (isLiquid) rememberInfiniteTransition(label = "glass") else null
    // 动画值只在绘制阶段读（drawBehind 里），不参与重组。
    val sweep = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4_200, easing = LinearEasing), RepeatMode.Restart),
        label = "glass-sweep",
    )
    val drift = transition?.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(7_600, easing = LinearEasing), RepeatMode.Reverse),
        label = "glass-drift",
    )
    // 真·背景模糊：hazeChild 把内容侧（Modifier.haze）录下来的画面按 blurRadius 模糊后画在这里。
    // 参数按「看得见模糊」调：底色越透，背后的内容越透得出来；染色只负责压一点点色，
    // 之前底色 0.42 + 染色 0.55 叠起来接近不透明，模糊等于白做。
    val hazeStyle = HazeStyle(
        backgroundColor = if (t.isDark) t.colors.surfaceContainer.copy(alpha = 0.42f) else t.colors.surface.copy(alpha = 0.26f),
        tint = if (t.isDark) HazeTint(t.colors.onSurface.copy(alpha = 0.10f))
        else HazeTint(t.colors.surface.copy(alpha = 0.40f)),
        // 模糊半径给足：18dp 在 1080p 上几乎看不出「糊」，像只是蒙了层色。
        blurRadius = if (isLiquid) 40.dp else 24.dp,
        noiseFactor = if (isLiquid) 0.12f else 0.07f,
    )
    // 边缘的「折射」：真实玻璃的边是一圈亮线，上缘最亮、下缘次之，中间几乎透明。
    val rim = Brush.verticalGradient(
        0f to t.colors.glassSpecular.copy(alpha = if (t.isDark) 0.30f else 0.90f),
        0.42f to t.colors.glassSpecular.copy(alpha = if (t.isDark) 0.05f else 0.14f),
        1f to t.colors.glassSpecular.copy(alpha = if (t.isDark) 0.12f else 0.34f),
    )

    Box(
        modifier
            // 深色下纯黑投影落在近黑背景上看不见，底栏失去「浮起」的分离感；
            // 深色改用一点主题色光晕，浅色仍用默认黑影。
            .shadow(
                elevation = if (isLiquid) 24.dp else 14.dp,
                shape = shape,
                clip = false,
                ambientColor = if (t.isDark) t.colors.primaryContainer.copy(alpha = 0.35f) else t.colors.onSurface.copy(alpha = 0.26f),
                spotColor = if (t.isDark) t.colors.primaryContainer.copy(alpha = 0.35f) else t.colors.onSurface.copy(alpha = 0.26f),
            )
            .clip(shape)
            // 已经 clip(shape) 了，不需要再传 shape（传了会走 deprecated 重载）。
            // blurEnabled 必须显式打开：Haze 默认在 API 31 关掉模糊
            // （isBlurEnabledByDefault() = SDK_INT >= 32，因为 31 上 RenderNode 失效有已知问题 #77），
            // 而本机正是 Android 12 / API 31 —— 不打开就永远走 scrim 分支。
            .hazeChild(hazeState, hazeStyle) { blurEnabled = true }
            .border(BorderStroke(1.dp, rim), shape)
            .drawBehind {
                val s = sweep?.value ?: 0f
                val d = drift?.value ?: 0f
                val w = size.width
                val h = size.height
                // 体积感：上亮下暗的纵向渐变。模糊生效时它是一层很淡的镜面光泽；
                // 万一设备拿不到 RenderEffect（Haze 退化成纯色 scrim），它就是这块玻璃的
                // 主体——不管哪种情况都不会退化成「一块平的磨砂色」。
                drawRect(
                    Brush.verticalGradient(
                        0f to t.colors.glassSpecular.copy(alpha = if (t.isDark) 0.10f else 0.30f),
                        0.42f to Color.Transparent,
                        1f to (if (t.isDark) t.colors.background.copy(alpha = 0.28f) else t.colors.onSurface.copy(alpha = 0.07f)),
                    ),
                )
                // 上缘再叠一道更实的镜面线，压住圆角处的断层。
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(
                            t.colors.glassSpecular.copy(alpha = 0f),
                            t.colors.glassSpecular.copy(alpha = if (t.isDark) 0.22f else 0.75f),
                            t.colors.glassSpecular.copy(alpha = 0f),
                        ),
                    ),
                    start = Offset(w * 0.10f, 0.5f),
                    end = Offset(w * 0.90f, 0.5f),
                    strokeWidth = 1.dp.toPx(),
                )
                // 下缘一道很淡的暗边，把玻璃和背景分开（深色用 background 压暗，
                // 不能用 onSurface —— 深色下它是浅色，会变成一条亮线）。
                drawLine(
                    color = if (t.isDark) t.colors.background.copy(alpha = 0.50f)
                    else t.colors.onSurface.copy(alpha = 0.06f),
                    start = Offset(w * 0.08f, h - 0.5f),
                    end = Offset(w * 0.92f, h - 0.5f),
                    strokeWidth = 1.dp.toPx(),
                )
                if (isLiquid) {
                    // 液态玻璃：一道亮的斜向扫光 + 一道主题色的缓慢漂移，
                    // 叠在模糊底之上才有「流动的镜面」而不是「一块磨砂」。
                    val sweepX = w * s
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                t.colors.glassSpecular.copy(alpha = 0f),
                                t.colors.glassSpecular.copy(alpha = if (t.isDark) 0.16f else 0.55f),
                                t.colors.glassSpecular.copy(alpha = 0f),
                            ),
                            start = Offset(sweepX - w * 0.30f, 0f),
                            end = Offset(sweepX + w * 0.10f, h),
                        ),
                    )
                    val driftX = w * d
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                t.colors.primary.copy(alpha = 0f),
                                t.colors.primary.copy(alpha = if (t.isDark) 0.16f else 0.26f),
                                t.colors.primary.copy(alpha = 0f),
                            ),
                            start = Offset(driftX - w * 0.26f, h),
                            end = Offset(driftX + w * 0.26f, 0f),
                        ),
                    )
                }
            },
    ) {
        content()
    }
}
