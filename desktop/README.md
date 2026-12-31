# 行程足迹 · Windows 桌面版

把手机上的行程搬到电脑：同样的数据格式、同样的票根，随手记、随手撕、随手导出一张海报。

## 安装

1. 运行安装包（GitHub Release 上的文件名是 `TravelJournal-Desktop-1.0.0-Setup.exe`，本地构建产物是 `行程足迹-1.0.0-安装包.exe`）
2. 选择安装目录（默认装到当前用户，不需要管理员权限）
3. 桌面 / 开始菜单会出现「行程足迹」

系统要求：Windows 10 1809 及以上（x64）。安装包 78 MB，装完约占 270 MB 磁盘。

## 和手机版互通

两条路，选一条就够：

**① 备份文件**

- 手机：设置 → 数据 → 导出备份，得到一个 `traveljournal-*.json`
- 电脑：设置 → 数据 → 导入备份
- 反向同理，电脑导出的备份手机也能直接导入

**② WebDAV 自动同步**（推荐）

手机上填过的坚果云 / Nextcloud 账号，在电脑「设置 → WebDAV 同步」里照抄一份：

| 字段 | 说明 |
| --- | --- |
| 服务器地址 | 例如 `https://dav.jianguoyun.com/dav/` |
| 用户名 / 密码 | 坚果云要填**应用密码**，不是登录密码 |
| 目录 | 默认 `TravelJournal`，不存在会自动创建 |

填好后点「测试连接」，通过后即可「立即备份 / 从云端恢复」。开启「每天自动备份」后，应用每隔一天会把本机数据推一份到云端。

同步是**按行程 id 合并**的：同一段行程保留 `updatedAt` 较新的那份，两台设备各自独有的行程都不会丢。

## 功能

- **行程列表**：按月份分组，搜索框支持站名 / 车次 / 日期；`全部` `待检票` `集票箱` 三种筛选
- **新增 / 编辑**：航班、火车两类，支持站点、日期时间、车次、座位备注、经纬度、照片
- **检票**：点「待检票」进入票根，按住右侧副票往右拖即可撕下，撕下的票根进入集票箱
- **概览**：总段数、总里程、飞行 / 火车次数、每月分布、最常走的路线
- **分享海报**：四种配色（深海航线 / 午夜金线 / 纸白极简 / 日落暖霞），导出 1080×1440 PNG
- **设置**：中英文切换、跟随系统 / 浅色 / 深色、三档画质（流畅会关掉背景模糊）

## 数据存放

| 内容 | 位置 |
| --- | --- |
| 行程数据 | `%APPDATA%\行程足迹\trips.json` |
| 设置（含加密后的 WebDAV 密码） | `%APPDATA%\行程足迹\settings.json` |
| 照片 | `%APPDATA%\行程足迹\photos\` |

在「设置 → 数据」里点「打开数据目录」可直接定位。WebDAV 密码用 Electron `safeStorage`（Windows DPAPI）加密后落盘，明文不写文件。

## 从源码运行

```bash
npm install
npm start          # 开发运行
npm run dist:win   # 打 Windows 安装包，产物在 dist/
```

`npm run dist:win` 走的是 `tools/build-win.sh`，四步：生成图标 → `electron-builder --dir` 出
`dist/win-unpacked` → `tools/patch_exe.mjs` 用 resedit 把图标和版本信息写进 exe → Linux 版
`makensis` 编译 NSIS 安装包。**全程不需要 wine**，Linux / macOS 上都能直接出 Windows 安装包。

图标由 `tools/make_icon.py`（需要 Pillow）生成：`build/icon.ico`（PNG 压缩，Windows 用）、
`build/icon-nsis.ico`（BMP 格式，NSIS 用）、`build/icon.png`。小尺寸 16/24/32 单独画了简化版，
避免缩小后糊成一团。
