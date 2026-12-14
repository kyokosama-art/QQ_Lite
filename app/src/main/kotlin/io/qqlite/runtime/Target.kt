package io.qqlite.runtime

import org.luckypray.dexkit.DexKitBridge

private const val QQ = "com.tencent.mobileqq"

/** 锚点已在 QQ 9.3.95 (17260) 安装包中核对过类名与签名。 */
enum class Target(val find: (DexKitBridge) -> List<String>) {
    MSF_PUSH({ b ->
        b.findMethod {
            matcher {
                declaredClass("com.tencent.qqnt.kernel.nativeinterface.IQQNTWrapperSession\$CppProxy")
                name = "onMsfPush"
                paramTypes("java.lang.String", "byte[]", null)
            }
        }.map { it.descriptor }
    }),
    TAB_ADD_FRAME({ b ->
        b.findMethod {
            matcher {
                declaredClass("$QQ.activity.home.impl.TabFrameControllerImpl")
                name = "addFrame"
                paramCount = 4
            }
        }.map { it.descriptor }
    }),
    TAB_WIDGET({ b -> findClass(b, "$QQ.widget.QQTabWidget") }),
    SPLASH_AD_VIEW({ b -> findClass(b, "$QQ.splashad.SplashADView") }),
    BUBBLE_MANAGER({ b -> findClass(b, "$QQ.vas.bubble.impl.BubbleManagerImpl") }),
    PENDANT_MANAGER({ b -> findClass(b, "$QQ.vas.pendant.drawable.AvatarPendantManagerImpl") }),
}

private fun findClass(b: DexKitBridge, fullName: String) =
    b.findClass { matcher { className(fullName) } }.map { it.descriptor }
