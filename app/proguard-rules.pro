# LSPosed 入口与 YukiHookAPI 生成类不可混淆
-keep class io.qqlite.runtime.** { *; }
-keep class com.highcapable.yukihookapi.** { *; }
-keepattributes *Annotation*, InnerClasses, Signature, Exceptions
-keepclassmembers class * {
    @com.highcapable.yukihookapi.hook.factory.* <fields>;
}
-dontwarn org.luckypray.dexkit.**
