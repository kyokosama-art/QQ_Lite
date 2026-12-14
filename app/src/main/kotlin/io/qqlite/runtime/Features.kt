package io.qqlite.runtime

import android.view.View
import android.view.ViewGroup
import android.widget.TabWidget
import android.widget.TextView
import com.highcapable.yukihookapi.hook.log.YLog
import com.highcapable.yukihookapi.hook.param.PackageParam
import org.luckypray.dexkit.wrap.DexMethod

private val HIDDEN = listOf("频道", "短视频", "小世界")

fun PackageParam.installHooks(cl: ClassLoader, targets: Map<Target, String>, on: Set<Feature>) {
    fun install(f: Feature, block: () -> Unit) {
        if (f in on) runCatching(block).onFailure { YLog.error("${f.name} 安装失败", it) }
    }
    fun method(t: Target) = DexMethod(targets.getValue(t)).getMethodInstance(cl)
    fun methods(cls: String, vararg names: String) =
        cl.loadClass("com.tencent.mobileqq.$cls").declaredMethods.filter { it.name in names }
            .also { require(it.isNotEmpty()) { "$cls 未找到方法" } }

    install(Feature.ANTI_RECALL) {
        method(Target.MSF_PUSH).hook {
            before {
                if (args[0] != "trpc.msg.olpush.OlPushService.MsgPush") return@before
                val data = args[1] as? ByteArray ?: return@before
                val recall = runCatching { parseRecall(data) }.getOrNull() ?: return@before
                val session = instance<Any>()
                result = null // 丢弃撤回推送，原消息保持不变
                insertGrayTip(session, recall)
            }
        }
    }
    if (Feature.HIDE_TABS in on || Feature.FLOATING_BAR in on) runCatching {
        method(Target.TAB_ADD_FRAME).hook {
            after { (args[1] as? View)?.let { it.post { watchTabs(it.rootView, on) } } }
        }
    }.onFailure { YLog.error("底栏 Hook 安装失败", it) }
    install(Feature.BLOCK_SPLASH) {
        methods("splashad.SplashADView", "f").forEach { m ->
            m.hook { after { (result as? View)?.apply { alpha = 0f; visibility = View.GONE } } }
        }
    }
    install(Feature.BLOCK_DECOR) {
        (methods("vas.bubble.impl.BubbleManagerImpl", "getAnimDrawable", "getShootAnimDrawable") +
            methods("vas.pendant.drawable.AvatarPendantManagerImpl", "getPendantInfo"))
            .forEach { m -> m.hook { before { result = null } } }
    }
}

private val styled = java.util.WeakHashMap<View, Boolean>()
private val watched = java.util.WeakHashMap<View, Boolean>()

private fun watchTabs(root: View, on: Set<Feature>) {
    if (watched.put(root, true) != null) return
    fun hasHiddenText(v: View): Boolean =
        HIDDEN.any { v.contentDescription?.startsWith(it) == true || (v as? TextView)?.text?.toString() == it } ||
            (v is ViewGroup && (0 until v.childCount).any { hasHiddenText(v.getChildAt(it)) })
    fun apply(v: View) {
        if (v is TabWidget) {
            if (Feature.FLOATING_BAR in on && styled.put(v, true) == null) {
                runCatching { floatBar(v, root, Feature.LIQUID_GLASS in on) }
                    .onFailure { YLog.error("悬浮底栏失败", it) }
            }
            if (Feature.HIDE_TABS in on)
            for (i in 0 until v.childCount) v.getChildAt(i).let {
                if (it.visibility != View.GONE && hasHiddenText(it)) it.visibility = View.GONE
            }
        } else if (v is ViewGroup) for (i in 0 until v.childCount) apply(v.getChildAt(i))
    }
    root.viewTreeObserver.addOnGlobalLayoutListener { apply(root) }
    apply(root)
}
