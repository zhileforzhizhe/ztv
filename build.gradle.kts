buildscript {
    dependencies {
        // AGP 9 内置 Kotlin 的编译器版本跟随 classpath 上解析到的 KGP（AGP POM 默认 2.2.10，
        // 但 compose 插件更高版本会把整条链静默拖上去）。
        // 钉到 prelook 本机实证干净的 2.4.0（2.4.20 起 CFA 变严：while(true) 内联
        // lambda 误报 Missing return）。
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")
    }
}

plugins {
    id("com.android.application") version "9.5.1" apply false
    // compose/serialization 编译器插件与 Kotlin 编译器版本锁死，随 KGP 一起 2.4.0
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.0" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.4.0" apply false
}
