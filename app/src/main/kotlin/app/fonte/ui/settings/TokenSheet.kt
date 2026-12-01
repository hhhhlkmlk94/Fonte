package app.fonte.ui.settings

import android.content.ClipboardManager
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.SecureFlagPolicy
import app.fonte.ui.Icons
import app.fonte.ui.openLink

/**
 * The GitHub token: a guide to make a fine-grained token with the least access, and the field to save it. The
 * guide opens GitHub's token form with the name, the expiry and (for private repositories) the permission set.
 */
@Composable
fun TokenSheet(isSet: Boolean, onDismiss: () -> Unit, onSave: (String?) -> Unit) {
    val context = LocalContext.current
    val sheet = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))
    var private by rememberSaveable { mutableStateOf(false) }
    // Not saveable: the token stays out of the saved instance state.
    var value by remember { mutableStateOf("") }

    // A secret: no screenshot and no picture in the recent apps.
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, properties = ModalBottomSheetProperties(securePolicy = SecureFlagPolicy.SecureOn)) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp).imePadding()) {
            Text("GitHub 令牌", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(6.dp))
            Text(
                "可选配置。配置令牌后，GitHub 每小时允许 5,000 次请求（未配置为 60 次）；每次检查单个应用消耗 1 次。私有仓库必须配置令牌。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            Text("您的 GitHub 应用位于", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                SegmentedButton(selected = !private, onClick = { private = false }, shape = SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text("仅公开仓库")
                }
                SegmentedButton(selected = private, onClick = { private = true }, shape = SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text("包含私有仓库")
                }
            }
            Spacer(Modifier.height(20.dp))
            (if (private) PRIVATE_STEPS else PUBLIC_STEPS).forEachIndexed { i, step -> Step(i + 1, step) }
            Text(
                "当令牌过期时，检查会提示“GitHub 已拒绝当前令牌”，届时请重新生成。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            FilledTonalButton(
                onClick = { openLink(context, tokenForm(private)) },
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) {
                Icon(Icons.OpenInNew, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("前往 GitHub 创建令牌")
            }
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = value,
                onValueChange = { value = it.trim() },
                label = { Text(if (isSet) "新令牌" else "令牌") },
                placeholder = { Text("github_pat_…") },
                supportingText = {
                    Text(
                        "使用手机安全硬件中的密钥加密存储，仅在检查时发送至 api.github.com（GitHub 会将这些请求关联到您的账号）。",
                    )
                },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false),
                trailingIcon = {
                    IconButton(onClick = {
                        // The token does not stay on the clipboard after Paste (Review STORAGE-6).
                        val cm = context.getSystemService(ClipboardManager::class.java)
                        cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                            ?.let { value = it; if (TOKEN.matches(it)) cm.clearPrimaryClip() }
                    }) { Icon(Icons.Paste, contentDescription = "粘贴") }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = {
                    // A paste through the system menu also leaves the token on the clipboard (review T-M17).
                    val cm = context.getSystemService(ClipboardManager::class.java)
                    if (cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.text?.toString()?.trim() == value) cm.clearPrimaryClip()
                    onSave(value)
                },
                enabled = TOKEN.matches(value),
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("保存") }
            if (isSet) {
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = { onSave(null) }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("移除令牌", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

/** One numbered step. Words between asterisks are the names on GitHub's page, in bold. */
@Composable
private fun Step(number: Int, text: String) {
    Row(Modifier.padding(bottom = 14.dp)) {
        Box(
            Modifier.size(24.dp).background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text("$number", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        Spacer(Modifier.width(12.dp))
        Text(
            buildAnnotatedString {
                text.split('*').forEachIndexed { i, part ->
                    if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(part) } else append(part)
                }
            },
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f).padding(top = 2.dp),
        )
    }
}

/** The ghp_, github_pat_ and old 40-hex forms. Stops a wrong paste and line breaks in the header (Review NETWORK-4). */
private val TOKEN = Regex("[A-Za-z0-9_]{20,255}")

private val PUBLIC_STEPS = listOf(
    "轻触 *前往 GitHub 创建令牌* 并登录，名称与有效期（一年）已自动填好。",
    "在 *Repository access* 中选择 *Public repositories*。",
    "无需添加任何权限，令牌默认即可读取公开仓库。",
    "轻触 *Generate token*，复制生成的令牌并粘贴到下方。",
)

private val PRIVATE_STEPS = listOf(
    "轻触 *前往 GitHub 创建令牌* 并登录，名称、有效期（一年）及所需权限已自动填好。",
    "在 *Resource owner* 中选择拥有这些仓库的账号或组织。",
    "在 *Repository access* 中选择 *Only select repositories*，然后勾选您要追踪的仓库。",
    "在 *Permissions* 中确认 *Contents* 为 *Read-only*，GitHub 会自动附带 *Metadata*（只读），无需添加其他权限。",
    "轻触 *Generate token*，复制生成的令牌并粘贴到下方。",
)

/** GitHub's form for a new fine-grained token, filled in through its template parameters. */
private fun tokenForm(private: Boolean): String = buildString {
    append("https://github.com/settings/personal-access-tokens/new?name=Fonte&expires_in=366&description=")
    append(Uri.encode("Fonte: reads releases to update apps"))
    if (private) append("&contents=read")
}
