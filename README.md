# 行程足迹 · TravelJournal

<p align="center">
  <img src="docs/brand/icon-512.png" width="118" alt="行程足迹">
</p>

> 把每一次出发，都收进一张地图。

一款记录航班与火车行程的应用，有 **Android 手机版**和 **Windows 桌面版**两端。输入航班号或车次即可联网自动识别航线，所有旅程在真实地图上连成你的足迹。

<p align="left">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-1.9.24-7F52FF?logo=kotlin&logoColor=white">
  <img alt="Jetpack Compose" src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202024.06-4285F4?logo=jetpackcompose&logoColor=white">
  <img alt="minSdk" src="https://img.shields.io/badge/minSdk-24%20(Android%207.0)-3DDC84?logo=android&logoColor=white">
  <img alt="License" src="https://img.shields.io/badge/License-MIT-blue">
</p>

## 界面预览

<p align="left">
  <img src="docs/screenshots/list.png" width="24%" alt="行程列表">
  <img src="docs/screenshots/dark-list.png" width="24%" alt="行程列表·深色">
  <img src="docs/screenshots/overview.png" width="24%" alt="足迹总览">
  <img src="docs/screenshots/form.png" width="24%" alt="添加行程">
</p>

<p align="left">
  <img src="docs/screenshots/about.png" width="24%" alt="我的">
  <img src="docs/screenshots/empty.png" width="24%" alt="空状态">
  <img src="docs/screenshots/agreement.png" width="24%" alt="用户协议">
  <img src="docs/screenshots/language.png" width="24%" alt="语言切换">
  <img src="docs/screenshots/about-en.png" width="24%" alt="英文界面">
  <img src="docs/screenshots/perf.png" width="24%" alt="性能自检">
  <img src="docs/screenshots/levels.png" width="24%" alt="三档画质">
</p>

<p align="left">
  <img src="docs/screenshots/ticket-checkin.png" width="24%" alt="检票·登机牌">
  <img src="docs/screenshots/ticket-torn.png" width="24%" alt="撕下副票">
  <img src="docs/screenshots/ticket-done.png" width="24%" alt="存根已撕下">
  <img src="docs/screenshots/ticket-box.png" width="24%" alt="集票箱">
  <img src="docs/screenshots/form-recognize.png" width="24%" alt="图片识别乘坐信息">
</p>

<p align="left">
  <img src="docs/screenshots/navdock.png" width="24%" alt="底部导航栏">
  <img src="docs/screenshots/navdock-dark.png" width="24%" alt="底部导航栏·深色">
  <img src="docs/screenshots/share-styles.png" width="24%" alt="分享样式">
  <img src="docs/screenshots/share-ocean.png" width="24%" alt="分享卡片·深蓝航线">
  <img src="docs/screenshots/share-paper.png" width="24%" alt="分享卡片·纸白极简">
</p>

图标是一只定位针，下方是用一串由大渐小的圆点铺出的路线——走过的路，和还没走完的路。

界面采用 iOS 26 液态玻璃（Liquid Glass）风格：通透渐变、镜面高光、底部内阴影、边缘环境色折射、缓存噪点纹理、顶边锐利高光、覆盖反射层，顶档另有边缘色散（红/青 1px 偏移）与缓慢扫光；自研超椭圆连续圆角，背景为蓝/紫/薄荷/暖橙四色径向光晕。

玻璃强度按设备能力分三档（精致 / 均衡 / 流畅），首次运行会实测帧率给出推荐值，随时可在「我的 → 画质与流畅度」修改。

底部标签栏按 FlClash（`prism_ui` NavigationDock）的 iOS 26 规格一比一复刻：62dp 高、21dp 侧边距、28dp 图标、10sp 标签、四个内边距，选中项是一枚比格宽多 4dp 的药丸透镜。按下时整条膨胀约 5.8%、透镜抬升 8dp 并放大 16%（连同里面的图标文字），手指在条上左右拖动时透镜跟手滑动、越过两端有橡皮筋阻力、每跨一格触发一次触感，快速切换时透镜按速度横向拉伸、纵向压扁（果冻），顶档还会在指尖位置亮起一圈柔光。

