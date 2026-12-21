package com.qqfarm.mobile.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.qqfarm.mobile.data.network.ApiException
import com.qqfarm.mobile.data.network.FarmApiClient
import com.qqfarm.mobile.data.network.GiftCodeRedeemResult
import com.qqfarm.mobile.ui.components.AppleGroupedCard
import com.qqfarm.mobile.ui.components.AppleScrollablePills
import com.qqfarm.mobile.ui.state.SessionUiState
import com.qqfarm.mobile.ui.theme.LocalAppleColors
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.ui.draw.alpha
import com.qqfarm.mobile.data.network.QingMeiSettings
import com.qqfarm.mobile.data.network.QingMeiSwitch
import com.qqfarm.mobile.ui.components.AppleSwitchRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class MobilePlugin(
    val id: String,
    val category: String,
    val name: String,
    val description: String,
    val capabilities: List<String>,
    val icon: ImageVector,
)

private data class GiftCodeHistoryItem(
    val code: String,
    val message: String,
    val confirmed: Boolean?,
    val mailTitle: String = "",
)

private val MOBILE_PLUGINS = listOf(
    MobilePlugin(
        id = "qingmei",
        category = "农场玩法",
        name = "琼酿换万金",
        description = "北京时间 2026-12-18 14:00:00 至 2026-12-25 23:59:59",
        capabilities = listOf("每日领种", "点券礼包", "自动酿造"),
        icon = Icons.Rounded.LocalBar,
    ),
    MobilePlugin(
        id = "gift-code",
        category = "福利工具",
        name = "口令兑换",
        description = "提交游戏兑换口令，并查看奖励邮件确认状态。",
        capabilities = listOf("快速口令", "奖励邮件确认"),
        icon = Icons.Rounded.CardGiftcard,
    ),
    MobilePlugin(
        id = "chuanshu-travel",
        category = "农场玩法",
        name = "川蜀纪行 · 宠物出行",
        description = "按旅行加成安排出游、守护互换及旅行窗口内邀请补发。",
        capabilities = listOf("自动出游", "守护换岗", "邀请补发"),
        icon = Icons.Rounded.Explore,
    ),
)

private val GIFT_CODE_PRESETS = listOf(
    "一起玩才MOREFUN",
    "来农场领金魔方",
    "来魔方转一转",
    "魔方16岁生日快乐",
    "魔方16周年感恩有你",
)

