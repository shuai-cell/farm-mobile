package com.qqfarm.mobile.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.qqfarm.mobile.ui.components.AppleGroupedCard
import com.qqfarm.mobile.ui.components.AppleScrollablePills
import com.qqfarm.mobile.ui.state.SessionUiState
import com.qqfarm.mobile.ui.theme.LocalAppleColors

private data class MobilePlugin(
    val category: String,
    val name: String,
    val description: String,
    val capabilities: List<String>,
    val icon: ImageVector,
)

private val MOBILE_PLUGINS = listOf(
    MobilePlugin(
        category = "福利工具",
        name = "口令兑换",
        description = "提交游戏兑换口令，并查看奖励邮件确认状态。",
        capabilities = listOf("快速口令", "奖励邮件确认"),
        icon = Icons.Rounded.CardGiftcard,
    ),
    MobilePlugin(
        category = "以薯换福",
        name = "QQ 小程序分享链接探测",
        description = "扫描 Helper 会话中的好友铺子请求，查看行情与出售额度。",
        capabilities = listOf("分享目标识别", "铺子行情"),
        icon = Icons.Rounded.Storefront,
    ),
)

@Composable
fun PluginCenterScreen(session: SessionUiState) {
    val apple = LocalAppleColors.current
    var selectedCategory by rememberSaveable { mutableIntStateOf(0) }
    val categories = listOf("全部插件", "福利工具", "以薯换福")
    val plugins = remember(selectedCategory) {
        if (selectedCategory == 0) MOBILE_PLUGINS
        else MOBILE_PLUGINS.filter { it.category == categories[selectedCategory] }
    }
    val accountLabel = session.currentAccount?.name?.takeIf { it.isNotBlank() } ?: "未选择账号"
    val accountRunning = session.status?.connected == true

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
                selectedIndex = selectedCategory,
                onSelect = { selectedCategory = it },
            )
        }
        items(plugins, key = { it.name }) { plugin ->
            AppleGroupedCard(contentPadding = PaddingValues(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.Top,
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
                        Spacer(Modifier.height(2.dp))
                        Text(
                            plugin.capabilities.joinToString(" · "),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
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
