package com.qqfarm.mobile.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.qqfarm.mobile.data.model.ActivityDirectoryItem
import com.qqfarm.mobile.data.network.FarmApiClient
import com.qqfarm.mobile.ui.components.AppleGroupedCard
import com.qqfarm.mobile.ui.components.AppleSubPageHeader
import com.qqfarm.mobile.ui.state.SessionUiState
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TravelActivityScreen(
    item: ActivityDirectoryItem,
    session: SessionUiState,
    apiClient: FarmApiClient,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
) {
    val accountId = session.config.currentAccountId
    val scope = rememberCoroutineScope()
    var activity by remember(accountId) { mutableStateOf<JSONObject?>(null) }
    var pass by remember(accountId) { mutableStateOf<JSONObject?>(null) }
    var diaries by remember(accountId) { mutableStateOf<JSONObject?>(null) }
    var map by remember(accountId) { mutableStateOf<JSONObject?>(null) }
    var error by remember(accountId) { mutableStateOf("") }
    var loading by remember(accountId) { mutableStateOf(false) }
    var selectedFoodId by remember(accountId) { mutableStateOf("") }
    var selectedDogId by remember(accountId) { mutableStateOf("") }
    var foodMenu by remember { mutableStateOf(false) }
    var dogMenu by remember { mutableStateOf(false) }

    fun update(action: String? = null, body: JSONObject = JSONObject()) {
        if (loading) return
        loading = true
        error = ""
        scope.launch {
            try {
                if (action != null) {
                    try {
                        val result = apiClient.operateTravel(accountId, action, body)
                        val feedback = when (action) {
                            "card/rewards/claim" -> if (result.optBoolean("skipped")) "暂无可领取档位" else jsonRows(result.optJSONArray("rewards")).joinToString("、") {
                                "${it.optString("name", it.optString("id"))} ×${it.optString("count")}"
                            }.ifBlank { "已提交领奖，请核对档位" }
                            "card/request" -> "已发送索要，等待好友处理"
                            "card/claim" -> if (result.optBoolean("confirmed")) "已入册" else "领取已提交，请核对卡册"
                            else -> "操作已完成"
                        }
                        onMessage(feedback)
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.message ?: "操作失败"
                        onMessage(error)
                    }
                }
                // 同意索要即使报错也可能改变持卡量。只重读，不重发写请求。
                activity = apiClient.fetchTravel(accountId)
                if (action?.startsWith("card/") != true) {
                    suspend fun optional(load: suspend () -> JSONObject) = try { load() }
                        catch (e: kotlinx.coroutines.CancellationException) { throw e }
                        catch (_: Exception) { null }
                    pass = optional { apiClient.fetchTravelPass(accountId) }
                    diaries = optional { apiClient.fetchTravelDiaries(accountId) }
                    map = optional { apiClient.fetchTravelMap(accountId) }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                activity = null
                error = listOf(error, "刷新失败，请重新读取后核对状态：${e.message.orEmpty()}").filter { it.isNotBlank() }.joinToString("\n")
            } finally { loading = false }
        }
    }
    fun refresh() = update()
    fun operate(action: String, body: JSONObject = JSONObject()) = update(action, body)
    LaunchedEffect(accountId) { refresh() }

    Column(Modifier.fillMaxSize()) {
        AppleSubPageHeader(title = item.name.ifBlank { "川蜀纪行" }, subtitle = "个人旅行 · 明信片 · 成长基金", onBack = onBack,
            trailing = { OutlinedButton(onClick = ::refresh, enabled = !loading) { Text("刷新") } })
        LazyColumn(Modifier.weight(1f).fillMaxWidth(), contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                AppleGroupedCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("川蜀纪行", style = MaterialTheme.typography.titleLarge)
                        Text("活动状态：${activeLabel(activity)}", style = MaterialTheme.typography.bodyMedium)
                        Text("游历等级 ${activity?.optInt("level", 0) ?: 0} · 经验 ${activity?.optLong("exp", 0) ?: 0} / ${activity?.optLong("nextLevelExp", 0) ?: 0}")
                        Text("活动：${formatUnix(activity?.optLong("startTime", activity?.optLong("beginTime", 0) ?: 0) ?: 0)} — ${formatUnix(activity?.optLong("endTime", 0) ?: 0)}", style = MaterialTheme.typography.bodySmall)
                        Text("服务端时间：${formatUnix(activity?.optLong("serverTime", 0) ?: 0)}", style = MaterialTheme.typography.bodySmall)
                        Text("成长基金：${if (pass?.optBoolean("active", false) == true) "进行中" else "状态未知/未开放"} · ${formatUnix(pass?.optLong("startTime", 0) ?: 0)} — ${formatUnix(pass?.optLong("endTime", 0) ?: 0)}", style = MaterialTheme.typography.bodySmall)
                        val warnings = activity?.optJSONArray("warnings")
                        if (warnings != null) for (i in 0 until warnings.length()) Text("提示：${warnings.optString(i)}", color = MaterialTheme.colorScheme.error)
                        if (loading) CircularProgressIndicator()
                        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            item {
                AppleGroupedCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("个人旅行", style = MaterialTheme.typography.titleMedium)
                        val dogs = activity?.optJSONArray("dogs")
                        val foods = activity?.optJSONArray("foods")
                        val trip = activity?.optJSONObject("trip")
                        val traveling = jsonRows(dogs).any { it.optBoolean("busy") || it.optInt("state") == 2 }
                        Text("当前行程：${if (traveling) "旅行进行中" else if (activity?.optBoolean("settlePending") == true) "归家待结算" else "暂无进行中的行程"}")
                        Text("宠物犬 ${dogs?.length() ?: 0} 只 · 可用食物 ${foods?.length() ?: 0} 种")
                        val selectedDog = findById(dogs, selectedDogId)
                        val selectedFood = findById(foods, selectedFoodId)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            androidx.compose.foundation.layout.Box {
                                OutlinedButton(onClick = { dogMenu = true }, enabled = !loading) { Text(selectedDog?.optString("name")?.ifBlank { "选择旅行犬" } ?: "选择旅行犬") }
                                DropdownMenu(expanded = dogMenu, onDismissRequest = { dogMenu = false }) {
                                    for (dog in jsonRows(dogs)) {
                                        val id = dog.optString("id")
                                        DropdownMenuItem(text = { Text("${dog.optString("name", id)}${if (dog.optBoolean("guarding")) " · 守护中" else if (dog.optBoolean("busy")) " · 旅行中" else if (dog.optBoolean("resting")) " · 休息中" else ""}") }, onClick = { selectedDogId = id; dogMenu = false })
                                    }
                                }
                            }
                            androidx.compose.foundation.layout.Box {
                                OutlinedButton(onClick = { foodMenu = true }, enabled = !loading) { Text(selectedFood?.optString("name")?.ifBlank { "选择食物" } ?: "选择食物") }
                                DropdownMenu(expanded = foodMenu, onDismissRequest = { foodMenu = false }) {
                                    for (food in jsonRows(foods).filter { it.optBoolean("unlocked", false) && it.optInt("owned", 0) > 0 }) {
                                        val id = food.optString("id")
                                        DropdownMenuItem(text = { Text("${food.optString("name", id)} · 持有 ${food.optInt("owned")}") }, onClick = { selectedFoodId = id; foodMenu = false })
                                    }
                                }
                            }
                        }
                        val dogBlocked = selectedDog == null || selectedDog.optBoolean("busy") || selectedDog.optBoolean("resting") || selectedDog.optBoolean("guarding")
                        if (selectedDog?.optBoolean("guarding") == true) {
                            Text("所选旅行犬正在守护，请先收回守护犬再出发。", color = MaterialTheme.colorScheme.error)
                            OutlinedButton(onClick = { operate("dog/withdraw") }, enabled = !loading) { Text("收回守护犬") }
                        }
                        Button(
                            onClick = { operate("place", JSONObject().put("foodId", selectedFoodId).put("dogId", selectedDogId).put("foodCount", 1)) },
                            enabled = !loading && selectedFood != null && selectedDog != null && !dogBlocked && selectedFood.optBoolean("unlocked") && selectedFood.optInt("owned") > 0 && selectedDog.optBoolean("unlocked"),
                        ) { Text("使用现有食物出发") }
                        val cities = activity?.optJSONArray("cities")
                        Text("已发现城市：${citySummary(cities)}", style = MaterialTheme.typography.bodySmall)
                        val settlePending = activity?.optBoolean("settlePending") == true || trip?.optBoolean("settlePending") == true
                        if (settlePending) Button(onClick = { operate("settle/claim") }, enabled = !loading) { Text("领取旅行结算") }
                        val letters = activity?.optJSONArray("letters")
                        if (letters != null && letters.length() > 0) Button(onClick = { operate("letter/claim") }, enabled = !loading) { Text("领取旅行来信") }
                        Button(onClick = { operate("initial/claim") }, enabled = !loading) { Text("领取初始行囊") }
                    }
                }
            }
            item(key = "cards-$accountId") {
                activity?.let { TravelCardBook(it, accountId, apiClient, loading, ::operate) }
            }
            item {
                AppleGroupedCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("旅行邀请", style = MaterialTheme.typography.titleMedium)
                        val invites = activity?.optJSONObject("invites")
                        val inviteOpen = invites?.optBoolean("inviteOpen", false) == true
                        val alreadyCompanion = invites?.optBoolean("alreadyCompanion", false) == true
                        Text(
                            when {
                                alreadyCompanion -> "已建立同游，本轮邀请补发已停止。"
                                inviteOpen -> "邀请窗口开放中。启用插件自动邀请后，后台将按名单检查补邀。"
                                else -> "出发后 60 分钟内开放邀请；补发目标需在插件中心明确加入 UID 白名单。"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (inviteOpen && !alreadyCompanion) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val sent = invites?.optJSONArray("sent")
                        if (invites?.optBoolean("sentAvailable") == true) {
                            val eligible = jsonRows(sent).count { it.optInt("state") == 1 }
                            Text("可邀请好友：$eligible 位", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            item {
                AppleGroupedCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("成长基金", style = MaterialTheme.typography.titleMedium)
                        Text("进度 ${pass?.optLong("progress", 0) ?: 0} · 可领 ${pass?.optJSONArray("claimable")?.length() ?: 0} 档")
                        val tiers = pass?.optJSONArray("tiers")
                        if (tiers != null) {
                            for (i in 0 until minOf(tiers.length(), 6)) {
                                val tier = tiers.optJSONObject(i) ?: continue
                                Text("阶段 ${tier.optString("id")} · ${when (tier.optInt("state")) { 2 -> "可领取"; 3 -> "已领取"; else -> "进行中" }}")
                            }
                        }
                        Button(onClick = { operate("pass/claim") }, enabled = !loading && (pass?.optJSONArray("claimable")?.length() ?: 0) > 0) { Text("领取可领档位") }
                    }
                }
            }
            item {
                AppleGroupedCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("游历日记与地图", style = MaterialTheme.typography.titleMedium)
                        Text("日记 ${diaries?.optJSONArray("diaries")?.length() ?: 0} 条 · 地图城市 ${map?.optJSONArray("cities")?.length() ?: 0} 个")
                        Text("明信片与行囊明细以服务端当前数据为准。", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

private data class CardDecision(val title: String, val action: String, val body: JSONObject)

@Composable
private fun TravelCardBook(
    data: JSONObject,
    accountId: String,
    apiClient: FarmApiClient,
    loading: Boolean,
    operate: (String, JSONObject) -> Unit,
) {
    val book = data.optJSONObject("collection")
    val cards = jsonRows(book?.optJSONArray("cards"))
    val quota = data.optJSONObject("cardQuota")
    val canUse = data.optBoolean("active") && !loading && data.optBoolean("cardBookAvailable")
    val canGive = canUse && (quota?.optInt("giveLeft") ?: 0) > 0
    val canAsk = canUse && (quota?.optInt("askLeft") ?: 0) > 0 && data.optJSONObject("cardCapabilities")?.optBoolean("askCard") == true
    val chips = if (data.optBoolean("bagAvailable")) data.optJSONObject("cardChip")?.optInt("count") else null
    val friends = jsonRows(data.optJSONObject("invites")?.optJSONArray("sent")).associate { it.optString("uid") to it.optString("nickname") }
    fun friend(uid: String) = friends[uid].orEmpty().ifBlank { "好友" } + " ($uid)"
    var selectedId by remember(accountId) { mutableStateOf("") }
    val selected = cards.find { it.optString("id") == selectedId } ?: cards.firstOrNull { !it.optBoolean("owned") } ?: cards.firstOrNull()
    var decision by remember(data, selectedId) { mutableStateOf<CardDecision?>(null) }
    var menu by remember(data) { mutableStateOf(false) }
    var mode by remember(data, selectedId) { mutableStateOf("") }
    val cardId = selected?.optString("id").orEmpty()
    var choices by remember(data, mode, cardId) { mutableStateOf<List<JSONObject>?>(null) }
    var lookupError by remember(data, mode, cardId) { mutableStateOf("") }
    LaunchedEffect(data, mode, cardId) {
        if (mode.isEmpty()) return@LaunchedEffect
        try {
            val reply = apiClient.fetchTravelCardHolders(accountId, cardId)
            choices = jsonRows(reply.optJSONArray(if (mode == "gift") "recipients" else "holders"))
                .filter { it.optString("uid").isNotBlank() && (mode == "gift" || it.optInt("count") > 0) }
                .sortedBy { if (mode == "gift") it.optInt("count") else -it.optInt("count") }
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            lookupError = e.message ?: "读取好友持卡失败"
        }
    }

    AppleGroupedCard {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("明信片卡册", style = MaterialTheme.typography.titleMedium)
            if (book == null || cards.isEmpty() || !data.optBoolean("cardBookAvailable")) {
                Text("卡册暂不可用，请刷新后再试", color = MaterialTheme.colorScheme.error)
                return@Column
            }
            Text("已收录 ${book.optInt("owned")} / ${book.optInt("total")} 种 · 碎片 ${chips ?: "—"}")
            Text(if (quota == null) "今日次数暂不可用" else "今日可赠送 ${quota.optInt("giveLeft")} 次 · 可索要 ${quota.optInt("askLeft")} 次")
            val rewards = jsonRows(book.optJSONArray("rewards"))
            val claimable = rewards.count { it.optString("state") == "claimable" }
            rewards.forEach { reward ->
                val item = reward.optJSONObject("item")
                val state = when (reward.optString("state")) {
                    "claimed" -> "已领取"
                    "claimable" -> "可领取"
                    "locked" -> "未达成"
                    else -> "待刷新"
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("${reward.optInt("target")} 种 · ${item?.optString("name").orEmpty()} ×${item?.optString("count").orEmpty()}", Modifier.weight(1f))
                    Text(state, color = if (state == "可领取") MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (rewards.isEmpty()) Text("暂无搜集奖励信息")
            if (claimable > 0) Button({ operate("card/rewards/claim", JSONObject()) }, enabled = canUse) { Text("领取全部 $claimable 档奖励") }
            val unread = cards.filter { it.optBoolean("isNew") }.map { it.optString("id") }
            if (unread.isNotEmpty()) OutlinedButton({ operate("card/clear-new", JSONObject().put("cardIds", JSONArray(unread))) }, enabled = canUse) { Text("标记 ${unread.size} 张新卡为已读") }

            val inbox = data.optJSONObject("cardInbox")
            val gifts = jsonRows(inbox?.optJSONArray("gifts"))
            val requests = jsonRows(inbox?.optJSONArray("requests"))
            Text("收件箱 · 赠卡 ${gifts.size} · 索要 ${requests.size}", style = MaterialTheme.typography.titleSmall)
            if (inbox?.optBoolean("available") != true) Text("收件箱读取不完整，请刷新核对")
            else if (gifts.isEmpty() && requests.isEmpty()) Text("暂无待处理消息")
            fun entryLabel(entry: JSONObject, verb: String): String {
                val sender = entry.optString("senderName").ifBlank { friend(entry.optString("senderUid")) }
                val id = entry.optString("cardId")
                return "$sender $verb「${cards.find { it.optString("id") == id }?.optString("name") ?: id}」"
            }
            gifts.forEach { gift ->
                Text(entryLabel(gift, "赠送了"))
                val submitted = gift.optBoolean("claimSubmitted")
                OutlinedButton({ operate("card/claim", JSONObject().put("giftId", gift.optString("giftId"))) }, enabled = canUse && !submitted) {
                    Text(if (submitted) "已提交，等待确认" else "领取赠卡")
                }
            }
            requests.forEach { request ->
                val count = cards.find { it.optString("id") == request.optString("cardId") }?.optInt("count") ?: 0
                val label = entryLabel(request, "想要")
                val blocked = request.optBoolean("acceptBlocked")
                Text("$label · 现有 $count 张")
                if (blocked) Text("已尝试同意，请核对库存，不再重复提交", color = MaterialTheme.colorScheme.error)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (accept in listOf(false, true)) {
                        val verb = if (accept) "同意赠送" else "拒绝"
                        OutlinedButton({
                            decision = CardDecision("$label，确认$verb？", "card/respond", JSONObject().put("giftId", request.optString("giftId")).put("accept", accept))
                        }, enabled = canUse && (!accept || (canGive && count > 1 && !blocked))) { Text(verb) }
                    }
                }
            }
            Text("兑换与好友互赠", style = MaterialTheme.typography.titleSmall)
            Text("赠送时保留最后一张。索要后需等待好友处理。", style = MaterialTheme.typography.bodySmall)
            if (selected != null) {
                val name = selected.optString("name")
                val count = selected.optInt("count")
                val cost = selected.optInt("cost")
                androidx.compose.foundation.layout.Box {
                    OutlinedButton({ menu = true }, enabled = !loading) { Text("选择卡片 · $name ×$count ▾") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        cards.forEach { row ->
                            val note = if (row.optBoolean("owned")) "持有 ${row.optInt("count")} 张" else "未收录"
                            DropdownMenuItem(text = { Text("${row.optString("name")} · $note") }, onClick = {
                                selectedId = row.optString("id")
                                menu = false
                            })
                        }
                    }
                }
                if (!selected.optBoolean("owned") && selected.optBoolean("canExchange") && cost > 0) {
                    Button({ decision = CardDecision("消耗 $cost 枚碎片兑换「$name」？", "card/unlock", JSONObject().put("cardId", cardId)) }, enabled = canUse && (chips ?: 0) >= cost) {
                        Text(if (chips != null && chips < cost) "还差 ${cost - chips} 枚碎片" else "用 $cost 枚碎片兑换")
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton({ mode = "gift" }, enabled = canGive && count > 1) { Text("赠送好友") }
                    OutlinedButton({ mode = "request" }, enabled = canAsk && count == 0) { Text("向好友索要") }
                }
                if (mode.isNotBlank()) {
                    val verb = if (mode == "gift") "赠送" else "索要"
                    val rows = choices
                    when {
                        lookupError.isNotBlank() -> Text(lookupError, color = MaterialTheme.colorScheme.error)
                        rows == null -> Text("正在查询好友持卡…")
                        rows.isEmpty() -> Text("暂无可${verb}的好友")
                        else -> androidx.compose.foundation.layout.Box {
                            var expanded by remember(rows) { mutableStateOf(true) }
                            OutlinedButton({ expanded = true }) { Text("选择$verb 对象 · ${rows.size} 人") }
                            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                                rows.forEach { row ->
                                    val uid = row.optString("uid")
                                    DropdownMenuItem(text = { Text("${friend(uid)} · 持有 ${row.optInt("count")} 张") }, onClick = {
                                        expanded = false
                                        decision = CardDecision("确认向${friend(uid)}$verb「$name」？", "card/$mode", JSONObject().put("cardId", cardId).put("targetUid", uid))
                                    })
                                }
                            }
                        }
                    }
                    OutlinedButton({ mode = "" }) { Text("收起好友列表") }
                }
            }
        }
    }
    decision?.let { pending ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { decision = null },
            title = { Text(pending.title) },
            confirmButton = { Button({ decision = null; operate(pending.action, pending.body) }, enabled = canUse) { Text("确认") } },
            dismissButton = { OutlinedButton({ decision = null }) { Text("取消") } },
        )
    }
}

private fun jsonRows(array: JSONArray?): List<JSONObject> = if (array == null) emptyList() else
    (0 until array.length()).mapNotNull { array.optJSONObject(it) }

private fun findById(array: JSONArray?, id: String): JSONObject? = jsonRows(array).firstOrNull { it.optString("id") == id }

private fun formatUnix(seconds: Long): String = if (seconds <= 0L || seconds > 4_000_000_000L) "—" else
    SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date(seconds * 1000L))

private fun activeLabel(json: JSONObject?): String {
    if (json == null) return "加载中"
    val active = json.optBoolean("active", false)
    return if (active) "进行中" else "已结束或未开始"
}

private fun citySummary(cities: JSONArray?): String {
    if (cities == null || cities.length() == 0) return "—"
    return (0 until minOf(cities.length(), 4)).mapNotNull { cities.optJSONObject(it)?.optString("name")?.takeIf(String::isNotBlank) }.joinToString("、").ifBlank { "${cities.length()} 个" }
}
