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
import androidx.compose.ui.unit.dp
import com.qqfarm.mobile.data.network.ApiException
import com.qqfarm.mobile.data.network.FarmApiClient
import com.qqfarm.mobile.data.network.GiftCodeRedeemResult
import com.qqfarm.mobile.ui.components.AppleGroupedCard
import com.qqfarm.mobile.ui.components.AppleScrollablePills
import com.qqfarm.mobile.ui.state.SessionUiState
import com.qqfarm.mobile.ui.theme.LocalAppleColors
import kotlinx.coroutines.CancellationException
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
            AppleGroupedCard(
                modifier = Modifier.clickable {
                    when (plugin.id) {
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
                    Icon(Icons.Rounded.ChevronRight, contentDescription = "打开${plugin.name}", tint = apple.secondaryText)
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
