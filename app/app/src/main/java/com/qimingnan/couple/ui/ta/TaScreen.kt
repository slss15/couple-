package com.qimingnan.couple.ui.ta

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.qimingnan.couple.R
import com.qimingnan.couple.data.net.ImportantDay
import com.qimingnan.couple.theme.LocalCoupleTokens
import com.qimingnan.couple.ui.components.GlyphAvatar

@Composable
fun TaScreen(
    vm: TaViewModel,
    modifier: Modifier = Modifier,
    cardOrder: List<String> = listOf("partner_card", "anniversary", "days"),
) {
    val t = LocalCoupleTokens.current
    val state by vm.state.collectAsStateWithLifecycle()
    var editingMe by rememberSaveable { mutableStateOf(false) }
    var addingDay by rememberSaveable { mutableStateOf(false) }

    // 内层 Scaffold：外层 MainShell 的 Scaffold 已给过一次状态栏留白，这里只留底部
    // 手势条 inset，不再重复加顶部留白，否则 TA 页最上方会多出一整段状态栏高度的空白。
    Scaffold(
        containerColor = t.colors.background,
        contentWindowInsets = WindowInsets.navigationBars,
        floatingActionButton = {
            if (state.summary != null && "days" in cardOrder) {
                androidx.compose.material3.ExtendedFloatingActionButton(
                    onClick = { addingDay = true },
                    icon = { Icon(Icons.Filled.Add, contentDescription = null) },
                    text = { Text(stringResource(R.string.ta_add_day)) },
                    // 底栏是浮层：不补 inset，FAB 会整块藏在玻璃栏后面。
                    modifier = Modifier.padding(bottom = com.qimingnan.couple.ui.components.LocalBottomBarInset.current),
                    containerColor = t.colors.primaryContainer,
                    contentColor = t.colors.onPrimaryContainer,
                )
            }
        },
    ) { padding ->
        Box(modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading && state.summary == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = t.colors.primary)
                }
                state.summary == null -> Column(
                    Modifier.fillMaxSize().padding(t.spacing.lg),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Text(state.error ?: stringResource(R.string.placeholder_coming), style = t.typography.body, color = t.colors.onSurfaceVariant)
                    TextButton(onClick = { vm.refresh() }) { Text(stringResource(R.string.retry)) }
                }
                else -> {
                    val s = state.summary!!
                    val cards = cardOrder.ifEmpty { listOf("partner_card", "anniversary", "days") }
                    LazyColumn(
                        Modifier.fillMaxSize(),
                        // 底栏浮在内容上，列表末尾要留出它的高度。
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(
                            start = t.spacing.md, end = t.spacing.md, top = t.spacing.md,
                            bottom = t.spacing.md + com.qimingnan.couple.ui.components.LocalBottomBarInset.current,
                        ),
                        verticalArrangement = Arrangement.spacedBy(t.spacing.md),
                    ) {
                        cards.forEach { card ->
                            when (card) {
                                "partner_card" -> item(key = "partner_card") {
                                    PartnerCard(s.partner, state.partnerOnline, vm)
                                }
                                "anniversary" -> s.anniversary?.let { ann ->
                                    item(key = "anniversary") {
                                        AnniversaryRow(days = (System.currentTimeMillis() - ann) / 86_400_000L)
                                    }
                                }
                                "days" -> {
                                    item(key = "days_title") {
                                        Text(stringResource(R.string.ta_days_title), style = t.typography.headline, color = t.colors.onBackground)
                                    }
                                    if (s.days.isEmpty()) {
                                        item(key = "days_empty") {
                                            Text(
                                                stringResource(R.string.ta_days_empty),
                                                style = t.typography.caption, color = t.colors.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    items(s.days, key = { it.id }) { day ->
                                        DayRow(day, canDelete = true, onDelete = { vm.deleteDay(day.id) })
                                    }
                                }
                            }
                        }
                        item(key = "edit_me") {
                            // 原来是一个裸 TextButton：夹在一列卡片后面，既没有行结构也没有点击面积，
                            // 读起来像一句可以忽略的脚注。改成和设置项一致的可点行：
                            // 底色分层撑出卡片感，右侧 "›" 说明"点进去还有内容"。
                            Surface(
                                shape = t.shapes.medium,
                                color = t.colors.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { editingMe = true },
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = t.spacing.lg, vertical = t.spacing.lg),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        stringResource(R.string.ta_edit_me),
                                        style = t.typography.label, color = t.colors.onSurface,
                                        modifier = Modifier.weight(1f),
                                    )
                                    Icon(
                                        Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = t.colors.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (editingMe) {
        val me = state.summary?.me
        if (me != null) EditMeDialog(me, onSave = { bio, bd, by, show ->
            vm.saveMe(bio, bd, by, show)
            editingMe = false
        }, onCancel = { editingMe = false })
    }
    if (addingDay) {
        DayDialog(existing = null, onSave = { name, m, d, y ->
            vm.addDay(name, m, d, y)
            addingDay = false
        }, onCancel = { addingDay = false })
    }
}

@Composable
private fun PartnerCard(p: com.qimingnan.couple.data.net.TaPartnerView, online: Boolean, vm: TaViewModel) {
    val t = LocalCoupleTokens.current
    Surface(shape = t.shapes.large, color = t.colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(t.spacing.lg), horizontalAlignment = Alignment.CenterHorizontally) {
            Box {
                if (p.avatarUrl != null) {
                    AsyncImage(
                        model = vm.mediaUrlOf(p.avatarUrl),
                        contentDescription = null,
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.size(96.dp).clip(CircleShape),
                    )
                } else {
                    Surface(shape = CircleShape, color = t.colors.primaryContainer, modifier = Modifier.size(96.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.Favorite, contentDescription = null, tint = t.colors.primary, modifier = Modifier.size(40.dp))
                        }
                    }
                }
                // 在线状态圆点（presence 流）
                // 深色下 primary 和 onSurfaceVariant 亮度几乎相同（1.00:1），在线/离线只能靠色相，
// 16dp 的小圆点上分不出来。离线改用 outline，和聊天页头那组对齐。
                        val dot = if (online) t.colors.success else t.colors.outline
                Box(
                    Modifier.align(Alignment.BottomEnd).size(16.dp).clip(CircleShape).background(dot),
                )
            }
            Spacer(Modifier.size(t.spacing.sm))
            Text(p.displayName, style = t.typography.headline, color = t.colors.onSurface)
            p.bio?.let { Spacer(Modifier.size(t.spacing.xs)); Text(it, style = t.typography.body, color = t.colors.onSurfaceVariant) }
            val bd = when {
                p.birthday != null -> stringResource(R.string.ta_birthday, p.birthday) +
                    (p.birthYear?.let { "（${java.time.LocalDate.now().year - it} 岁）" } ?: "")
                !p.birthdayVisible -> stringResource(R.string.ta_birthday_hidden)
                else -> null
            }
            bd?.let {
                Spacer(Modifier.size(t.spacing.xs))
                Text(it, style = t.typography.caption, color = t.colors.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun AnniversaryRow(days: Long) {
    val t = LocalCoupleTokens.current
    // 原来是一行 body 文字塞在 medium 圆角条里，比下面的名字（headline）还轻，
    // 「在一起 N 天」却是这一页最该被一眼看到的信息。改成整块 hero：
    // primaryContainer 大圆角 + 40sp 数字 + 右侧大爱心。
    Surface(shape = t.shapes.large, color = t.colors.primaryContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(t.spacing.xl),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("在一起", style = t.typography.caption, color = t.colors.onPrimaryContainer.copy(alpha = 0.86f))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        days.toString(),
                        // display 自带 4sp 字距，数字后面还要接单位「天」，不收掉会平白多出一截空隙。
                        style = t.typography.display.copy(letterSpacing = 0.sp),
                        color = t.colors.onPrimaryContainer,
                        maxLines = 1,
                    )
                    Text(
                        "天",
                        style = t.typography.label,
                        color = t.colors.onPrimaryContainer.copy(alpha = 0.86f),
                        modifier = Modifier.padding(start = t.spacing.xs, bottom = t.spacing.sm),
                    )
                }
            }
            Icon(
                Icons.Filled.Favorite,
                contentDescription = null,
                tint = t.colors.onPrimaryContainer,
                modifier = Modifier.size(40.dp),
            )
        }
    }
}

@Composable
private fun DayRow(day: ImportantDay, canDelete: Boolean, onDelete: () -> Unit) {
    val t = LocalCoupleTokens.current
    // 原来两行都是同色 caption 级文字，日期和倒计时糊成一条，扫不出「哪一天、还剩几天」。
    // 改成账本行同构：左侧月份字形，中间名字 + 日期，右侧倒计时用 primary 提亮。
    // LedgerEntryRow 不支持行尾按钮，这里手写同样的 Row 结构，保留删除 IconButton。
    Surface(shape = t.shapes.medium, color = t.colors.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = t.spacing.md, vertical = t.spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(t.spacing.md),
        ) {
            GlyphAvatar("%02d".format(day.month), modifier = Modifier.size(40.dp))
            Column(Modifier.weight(1f)) {
                Text(day.name, style = t.typography.body, color = t.colors.onSurface)
                val whenText = "%02d-%02d".format(day.month, day.day) + (day.year?.let { " · $it" } ?: "")
                Text(whenText, style = t.typography.caption, color = t.colors.onSurfaceVariant)
            }
            val inDays = daysUntil(day.month, day.day, System.currentTimeMillis())
            Text("还有 $inDays 天", style = t.typography.label, color = t.colors.primary)
            if (canDelete) {
                IconButton(onClick = onDelete, modifier = Modifier.size(t.spacing.minTouchTarget)) {
                    Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.feed_delete), tint = t.colors.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun EditMeDialog(me: com.qimingnan.couple.data.net.TaMeView, onSave: (String, String, Int?, Boolean) -> Unit, onCancel: () -> Unit) {
    val t = LocalCoupleTokens.current
    var bio by rememberSaveable { mutableStateOf(me.bio ?: "") }
    var birthday by rememberSaveable { mutableStateOf(me.birthday ?: "") }
    var birthYear by rememberSaveable { mutableStateOf(me.birthYear?.toString() ?: "") }
    var showBirthday by rememberSaveable { mutableStateOf(me.showBirthday) }

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = t.colors.surfaceContainer,
        title = { Text(stringResource(R.string.ta_edit_me), color = t.colors.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                OutlinedTextField(bio, { bio = it }, label = { Text(stringResource(R.string.ta_bio)) }, textStyle = t.typography.body)
                OutlinedTextField(
                    birthday, { birthday = it },
                    label = { Text(stringResource(R.string.ta_birthday_hint)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = t.typography.body,
                )
                OutlinedTextField(
                    birthYear, { birthYear = it },
                    label = { Text(stringResource(R.string.ta_birth_year)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    textStyle = t.typography.body,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.ta_show_birthday), style = t.typography.body, color = t.colors.onSurface, modifier = Modifier.weight(1f))
                    Switch(checked = showBirthday, onCheckedChange = { showBirthday = it })
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(bio, birthday, birthYear.toIntOrNull(), showBirthday)
            }) { Text(stringResource(R.string.feed_send)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.back)) } },
    )
}

@Composable
private fun DayDialog(existing: ImportantDay?, onSave: (String, Int, Int, Int?) -> Unit, onCancel: () -> Unit) {
    val t = LocalCoupleTokens.current
    var name by rememberSaveable { mutableStateOf(existing?.name ?: "") }
    var month by rememberSaveable { mutableStateOf(existing?.month?.toString() ?: "") }
    var day by rememberSaveable { mutableStateOf(existing?.day?.toString() ?: "") }
    var year by rememberSaveable { mutableStateOf(existing?.year?.toString() ?: "") }
    // 只校验 1..31 会放进 "2-31""4-31"，落库后按 Calendar 宽松规则滚到下个月 1 号，
    // 倒计时就指向了一个不存在的日期。
    val monthValue = month.toIntOrNull()?.takeIf { it in 1..12 }
    val dayMax = monthValue?.let { java.time.Month.of(it).maxLength() } ?: 31
    val ok = name.isNotBlank() && monthValue != null && day.toIntOrNull() in 1..dayMax

    AlertDialog(
        onDismissRequest = onCancel,
        containerColor = t.colors.surfaceContainer,
        title = { Text(stringResource(R.string.ta_add_day), color = t.colors.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                OutlinedTextField(name, { name = it }, label = { Text(stringResource(R.string.ta_day_name)) }, textStyle = t.typography.body)
                Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                    OutlinedTextField(
                        month, { month = it }, label = { Text(stringResource(R.string.ta_month)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = t.typography.body, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        day, { day = it }, label = { Text(stringResource(R.string.ta_day)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = t.typography.body, modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        year, { year = it }, label = { Text(stringResource(R.string.ta_year_optional)) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        textStyle = t.typography.body, modifier = Modifier.weight(1f),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, month.toInt(), day.toInt(), year.toIntOrNull()) },
                enabled = ok,
            ) { Text(stringResource(R.string.feed_send)) }
        },
        dismissButton = { TextButton(onClick = onCancel) { Text(stringResource(R.string.back)) } },
    )
}
