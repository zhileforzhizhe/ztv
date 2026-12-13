import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.zysher.ztv"

    compileSdk {
        version = release(37) {
            minorApiLevel = 1
        }
    }

    defaultConfig {
        applicationId = "com.zysher.ztv"
        minSdk = 26
        // prelook 同款：29 起手势小白条真正沉浸（无强制不透明 scrim）
        targetSdk = 29
        versionCode = 50
        versionName = "5.4.20"
        ndk {
            // 只打 arm64（运行设备为 arm64 手机）
            abiFilters += "arm64-v8a"
        }
        // v5.4.17: 协议敏感常量外置（防仓库敏感泄露）——本地读
        // protocol.properties(gitignore)/CI 走 Secrets 注入同名文件,
        // 编译期打进 BuildConfig。缺失时构建通过但网络功能不可用。
        val proto = Properties().apply {
            val f = rootProject.file("protocol.properties")
            if (f.exists()) load(f.inputStream())
        }
        fun protoEsc(k: String) = proto.getProperty(k, "")
            .replace("\\", "\\\\").replace("\"", "\\\"")
        buildConfigField("String", "API_BASES", "\"${protoEsc("apiBases")}\"")
        buildConfigField("String", "PROTO_BT", "\"${protoEsc("bt")}\"")
        buildConfigField("String", "PROTO_SALT", "\"${protoEsc("salt")}\"")
        buildConfigField("String", "PROTO_PKG", "\"${protoEsc("pkg")}\"")
        buildConfigField("String", "PROTO_VERSION", "\"${protoEsc("version")}\"")
        buildConfigField("String", "PROTO_VERSION_NUMBER", "\"${protoEsc("versionNumber")}\"")
        buildConfigField("String", "PROTO_RSA_N", "\"${protoEsc("rsaN")}\"")
        buildConfigField("String", "PROTO_RSA_D", "\"${protoEsc("rsaD")}\"")
        buildConfigField("String", "PROTO_PATH_BOOT", "\"${protoEsc("pathBoot")}\"")
        buildConfigField("String", "PROTO_PATH_LOGS", "\"${protoEsc("pathLogs")}\"")
        buildConfigField("String", "PROTO_DETAIL_SIGN_MD5", "\"${protoEsc("detailSignMd5")}\"")
        buildConfigField("String", "PROTO_DETAIL_APK_PATH", "\"${protoEsc("detailApkPath")}\"")
        buildConfigField("long", "PROTO_DETAIL_APK_LENGTH",
            "${proto.getProperty("detailApkLength", "0").toLongOrNull() ?: 0L}L")
    }

    buildFeatures {
        buildConfig = true
    }

    signingConfigs {
        create("release") {
            // 正式签名(v5.0 起商用发版): 密钥与口令在 keystore.properties(gitignore, 勿入库)
            val ksProps = Properties()
            val ksFile = rootProject.file("keystore.properties")
            if (ksFile.exists()) ksProps.load(ksFile.inputStream())
            storeFile = rootProject.file(ksProps.getProperty("storeFile", "ztv-release.jks"))
            storePassword = ksProps.getProperty("storePassword", "")
            keyAlias = ksProps.getProperty("keyAlias", "")
            keyPassword = ksProps.getProperty("keyPassword", "")
        }
    }

    buildTypes {
        debug {
            // APK 瘦身: debug 包也跑 R8 裁剪 + 资源收缩(未裁剪 dex 81MB → 裁后大幅缩小)
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    lint {
        // 自用 APK 不上架：跳过发布前致命 lint（targetSdk=29 的 ExpiringTargetSdkVersion 等）
        checkReleaseBuilds = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_21
        targetCompatibility = JavaVersion.VERSION_21
    }
}

dependencies {
    // Miuix 五件套（KernelSU manager 同款：ui/图标/导航/偏好设置/液态玻璃）
    implementation("top.yukonga.miuix.kmp:miuix-ui-android:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-icons-android:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-preference-android:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-nav-android:0.9.4")
    implementation("top.yukonga.miuix.kmp:miuix-blur-android:0.9.4")
    // KernelSU 同款：动态取色种子 + 预测返回
    implementation("com.materialkolor:material-kolor:5.0.1")
    implementation("androidx.navigationevent:navigationevent-compose:1.1.2")
    implementation("org.lsposed.hiddenapibypass:hiddenapibypass:6.1")
    // Compose（BOM 统一版本）
    implementation(platform("androidx.compose:compose-bom:2026.11.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.animation:animation")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.material3:material3")
    // Android 基础
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.core:core-ktx:1.19.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.11.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.11.1")
    // 协程 + 序列化（miuix-nav Route @Serializable）
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.11.0")
    // 播放器（Media3 ExoPlayer + HLS）
    implementation("androidx.media3:media3-exoplayer:1.4.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.4.1")
    implementation("androidx.media3:media3-ui:1.4.1")
    // 图片加载
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.palette:palette-ktx:1.0.0")
    // Baseline Profile 运行时装载(侧载场景确保 profile 落地; 规则在 src/main/baseline-prof.txt)
    implementation("androidx.profileinstaller:profileinstaller:1.4.0")
}
