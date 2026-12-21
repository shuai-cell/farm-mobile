package com.qqfarm.mobile.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.qqfarm.mobile.data.model.AccountSettingsModel
import com.qqfarm.mobile.data.network.FarmApiClient
import com.qqfarm.mobile.ui.components.AppleGroupedCard
import com.qqfarm.mobile.ui.components.AppleHairlineDivider
import com.qqfarm.mobile.ui.components.AppleSwitchRow
import com.qqfarm.mobile.ui.theme.LocalAppleColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

private val TRAVEL_PLUGIN_DEFAULTS = mapOf(
    "travel_auto_enabled" to false,
    "travel_auto_claim_letter" to true,
    "travel_auto_claim_settle" to true,
    "travel_auto_claim_pass" to true,
    "travel_auto_claim_card_rewards" to false,
    "travel_auto_start_trip" to true,
    "travel_auto_buy_food" to true,
    "travel_auto_buy_allow_gold" to true,
    "travel_auto_buy_allow_coupon" to false,
    "travel_auto_buy_allow_diamond" to false,
    "travel_auto_guard_swap" to true,
    "travel_auto_take_toy" to true,
    "travel_auto_prefer_owned_diamond_food" to true,
    "travel_auto_invite" to false,
    "travel_auto_wait_friend" to false,
)
private val TRAVEL_UID_PATTERN = Regex("^[1-9]\\d{4,19}$")

private fun automationObject(rawAutomationJson: String): JSONObject = runCatching { JSONObject(rawAutomationJson) }.getOrDefault(JSONObject())

private fun parseUidList(rawAutomationJson: String, key: String): List<String> = runCatching {
    val array = JSONObject(rawAutomationJson).optJSONArray(key) ?: JSONArray()
    (0 until array.length()).map { array.optString(it).trim() }
        .filter { TRAVEL_UID_PATTERN.matches(it) }
        .distinct()
}.getOrDefault(emptyList())