## 功能

- **航班 / 火车双模式记录** —— 航班号或车次、日期、起降时刻、备注，点击编辑、垃圾桶删除
- **联网自动识别航线** —— 输入航班号（如 MU5103）或车次（如 G1），出发地和目的地自动填好
- **图片识别乘坐信息** —— 选一张登机牌 / 12306 截图 / 车票照片，端侧 OCR 读出车次或航班号、日期、时刻、起终点与座位并自动填表；模型随包离线、图片不上传
- **按日期的航班排班** —— 查询时带上日期，调图后换机场也能查准；同时带出计划起降时刻、航站楼，红眼航班自动标「次日 +1」
- **行程照片（只存本机）** —— 机场、车站、登机牌随手拍，支持多图、点开大图、随手删除；照片不上传、不云同步、不进备份
- **高铁按实际区间记录** —— 列出车次全部经停站（含到发时刻），自选上车站与下车站
- **足迹总览** —— 高德地图真实底图上绘制航班线与铁路线，境内坐标按 GCJ-02 纠偏，统计行程段数、城市数、总里程
- **云端同步** —— 免注册，按设备 ID 双向合并，换手机不丢数据
- **WebDAV 备份** —— 备份到自己的坚果云 / Nextcloud / 群晖，完整 JSON、带时间戳多版本，支持手动与每日自动备份
- **足迹分享卡片** —— 四种样式（深蓝航线 / 午夜金线 / 纸白极简 / 日落暖霞），实时预览后再分享
- **丝滑转场** —— 标签切换按方向推移淡入，子页推入返回、弹窗浮出，卡片按压缩放，列表增删平滑让位；流畅档自动退化为纯淡入
- **iOS 26 悬浮标签栏** —— 按 FlClash 规格复刻：药丸透镜跟手滑动、按下抬升放大、果冻形变、指尖光晕、逐格触感
- **检票 · 撕副票** —— 还没出发的行程可以拉出一张登机牌：右滑撕下存根，正票缩小落进集票箱，全程跟手、逐格触感
- **集票箱** —— 主页标题下常驻入口，撕下来的票根按 id 稳定倾斜地贴成一面墙，带票号、撕口与收藏日期，点开可以取回重新检票
- **按月自动分组** —— 列表顶部是玻璃月份标签，同一个月内的行程归在一起，滚到哪个月一眼就知道
- **就地搜索** —— 点标题右侧的放大镜，按站名、航班号、车次或日期筛，边打边筛
- **长按不再误删** —— 卡片右上角的菜单里才有删除，且会先弹确认；出发地与目的地分两行排布，长站名不再被截断
- **性能自检** —— 首次运行用 Choreographer 采帧实测动画帧率，结合 CPU 核数/主频/内存推荐画质档位，结果只存本机
- **应用内版本更新** —— 读取 GitHub Releases 检查新版本，玻璃弹窗展示更新日志，一键跳转下载
- **首次启动用户协议** —— 未同意前不进入主界面、不发起任何联网请求；协议可随时在「我的」页复看
- **关于与作者** —— 版本号、两位作者（开发 / UI 设计）的主页、仓库地址、开源许可与问题反馈入口
- **中英双语** —— 「我的 → 语言」一键切换简体中文 / English，界面即时生效、无需重启，选择会持久保存
- **完全离线可用** —— Room 本地数据库，断网照常记录查看
- **深色模式** —— 黑玻璃质感自动适配系统主题

## 检票 · 撕票 · 集票箱

行程如果还没出发，它在列表里会多一枚「待检票」小票根。点进去是一张按行程生成的登机牌 / 车票：

- 左边正票、右边副票，中间一条齿孔撕线；票号、条码、站名缩写都由行程 id 稳定派生，同一条行程每次打开长得一模一样
- 按住副票往右拖，纸会跟手走、撕线处的锯齿随进度长出来，越过 55%（或者拖动一段后快速一甩）就判定为撕开
- 松手后副票带着旋转飞出屏幕，正票缩小、下落，掉进底部那只开了口的集票箱，落定时触发一次触感
- 撕过的行程在列表里显示票号，可随时从「集票箱」里取回，重新变回待检票

