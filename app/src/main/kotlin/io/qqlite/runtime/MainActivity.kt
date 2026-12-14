package io.qqlite.runtime

import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.highcapable.yukihookapi.YukiHookAPI
import com.highcapable.yukihookapi.hook.factory.prefs
import com.tencent.mmkv.MMKV
import top.yukonga.miuix.kmp.basic.Scaffold
import top.yukonga.miuix.kmp.basic.SmallTitle
import top.yukonga.miuix.kmp.basic.SmallTopAppBar
import top.yukonga.miuix.kmp.basic.TabRow
import top.yukonga.miuix.kmp.extra.SuperSwitch
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.basic.Card as MiuixCard
import top.yukonga.miuix.kmp.basic.Text as MiuixText
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDark
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLight

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        MMKV.initialize(this)
        val kv = MMKV.mmkvWithID(Config.PREFS)

        // MMKV 为主存储；镜像到 LSPosed 共享配置供 QQ 进程读取
        fun mirror(key: String, value: Boolean) = prefs(Config.PREFS).edit { putBoolean(key, value) }
        Feature.entries.forEach { mirror(it.key, kv.decodeBool(it.key, it.default)) }

        mirror(Config.KEY_MIUIX, kv.decodeBool(Config.KEY_MIUIX, true))
        setContent {
            var miuix by remember { mutableStateOf(kv.decodeBool(Config.KEY_MIUIX, true)) }
            // 状态提升到主题切换之外，两套界面共用
            val states = remember {
                Feature.entries.associateWith { mutableStateOf(kv.decodeBool(it.key, it.default)) }
            }
            val status = if (YukiHookAPI.Status.isXposedModuleActive) "模块已激活"
                else "模块未激活：请在 LSPosed 中启用并勾选 QQ"
            val setStyle = { value: Boolean -> miuix = value; kv.encode(Config.KEY_MIUIX, value); mirror(Config.KEY_MIUIX, value); Unit }
            val setFeature = { f: Feature, value: Boolean ->
                states.getValue(f).value = value
                kv.encode(f.key, value)
                mirror(f.key, value)
                Unit
            }
            val values = states.mapValues { it.value.value }
            if (miuix) MiuixSettings(status, values, setStyle, setFeature)
            else MaterialSettings(status, values, setStyle, setFeature)
        }
    }
}

private fun summaryOf(f: Feature) =
    if (f != Feature.BLOCK_BANNER) "实验性，待真机验证" else "尚未实现，当前不生效"

private const val HINT = "液态玻璃需同时开启悬浮底栏。修改后请强制停止并重启 QQ"

@Composable
private fun MiuixSettings(
    status: String, values: Map<Feature, Boolean>,
    onStyle: (Boolean) -> Unit, onFeature: (Feature, Boolean) -> Unit,
) {
    val colors = if (isSystemInDarkTheme()) miuixDark() else miuixLight()
    MiuixTheme(colors = colors) {
        Scaffold(topBar = { SmallTopAppBar(title = "QQLite Runtime") }) { padding ->
            Column(Modifier.padding(padding).verticalScroll(rememberScrollState()).padding(12.dp)) {
                MiuixText(status, Modifier.padding(12.dp))
                TabRow(listOf("Miuix", "Material 3"), 0, { onStyle(it == 0) })
                SmallTitle("功能")
                MiuixCard {
                    Feature.entries.forEach { f ->
                        SuperSwitch(
                            checked = values.getValue(f),
                            onCheckedChange = { onFeature(f, it) },
                            title = f.title,
                            summary = summaryOf(f),
                        )
                    }
                }
                MiuixText(HINT, Modifier.padding(12.dp))
            }
        }
    }
}

@Composable
private fun MaterialSettings(
    status: String, values: Map<Feature, Boolean>,
    onStyle: (Boolean) -> Unit, onFeature: (Feature, Boolean) -> Unit,
) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        Build.VERSION.SDK_INT >= 31 -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors) {
        Surface(Modifier.fillMaxSize()) {
            Column(Modifier.verticalScroll(rememberScrollState()).safeDrawingPadding().padding(16.dp)) {
                Text("QQLite Runtime", style = MaterialTheme.typography.headlineLarge)
                Text(status)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(false, { onStyle(true) }, { Text("Miuix") })
                    FilterChip(true, {}, { Text("Material 3") })
                }
                Feature.entries.forEach { f ->
                    ListItem(
                        headlineContent = { Text(f.title) },
                        supportingContent = { Text(summaryOf(f)) },
                        trailingContent = { Switch(values.getValue(f), { onFeature(f, it) }) },
                    )
                }
                Text(HINT, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}
