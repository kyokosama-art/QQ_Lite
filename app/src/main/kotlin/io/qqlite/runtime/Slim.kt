package io.qqlite.runtime

import com.highcapable.yukihookapi.hook.log.YLog
import com.highcapable.yukihookapi.hook.param.PackageParam

private val KEEP = listOf("空间", "好友动态")

fun PackageParam.slimPages(cl: ClassLoader) {
    val base = "com.tencent.mobileqq."
    val info = cl.loadClass(base + "leba.entity.LebaPluginInfo")
    val nameOf = info.declaredMethods.first { it.name == "getPluginName" }

    // 条目本身或其字段里的 LebaPluginInfo；取不到则原样保留
    fun pluginName(item: Any?): String? = runCatching {
        val target = if (info.isInstance(item)) item else item!!.javaClass.declaredFields
            .first { it.type == info }.apply { isAccessible = true }.get(item)
        nameOf.invoke(target, false) as? String
    }.getOrNull()

    val logged = HashSet<String>()
    cl.loadClass(base + "leba.list.ListPluginDataManager").declaredMethods
        .filter { m -> m.name in listOf("i", "y") && m.parameterTypes.all { it == List::class.java } }
        .forEach { m ->
            m.hook {
                before {
                    args.indices.forEach { i ->
                        val list = args[i] as? List<*> ?: return@forEach
                        val names = list.map { pluginName(it) }
                        names.filterNotNull().filter(logged::add).forEach { YLog.info("动态页条目: $it") }
                        // 一个 QQ 空间都没认出时不过滤，避免清空整页
                        if (names.none { n -> n != null && KEEP.any { it in n } }) return@forEach
                        args[i] = ArrayList(list.filterIndexed { j, _ ->
                            val n = names[j]
                            n == null || KEEP.any { it in n }
                        })
                    }
                }
            }
        }

    // 抽屉菜单的数据来源尚未确认，先记录菜单项配置（不含账号或聊天内容）
    val bean = cl.loadClass(base + "activity.qqsettingme.config.QQSettingMeBizBean")
    bean.declaredConstructors.filter { it.parameterTypes.size > 1 }.forEach { c ->
        c.hook {
            after { YLog.info("抽屉条目: " + args.filterIsInstance<String>().joinToString(" | ")) }
        }
    }
}