| 细节 | 做法 |
|---|---|
| 撕口形状 | 自绘 `TicketPieceShape`：外侧三角圆角、内侧锯齿，振幅为 0 时两片严丝合缝拼成一张整卡 |
| 拖动 | `awaitEachGesture` + `VelocityTracker`；越过 1.15 倍副票宽度后加阻尼，像拉一根有弹性的纸 |
| 落点 | 正票与箱口的位置在布局阶段实测，用真实距离算位移，不写死 dp |
| 票根墙 | 两列网格，每张按 `id` 哈希稳定倾斜 ±2.4°，撕过的那一侧保留锯齿 |
| 数据 | 行程表新增 `tornAt`（0 表示未撕），数据库升到 v3，旧备份恢复时自动补 0 |

## 技术栈

| 层次 | 选型 |
|---|---|
| 语言 / UI | Kotlin + Jetpack Compose（Material 3） |
| 本地存储 | Room 2.6.1（KSP 注解处理） |
| 网络 | Retrofit 2.11 + OkHttp 4.12 + Gson |
| 地图 | 高德瓦片（境内）+ Esri（境外），osmdroid 6.1.18 渲染，免 API Key |
| 导航 | navigation-compose |
| 图片识别 | ML Kit 中文文字识别（端侧，随包） |
| UI 快照测试 | Paparazzi 1.3.4 |
| 桌面版 | Electron 33（原生 ES 模块，无框架）+ electron-builder |

工程结构：

```
app/src/main/java/cn/traveljournal/app/
├── MainActivity.kt              主框架 + 路由 + 全局转场
├── data/
│   ├── local/                   Room 实体、DAO、数据库
│   ├── remote/                  Retrofit 接口 + GitHub 版本检查
│   ├── Prefs.kt                 协议同意状态、版本检查缓存
│   ├── PerfProfile.kt           画质档位、设备探测与自检推荐
│   ├── WebDav.kt                WebDAV 配置、客户端、PROPFIND 解析
│   ├── BackupService.kt         备份导出与合并恢复
│   ├── SecretBox.kt             密码的 Keystore AES-GCM 加密
│   ├── PhotoStore.kt            照片压缩落盘与缩略图解码（仅本机）
│   ├── TripJson.kt              旧备份/旧同步数据的字段补齐
│   ├── Ticket.kt                票根逻辑：可撕判定、票号/条码/站名缩写、撕票阈值
│   └── TripRepository.kt        仓库层（本地 + 云端 + 照片）
└── ui/
    ├── Theme.kt                 主题与配色
    ├── TripListScreen.kt        行程列表
    ├── TripEditScreen.kt        新增/编辑 + 经停站选择器
    ├── OverviewScreen.kt        地图总览
    ├── AgreementScreen.kt       用户协议（首次启动门禁）
    ├── AboutScreen.kt           我的：版本更新 / 作者 / 条款
    ├── BackupScreen.kt          WebDAV 备份配置与恢复
    ├── ShareCard.kt             分享卡片绘制（四种样式）
    ├── ShareSheet.kt            分享面板：样式选择 + 实时预览
    ├── PhotoUi.kt               照片缩略图与全屏查看
    ├── TimeUtil.kt              HH:mm 输入校验与补零
    ├── i18n/Strings.kt          中英文案表 + LocalStrings
    ├── ticket/
    │   ├── TicketArt.kt         票面纸张、撕口形状、条码、票根图标与集票箱插画
    │   ├── BoardingPass.kt      可撕的登机牌 / 车票
    │   ├── TicketTearSheet.kt   检票面板：手势、甩飞、落入票箱
    │   └── TicketBoxView.kt     集票箱：票根墙与空状态
    └── glass/
        ├── Glass.kt             液态玻璃组件库（三档画质）
        └── NavDock.kt           iOS 26 悬浮标签栏（FlClash 规格复刻）
tools/
└── build_icons.py               图标生成脚本（自适应图标 + 各密度回退 + 单色层）
```

## 构建

环境要求：JDK 17+、Android SDK Platform 34、Build-Tools 34.0.0。

