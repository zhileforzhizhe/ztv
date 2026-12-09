# ZTV

轻量、干净的安卓影视聚合客户端（FlClash 风格 Material 3 UI）。

基于对「大师兄影视 v4.5.1」的完整协议逆向（协议 100% 破解、活体全链路验证），
用 **Kotlin 原生最轻方案** 重制的参考实现。

## 特点

- **极轻量**：Kotlin + Jetpack Compose + Material 3，无 navigation/serialization/hilt 等框架，
  JSON 用内置 `org.json`，网络用 `HttpURLConnection`，AES/RSA/MD5/Base64/gzip 全部内置实现，
  零反射零注解处理器，目标包体 ~3MB，内存占用 60-90MB
- **完整功能**：首页推荐 + 分类筛选（类型/地区/年份/语言）+ 搜索（历史记录）+ 榜单
  + 视频详情（多播放源切换 + 选集）+ ExoPlayer 播放（HLS/MP4、自动换集）
- **协议层精确移植**：请求签名 / 加密响应解密（含补头重建三分支）/ RSA 解析响应，
  与逆向参考实现（replay.py）逐行对齐，24/24 活体验证

## 构建

要求：Android Studio（Koala+）或本地 JDK 17 + Android SDK 35。

```sh
./gradlew assembleDebug        # 调试包 app/build/outputs/apk/debug/
./gradlew assembleRelease      # 需自行配置签名 (app/build.gradle.kts)
```

直接用 Android Studio 打开根目录 → Run 即可。

## 结构

```
app/src/main/java/com/zysher/ztv/
├── MainActivity.kt          # 入口 + 底部导航 + 页面叠加路由
├── AppViewModel.kt          # 全局状态 (首页/分类/榜单/搜索/详情/播放会话)
├── net/Protocol.kt          # 协议层: 签名/响应解密/RSA 解析 (逆向还原)
├── data/Models.kt           # 数据模型 + JSON 解析
├── data/Repository.kt       # API 仓库层 (挂起函数)
└── ui/                      # Compose 界面
    ├── HomeScreen.kt        # 首页: banner + 推荐分区 + 下拉刷新
    ├── CategoryScreen.kt    # 分类: 8 分类 + 四维筛选 + 无限滚动
    ├── SearchScreen.kt      # 搜索: 历史 + 分页结果
    ├── RankScreen.kt        # 榜单: 日榜/周榜/月榜…
    ├── DetailScreen.kt      # 详情: 信息 + 多源切换 + 选集
    ├── PlayerScreen.kt      # 播放器: 解析→ExoPlayer, 换集/重试
    ├── SettingsScreen.kt    # 设置
    └── Common.kt            # 海报卡片/网格/加载错误占位
```

## 协议常量维护

上游版本更新时，改 `net/Protocol.kt` 顶部常量即可：

| 常量 | 说明 |
|---|---|
| `BT` | build-time（HTTP 头 + signkey 计算） |
| `SALT` | signkey 盐 `^~!@#[-` |
| `PKG` / `HEADERS` | pk-id 与全部请求头（WAF 校验 UA/版本） |
| `N_HEX` / `D_HEX` | App 内置 RSA-1024 私钥（解解析接口响应） |

提取方法见姊妹仓库 `dsx-reverse`（版本无关提取管道 + 活体重放客户端）。

## 声明

仅用于逆向工程学习与研究。全部内容来自第三方接口，本应用不存储、不分发任何媒体资源。
