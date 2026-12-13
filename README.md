# ZTV

轻量、干净的安卓影视聚合客户端（miuix · HyperOS 风格 UI）。

**Kotlin 原生最轻方案**重制：Kotlin + Jetpack Compose + miuix + miuix-nav 类型安全导航。

## 功能总览

**浏览**

- 首页推荐：奈飞式 Hero 轮播（自动换页）+ 分区海报墙 + 下拉刷新 + 「继续观看」断点续播区
- 分类：类型/地区/年份/语言四维筛选 + 无限滚动
- 搜索：历史记录 + 分页结果
- 榜单：日榜/周榜/月榜

**播放**

- ExoPlayer（media3）: HLS / MP4，多线路多集切换、播完自动下一集
- 自动换源：播放失败自动尝试下一条线路，直到能播为止（可关闭；手动选定的线路失败会先询问，不直接干预）
- 播放器手势（View 级实现）: 单击显隐控制层 / 双击播放暂停 /
  横滑快进快退（实时预览）/ 长按 3x 倍速 / 双指缩放（1x-4x）
- 断点续播（播放历史）、倍速、下载管理（前台服务）
- 全屏沉浸：横屏播放自动隐藏状态栏与导航条，滑动临时呼出后自动收回
- 音效增强：环绕声 / 低音增强 / 响度均衡（可选开启）
- 播放页恒定深色（不受系统浅色模式影响）

**投屏（DLNA）**

- 零依赖自研：SSDP 组播发现 + AVTransport SOAP 控制（`dlna/Dlna.kt`，无第三方投屏 SDK）
- 投屏开始同步一次手机断点（电视从手机进度继续），此后**电视/手机进度双控制**
- 手机端可直接控制电视：进度条拖动 / ±10s / 播放暂停；电视端 1.5s 轮询回显
- 投屏中换集电视自动跟随、电视播完自动下一集；「回到手机播放」把电视进度拉回本机续播

**莫奈动态取色**

- 播放页背景：封面提取两色（vibrant 主色 + muted 次色）对角流动渐变，速度低/中/高三档
- 首页整页背景：跟随当前轮播封面取色，换封面 3.5s 平滑过渡不硬切；可在设置中关闭（播放页渐变不受影响）
- 染层可见性归一化（HSV 域拉饱和 + 深色提亮/浅色压暗），深浅色模式下一眼可见；取色按 URL 缓存

**体验细节**

- 全局触感分级反馈：不同交互不同震感（点按 / 拨动 / 重按多档）
- iOS 风格弹性动画、玻璃质感顶栏与卡片
- 首页磁盘缓存：二次启动秒出数据（启动遮罩最长 2s 兜底）
- 详情区错峰入场动画、全局排版加大一档
- 声音设置：声道偏好（自动/立体声/单声道，media3 选轨）/ 播放器音量 / 静音
- 浅色 / 深色 / 跟随系统主题 + 取色盘自定义

## 技术特点

- **极轻量**：Kotlin + Jetpack Compose + miuix + miuix-nav 类型安全导航，
  无 androidx.navigation / hilt / 反射 / 注解处理器；JSON 用内置 `org.json`，
  网络用 `HttpURLConnection`，AES/RSA/MD5/Base64/gzip 全内置实现
- **APK 约 3MB**：R8 全量裁剪 + shrinkResources
- **多线路容灾**：内置三条 API 线路，主线路故障自动轮转，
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
├── net/Protocol.kt            # 接口层: 请求签名 / 加密响应解密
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
    ├── AudioSettingsScreen.kt # 声音: 声道偏好/音量/静音/音效增强
    ├── ColorPaletteScreen.kt  # 主题设置
    ├── SplashScreen.kt        # 启动遮罩
    ├── Common.kt              # 海报卡/Hero 横幅/轮播/骨架屏等
    ├── component/             # 底栏/液态玻璃/浮动条等自绘组件
    ├── theme/                 # miuix 主题桥接 + M3 色板映射
    ├── util/                  # 莫奈取色/触感/延迟组合/模糊等工具
    └── navigation/Nav.kt      # Route + Navigator (miuix-nav)
```

## 接口配置

接口线路与协议参数**不入库**（源码零线路零密钥）：编译期从 `protocol.properties`
读取打进 `BuildConfig`。

- 本地开发：复制 `protocol.properties.example` 为 `protocol.properties` 填入真实值
  （已 gitignore，勿提交）
- CI 构建：走 Actions Secret `PROTOCOL_PROPERTIES` 注入同名文件
- 配置缺失时构建仍通过，但网络功能不可用

| 配置项 | 说明 |
|---|---|
| `apiBases` | API 线路列表（逗号分隔，故障自动轮转） |
| `bt` / `salt` / `pkg` | 协议握手常量 |
| `version` / `versionNumber` | 协议版本头 |
| `rsaN` / `rsaD` | 解析接口响应用的 RSA 密钥（十六进制） |
| `pathBoot` / `pathLogs` | 引导/日志接口路径 |
| `detailSignMd5` / `detailApkPath` / `detailApkLength` | 详情接口校验参数 |

## 版本里程碑

| 版本 | 要点 |
|---|---|
| v1.0.0 | MVP 全链路（首页/分类/搜索/榜单/详情/播放） |
| v2.0.0 | miuix UI 重构，下载管理 + 播放历史 + 断点续播 |
| v3.x | 播放器手势/控制层重做、主题取色盘、莫奈取色背景、APK 瘦身 |
| v4.x | 手势精简、全局触感、排版加大、首页磁盘缓存、播放页恒定深色、飘速三档、声音设置 |
| v5.0 | **正式版**：DLNA 投屏（双控制/断点同步）、莫奈背景全局化、扭曲波转场、全新图标、正式签名发版 |
| v5.1 | 全屏沉浸、自动换源、音效增强、波转场与预测返回修复、iOS 风动画、玻璃顶栏、触感分级、背景渐变开关、搜索页重设计 |

## 声明

- 本项目为个人学习用途的技术实践，仅供学习交流，不作任何商业用途。
- 本应用不存储、不分发任何媒体资源；全部内容来自第三方接口，如有侵权请联系删除。
- 本项目与任何第三方平台、应用无关联、无合作；如有雷同纯属技术方案巧合。
- 使用本项目产生的任何法律后果由使用者自行承担。
