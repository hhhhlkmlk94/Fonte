package app.fonte.ui.settings

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.fonte.BuildConfig
import app.fonte.Library
import app.fonte.app
import app.fonte.data.Settings
import app.fonte.ui.Bar
import app.fonte.ui.DONATE_URL
import app.fonte.ui.GroupItem
import app.fonte.ui.IMPORT_TYPES
import app.fonte.ui.ItemRow
import app.fonte.ui.SectionTitle
import app.fonte.ui.SwitchItem
import app.fonte.ui.importFile
import app.fonte.ui.nav.Navigator
import app.fonte.ui.openLink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

@Composable
fun SettingsScreen(nav: Navigator) {
    val context = LocalContext.current
    val app = context.app
    val data by app.store.state.collectAsStateWithLifecycle()
    val tokenSet by app.token.isSet.collectAsStateWithLifecycle()
    val tokenRefused by app.token.refused.collectAsStateWithLifecycle()
    val s = data.settings
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    var editingToken by rememberSaveable { mutableStateOf(false) }
    fun set(change: (Settings) -> Settings) = app.store.updateSettings(change)

    val notifications = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) scope.launch {
            val text = try {
                withContext(Dispatchers.IO) {
                    // A provider can return no stream; that is a failure, not an empty success.
                    val out = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("无法打开文件")
                    out.use { it.write(app.library.export().toByteArray()) }
                }
                "已导出 ${app.store.apps.size} 个应用"
            } catch (e: Exception) {
                Library.userText(e, "导出失败")
            }
            snackbar.showSnackbar(text)
        }
    }
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch { snackbar.showSnackbar(importFile(context, uri, app)) }
    }

    Scaffold(topBar = { Bar("设置", onBack = nav::back) }, snackbarHost = { SnackbarHost(snackbar) }) { padding ->
        // The bottom inset goes inside the scroll, so that the last item scrolls clear of the navigation bar.
        val dir = LocalLayoutDirection.current
        Column(
            Modifier.fillMaxSize().padding(top = padding.calculateTopPadding(), start = padding.calculateStartPadding(dir), end = padding.calculateEndPadding(dir))
                .verticalScroll(rememberScrollState()).padding(bottom = 32.dp + padding.calculateBottomPadding()),
        ) {
            SectionTitle("更新")
            val count = if (s.background) 4 else 1
            SwitchItem(0, count, "后台检查更新", s.background, { v ->
                set { it.copy(background = v) }
                if (v && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                    notifications.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            })
            if (s.background) {
                GroupItem(1, count) {
                    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 16.dp)) {
                        Text("检查间隔", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        val options = listOf(3, 6, 12, 24)
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            options.forEachIndexed { i, hours ->
                                SegmentedButton(
                                    selected = s.intervalHours == hours,
                                    onClick = { set { it.copy(intervalHours = hours) } },
                                    shape = SegmentedButtonDefaults.itemShape(i, options.size),
                                ) { Text("$hours 小时") }
                            }
                        }
                    }
                }
                SwitchItem(
                    2, count, "自动安装", s.autoInstall, { v -> set { it.copy(autoInstall = v) } },
                    subtitle = "在应用未使用时后台安装。由其他应用商店安装的应用首次更新会提示确认。",
                )
                SwitchItem(
                    3, count, "仅在非按流量计费网络下下载", s.unmeteredOnly, { v -> set { it.copy(unmeteredOnly = v) } },
                    subtitle = "仅限自动安装；检查更新可使用任意网络。",
                )
            }

            SectionTitle("GitHub")
            GroupItem(0, 1, onClick = { editingToken = true }) {
                ItemRow(
                    "访问令牌",
                    when {
                        tokenRefused -> "已被 GitHub 拒绝 · 轻触更换"
                        tokenSet -> "已配置 · 每小时 5,000 次请求"
                        else -> "未配置 · 每小时 60 次请求，轻触查看指南。"
                    },
                    subtitleColor = if (tokenRefused) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            SectionTitle("应用列表")
            GroupItem(0, 2, onClick = { importer.launch(IMPORT_TYPES) }) {
                ItemRow("导入", "从 Obtainium 或 Fonte 导出文件导入")
            }
            GroupItem(1, 2, onClick = { exporter.launch("fonte-apps.json") }) {
                ItemRow("导出", "包含应用列表、配置与固定的证书（不含令牌）。")
            }

            SectionTitle("关于")
            GroupItem(0, 2) { ItemRow("Fonte ${BuildConfig.VERSION_NAME}", "无追踪、无统计、无需账号。GPL-3.0 开源协议。") }
            GroupItem(1, 2, onClick = { openLink(context, "https://docs.github.com/en/authentication/keeping-your-account-and-data-secure/managing-your-personal-access-tokens") }) {
                ItemRow("关于 GitHub 令牌", "docs.github.com")
            }

            SectionTitle("支持")
            GroupItem(0, 3, onClick = { openLink(context, DONATE_URL) }) {
                ItemRow("捐赠比特币", "btcpay.priorato.org")
            }
            GroupItem(1, 3, onClick = { openLink(context, "https://x.com/turtlecute33") }) {
                ItemRow("X", "@turtlecute33")
            }
            GroupItem(2, 3, onClick = { openLink(context, "https://primal.net/turtlecute") }) {
                ItemRow("Nostr", "turtlecute@primal.net")
            }
        }
    }

    if (editingToken) TokenSheet(
        isSet = tokenSet,
        onDismiss = { editingToken = false },
        onSave = { value ->
            editingToken = false
            scope.launch {
                val text = try {
                    withContext(Dispatchers.IO) {
                        app.token.set(value)
                        app.notifier.tokenRefused(false)
                    }
                    if (value.isNullOrBlank()) "已移除令牌" else "已保存令牌"
                } catch (e: Exception) {
                    e.message ?: "无法保存令牌"
                }
                snackbar.showSnackbar(text)
            }
        },
    )
}
