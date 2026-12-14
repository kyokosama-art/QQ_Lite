package io.qqlite.runtime

/** 键名两端共用。phase 表示该功能在第几阶段接入。 */
enum class Feature(val key: String, val title: String, val phase: Int, val default: Boolean = true) {
    HIDE_TABS("hide_tabs", "隐藏频道 / 短视频 Tab", 2),
    BLOCK_SPLASH("block_splash", "拦截开屏广告", 2),
    BLOCK_BANNER("block_banner", "拦截横幅广告", 2),
    BLOCK_DECOR("block_decor", "屏蔽气泡 / 头像挂件特效", 2),
    SLIM_PAGES("slim_pages", "动态页只保留 QQ 空间（附带抽屉探测日志）", 2),
    ANTI_RECALL("anti_recall", "消息防撤回", 2),
    FLOATING_BAR("floating_bar", "悬浮胶囊底栏", 3),
    LIQUID_GLASS("liquid_glass", "液态玻璃材质", 3),
}

object Config {
    const val PREFS = "qqlite_config"
    const val KEY_MIUIX = "style_miuix"
}
