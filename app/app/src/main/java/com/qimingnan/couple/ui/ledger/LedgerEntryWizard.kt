package com.qimingnan.couple.ui.ledger

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.qimingnan.couple.data.ledger.*
import com.qimingnan.couple.theme.LocalCoupleTokens
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.qimingnan.couple.ui.components.*
import java.io.File
import java.time.LocalDate
import java.util.UUID

/** 普通收支六步、转账五步；每页只处理当前一步，不提供极速全表单。 */
@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun LedgerEntryWizard(
    vm: LedgerViewModel,
    accounts: List<LedgerAccount>,
    entries: List<LedgerEntry>,
    onDismiss: () -> Unit,
    initialLoanId: String? = null,
) {
    val t = LocalCoupleTokens.current
    val context = LocalContext.current
    var photoUrisText by rememberSaveable { mutableStateOf("") }
    val photoUris = remember(photoUrisText) { photoUrisText.lineSequence().filter { it.isNotBlank() }.toList() }
    // 持久 URI 授权有系统上限（每个 App 128 个），只申请不释放，用久了 takePersistableUriPermission
    // 会静默失败、重启后照片读不出来。这里统一管：移除照片、放弃本次记账都释放。
    fun releasePhoto(uri: String) {
        runCatching {
            context.contentResolver.releasePersistableUriPermission(Uri.parse(uri), Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    fun releaseUnsavedPhotos() {
        // 只释放本次新加、且没进过库的那些（已保存账目的照片还要继续显示）。
        photoUris.filter { uri -> entries.none { it.photoUris.contains(uri) } }.forEach(::releasePhoto)
    }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val current = photoUris.toMutableList()
        uris.take((9 - current.size).coerceAtLeast(0)).forEach { uri ->
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val value = uri.toString()
            if (value !in current) current += value
        }
        photoUrisText = current.joinToString("\n")
    }
    // 拍照：系统相机把照片写进 filesDir/ledger-photos，再用 FileProvider 授权它写这一个 URI。
    // 不用 cacheDir —— cache 会被系统清掉，清掉之后账目里的照片就空白了。
    var cameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = cameraUri
        cameraUri = null
        if (uri == null) return@rememberLauncherForActivityResult
        if (saved) {
            val current = photoUris.toMutableList()
            if (current.size < 9 && uri.toString() !in current) current += uri.toString()
            photoUrisText = current.joinToString("\n")
        } else {
            // 用户在相机里取消了：把刚建的空文件删掉，别在 filesDir 里留垃圾。
            runCatching { File(uri.path ?: "").delete() }
        }
    }
    // 清单里声明了 CAMERA（扫码要用），所以 ACTION_IMAGE_CAPTURE 必须真的持有这个权限，
    // 否则系统直接 Permission Denial 拒绝拉起相机（真机 logcat 里就是这么报的）。
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }
    fun launchCameraFor(file: File) {
        runCatching {
            val uri = androidx.core.content.FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            cameraUri = uri
            cameraLauncher.launch(uri)
        }.onFailure {
            cameraUri = null
            runCatching { file.delete() }
        }
    }
    val cameraPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val file = pendingCameraFile
        pendingCameraFile = null
        if (granted && file != null) {
            launchCameraFor(file)
        } else {
            file?.let { runCatching { it.delete() } }
            android.widget.Toast.makeText(context, "没有相机权限，拍不了照片", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    fun takePhoto() {
        if (photoUris.size >= 9) return
        val dir = File(context.filesDir, "ledger-photos").apply { mkdirs() }
        val file = File(dir, "img-${System.currentTimeMillis()}.jpg")
        val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.CAMERA) ==
            android.content.pm.PackageManager.PERMISSION_GRANTED
        if (granted) {
            launchCameraFor(file)
        } else {
            pendingCameraFile = file
            cameraPermission.launch(android.Manifest.permission.CAMERA)
        }
    }
    val loans by vm.loans.collectAsStateWithLifecycle()
    val initialLoan = loans.firstOrNull { it.id == initialLoanId }
    val cashAccounts = accounts.filterNot { it.type.isLoan }
    val allAccounts by vm.accounts.collectAsStateWithLifecycle()
    val entryId = rememberSaveable { UUID.randomUUID().toString() }
    var step by rememberSaveable { mutableIntStateOf(0) }
    var amount by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(if (initialLoan?.kind == LoanKind.LENT) LedgerEntryType.INCOME else LedgerEntryType.EXPENSE) }
    var accountId by rememberSaveable { mutableStateOf<String?>(null) }
    var toId by rememberSaveable { mutableStateOf<String?>(null) }
    var category by rememberSaveable { mutableStateOf<String?>(if (initialLoanId != null) "还钱" else null) }
    var loanId by rememberSaveable { mutableStateOf(initialLoanId) }
    var loanAccountId by rememberSaveable { mutableStateOf(initialLoan?.loanAccountId) }
    var counterpartyKey by rememberSaveable { mutableStateOf(initialLoan?.counterpartyKey) }
    var loanEditorOpen by remember { mutableStateOf(false) }
    var detail by rememberSaveable { mutableStateOf<String?>(null) }
    var note by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
    var addAccount by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val transfer = type == LedgerEntryType.TRANSFER
    val repayment = !transfer && category == "还钱"
    val selectedLoan = loans.firstOrNull { it.id == loanId }
    val expectedKind = if (type == LedgerEntryType.INCOME) LoanKind.LENT else LoanKind.BORROWED
    val selectedLoanAccount = allAccounts.firstOrNull { it.id == loanAccountId && it.type.loanKind == expectedKind }
    val eligibleLoans = loans.filter { !it.settled && it.kind == expectedKind && it.loanAccountId == selectedLoanAccount?.id }
    // 从借贷明细点「收回借款 / 归还借款」进来时分类已经定成「还钱」，第 4 步（一级分类）
    // 是多余的：走一遍还会把 loanId / loanAccountId / counterpartyKey 全清掉，
    // 用户得重新选一遍账户和对象。所以这条路径直接跳过分类步。
    val presetLoan = initialLoanId != null
    fun advance(from: Int) {
        step = if (presetLoan && from == 2) 4 else from + 1
    }
    fun goBack() {
        when {
            step == 4 && repayment && counterpartyKey != null -> { counterpartyKey = null; loanId = null }
            step == 4 && repayment && loanAccountId != null -> { loanAccountId = null; loanId = null }
            step == 4 && presetLoan -> step = 2
            step > 0 -> step--
            else -> { releaseUnsavedPhotos(); onDismiss() }
        }
    }
    val draft = LedgerEntryDraft(parseCents(amount), type, accountId, toId, category, detail, LocalDate.parse(date), note, photoUris)
    val titles = if (repayment) draft.steps.mapIndexed { index, title -> if (index == 4) "选择借贷账户与个人 / 平台" else title } else draft.steps
    val lastStep = titles.lastIndex
    val selectedAccount = cashAccounts.firstOrNull { it.id == accountId }
    val selectedTo = cashAccounts.firstOrNull { it.id == toId }
    val summary = listOfNotNull(
        amount.takeIf { parseCents(it) > 0 }?.let { centsText(parseCents(it)) },
        if (step > 1) when (type) { LedgerEntryType.EXPENSE -> "支出"; LedgerEntryType.INCOME -> "收入"; LedgerEntryType.TRANSFER -> "转账" } else null,
        selectedAccount?.name,
        if (transfer) selectedTo?.name?.let { "→ $it" } else category,
        if (repayment) selectedLoan?.counterpartyName else if (!transfer) detail else null,
    ).joinToString(" · ")
    if (loanEditorOpen && selectedLoanAccount != null) LoanEditor(vm, selectedLoanAccount, cashAccounts, onDismiss = { loanEditorOpen = false })
    val scroll = rememberScrollState()
    LaunchedEffect(step) { scroll.scrollTo(0); error = null; addAccount = false }
    // 「记一笔」是抽屉：贴底滑出，不占整页；六步仍在同一张弹层里走完。
    ModalBottomSheet(
        onDismissRequest = { if (!saving) { releaseUnsavedPhotos(); onDismiss() } },
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        // surface 在深色下和 background 同色，抽屉会糊成一整块纯黑；用 surfaceContainer 才浮得起来。
        containerColor = t.colors.surfaceContainer,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = { BottomSheetDefaults.DragHandle(color = t.colors.onSurfaceVariant.copy(alpha = 0.4f)) },
    ) {
            BackHandler(enabled = !saving) { goBack() }
            Column(
                Modifier.fillMaxWidth()
                    .heightIn(max = (LocalConfiguration.current.screenHeightDp * 0.9f).dp)
                    .imePadding()
                    .padding(t.spacing.lg),
                verticalArrangement = Arrangement.spacedBy(t.spacing.md),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("记一笔", style = t.typography.headline, color = t.colors.onSurface)
                        Text("第 " + (step + 1) + " 步 / 共 " + titles.size + " 步", style = t.typography.caption, color = t.colors.onSurfaceVariant)
                    }
                    TextButton(onClick = onDismiss, enabled = !saving) { Text("取消") }
                }
                StitchProgressCapsules(step = step, total = titles.size)
                // 第 1 步不显示「已选」条：金额本来就用 display 大字显示在上面，
                // 这条重复信息会把键盘整体往下推，1080×1920 上「下一步」直接被屏幕底边裁掉。
                if (step > 0 && summary.isNotBlank()) PickedSummaryPill(summary)
                // weight 必须 fill：fill=false 时这一列只按内容高度撑开，键盘最后一行
                // （下一步）会被挤出屏幕底边裁掉——1080×1920 的真机上就是这样。
                Column(Modifier.weight(1f).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(t.spacing.md)) {
                    Text(titles[step], style = t.typography.title, color = t.colors.onSurface)
                    when {
                        step == 0 -> {
                            Text(centsText(parseCents(amount)), style = t.typography.display, color = t.colors.primary)
                            AmountKeypad(amount, { amount = it }, { if (parseCents(amount) > 0) step++ }, confirmLabel = "下一步", requirePositive = true)
                        }
                        step == 1 -> {
                            LedgerEntryType.entries.forEach { kind ->
                                val label = when (kind) { LedgerEntryType.EXPENSE -> "支出"; LedgerEntryType.INCOME -> "收入"; LedgerEntryType.TRANSFER -> "账户转账" }
                                OptionCard(label, when (kind) { LedgerEntryType.EXPENSE -> "花出去的钱"; LedgerEntryType.INCOME -> "收到的钱"; LedgerEntryType.TRANSFER -> "只移动账户余额，不计收入或支出" }, {
                                    if (type != kind || initialLoanId == null) {
                                        category = null; detail = null; loanId = null; loanAccountId = null; counterpartyKey = null
                                    }
                                    type = kind; accountId = null; toId = null; step = 2
                                }, leading = { GlyphAvatar(label.take(1)) })
                            }
                        }
                        step == 2 || (transfer && step == 3) -> {
                            val choices = if (transfer && step == 3) cashAccounts.filter { it.id != accountId } else cashAccounts
                            if (choices.isEmpty()) Text(if (cashAccounts.isEmpty()) "先添加一个资金账户，再继续记账。" else "转账需要另一个账户。", style = t.typography.body, color = t.colors.onSurfaceVariant)
                            choices.forEach { account ->
                                OptionCard(account.name, "余额 " + centsText(vm.balance(account, entries)), {
                                    if (step == 2) {
                                        accountId = account.id
                                        // 返回改转出账户时，原来选的转入可能和它撞成同一个，
                                        // 确认页会显示 C → C 且保存按钮静默置灰。
                                        if (toId == account.id) toId = null
                                    } else {
                                        toId = account.id
                                    }
                                    advance(step)
                                }, selected = account.id == if (step == 2) accountId else toId, leading = {
                                    AccountIcon(account.type, Modifier.size(44.dp), account.bankCode)
                                })
                            }
                            TextButton(onClick = { addAccount = !addAccount }) { Text(if (addAccount) "取消新增" else "新增账户") }
                            if (addAccount) AccountForm(vm, onDone = { addAccount = false }, allowLoanTypes = false)
                        }
                        step == 3 -> {
                            val categories = (if (type == LedgerEntryType.INCOME) LedgerCategories.INCOME else LedgerCategories.EXPENSE) + "还钱"
                            categories.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                                    row.forEach { c ->
                                        OptionCard(if (c == "还钱") (if (type == LedgerEntryType.INCOME) "还钱 · 收回借款" else "还钱 · 归还借款") else c,
                                            if (c == "还钱") "选择借出/借入账户，再选择对应个人或平台" else "",
                                            { category = c; detail = null; loanId = null; loanAccountId = null; counterpartyKey = null; step++ }, modifier = Modifier.weight(1f), leading = { GlyphAvatar(c.take(1)) })
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                        step == 4 && repayment -> {
                            when {
                                selectedLoanAccount == null -> {
                                    val choices = allAccounts.filter { it.type.loanKind == expectedKind }
                                    Text(if (type == LedgerEntryType.INCOME) "选择借出账户（对方还钱）" else "选择借入账户（我还钱）", style = t.typography.body)
                                    choices.forEach { account -> OptionCard(account.name, account.type.loanKind?.label.orEmpty(), { loanAccountId = account.id; counterpartyKey = null }) }
                                    if (choices.isEmpty()) Text("还没有对应的借贷账户，请先在账户页添加。", color = t.colors.onSurfaceVariant)
                                }
                                counterpartyKey == null -> {
                                    Text(if (type == LedgerEntryType.INCOME) "选择借款人 / 平台" else "选择还款对象 / 平台", style = t.typography.body)
                                    eligibleLoans.groupBy { it.counterpartyKey }.toSortedMap().forEach { (key, records) ->
                                        OptionCard(records.first().counterpartyName,
                                            "${records.first().counterpartyType.label} · 未结清 ${centsText(records.sumOf { it.remainingCents })}",
                                            { counterpartyKey = key })
                                    }
                                    if (eligibleLoans.isEmpty()) Text("该账户没有未结清借款。", color = t.colors.onSurfaceVariant)
                                    TextButton(onClick = { loanEditorOpen = true }) { Text("新增借贷明细") }
                                }
                                else -> {
                                    Text(eligibleLoans.firstOrNull { it.counterpartyKey == counterpartyKey }?.counterpartyName ?: "该分类已结清或删除", style = t.typography.title)
                                    eligibleLoans.filter { it.counterpartyKey == counterpartyKey }.forEach { loan ->
                                        OptionCard(loan.label.ifBlank { "借款明细" }, "未结清 ${centsText(loan.remainingCents)} · 借款日期 ${loan.occurredOn ?: "未填写"}", {
                                            loanId = loan.id; detail = loan.counterpartyName; step++
                                        })
                                    }
                                }
                            }
                        }
                        step == 4 && !transfer -> {
                            LedgerSubcategories.forCategory(category ?: "其他").chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                                    row.forEach { d ->
                                        OptionCard(d, "", { detail = d; step++ }, modifier = Modifier.weight(1f))
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                            OptionCard("不细分", "只记录一级分类", { detail = null; step++ }, leading = { GlyphAvatar("略") })
                        }
                        step == lastStep -> {
                            SectionCard(if (transfer) "确认转账" else if (repayment) "确认还钱" else "确认账目") {
                                Text(centsText(draft.amountCents), style = t.typography.display, color = t.colors.primary)
                                Text(if (transfer) (selectedAccount?.name ?: "账户已删除") + " → " + (selectedTo?.name ?: "账户已删除") else "账户：" + (selectedAccount?.name ?: "账户已删除"), style = t.typography.body, color = t.colors.onSurface)
                                if (!transfer) Text(
                                    if (repayment) "借贷账户：${selectedLoanAccount?.name ?: "已删除"} · ${selectedLoan?.counterpartyType?.label.orEmpty()} · ${selectedLoan?.counterpartyName ?: "已删除"}"
                                    // detail 是 null 时直接拼字符串会显示「分类：餐饮 · null」。
                                    else "分类：" + category + (detail?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "（不细分）"),
                                    style = t.typography.body, color = t.colors.onSurface,
                                )
                                if (selectedAccount != null && type != LedgerEntryType.INCOME && vm.balance(selectedAccount, entries) < draft.amountCents) {
                                    Text("本笔之后账户余额可能为负，仍可记账。", style = t.typography.caption, color = t.colors.warning)
                                }
                            }
                            if (repayment && selectedLoan == null) Text("所选借贷已删除，请返回重新选择。", color = t.colors.error)
                            if (repayment && selectedLoan != null && draft.amountCents > selectedLoan.remainingCents) Text("还款超过未结清金额 ${centsText(selectedLoan.remainingCents)}，请返回修改金额。", color = t.colors.error)
                            EntryDatePicker(date, { date = it })
                            OutlinedTextField(note, { note = it }, label = { Text("备注（选填）") }, modifier = Modifier.fillMaxWidth(), maxLines = 3)
                            Text("照片（选填，最多 9 张）", style = t.typography.label, color = t.colors.onSurface)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(t.spacing.sm),
                                verticalArrangement = Arrangement.spacedBy(t.spacing.sm),
                            ) {
                                photoUris.forEach { uri ->
                                    Box(Modifier.size(72.dp)) {
                                        AsyncImage(
                                            model = Uri.parse(uri),
                                            contentDescription = "备注照片",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize().clip(t.shapes.medium),
                                        )
                                        IconButton(
                                            onClick = {
                                                // 这张是新加的（还没入库）才释放授权，已保存账目的照片继续要用。
                                                if (entries.none { it.photoUris.contains(uri) }) releasePhoto(uri)
                                                photoUrisText = photoUris.filterNot { it == uri }.joinToString("\n")
                                            },
                                            modifier = Modifier.align(Alignment.TopEnd).size(24.dp),
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "删除照片", tint = t.colors.error)
                                        }
                                    }
                                }
                            }
                            if (photoUris.size < 9) {
                                // 两个入口平铺而不是一个「+」：拍照和从相册选是两种不同意图，
                                // 塞进同一个加号里还得再点一次选。
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                                    OutlinedButton(onClick = { photoPicker.launch(arrayOf("image/*")) }, modifier = Modifier.weight(1f)) {
                                        Text("从相册选")
                                    }
                                    OutlinedButton(onClick = { takePhoto() }, modifier = Modifier.weight(1f)) {
                                        Text("拍照")
                                    }
                                }
                            }
                            Text("照片只保存在本机，不会上传服务器。", style = t.typography.caption, color = t.colors.onSurfaceVariant)
                            Text("只记入你的个人账本。" + if (transfer || repayment) "借贷本金与转账不计入日常预算和收支统计，实际账户余额照常变动。" else "不会出现在动态、聊天或 TA 页面。", style = t.typography.caption, color = t.colors.onSurfaceVariant)
                        }
                    }
                    error?.let { Text(it, style = t.typography.caption, color = t.colors.error) }
                }
                if (step > 0) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(t.spacing.sm)) {
                    TextButton(onClick = { goBack() }, enabled = !saving) { Text("上一步") }
                    if (step == lastStep) {
                        val candidate = draft.toEntry(entryId)
                        Button(onClick = {
                            saving = true
                            val onComplete: (String?) -> Unit = { problem ->
                                saving = false; error = problem
                                if (problem == null) onDismiss()
                            }
                            if (repayment && selectedLoan != null && accountId != null) {
                                vm.recordRepayment(entryId, selectedLoan.id, accountId!!, draft.amountCents, date, note, expectedKind, onComplete)
                            } else vm.saveEntry(candidate, onComplete)
                        }, enabled = !saving && selectedAccount != null && (!transfer || selectedTo != null) && LedgerLogic.validate(candidate) == null && (!repayment || selectedLoanAccount != null && selectedLoan != null && !selectedLoan.settled && selectedLoan.kind == expectedKind && draft.amountCents <= selectedLoan.remainingCents),
                            modifier = Modifier.weight(1f)) { Text(if (saving) "保存中…" else if (transfer) "保存转账" else if (repayment) "保存还钱" else "保存账目") }
                    }
                }
            }
        }
}

@Composable
private fun EntryDatePicker(date: String, onPick: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    OutlinedButton(onClick = {
        val current = LocalDate.parse(date)
        android.app.DatePickerDialog(context, { _, year, month, day -> onPick(LocalDate.of(year, month + 1, day).toString()) }, current.year, current.monthValue - 1, current.dayOfMonth).show()
    }) { Text("日期：$date") }
}
