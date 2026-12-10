pluginManagement {
    repositories {
        // dl.google.com 被墙（SNI），插件解析走腾讯镜像（含 google maven 全量镜像）
        maven { url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }
        mavenCentral()
        gradlePluginPortal()
        google()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // dl.google.com 被墙时走腾讯镜像（含 androidx 全量镜像），google() 兜底
        maven { url = uri("https://mirrors.cloud.tencent.com/nexus/repository/maven-public/") }
        mavenCentral()
        google()
    }
}
rootProject.name = "ZTV"
include(":app")
