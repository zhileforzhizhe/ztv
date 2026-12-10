# ZTV

轻量、干净的安卓影视聚合客户端（miuix · HyperOS 风格 UI）。

基于对上游影视 App v4.5.1 的完整协议逆向（协议 100% 破解、活体全链路验证 24/24），
用 **Kotlin 原生最轻方案** 重制的参考实现。

## 功能总览

**浏览**

- 首页推荐：奈飞式 Hero 轮播（4s 自动换页）+ 分区海报墙 + 下拉刷新 + 「继续观看」断点续播区
- 分类：类型/地区/年份/语言四维筛选 + 无限滚动
- 搜索：历史记录 + 分页结果
- 榜单：日榜/周榜/月榜

**播放**

- ExoPlayer（media3）: HLS / MP4，多线路多集切换、播完自动下一集
- 播放器手势（bilibili 风格 View 级实现）: 单击显隐控制层 / 双击播放暂停 /
  横滑快进快退（实时预览）/ 长按 2x 倍速 / 双指缩放（1x-4x）
- 断点续播（播放历史）、倍速、下载管理（前台服务）
- 播放页恒定深色（不受系统浅色模式影响）

**投屏（DLNA）**

- 零依赖自研：SSDP 组播发现 + AVTransport SOAP 控制（`dlna/Dlna.kt`，无第三方投屏 SDK）
- 投屏开始同步一次手机断点（电视从手机进度继续），此后**电视/手机进度双控制**
- 手机端可直接控制电视：进度条拖动 / ±10s / 播放暂停；电视端 1.5s 轮询回显
- 投屏中换集电视自动跟随、电视播完自动下一集；「回到手机播放」把电视进度拉回本机续播

**画中画（PiP）**

- 播放中按 Home 自动进小窗续播（窗口宽高比跟随视频画面）
- 小窗内只渲染画面区，控制层全收；小窗被划掉自动暂停

**莫奈动态取色**

- 播放页背景：封面提取两色（vibrant 主色 + muted 次色）对角流动渐变，速度低/中/高三档
- 首页整页背景：跟随当前轮播封面取色，换封面 900ms 平滑过渡不硬切
- 染层可见性归一化（HSV 域拉饱和 + 深色提亮/浅色压暗），深浅色模式下一眼可见；取色按 URL 缓存

**体验细节**

- 全局按钮震动反馈（EFFECT_CLICK）
- 首页磁盘缓存：二次启动秒出数据（启动遮罩最长 2s 兜底）
- 详情区错峰入场动画、全局排版加大一档
- 声音设置：声道偏好（自动/立体声/单声道，media3 选轨）/ 播放器音量 / 静音
- 浅色 / 深色 / 跟随系统主题 + 取色盘自定义

## 技术特点

- **极轻量**：Kotlin + Jetpack Compose + miuix 0.9.4 + miuix-nav 类型安全导航，
  无 androidx.navigation / hilt / 反射 / 注解处理器；JSON 用内置 `org.json`，
  网络用 `HttpURLConnection`，AES/RSA/MD5/Base64/gzip 全内置实现
- **APK 7.6MB**：R8 全量裁剪 + shrinkResources（debug/release 同开），
  27MB → 7.6MB（-72%）
- **协议层精确移植**：请求签名 / 加密响应解密（含补头重建三分支）/ RSA 解析响应，
  与逆向参考实现（replay.py）逐行对齐，24/24 活体验证
- **三线路容灾**：内置原版 App 同款三条 API 线路，主线路被墙/故障自动轮转，
  活线持久化（冷启动直接用上次可用线路），全线故障才报错

## 下载