@Composable
fun PluginCenterScreen(
    session: SessionUiState,
    apiClient: FarmApiClient,
    onMessage: (String) -> Unit,
) {
    val apple = LocalAppleColors.current
    var selectedCategory by rememberSaveable { mutableIntStateOf(0) }
    var redeemPageOpen by rememberSaveable { mutableStateOf(false) }
    var travelPluginOpen by rememberSaveable { mutableStateOf(false) }
    val categories = listOf("全部插件", "福利工具", "农场玩法")
    val categoryIndex = selectedCategory.coerceIn(categories.indices)
    val plugins = remember(categoryIndex) {
        if (categoryIndex == 0) MOBILE_PLUGINS
        else MOBILE_PLUGINS.filter { it.category == categories[categoryIndex] }
    }
    val accountLabel = session.currentAccount?.name?.takeIf { it.isNotBlank() } ?: "未选择账号"
    val accountId = session.config.currentAccountId
    val accountRunning = session.status?.connected == true

    var qingMeiOpen by rememberSaveable { mutableStateOf(false) }
    var offset by remember(session.config.serverUrl, accountId) { mutableStateOf(0L) }
    var clock by remember { mutableStateOf(System.currentTimeMillis() / 1000L) }
    val now = clock + offset
    val active = QingMeiSwitch.BREW.active(now)
    LaunchedEffect(offset) {
        while (true) {
            val millis = System.currentTimeMillis()
            clock = millis / 1000L
            val current = clock + offset
            if (!QingMeiSwitch.BREW.active(current)) qingMeiOpen = false
            val next = when {
                current < QingMeiSwitch.START_SEC -> QingMeiSwitch.START_SEC
                QingMeiSwitch.CLAIM.active(current) -> QingMeiSwitch.CLAIM.endSec + 1
                QingMeiSwitch.BREW.active(current) -> QingMeiSwitch.BREW.endSec + 1
                else -> break
            }
            delay(((next - offset) * 1000L - millis).coerceIn(1L, 60_000L))
        }
    }
    if (qingMeiOpen && active) {
        key(session.config.activeProfileId, session.config.serverUrl, accountId) {
            QingMeiPluginScreen(accountId, accountLabel, apiClient, now, offset,
                onOffset = { offset = it }, onBack = { qingMeiOpen = false })
        }
        return
    }

    if (travelPluginOpen) {
        TravelAutomationPluginScreen(
            accountId = accountId,
            accountLabel = accountLabel,
            accountRunning = accountRunning,
            apiClient = apiClient,
            onBack = { travelPluginOpen = false },
            onMessage = onMessage,
        )
        return
    }

    if (redeemPageOpen) {
        GiftCodeRedeemScreen(
            accountId = accountId,
            accountLabel = accountLabel,
            accountRunning = accountRunning,
            apiClient = apiClient,
            onBack = { redeemPageOpen = false },
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            AppleGroupedCard(contentPadding = PaddingValues(16.dp)) {
                Text("插件中心", style = MaterialTheme.typography.headlineSmall, color = apple.primaryText)
                Spacer(Modifier.height(4.dp))
                Text(
                    "按用途浏览农场工具分类，并查看当前账号运行状态。",
                    style = MaterialTheme.typography.bodySmall,
                    color = apple.secondaryText,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (accountRunning) apple.green.copy(alpha = 0.14f) else apple.card,
                    ) {
                        Text(
                            if (accountRunning) "运行中" else "未运行",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (accountRunning) apple.green else apple.secondaryText,
                        )
                    }
                    Text(accountLabel, style = MaterialTheme.typography.bodySmall, color = apple.secondaryText)
                }
            }
        }
        item {
            AppleScrollablePills(
                options = categories,
                selectedIndex = categoryIndex,
                onSelect = { selectedCategory = it },
            )
        }
        items(plugins, key = { it.name }) { plugin ->
            val enabled = plugin.id != "qingmei" || active
            AppleGroupedCard(
                modifier = Modifier.alpha(if (enabled) 1f else 0.55f).clickable(enabled = enabled) {
                    when (plugin.id) {
                        "qingmei" -> qingMeiOpen = true
                        "gift-code" -> redeemPageOpen = true
                        "chuanshu-travel" -> travelPluginOpen = true
                    }
                },
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        modifier = Modifier.size(42.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                    ) {
                        Icon(
                            imageVector = plugin.icon,
                            contentDescription = null,
                            modifier = Modifier.padding(9.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Text(plugin.category, style = MaterialTheme.typography.labelMedium, color = apple.secondaryText)
                        Text(plugin.name, style = MaterialTheme.typography.titleMedium, color = apple.primaryText)
                        Text(plugin.description, style = MaterialTheme.typography.bodySmall, color = apple.secondaryText)
                        Text(
                            plugin.capabilities.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    if (enabled) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "打开${plugin.name}", tint = apple.secondaryText)
                    } else {
                        Text(if (now < QingMeiSwitch.START_SEC) "未开始" else "已结束", color = apple.secondaryText)
                    }
                }
            }
        }
        if (plugins.isEmpty()) {
            item {
                Text("该分类暂无插件", modifier = Modifier.fillMaxWidth().padding(24.dp), color = apple.secondaryText)
            }
        }
    }
}