```bash
# 1. 指定 SDK 路径（或直接用 Android Studio 打开，会自动生成）
echo "sdk.dir=/your/path/to/android-sdk" > local.properties

# 2. 编译 Debug 包
./gradlew :app:assembleDebug
# 产物：app/build/outputs/apk/debug/app-debug.apk

# 3. 重新生成 UI 预览截图（Paparazzi）
./gradlew :app:recordPaparazziDebug
# 产物：app/src/test/snapshots/images/
```

用 Android Studio 打开：`File → Open` 选择项目根目录，等待 Gradle Sync 完成后直接运行。

## 桌面版（Windows）

<p align="left">
  <img src="docs/screenshots/desktop-list.png" width="72%" alt="桌面版行程列表">
</p>

功能和手机版对齐：列表（按月分组、搜索、全部 / 待检票 / 集票箱）、新增编辑、检票撕票、集票箱、概览统计、分享海报（四套配色 1080×1440）、备份导入导出、中英切换、深浅色。

两端数据互通两条路：

- **备份文件**：手机「设置 → 数据 → 导出备份」得到 `traveljournal-*.json`，电脑端「设置 → 数据 → 导入备份」，反向同理
- **WebDAV 自动同步**：两边填同一个坚果云 / Nextcloud 账号，按行程 `id` 合并、`updatedAt` 新的胜出，各自独有的行程都不会丢

票号用的是 Java `String.hashCode`，在桌面端按 `Math.imul` 重写了一份，所以同一条行程在手机和电脑上显示的 `#216180` 一致。

