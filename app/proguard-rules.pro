# saki-LinkDeck v1.0.0 — R8 / ProGuard 保留规则
#
# 仅 release 构建启用（app/build.gradle.kts：isMinifyEnabled = true、isShrinkResources = true，
# proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")）。
#
# 原则：能被静态分析到的代码不需要保留。只有按名字反射加载、由 JNI 查找、
# 或由 ServiceLoader / WorkManager 运行时实例化的类才需要写规则。
# 新增规则前先确认调用方，并写清是哪一条调用链需要它。

# ---- 1. 通用属性 ----
# 保留源码行号与文件名，崩溃堆栈可读。
-keepattributes SourceFile,LineNumberTable
# 保留运行时注解、泛型签名、内部类与外部方法信息，供序列化、反射与 JNI 查找使用。
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,Exceptions

# ---- 2. Chaquopy（视频解析内核，M2）----
# Chaquopy Gradle 插件自带规则已保留 com.chaquo.python.**、kotlin.jvm.functions.**、
# kotlin.jvm.internal.FunctionBase 与 kotlin.reflect.KAnnotatedElement
# （上游 product/gradle-plugin/src/main/resources/com/chaquo/python/proguard-rules.pro），此处不重复。
# app/src/main/python/linkdeck_video.py 不按名字回调任何 Java 类
# （无 jclass / javaClass / jarray / JavaObject），因此不需要为本应用的类追加保留规则。
# Python.getModule 走 native 导入器（Python.java: getModuleNative），
# 现有 debug / release 产物中都没有 Py* 生成类，不依赖生成类名。

# ---- 3. 工具注册表（M5，ServiceLoader）----
# ToolRegistry 用 ServiceLoader.load(ToolProvider) 按 META-INF/services 里的类名加载实现，
# 实现类必须有公开无参构造。
-keep class com.saki.linkdeck.feature.tools.registry.ToolProvider { *; }
-keep class * implements com.saki.linkdeck.feature.tools.registry.ToolProvider {
    public <init>();
}
# 当前已登记的实现（feature/tools 与 feature/tools/media 的 META-INF/services）。
# 保留类名与无参构造：ServiceLoader 用类名查类，不能被改名。
-keepnames class com.saki.linkdeck.feature.tools.media.MediaToolProvider
-keepnames class com.saki.linkdeck.feature.tools.provider.EnhanceToolProvider

# ---- 4. 原生增强（JNI，M5 :native:enhance）----
# libenhance.so 通过 JNI 按名字查找 com.saki.linkdeck.enhance 下的方法与字段
# （EnhanceNative.kt：System.loadLibrary("enhance") + external fun）。
-keep class com.saki.linkdeck.enhance.** { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}

# ---- 5. WorkManager（M3 文件下载）----
# Worker 由 WorkManager 按类名反射实例化，必须保留 (Context, WorkerParameters) 构造。
-keep class * extends androidx.work.ListenableWorker {
    public <init>(android.content.Context, androidx.work.WorkerParameters);
}

# ---- 6. kotlinx.serialization（导航 Route，M0/M1）----
# kotlinx-serialization-core 自带 consumer 规则，已覆盖 @Serializable 类的 Companion、
# serializer()、INSTANCE 与 $$serializer 的 descriptor 字段，此处不需要额外规则。

# ---- 7. 其它 ----
# 应用侧反射只针对系统类（OemHelper / DeviceNameHelper 的 Class.forName），无需保留。
# Media3、OkHttp、Coil、DataStore、WorkManager、Material 等依赖自带 consumer 规则。