@Composable
private fun QingMeiPluginScreen(
    accountId: String,
    accountLabel: String,
    apiClient: FarmApiClient,
    now: Long,
    offset: Long,
    onOffset: (Long) -> Unit,
    onBack: () -> Unit,
) {
    val apple = LocalAppleColors.current
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf<QingMeiSettings?>(null) }
    var busy by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf("") }

    var fruitInput by remember { mutableStateOf("") }
    fun request(change: Pair<QingMeiSwitch, Boolean>? = null, minFruit: Int? = null) {
        if (minFruit != null && (settings == null || !QingMeiSwitch.BREW.active(System.currentTimeMillis() / 1000L + offset))) return
        if (busy || accountId.isBlank()) return
        if (change != null && (settings == null || !change.first.active(System.currentTimeMillis() / 1000L + offset))) return
        busy = true
        feedback = if (change == null && minFruit == null) "正在读取配置…" else "正在保存…"
        scope.launch {
            try {
                val result = apiClient.qingMeiSettings(accountId, change, minFruit)
                if (change == null) fruitInput = result.minFruit.toString()
                settings = result
                if (result.serverTime > 0) onOffset(result.serverTime - System.currentTimeMillis() / 1000L)
                feedback = when {
                    minFruit != null && result.minFruit != minFruit -> "门槛未生效，已显示服务端配置。"
                    change == null && minFruit == null -> "开关立即保存，数量修改后请保存门槛。"
                    change != null && result.values[change.first] != change.second -> "修改未生效，已显示服务端配置。"
                    result.stopped -> "已保存，账号启动后生效。"
                    else -> "已保存。"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                settings = null
                feedback = if (e is ApiException && e.httpCode == 202) "配置已保存，运行中的账号尚未确认，请刷新核对。"
                else "${e.message ?: "请求失败"} 请刷新核对。"
            } finally {
                busy = false
            }
        }
    }

    LaunchedEffect(accountId) { request() }
    BackHandler { if (!busy) onBack() }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, enabled = !busy) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "返回插件中心")
                }
                Column(Modifier.weight(1f)) {
                    Text("琼酿换万金", style = MaterialTheme.typography.titleLarge, color = apple.primaryText)
                    Text(accountLabel, style = MaterialTheme.typography.bodySmall, color = apple.secondaryText)
                }
                Button(onClick = { request() }, enabled = !busy && accountId.isNotBlank()) { Text("刷新") }
            }
            Text(if (accountId.isBlank()) "请先选择账号。" else feedback, color = apple.secondaryText)
        }
        val current = settings ?: return@LazyColumn
        item {
            AppleGroupedCard(contentPadding = PaddingValues(vertical = 8.dp)) {
                @Composable
                fun option(switch: QingMeiSwitch, title: String, subtitle: String) {
                    AppleSwitchRow(
                        icon = if (switch == QingMeiSwitch.BREW) Icons.Rounded.LocalBar else Icons.Rounded.CardGiftcard,
                        iconTint = apple.green, title = title, subtitle = subtitle,
                        checked = current.values.getValue(switch), enabled = !busy,
                        onCheckedChange = { request(switch to it) },
                    )
                }
                if (QingMeiSwitch.CLAIM.active(now)) {
                    option(QingMeiSwitch.CLAIM, "每日自动领取黑布林种子", "签到至北京时间 2026-12-24 23:59:59")
                    option(QingMeiSwitch.BUY, "每日自动购买种子礼包", "签到期内每日最多 1 份，消耗 60 点券，不使用钻石。")
                }
                option(QingMeiSwitch.BREW, "自动酿造并分享结算", "未锁定黑布林达到 ${current.minFruit} 个时全部投入。已有批次继续酿造，满 3 轮后分享，按 1.5 倍结算。")
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                val amount = fruitInput.toIntOrNull()?.takeIf { it > 0 }
                OutlinedTextField(
                    value = fruitInput, onValueChange = { if (it.all(Char::isDigit)) fruitInput = it },
                    label = { Text("自动开酿数量（个，默认 300）") },
                    modifier = Modifier.fillMaxWidth(), enabled = !busy, singleLine = true,
                    isError = amount == null, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Button(onClick = { amount?.let { request(minFruit = it) } },
                    enabled = !busy && amount != null && amount != current.minFruit) { Text("保存门槛") }
            }
        }
    }
}