安装包在 [Releases](https://github.com/xiaomingtx2012/TravelJournal/releases) 里下载：`TravelJournal-Desktop-1.0.0-Setup.exe`（GitHub 会剥离中文资产名，装好后程序叫「行程足迹」），装到当前用户目录，不需要管理员权限。

从源码构建（Linux / macOS / Windows 均可，**不需要 wine**）：

```bash
cd desktop
npm install
npm start          # 开发运行
npm run dist:win   # 打 Windows 安装包，产物在 desktop/dist/
```

`dist:win` 走 `tools/build-win.sh` 四步：生成图标 → `electron-builder --dir` 出 `win-unpacked` → `tools/patch_exe.mjs`（resedit）把图标与版本信息写进 exe → Linux 版 `makensis` 编译 NSIS 安装包。细节见 [`desktop/README.md`](desktop/README.md)。

## 后端服务

联网功能依赖同仓库配套的 Node.js 服务，提供三个接口：

| 接口 | 用途 |
|---|---|
| `GET /api/places?q=&type=` | 机场/车站关键词搜索（内置 50+ 机场、100+ 车站） |
| `GET /api/flight/search?no=&date=` | 按日期查航班排班：起降机场、时刻、航站楼（FlightStats，最近一周）；更早/未来日期回退 adsbdb 的近期航线 |
| `GET /api/train/stops?no=&date=` | 车次全部经停站（数据源 12306，小站坐标经 OSM 地理编码补全并缓存） |
| `GET /api/sync` / `POST /api/sync` | 行程云端同步 |

服务地址在 `app/build.gradle.kts` 中配置：

```kotlin
buildConfigField("String", "API_BASE_URL", "\"https://your-server.example.com/\"")
buildConfigField("String", "API_SHARE_CODE", "\"YOUR_SHARE_CODE\"")
```

> 仓库默认指向作者自建的演示服务，仅用于体验。长期使用请自建部署：`npm install && PORT=8080 node server.js`。

## 照片与隐私

- 照片通过系统相册选择器导入（`PickMultipleVisualMedia`），**不申请存储权限**，也不读整个相册
- 导入时按最长边 1600px、JPEG 88% 重新编码，落在应用私有目录 `files/photos`，卸载即清除
- 照片独立存在 `trip_photos` 表，**不进入云同步、不进入 WebDAV 备份**；换设备需要重新添加
- 取消新建行程时会把刚导入的照片一并删掉，云同步删掉记录后也会清理孤儿照片

## 说明

- 航班按日期查询依赖 FlightStats 的公开排班（约最近一周），更早或更远的日期会回退到 adsbdb 的近期航线，界面会提示「该日期暂无排班数据」，此时起降机场与时刻请手动核对
- 车站/机场坐标统一为 WGS-84，绘制到高德底图前已按 GCJ-02 纠偏，境内落点误差由原来的 300~600 米降到数十米；跨境航段两侧使用不同网格，接缝处会有轻微错位，属正常现象
- 云端同步仅以随机设备 ID 标识，不收集任何个人身份信息

## 版本更新机制

应用通过 `https://api.github.com/repos/xiaomingtx2012/TravelJournal/releases/latest` 读取最新正式版：

- 进入「我的」页自动检查，结果缓存 6 小时（GitHub 未认证接口限 60 次/小时/IP）
- 用语义化版本逐段比较 `tag_name` 与本机 `versionName`，高于当前版本才提示
- 弹窗展示 Release 说明（自动把 Markdown 的 `#` 标题、`-` 列表转成小标题与条目），「下载更新」直接打开 APK 资产直链
- 发布新版本只需在 GitHub 打一个更高版本的 Release 并附上 APK，客户端即可感知

## WebDAV 备份

数据可以完整备份到你自己的网盘，不依赖本项目的服务端。「我的 → WebDAV 备份」填入四项即可：

| 服务 | 服务器地址 | 备注 |
|---|---|---|
| 坚果云 | `https://dav.jianguoyun.com/dav/` | 密码必须在「账户信息 → 安全选项 → 添加应用」生成第三方应用密码，用登录密码会返回 401 |
| Nextcloud | `https://域名/remote.php/dav/files/用户名/` | 用户名要同时写进地址和账号栏 |
| 群晖 | `http://内网IP:5005/` | 套件中心安装 WebDAV Server 后启用 |

实现要点：

- 只依赖标准 WebDAV 动词（`PROPFIND` / `MKCOL` / `PUT` / `GET`），没有引入第三方 SDK
- 备份为明文 JSON（`traveljournal-年月日-时分秒.json`），每份带时间戳，可回退到任意历史版本
- 恢复采用合并策略：按 `id` 取 `updatedAt` 较新的一份，**不会删除本机已有行程**
- 目录不存在时自动逐级 `MKCOL`
- 密码用 Android Keystore 里的 AES-GCM 密钥加密后存储，密钥不可导出
- 可开启「每天自动备份」：每次启动检查，距上次超过 24 小时则静默上传一份

协议层有 6 个单元测试（`WebDavTest.kt`，用 MockWebServer 模拟服务器），覆盖目录拼接、PROPFIND 解析与排序、PUT 上传、409 自动建目录重试、401 错误翻译。

```bash
./gradlew :app:testDebugUnitTest --tests "cn.traveljournal.app.WebDavTest"
```

## 多语言

界面文案集中在 `ui/i18n/Strings.kt` 的 `Strings` 接口里，`ZhStrings` / `EnStrings` 两个实现分别对应简体中文与英文：

- 切换语言时由 `CompositionLocalProvider(LocalStrings provides stringsFor(lang))` 触发重组，不重建 Activity，页面不会闪一下、也不会丢失滚动位置
- 语言偏好存在 `SharedPreferences`（`Prefs.language`），默认简体中文
- 数据层（WebDAV 错误提示、备份文件校验）用 `tr("中文", "English")` 取当前语言，保证 toast 与状态行也跟着切换
- 若后续要加第三种语言：新增一个 `Strings` 实现，再在 `AppLanguage` 里加一项即可，编译器会提示所有未实现的文案

> 注意：车次、车站、机场名称来自 12306 / OpenStreetMap 的原始数据，语言切换只影响界面文案，不改写这些地名。

## 作者

| 角色 | 作者 | 主页 |
|---|---|---|
| 开发 · Android / Kotlin | xiaomingtx2012 | [@xiaomingtx2012](https://github.com/xiaomingtx2012) |
| UI 设计 · 界面与视觉 | 15018159913-hash | [@15018159913-hash](https://github.com/15018159913-hash) |

- 问题反馈：[Issues](https://github.com/xiaomingtx2012/TravelJournal/issues)
- 版本历史：[Releases](https://github.com/xiaomingtx2012/TravelJournal/releases)

## License

[MIT](LICENSE)
