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
import com.qqfarm.mobile.data.network.ApiException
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

    fun refresh() {
        scope.launch {
            loading = true
            error = ""
            try {
                activity = apiClient.fetchTravel(accountId)
                // Auxiliary endpoints must not hide the primary travel view when they fail.
                pass = try { apiClient.fetchTravelPass(accountId) } catch (_: Exception) { null }
                diaries = try { apiClient.fetchTravelDiaries(accountId) } catch (_: Exception) { null }
                map = try { apiClient.fetchTravelMap(accountId) } catch (_: Exception) { null }
            } catch (e: Exception) {
                error = e.message ?: "读取旅行信息失败"
            } finally { loading = false }
        }
    }
    LaunchedEffect(accountId) { refresh() }

    fun operate(action: String, body: JSONObject = JSONObject()) {
        scope.launch {
            loading = true
            error = ""
            try {
                apiClient.operateTravel(accountId, action, body)
                onMessage("操作已完成")
                refresh()
            } catch (e: Exception) {
                error = e.message ?: "操作失败"
            } finally { loading = false }
        }
    }

    Column(Modifier.fillMaxSize()) {
        AppleSubPageHeader(title = item.name.ifBlank { "川蜀纪行" }, subtitle = "个人旅行 · 成长基金", onBack = onBack,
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