@Composable
private fun GiftCodeRedeemScreen(
    accountId: String,
    accountLabel: String,
    accountRunning: Boolean,
    apiClient: FarmApiClient,
    onBack: () -> Unit,
) {
    val apple = LocalAppleColors.current
    val scope = rememberCoroutineScope()
    var code by remember(accountId) { mutableStateOf("") }
    var busy by remember(accountId) { mutableStateOf(false) }
    var validationMessage by remember(accountId) { mutableStateOf("") }
    var retryUnconfirmedCode by remember(accountId) { mutableStateOf<String?>(null) }
    val history = remember(accountId) { mutableStateListOf<GiftCodeHistoryItem>() }

    BackHandler(enabled = true) {
        if (!busy) onBack()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack, enabled = !busy) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "返回插件中心")
                }
                Column {
                    Text("口令兑换", style = MaterialTheme.typography.titleLarge, color = apple.primaryText)
                    Text(accountLabel, style = MaterialTheme.typography.bodySmall, color = apple.secondaryText)
                }
            }
        }
        item {
            AppleGroupedCard(contentPadding = PaddingValues(16.dp)) {
                Text("快速口令", style = MaterialTheme.typography.titleSmall, color = apple.primaryText)
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GIFT_CODE_PRESETS) { preset ->
                        Surface(
                            modifier = Modifier.clickable(enabled = !busy) {
                                code = preset
                                validationMessage = ""
                                retryUnconfirmedCode = null
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                        ) {
                            Text(
                                preset,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = code,
                    onValueChange = {
                        code = it
                        validationMessage = ""
                        retryUnconfirmedCode = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    label = { Text("兑换口令") },
                    placeholder = { Text("输入或选择上方口令") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                )
                if (validationMessage.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(validationMessage, style = MaterialTheme.typography.bodySmall, color = apple.red)
                }
                Spacer(Modifier.height(12.dp))
                val buttonLabel = when {
                    accountId.isBlank() -> "请先选择账号"
                    !accountRunning -> "请先启动当前账号"
                    else -> "提交兑换"
                }
                Button(
                    onClick = {
                        val submittedCode = code.trim()
                        when {
                            accountId.isBlank() -> validationMessage = "请先选择账号，再提交兑换口令。"
                            !accountRunning -> validationMessage = "当前账号未运行，请先启动账号后再兑换。"
                            submittedCode.isEmpty() -> validationMessage = "请输入兑换口令，或选择一个快速口令。"
                            submittedCode.toByteArray(Charsets.UTF_8).size > 256 -> validationMessage = "口令长度超过限制，请检查后重试。"
                            history.any { it.code == submittedCode && it.confirmed == true } -> validationMessage = "该口令已确认收到奖励邮件，请勿重复提交。"
                            history.any { it.code == submittedCode && it.confirmed == null } && retryUnconfirmedCode != submittedCode -> {
                                retryUnconfirmedCode = submittedCode
                                validationMessage = "该口令结果待确认。请先核对游戏邮箱，确认后再次点击以重新提交。"
                            }
                            else -> {
                                busy = true
                                validationMessage = ""
                                retryUnconfirmedCode = null
                                scope.launch {
                                    val result = try {
                                        apiClient.redeemGiftCode(accountId, submittedCode)
                                    } catch (error: CancellationException) {
                                        throw error
                                    } catch (error: ApiException) {
                                        val uncertain = error.httpCode == 0
                                        GiftCodeRedeemResult(
                                            status = if (uncertain) "unconfirmed" else "failed",
                                            code = submittedCode,
                                            message = if (uncertain) {
                                                "请求中断，服务端可能已提交。请先核对游戏邮箱，再决定是否重试。"
                                            } else error.message,
                                        )
                                    } catch (_: Exception) {
                                        GiftCodeRedeemResult(
                                            status = "unconfirmed",
                                            code = submittedCode,
                                            message = "请求中断，服务端可能已提交。请先核对游戏邮箱，再决定是否重试。",
                                        )
                                    }
                                    history.add(
                                        0,
                                        GiftCodeHistoryItem(
                                            code = submittedCode,
                                            message = result.message.ifBlank { "兑换结果待确认，请核对游戏邮箱。" },
                                            confirmed = when (result.status) {
                                                "confirmed" -> true
                                                "unconfirmed" -> null
                                                else -> false
                                            },
                                            mailTitle = result.mailTitle,
                                        ),
                                    )
                                    if (history.size > 20) history.removeAt(history.lastIndex)
                                    busy = false
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                ) {
                    if (busy) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(8.dp))
                        Text("正在提交并确认奖励邮件…")
                    } else {
                        Text(buttonLabel)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "确认状态根据新收到的礼包码奖励邮件判断，附件领取状态请以游戏邮箱为准。若请求中断，请先核对邮箱再重试。",
                    style = MaterialTheme.typography.bodySmall,
                    color = apple.secondaryText,
                )
            }
        }
        if (history.isNotEmpty()) {
            item {
                Text("兑换记录", style = MaterialTheme.typography.titleMedium, color = apple.primaryText)
            }
            items(history) { record ->
                AppleGroupedCard(contentPadding = PaddingValues(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(record.code, style = MaterialTheme.typography.titleSmall, color = apple.primaryText)
                        val status = when (record.confirmed) {
                            true -> "已确认"
                            false -> "失败"
                            null -> "待确认"
                        }
                        Text(
                            status,
                            style = MaterialTheme.typography.labelMedium,
                            color = when (record.confirmed) {
                                true -> apple.green
                                false -> apple.red
                                null -> apple.orange
                            },
                        )
                    }
                    Spacer(Modifier.height(5.dp))
                    Text(record.message, style = MaterialTheme.typography.bodySmall, color = apple.secondaryText)
                    if (record.mailTitle.isNotBlank()) {
                        Text("邮件：${record.mailTitle}", style = MaterialTheme.typography.labelSmall, color = apple.secondaryText)
                    }
                }
            }
        }
    }
}
