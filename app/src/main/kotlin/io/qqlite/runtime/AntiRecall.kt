package io.qqlite.runtime

import com.highcapable.yukihookapi.hook.log.YLog
import java.io.ByteArrayInputStream

/** 极简 protobuf 读取：字段号 -> 值列表（Long 或 ByteArray）。 */
class Pb(bytes: ByteArray) {
    private val fields = HashMap<Int, MutableList<Any>>()

    init {
        val s = ByteArrayInputStream(bytes)
        fun varint(): Long {
            var v = 0L; var shift = 0
            while (true) {
                val b = s.read(); require(b >= 0 && shift < 64)
                v = v or ((b and 0x7f).toLong() shl shift)
                if (b < 0x80) return v
                shift += 7
            }
        }
        fun take(n: Int): ByteArray {
            require(n >= 0 && n <= s.available())
            return ByteArray(n).also { s.read(it) }
        }
        while (s.available() > 0) {
            val tag = varint().toInt()
            val value: Any = when (tag and 7) {
                0 -> varint()
                1 -> take(8)
                2 -> take(varint().toInt())
                5 -> take(4)
                else -> error("wire type")
            }
            fields.getOrPut(tag ushr 3) { mutableListOf() }.add(value)
        }
    }

    fun num(n: Int) = fields[n]?.firstOrNull() as? Long
    fun bytes(n: Int) = fields[n]?.firstOrNull() as? ByteArray
    fun str(n: Int) = bytes(n)?.decodeToString()
    fun msg(n: Int) = bytes(n)?.let(::Pb)
}

data class Recall(val chatType: Int, val peer: String)

/** 返回非空表示这是应拦截的撤回推送。字段布局参考 NTQQ 社区协议定义，需真机验证。 */
fun parseRecall(push: ByteArray): Recall? {
    val msg = Pb(push).msg(1) ?: return null
    val head = msg.msg(1)
    val content = msg.msg(2) ?: return null
    val type = content.num(1)
    val sub = content.num(2)
    val data = msg.msg(3)?.bytes(2) ?: return null
    val selfUid = head?.str(6)
    return when {
        type == 732L && sub == 17L && data.size > 7 -> {
            val notify = Pb(data.copyOfRange(7, data.size))
            val operator = notify.msg(11)?.str(1) ?: return null
            val group = notify.num(4) ?: return null
            if (operator == selfUid) null else Recall(2, group.toString())
        }
        type == 528L && sub == 138L -> {
            val from = Pb(data).msg(1)?.str(1) ?: return null
            if (from == selfUid) null else Recall(1, from)
        }
        else -> null
    }
}

/** 在本地会话插入灰条（插在当前末尾，不上传服务器）。 */
fun insertGrayTip(session: Any, recall: Recall) = runCatching {
    val service = session.javaClass.getMethod("getMsgService").invoke(session) ?: return@runCatching
    val add = service.javaClass.methods.first { it.name == "addLocalJsonGrayTipMsg" }
    // 联系人对象类型由 addLocalJsonGrayTipMsg 的首参签名决定，避免硬编码 QQ 内部类名
    val contact = add.parameterTypes[0]
        .getConstructor(Int::class.javaPrimitiveType, String::class.java, String::class.java)
        .newInstance(recall.chatType, recall.peer, "")
    val text = "有一条消息被撤回，已为你保留"
    val element = add.parameterTypes[1].constructors.first { it.parameterTypes.size == 5 }
        .newInstance(1L, """{"align":"center","items":[{"type":"nor","txt":"$text"}]}""", text, false, null)
    add.invoke(service, contact, element, true, true, null)
}.onFailure { YLog.error("插入灰条失败", it) }