见 [Releases](https://github.com/zhileforzhizhe/ztv/releases)，每个版本附编译好的 APK。

## 构建

要求：JDK 17+ / Android SDK（compileSdk 37，minSdk 26）。

```sh
./gradlew assembleDebug        # 调试包 app/build/outputs/apk/debug/
./gradlew assembleRelease      # 需自行配置签名 (app/build.gradle.kts)
```

直接用 Android Studio 打开根目录 → Run 即可。

## 结构

```
app/src/main/java/com/zysher/ztv/
├── MainActivity.kt            # 入口 + 导航宿主 + 启动遮罩
├── MainApp.kt                 # 主屏: HorizontalPager 多页 + 底栏
├── AppViewModel.kt            # 全局状态 (首页/分类/榜单/搜索/详情/播放会话)
├── ZtvPrefs.kt                # DataStore 偏好 (主题/飘速/声音/分页手势…)
├── net/Protocol.kt            # 协议层: 签名/响应解密/RSA 解析 (逆向还原)
├── data/                      # 模型 / API 仓库 / 首页磁盘缓存
├── download/                  # 下载前台服务 + 队列持久化
├── dlna/Dlna.kt               # DLNA 投屏: SSDP 发现 + SOAP 控制(零依赖自研)
├── history/WatchHistory.kt    # 播放历史 (断点续播)
└── ui/
    ├── HomeScreen.kt          # 首页: Hero 轮播 + 整页莫奈背景 + 分区
    ├── CategoryScreen.kt      # 分类: 四维筛选 + 无限滚动
    ├── SearchScreen.kt        # 搜索: 历史 + 分页结果
    ├── RankScreen.kt          # 榜单: 日/周/月榜
    ├── PlayerScreen.kt        # 播放器: 手势/控制层/选集/线路/莫奈背景
    ├── HistoryScreen.kt       # 播放历史
    ├── DownloadsScreen.kt     # 下载管理
    ├── SettingsScreen.kt      # 设置
    ├── AudioSettingsScreen.kt # 声音: 声道偏好/音量/静音
    ├── ColorPaletteScreen.kt  # 主题设置
    ├── SplashScreen.kt        # 启动遮罩
    ├── Common.kt              # 海报卡/Hero 横幅/轮播/骨架屏等
    ├── component/             # 底栏/液态玻璃/浮动条等复刻组件
    ├── theme/                 # miuix 主题桥接 + M3 色板映射
    ├── util/                  # 莫奈取色/震动/延迟组合/模糊等工具
    └── navigation/Nav.kt      # Route + Navigator (miuix-nav)
```

## 协议常量维护

上游版本更新时，改 `net/Protocol.kt` 顶部常量即可：

| 常量 | 说明 |
|---|---|
| `API_BASES` | 三条 API 线路（主/备1/备2），被墙自动轮转 |
| `BT` | build-time（HTTP 头 + signkey 计算） |
| `SALT` | signkey 盐 `^~!@#[-` |
| `PKG` / `HEADERS` | pk-id 与全部请求头（WAF 校验 UA/版本） |
| `N_HEX` / `D_HEX` | App 内置 RSA-1024 私钥（解解析接口响应） |

提取方法见姊妹仓库 `dsx-reverse`（版本无关提取管道 + 活体重放客户端）。

## 版本里程碑

| 版本 | 要点 |
|---|---|
| v1.0.0 | 协议全破 24/24，MVP 全链路（首页/分类/搜索/榜单/详情/播放） |
| v2.0.0 | miuix UI 重构，下载管理 + 播放历史 + 断点续播 |
| v3.x | B 站播放器复刻（手势/控制层）、主题取色盘、莫奈取色背景、APK 瘦身 27→7.6MB |
| v4.0 | 手势精简、全局震动、排版加大、首页磁盘缓存、播放页恒定深色、飘速三档 |
| v4.1 | 播放页两色流动渐变、首页整页莫奈背景（跟随轮播 + 平滑过渡）、声音设置 |
| v5.0 | **正式版**：DLNA 投屏（双控制/断点同步）、画中画、染层可见性归一化、全新图标、正式签名发版 |

## 声明

仅用于逆向工程学习与研究。全部内容来自第三方接口，本应用不存储、不分发任何媒体资源。
