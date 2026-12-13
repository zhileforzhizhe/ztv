# ZTV: 粒子捕获反射调用 Compose internal 录制方法(v5.4.16 五修定稿)
# LayoutNodeDrawScope.record-JVtK1S4 是 Kotlin internal → 字节码 public,
# 但 R8 会改名/移除未直接调用的方法——方法名即反射契约, 必须 keep。
# 反射调用方: ParticlePanel.kt (this::class.java.getMethod("record-JVtK1S4", ...))
-keepclassmembers class androidx.compose.ui.node.LayoutNodeDrawScope {
    public void record-*(...);
}

# media3/coil 自带 consumer rules, 其余默认规则足够
