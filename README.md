# YouTube 直播

独立访问 YouTube 官网和官方直播频道的 Android 客户端，不依赖局域网网关或 `192.168.100.1:3010`。

## 功能

- 默认打开内置的 YouTube 官方新闻直播频道，点击“YouTube 首页”可直接浏览和搜索 YouTube。
- 内置频道列表覆盖台湾、香港共 8 个官方入口，包括频道 `/live` 地址和视频直播地址。
- 在任意直播视频或频道页面点“添加当前频道”，可编辑名称和分组并保存到“我的播放列表”；保存后重启应用仍保留，下次点击列表即可直接打开。
- 用户添加的频道与内置频道都支持单独“移除”。
- 内置频道隐藏状态会持久化；侧边列表会显示“恢复内置频道（数量）”，可一键恢复全部内置频道。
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
- 备份格式 2 会保存当前完整可见列表（内置频道 + 自己添加的频道）；恢复时以该备份列表为唯一权威列表，即使是内置频道也按备份恢复，当前版本中备份未包含的内置频道会保持隐藏。
- 恢复时通过 WebDAV `PROPFIND` 列出服务器历史备份，可先刷新列表、选择具体文件、查看备份时间和数量摘要，再确认覆盖恢复；旧版备份仍按兼容规则恢复。
- 修正“添加当前频道”：观看普通直播视频时保存精确的 `watch?v=...` 地址，频道页才保存频道 `/live` 入口；添加弹窗中的播放地址可编辑并会自动规范化为 `www.youtube.com`。
- 界面精简：移除侧栏“直播频道”标题、说明文字和版本号行；分组标签放到最上方，“检查更新 / DAV 备份”移动到“香港”分组后面；竖屏播放器底部增加黑色遮挡条隐藏 YouTube 视频标题区域。

## 在线更新与发布

- GitHub 仓库：`https://github.com/zzg341125/youtube-live-android`
- 更新检查接口：`https://api.github.com/repos/zzg341125/youtube-live-android/releases/latest`
- Release 资源需要包含一个非 `debug` 的 `.apk` 文件，例如 `youtube-live-1.7.0-release.apk`。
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

交付 APK：`dist/youtube-live-1.7.0-release.apk`。

## 技术栈

- Kotlin 2.0.21
- Jetpack Compose + Material 3
- Android WebView