private fun withTravelPluginDefaults(model: AccountSettingsModel): AccountSettingsModel = model.copy(
    automationBooleans = model.automationBooleans + TRAVEL_PLUGIN_DEFAULTS.mapValues { (key, fallback) ->
        when (key) {
            "travel_auto_buy_allow_coupon", "travel_auto_buy_allow_diamond" -> false
            else -> model.automationBooleans[key] ?: fallback
        }
    },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TravelAutomationPluginScreen(
    accountId: String,
    accountLabel: String,
    accountRunning: Boolean,
    apiClient: FarmApiClient,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val apple = LocalAppleColors.current
    val scope = rememberCoroutineScope()
    var saved by remember(accountId) { mutableStateOf<AccountSettingsModel?>(null) }
    var draft by remember(accountId) { mutableStateOf<AccountSettingsModel?>(null) }
    var accountUids by remember(accountId) { mutableStateOf("") }
    var friendUids by remember(accountId) { mutableStateOf("") }
    var strategy by remember(accountId) { mutableStateOf("smart") }
    var joinMode by remember(accountId) { mutableStateOf("off") }
    var joinMaxMinutes by remember(accountId) { mutableStateOf("30") }
    var unlockCardId by remember(accountId) { mutableStateOf("") }
    var serverOffset by remember(accountId) { mutableStateOf(0L) }
    var timeSec by remember(accountId) { mutableStateOf(System.currentTimeMillis() / 1000L) }
    val activityWindowActive = (timeSec + serverOffset) in 1796954400L..1799510399L
    LaunchedEffect(accountId) {
        while (true) {
            timeSec = System.currentTimeMillis() / 1000L
            delay(5000L)
        }
    }
    var loading by remember(accountId) { mutableStateOf(false) }
    var saving by remember(accountId) { mutableStateOf(false) }
    var error by remember(accountId) { mutableStateOf("") }
    var choices by remember(accountId) { mutableStateOf<JSONObject?>(null) }
    var choiceError by remember(accountId) { mutableStateOf("") }
    var picking by remember(accountId) { mutableStateOf("") }
    val dirty = draft != null && saved != null && run {
        val original = automationObject(saved!!.rawAutomationJson)
        draft != saved ||
            accountUids != parseUidList(saved!!.rawAutomationJson, "travel_auto_invite_account_uids").joinToString(", ") ||
            friendUids != parseUidList(saved!!.rawAutomationJson, "travel_auto_invite_friend_uids").joinToString(", ") ||
            strategy != original.optString("travel_auto_strategy", "smart") ||
            joinMode != original.optString("travel_auto_join_mode", "off") ||
            joinMaxMinutes != original.optInt("travel_auto_join_max_minutes", 30).toString() ||
            unlockCardId != original.optString("travel_auto_unlock_card_id", "") ||
            draft!!.automationBooleans["travel_auto_take_toy"] != (original.opt("travel_auto_take_toy") as? Boolean ?: true) ||
            draft!!.automationBooleans["travel_auto_prefer_owned_diamond_food"] != (original.opt("travel_auto_prefer_owned_diamond_food") as? Boolean ?: true)
    }

    BackHandler(enabled = true) { if (!saving) onBack() }

    var retry by remember(accountId) { mutableStateOf(0) }
    LaunchedEffect(accountId, retry) {
        saved = null
        draft = null
        error = ""
        accountUids = ""
        friendUids = ""
        strategy = "smart"
        joinMode = "off"
        joinMaxMinutes = "30"
        unlockCardId = ""
        if (accountId.isBlank()) return@LaunchedEffect
        loading = true
        try {
            val (model, serverTime) = apiClient.fetchTravelPluginConfig(accountId)
            if (serverTime > 0) serverOffset = serverTime - System.currentTimeMillis() / 1000L
            val settings = withTravelPluginDefaults(model)
            val automation = automationObject(settings.rawAutomationJson)
            saved = settings
            draft = settings
            accountUids = parseUidList(settings.rawAutomationJson, "travel_auto_invite_account_uids").joinToString(", ")
            friendUids = parseUidList(settings.rawAutomationJson, "travel_auto_invite_friend_uids").joinToString(", ")
            strategy = automation.optString("travel_auto_strategy", "smart").takeIf { it in setOf("smart", "speed", "idle") } ?: "smart"
            joinMode = automation.optString("travel_auto_join_mode", "off").takeIf { it in setOf("off", "faster", "selected") } ?: "off"
            joinMaxMinutes = automation.optInt("travel_auto_join_max_minutes", 30).coerceIn(1, 60).toString()
            unlockCardId = automation.optString("travel_auto_unlock_card_id", "").trim()
        } catch (e: Exception) {
            error = e.message ?: "读取川蜀纪行设置失败"
        } finally {
            loading = false
        }
    }

    LaunchedEffect(accountId, accountRunning, activityWindowActive, retry) {
        choices = null
        choiceError = ""
        if (!accountRunning || accountId.isBlank() || !activityWindowActive) return@LaunchedEffect
        try {
            choices = apiClient.fetchTravel(accountId)
        } catch (e: Exception) {
            choiceError = e.message ?: "暂时无法读取旅行好友与卡册"
        }
    }

    fun toggle(key: String, value: Boolean) {
        val current = draft ?: return
        if (key == "travel_auto_buy_allow_coupon" || key == "travel_auto_buy_allow_diamond") return
        draft = current.copy(automationBooleans = current.automationBooleans + (key to value))
    }

    fun parseEditedUids(value: String): List<String> = value.split(',', '\n', ' ', '，', '、')
        .map(String::trim)
        .filter(String::isNotBlank)
        .distinct()

    fun choicesFor(key: String): List<JSONObject> {
        val data = choices ?: return emptyList()
        val rows = if (key == "card") {
            if (!data.optBoolean("cardBookAvailable") || !data.optBoolean("bagAvailable")) return emptyList()
            data.optJSONObject("collection")?.optJSONArray("cards")
        } else {
            data.optJSONObject("invites")?.optJSONArray("sent")
        } ?: return emptyList()
        return (0 until rows.length()).mapNotNull { rows.optJSONObject(it) }.filter { row ->
            if (key == "card") !row.optBoolean("owned", true) && row.optBoolean("canExchange") && row.optInt("cost") > 0
            else TRAVEL_UID_PATTERN.matches(row.optString("uid"))
        }
    }

    @Composable
    fun Picker(key: String, label: String) {
        val rows = choicesFor(key)
        if (rows.isEmpty()) return
        Box(Modifier.padding(horizontal = 16.dp)) {
            TextButton(onClick = { picking = key }, enabled = !saving) { Text(label) }
            DropdownMenu(expanded = picking == key, onDismissRequest = { picking = "" }) {
                rows.forEach { row ->
                    val id = if (key == "card") row.optString("id") else row.optString("uid")
                    val text = if (key == "card") row.optString("name") + " · " + row.optInt("cost") + " 碎片"
                        else row.optString("nickname", "同游好友") + " · " + id
                    DropdownMenuItem(text = { Text(text) }, onClick = {
                        when (key) {
                            "card" -> unlockCardId = id
                            "priority" -> {
                                accountUids = (parseEditedUids(accountUids) + id).distinct().joinToString(", ")
                                friendUids = (parseEditedUids(friendUids) - id).joinToString(", ")
                            }
                            else -> {
                                friendUids = (parseEditedUids(friendUids) + id).distinct().joinToString(", ")
                                accountUids = (parseEditedUids(accountUids) - id).joinToString(", ")
                            }
                        }
                        picking = ""
                    })
                }
            }
        }
    }

    fun save() {
        val current = draft ?: return
        if (saved == null || saving || !activityWindowActive || accountId.isBlank()) return
        val accountTargets = parseEditedUids(accountUids)
        val friendTargets = parseEditedUids(friendUids).filterNot { it in accountTargets }
        val invalid = (accountTargets + friendTargets).firstOrNull { !TRAVEL_UID_PATTERN.matches(it) || it.toLongOrNull() == null }
        if (invalid != null) {
            error = "UID「$invalid」格式无效，请输入有效的正整数旅行 UID。"
            return
        }
        if (accountTargets.size > 100 || friendTargets.size > 100) {
            error = "优先账号和其他好友每组最多保存 100 个旅行 UID。"
            return
        }
        val joinMinutes = joinMaxMinutes.toIntOrNull()
        if (joinMode != "off" && (joinMinutes == null || joinMinutes !in 1..60)) {
            error = "接邀最大已出发时长请填写 1–60 分钟。"
            return
        }
        if (unlockCardId.isNotBlank() && !unlockCardId.matches(Regex("^[1-9]\\d{0,9}$"))) {
            error = "明信片 ID 只能填写十进制数字，留空即可关闭此项。"
            return
        }
        saving = true
        error = ""
        scope.launch {
            try {
                val values = JSONObject()
                for ((key, fallback) in TRAVEL_PLUGIN_DEFAULTS) {
                    values.put(key, if (key == "travel_auto_buy_allow_coupon" || key == "travel_auto_buy_allow_diamond") false
                        else current.automationBooleans[key] ?: fallback)
                }
                values.put("travel_auto_invite_account_uids", JSONArray(accountTargets))
                    .put("travel_auto_invite_friend_uids", JSONArray(friendTargets))
                    .put("travel_auto_strategy", strategy)
                    .put("travel_auto_take_toy", current.automationBooleans["travel_auto_take_toy"] ?: true)
                    .put("travel_auto_prefer_owned_diamond_food", current.automationBooleans["travel_auto_prefer_owned_diamond_food"] ?: true)
                    .put("travel_auto_join_mode", joinMode)
                    .put("travel_auto_join_max_minutes", joinMaxMinutes.toIntOrNull()?.coerceIn(1, 60) ?: 30)
                    .put("travel_auto_unlock_card_id", unlockCardId.trim())
                val (ok, message) = apiClient.saveTravelAutomationSettings(accountId, values)
                if (ok) {
                    val nextAutomation = automationObject(current.rawAutomationJson)
                    for (key in values.keys()) nextAutomation.put(key, values.get(key))
                    nextAutomation.put("travel_auto_buy_allow_coupon", false).put("travel_auto_buy_allow_diamond", false)
                    val next = withTravelPluginDefaults(current.copy(rawAutomationJson = nextAutomation.toString()))
                    joinMaxMinutes = values.getInt("travel_auto_join_max_minutes").toString()
                    saved = next
                    draft = next
                    accountUids = accountTargets.joinToString(", ")
                    friendUids = friendTargets.joinToString(", ")
                    onMessage(message.ifBlank { "川蜀纪行插件设置已保存" })
                } else {
                    error = message.ifBlank { "设置已写入，但运行中 Worker 尚未确认应用；待同步确认前不会提示生效" }
                }
            } catch (e: Exception) {
                error = e.message ?: "保存川蜀纪行设置失败"
            } finally {
                saving = false
            }
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text("川蜀纪行 · 宠物出行", color = apple.primaryText)
                    Text(
                        "$accountLabel · ${if (activityWindowActive) "活动进行中" else "活动窗口外"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = apple.secondaryText,
                    )
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack, enabled = !saving) {
                    Icon(Icons.Rounded.ChevronLeft, contentDescription = "返回插件中心")
                }
            },
            actions = {
                TextButton(onClick = ::save, enabled = dirty && activityWindowActive && !loading && !saving && draft != null) {
                    Text(if (saving) "保存中…" else "保存")
                }
            },
        )
        if (accountId.isBlank()) {
            Text("请先选择账号，再配置川蜀纪行插件。", modifier = Modifier.padding(20.dp), color = apple.secondaryText)
            return@Column
        }
        if (loading && draft == null) {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                CircularProgressIndicator()
                Spacer(Modifier.height(12.dp))
                Text("正在读取账号旅行策略…", color = apple.secondaryText)
            }
            return@Column
        }
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (error.isNotBlank()) item {
                AppleGroupedCard(contentPadding = PaddingValues(14.dp)) {
                    Text(error, color = apple.red, style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    TextButton(
                        onClick = { retry++ },
                        enabled = !loading && !saving,
                    ) { Text("重新读取") }
                }
            }
            if (!activityWindowActive) {
                item { Text("活动时间：2026/12/11 10:00:00 – 2027/01/09 23:59:59（北京时间）", color = apple.secondaryText) }
                return@LazyColumn
            }
            if (draft == null) return@LazyColumn
            item {
                AppleGroupedCard(contentPadding = PaddingValues(16.dp)) {
                    Text("出游策略", style = MaterialTheme.typography.titleMedium, color = apple.primaryText)
                    Spacer(Modifier.height(5.dp))
                    Text(
                        "每 10 分钟检查一次。按犬品质优先出行；需要换岗时先确认替补守护成功，再派原守护犬出游。",
                        style = MaterialTheme.typography.bodySmall,
                        color = apple.secondaryText,
                    )
                    Spacer(Modifier.height(12.dp))
                    TravelPluginToggle(
                        title = "启用川蜀纪行插件",
                        subtitle = "活动窗口内运行后台出游策略",
                        checked = draft?.automationBooleans?.get("travel_auto_enabled") == true,
                        enabled = draft != null && !saving,
                        onChange = { toggle("travel_auto_enabled", it) },
                        icon = Icons.Rounded.Explore,
                    )
                }
            }
            item {
                AppleGroupedCard {
                    Text("出游与领取", modifier = Modifier.padding(start = 16.dp, top = 15.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = apple.primaryText)
                    val rows = listOf(
                        Triple("travel_auto_start_trip", "自动出游", "有空闲旅行犬与已持有食物时出发"),
                        Triple("travel_auto_guard_swap", "守护互换", "先确认替补看护，再让原看护犬出游"),
                        Triple("travel_auto_claim_letter", "自动领回信", "领取旅行犬寄回的信件"),
                        Triple("travel_auto_claim_settle", "自动领游历结算", "归家后领取结算与游历经验"),
                        Triple("travel_auto_claim_pass", "自动领成长基金", "领取已达成的免费档位"),
                        Triple("travel_auto_claim_card_rewards", "自动领卡册搜集奖励", "合并领取已达成的档位，不消耗碎片"),
                    )
                    rows.forEachIndexed { index, (key, title, subtitle) ->
                        if (index > 0) AppleHairlineDivider()
                        TravelPluginToggle(
                            title = title,
                            subtitle = subtitle,
                            checked = draft?.automationBooleans?.get(key) == true,
                            enabled = !saving && (key != "travel_auto_guard_swap" || (strategy != "idle" && draft?.automationBooleans?.get("travel_auto_start_trip") == true)),
                            onChange = { toggle(key, it) },
                            icon = Icons.Rounded.Pets,
                        )
                    }
                }
            }
            item {
                AppleGroupedCard {
                    Text("食物补充", modifier = Modifier.padding(start = 16.dp, top = 15.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = apple.primaryText)
                    TravelPluginToggle(
                        title = "食物不足时自动购买",
                        subtitle = "须同时开启金币许可；只从服务端已核价商品中选择",
                        checked = draft?.automationBooleans?.get("travel_auto_buy_food") == true,
                        enabled = draft != null && !saving,
                        onChange = { toggle("travel_auto_buy_food", it) },
                        icon = Icons.Rounded.Pets,
                    )
                    AppleHairlineDivider()
                    TravelPluginToggle(
                        title = "允许金币购买",
                        subtitle = "仅核价通过的金币商品可购买",
                        checked = draft?.automationBooleans?.get("travel_auto_buy_allow_gold") == true,
                        enabled = draft != null && !saving,
                        onChange = { toggle("travel_auto_buy_allow_gold", it) },
                        icon = Icons.Rounded.CardGiftcard,
                    )
                    AppleHairlineDivider()
                    TravelPluginToggle(
                        title = "点券购买",
                        subtitle = "当前服务端只放行金币购买，固定关闭",
                        checked = false,
                        enabled = false,
                        onChange = {},
                        icon = Icons.Rounded.CardGiftcard,
                    )
                    AppleHairlineDivider()
                    TravelPluginToggle(
                        title = "钻石购买",
                        subtitle = "固定关闭，不执行钻石消费或付费解锁",
                        checked = false,
                        enabled = false,
                        onChange = {},
                        icon = Icons.Rounded.CardGiftcard,
                    )
                }
            }
            item {
                AppleGroupedCard {
                    Text("旅行偏好", modifier = Modifier.padding(start = 16.dp, top = 15.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = apple.primaryText)
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("犬只选择策略", style = MaterialTheme.typography.labelLarge, color = apple.primaryText)
                        Text("始终先选最高品质的可出行犬，同品质再参考加成与轮换。好品质犬配同档或更低品质的现有食物、玩具；只派空闲策略不会收回守护犬。", style = MaterialTheme.typography.bodySmall, color = apple.secondaryText)
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("smart" to "品质优先轮换", "speed" to "品质内速度优先", "idle" to "只派空闲").forEach { (value, label) ->
                                OutlinedButton(onClick = { strategy = value }, enabled = !saving) {
                                    Text(if (strategy == value) "✓ $label" else label, maxLines = 1)
                                }
                            }
                        }
                    }
                    AppleHairlineDivider()
                    TravelPluginToggle(
                        title = "出发时携带玩具",
                        subtitle = "默认携带已持有玩具；缺货不会为了玩具购买付费物品",
                        checked = draft?.automationBooleans?.get("travel_auto_take_toy") ?: true,
                        enabled = draft != null && !saving,
                        onChange = { toggle("travel_auto_take_toy", it) },
                        icon = Icons.Rounded.Pets,
                    )
                    AppleHairlineDivider()
                    TravelPluginToggle(
                        title = "优先使用已持有的高档食物",
                        subtitle = "即使食物有钻石标价，也先使用已有库存；自动购买仍仅限金币白名单",
                        checked = draft?.automationBooleans?.get("travel_auto_prefer_owned_diamond_food") ?: true,
                        enabled = draft != null && !saving,
                        onChange = { toggle("travel_auto_prefer_owned_diamond_food", it) },
                        icon = Icons.Rounded.CardGiftcard,
                    )
                    AppleHairlineDivider()
                    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("同游加入策略", style = MaterialTheme.typography.labelLarge, color = apple.primaryText)
                        androidx.compose.foundation.layout.Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            listOf("off" to "关闭", "faster" to "所有有效邀请优先", "selected" to "仅名单好友").forEach { (value, label) ->
                                OutlinedButton(onClick = { joinMode = value }, enabled = !saving) {
                                    Text(if (joinMode == value) "✓ $label" else label, maxLines = 1)
                                }
                            }
                        }
                        if (joinMode != "off") {
                            OutlinedTextField(
                                value = joinMaxMinutes,
                                onValueChange = { input -> if (input.all(Char::isDigit) && input.length <= 2) joinMaxMinutes = input },
                                modifier = Modifier.fillMaxWidth(),
                                enabled = !saving,
                                label = { Text("接邀最大已出发时长（分钟）") },
                                supportingText = { Text("输入 1–60，好友已出发超过此时长时将不加入") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                            )
                        }
                    }
                    AppleHairlineDivider()
                    TravelPluginToggle(
                        title = "等待指定好友同游",
                        subtitle = "好友正在旅行且剩余少于 1 小时则等待；空闲好友会在自己出发后邀请。",
                        checked = draft?.automationBooleans?.get("travel_auto_wait_friend") == true,
                        enabled = draft != null && !saving,
                        onChange = { toggle("travel_auto_wait_friend", it) },
                        icon = Icons.Rounded.Pets,
                    )
                    AppleHairlineDivider()
                    Picker("card", "从未收录的明信片中选择")
                    OutlinedTextField(
                        value = unlockCardId,
                        onValueChange = { input -> if (input.all(Char::isDigit) && input.length <= 10) unlockCardId = input },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        enabled = !saving,
                        label = { Text("可选：指定兑换缺失明信片 ID") },
                        placeholder = { Text("留空关闭此项；仅写入 ID，不在 Android 端发起兑换") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Done),
                    )
                }
            }
            item {
                AppleGroupedCard {
                    Text("旅行邀请", modifier = Modifier.padding(start = 16.dp, top = 15.dp, bottom = 4.dp), style = MaterialTheme.typography.titleSmall, color = apple.primaryText)
                    TravelPluginToggle(
                        title = "旅行窗口内持续补发邀请",
                        subtitle = "后台每轮最多发送一位白名单好友；仅窗口开启且目标可邀请时执行",
                        checked = draft?.automationBooleans?.get("travel_auto_invite") == true,
                        enabled = draft != null && !saving,
                        onChange = { toggle("travel_auto_invite", it) },
                        icon = Icons.Rounded.Pets,
                    )
                    AppleHairlineDivider()
                    if (choiceError.isNotBlank()) Text(choiceError, modifier = Modifier.padding(16.dp), color = apple.secondaryText)
                    Picker("priority", "添加优先账号")
                    OutlinedTextField(
                        value = accountUids,
                        onValueChange = { accountUids = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        enabled = !saving,
                        label = { Text("同系统优先账号 · 旅行 UID") },
                        placeholder = { Text("以逗号分隔，例如 123456789") },
                        supportingText = { Text("只向手动填写的 UID 发邀请；留空则跳过账号 UID 邀请") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    )
                    Picker("friend", "添加同游好友")
                    OutlinedTextField(
                        value = friendUids,
                        onValueChange = { friendUids = it },
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                        enabled = !saving,
                        label = { Text("好友 UID 白名单") },
                        placeholder = { Text("以逗号分隔，例如 123456789") },
                        supportingText = { Text("好友目标需处于服务端可邀请状态；留空则不发好友邀请") },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    )
                }
            }
            item {
                Text(
                    "只在名单内协同，优先账号排在好友之前。出发后首小时内持续检查，已有同行者后停止补邀。",
                    modifier = Modifier.padding(horizontal = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = apple.secondaryText,
                )
            }
        }
    }
}

@Composable
private fun TravelPluginToggle(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean,
    onChange: (Boolean) -> Unit,
    icon: ImageVector,
) {
    AppleSwitchRow(
        icon = icon,
        iconTint = MaterialTheme.colorScheme.primary,
        title = title,
        subtitle = subtitle,
        checked = checked,
        enabled = enabled,
        onCheckedChange = onChange,
    )
}
