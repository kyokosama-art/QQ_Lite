package io.qqlite.runtime

import android.content.Context
import com.highcapable.yukihookapi.hook.log.YLog
import com.tencent.mmkv.MMKV
import org.luckypray.dexkit.DexKitBridge

/** 特征缓存：QQ 或模块版本变化时自动失效。值为 DEX 描述符。 */
class TargetCache(private val app: Context) {
    private interface Store { fun get(k: String): String?; fun put(k: String, v: String) }

    private val store: Store = openStore()

    private fun openStore(): Store {
        val info = app.packageManager.getPackageInfo(app.packageName, 0)
        @Suppress("DEPRECATION")
        val id = "qqlite_targets_${info.versionCode}_${BuildConfig.VERSION_CODE}"
        return runCatching<Store> {
            MMKV.initialize(app, "${app.filesDir}/qqlite_mmkv")
            val kv = MMKV.mmkvWithID(id, MMKV.MULTI_PROCESS_MODE)
            object : Store {
                override fun get(k: String) = kv.decodeString(k)
                override fun put(k: String, v: String) { kv.encode(k, v) }
            }
        }.getOrElse {
            // QQ 自带 MMKV，native 库可能冲突，此时退回 SharedPreferences
            YLog.warn("MMKV 不可用，退回 SharedPreferences", it)
            val sp = app.getSharedPreferences(id, Context.MODE_PRIVATE)
            object : Store {
                override fun get(k: String) = sp.getString(k, null)
                override fun put(k: String, v: String) { sp.edit().putString(k, v).apply() }
            }
        }
    }

    fun resolveAll(): Map<Target, String> {
        val result = mutableMapOf<Target, String>()
        Target.entries.forEach { t -> store.get(t.name)?.let { result[t] = it } }
        val missing = Target.entries - result.keys
        if (missing.isEmpty()) return result

        System.loadLibrary("dexkit")
        DexKitBridge.create(app.applicationInfo.sourceDir).use { bridge ->
            missing.forEach { t ->
                val hits = runCatching { t.find(bridge) }.getOrDefault(emptyList())
                if (hits.size == 1) {
                    result[t] = hits[0]
                    store.put(t.name, hits[0])
                } else YLog.warn("${t.name}: 命中 ${hits.size} 个，跳过")
            }
        }
        return result
    }
}
