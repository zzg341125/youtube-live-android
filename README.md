# YouTube 直播

独立访问 YouTube 官网和官方直播频道的 Android 客户端，不依赖局域网网关或 `192.168.100.1:3010`。

## 功能

- 不预置内置频道列表；首次安装或从旧版升级时自动向个人列表一次性加入 68 个入口：央视网 20 个 CCTV 频道、央视频 22 个额外 CCTV/CGTN/4K/专题频道，以及 26 个卫视频道；之后可像普通频道一样排序或删除，删除后不会自动重新加入。
- 央视和 CGTN 频道统一归入“央视”（42 个），地方卫视频道归入独立“卫视”（26 个），不会混入台湾或香港；分类标签固定按“全部 → 我的频道 → 台湾 → 香港 → 央视 → 卫视”排序。
- 在任意直播视频或频道页面点“添加当前频道”，可编辑名称和分组并保存到“我的播放列表”；保存后重启应用仍保留，下次点击列表即可直接打开。
- 所有频道都保存在个人列表中，支持“↑ / ↓”上下调整顺序和“移除”；侧栏不显示“YouTube 首页 / 搜索”和“恢复内置频道”行。
- 删除频道前会弹出确认对话框，确认后才真正移除。
- 进入 YouTube 播放页时会同时调用播放器 `unMute()` / `setVolume()` 并解除 `<video>` 静音，避免声音被静音或仍显示静音图标。
- 播放页会通过 YouTube 网页播放器的质量接口优先请求 `hd1080`；若 12 秒内无法达到，或播放中出现连续等待、掉帧比例过高，则自动放宽到“不高于 1080P”的自适应档位，优先减少长时间卡顿。
- 应用开启 WebView 硬件加速，并在运行期间保持屏幕常亮，避免播放中进入休眠或降频导致的卡顿。
- 登录会话保存在本机 WebView：页面加载完成、切到后台和销毁页面前都会强制写入 Cookie；手动登录一次后，正常退出和重启应用会继续使用该会话。
- 直接加载 `https://www.youtube.com/...` 原生网页，不是本地网关页面，也不经过 YouTube iframe 嵌入页。
- 播放器区域不再叠加“YouTube 首页/用 YouTube 打开/全屏”浮层；全屏仍可通过 YouTube 网页播放器自带的全屏按钮进入。
- 支持网页内返回、顶部刷新、手机竖屏和电视宽屏布局。
- 支持 Android TV 遥控器方向键焦点和确认键操作。
- 在线更新：启动时静默检查 GitHub Releases，侧边栏可手动“检查更新”；发现新版后显示更新说明，下载 APK 并调用系统安装器。
- WebDAV 备份与恢复：侧边栏“DAV 备份”可配置 DAV 目录地址、用户名和密码；用户名和密码按要求明文保存并在界面明文显示。
- 每次手动备份都会生成带毫秒时间和随机后缀的独立 JSON 文件，不会覆盖旧备份；播放列表新增、移除或恢复变化后可按开关自动上传新备份。
- 备份格式 2 会保存当前完整频道列表；恢复时以该备份列表为唯一权威列表，即使旧备份或以后版本包含原本的内置频道，也全部按备份中的名称、分组、顺序和地址恢复。
- 调整频道顺序后播放列表签名会变化，开启自动备份时会立即上传新的快照；恢复时严格保持备份 JSON 中的频道顺序。
- 恢复时通过 WebDAV `PROPFIND` 列出服务器历史备份，可先刷新列表、选择具体文件、查看备份时间和数量摘要，再确认覆盖恢复；旧版备份仍按兼容规则恢复。
- 修正“添加当前频道”：观看普通直播视频时保存精确的 `watch?v=...` 地址，频道页才保存频道 `/live` 入口；添加弹窗中的播放地址可编辑并会自动规范化为 `www.youtube.com`。
- 界面精简：移除侧栏“直播频道”标题、说明文字和版本号行；“全部、我的频道、台湾、香港、检查更新、DAV 备份”放在同一可横向滚动行；隐藏页面元数据样式并让视频铺满播放器，避免标题文字露出。
- 视频画面铺满：对 YouTube 和央视频页面注入全容器视频样式，视频使用 `object-fit: cover` 填充播放器并在必要时裁边，不再保留黑边；同时保留元数据隐藏以免标题文字露出。
- 支持央视频全部 CCTV、CGTN、专题频道、地方卫视及 `yangshipin.cn` 页面，允许 `cctv.com`、`cctv.cn`、`cntv.cn`、`yangshipin.cn` 在应用内 WebView 打开。

## 在线更新与发布

- GitHub 仓库：`https://github.com/zzg341125/youtube-live-android`
- 更新检查接口：`https://api.github.com/repos/zzg341125/youtube-live-android/releases/latest`
- Release 资源需要包含一个非 `debug` 的 `.apk` 文件，例如 `youtube-live-1.9.0-release.apk`。
- 在线升级要求新旧 APK 使用同一签名证书；发布包必须继续用同一把签名密钥构建，否则系统会拒绝覆盖安装。
- Android 8+ 首次升级需要允许本应用安装未知应用。
- WebDAV 备份文件命名格式：`youtube-live-backup-yyyyMMdd-HHmmss-SSS-随机6位.json`；新版备份内容包含完整频道列表、导出时间和应用版本，并附带旧版可识别的兼容字段。
- WebDAV 密码按要求明文存入本机 `SharedPreferences` 并在设置界面显示；公网 WebDAV 必须使用 HTTPS，HTTP 仅允许本机或局域网地址，但 HTTP Basic Auth 仍会明文传输，请仅在可信局域网使用。

## 限制

- 设备必须能够直接访问 YouTube；部分网络环境需要用户自行解决网络连通性。
- 应用不拦截、不破解 YouTube 广告。广告和登录/人机验证均由 YouTube 官方控制。
- 1080P 需要直播源本身提供 1080P、设备支持对应解码并且带宽足够。本应用使用的是 YouTube 网页播放器内部质量接口，并非公开稳定 API，YouTube 改版后可能失效；若设备无法稳定解码 1080P，自动降档属于预期保护行为。
- 官方稳定去广告方式只有使用 YouTube Premium，或在取得电视台授权直连源后另行做原生 HLS 播放。
- 应用不会保存或自动填写 YouTube 账号密码。Google 可能拒绝 WebView 内的登录，或仍要求二次验证/人机验证；此时可使用系统浏览器或官方 YouTube App 登录。
- 当前 APK 使用本机 Android 默认调试证书签名，适合个人侧载，不是应用商店签名。

## 构建

```powershell
$env:GRADLE_USER_HOME = 'F:\codex\cache\gradle'
$env:GRADLE_RO_DEP_CACHE = 'C:\Users\Administrator\.gradle\caches'
.\gradlew.bat --no-daemon testDebugUnitTest lintDebug assembleDebug assembleRelease
```

交付 APK：`dist/youtube-live-1.9.0-release.apk`。

## 技术栈

- Kotlin 2.0.21
- Jetpack Compose + Material 3
- Android WebView
