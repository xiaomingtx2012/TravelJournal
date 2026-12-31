'use strict'

/**
 * 行程足迹 · 桌面版主进程。
 *
 * 只做四件事：开窗口、管本地文件、跑 WebDAV、把结果交给渲染进程。
 * 所有网络与磁盘操作都在这里，渲染进程拿不到 Node 权限。
 */

const { app, BrowserWindow, ipcMain, dialog, shell, safeStorage, protocol, net } = require('electron')
const path = require('path')
const fs = require('fs')
const crypto = require('crypto')
const { pathToFileURL } = require('url')

const USER_DIR = app.getPath('userData')
const DATA_FILE = path.join(USER_DIR, 'trips.json')
const SETTINGS_FILE = path.join(USER_DIR, 'settings.json')
const PHOTO_DIR = path.join(USER_DIR, 'photos')
const PHOTOS_FILE = path.join(USER_DIR, 'photos.json')

/* ---------------- 本地文件 ---------------- */

function readJson(file, fallback) {
  try {
    return JSON.parse(fs.readFileSync(file, 'utf8'))
  } catch {
    return fallback
  }
}

function writeJson(file, value) {
  fs.mkdirSync(path.dirname(file), { recursive: true })
  // 先写临时文件再改名：中途断电不会把原数据写成半截
  const tmp = file + '.tmp'
  fs.writeFileSync(tmp, JSON.stringify(value, null, 2), 'utf8')
  fs.renameSync(tmp, file)
}

function loadData() {
  const raw = readJson(DATA_FILE, null)
  if (raw && Array.isArray(raw.trips)) {
    return {
      deviceId: raw.deviceId || crypto.randomUUID(),
      trips: raw.trips
    }
  }
  return { deviceId: crypto.randomUUID(), trips: [] }
}

function saveData(data) {
  writeJson(DATA_FILE, {
    version: 1,
    app: 'TravelJournal',
    deviceId: data.deviceId,
    trips: data.trips
  })
}

/* ---------------- 设置（密码加密存放） ---------------- */

const DEFAULT_SETTINGS = {
  lang: 'zh',
  theme: 'auto',
  quality: 'balanced',
  webdav: {
    server: '',
    user: '',
    passwordEnc: '',
    folder: 'TravelJournal',
    autoDaily: false,
    lastBackupAt: 0,
    lastBackupName: ''
  }
}

function loadSettings() {
  const s = readJson(SETTINGS_FILE, {})
  return {
    ...DEFAULT_SETTINGS,
    ...s,
    webdav: { ...DEFAULT_SETTINGS.webdav, ...(s.webdav || {}) }
  }
}

function saveSettings(s) {
  writeJson(SETTINGS_FILE, s)
}

function seal(text) {
  if (!text) return ''
  try {
    if (safeStorage.isEncryptionAvailable()) {
      return 'enc:' + safeStorage.encryptString(text).toString('base64')
    }
  } catch {
    /* 降级到明文，至少别丢配置 */
  }
  return 'raw:' + Buffer.from(text, 'utf8').toString('base64')
}

function unseal(value) {
  if (!value) return ''
  try {
    if (value.startsWith('enc:')) {
      return safeStorage.decryptString(Buffer.from(value.slice(4), 'base64'))
    }
    if (value.startsWith('raw:')) {
      return Buffer.from(value.slice(4), 'base64').toString('utf8')
    }
  } catch {
    return ''
  }
  return value
}

function publicSettings() {
  const s = loadSettings()
  return {
    lang: s.lang,
    theme: s.theme,
    quality: s.quality,
    webdav: {
      server: s.webdav.server,
      user: s.webdav.user,
      folder: s.webdav.folder,
      autoDaily: !!s.webdav.autoDaily,
      lastBackupAt: s.webdav.lastBackupAt || 0,
      lastBackupName: s.webdav.lastBackupName || '',
      hasPassword: !!s.webdav.passwordEnc
    }
  }
}

/* ---------------- WebDAV ---------------- */

const PROPFIND_BODY = `<?xml version="1.0" encoding="utf-8"?>
<d:propfind xmlns:d="DAV:"><d:prop>
<d:getcontentlength/><d:getlastmodified/><d:resourcetype/>
</d:prop></d:propfind>`

function davTarget() {
  const w = loadSettings().webdav
  const server = (w.server || '').trim().replace(/\/+$/, '')
  const folder = (w.folder || '').trim().replace(/^\/+|\/+$/g, '')
  const dirPath = folder ? `/${folder}/` : '/'
  return {
    server,
    dirPath,
    dirUrl: server + dirPath,
    fileUrl: (name) => server + dirPath + name,
    auth: 'Basic ' + Buffer.from(`${w.user}:${unseal(w.passwordEnc)}`, 'utf8').toString('base64'),
    ready: !!(server && w.user && unseal(w.passwordEnc))
  }
}

function humanError(code) {
  const zh = (s) => s
  if (code === 401) return zh('用户名或密码错误（坚果云请用「应用密码」）')
  if (code === 403) return zh('没有访问权限，检查账号对该目录的授权')
  if (code === 404) return zh('路径不存在')
  if (code === 405) return zh('服务器不支持该操作（可能不是 WebDAV 地址）')
  if (code === 409) return zh('目录缺失')
  if (code === 507) return zh('云端空间不足')
  if (code >= 500) return zh(`服务器内部错误（${code}）`)
  return zh(`请求失败（HTTP ${code}）`)
}

async function davFetch(url, options = {}) {
  const t = davTarget()
  const res = await fetch(url, {
    ...options,
    headers: {
      Authorization: t.auth,
      ...(options.headers || {})
    },
    signal: AbortSignal.timeout(25000)
  })
  return res
}

async function ensureFolder() {
  const t = davTarget()
  const segs = t.dirPath.split('/').filter(Boolean)
  let cur = ''
  for (const seg of segs) {
    cur += '/' + seg
    try {
      await davFetch(t.server + cur, { method: 'MKCOL' })
    } catch {
      /* 已存在就忽略 */
    }
  }
}

function parseList(xml) {
  const out = []
  const blocks = [...xml.matchAll(/<(?:[\w.-]+:)?response[^>]*>([\s\S]*?)<\/(?:[\w.-]+:)?response>/g)]
  for (const b of blocks) {
    const block = b[1]
    const href = block.match(/<(?:[\w.-]+:)?href[^>]*>([\s\S]*?)<\/(?:[\w.-]+:)?href>/)?.[1]?.trim()
    if (!href) continue
    let decoded = href
    try { decoded = decodeURIComponent(href) } catch { /* 保留原样 */ }
    const name = decoded.replace(/\/+$/, '').split('/').pop()
    if (!name || !name.toLowerCase().endsWith('.json')) continue
    const size = Number(block.match(/<(?:[\w.-]+:)?getcontentlength[^>]*>(\d+)</)?.[1] || 0)
    const modifiedText = block.match(/<(?:[\w.-]+:)?getlastmodified[^>]*>([\s\S]*?)</)?.[1]?.trim()
    const modified = modifiedText ? Date.parse(modifiedText) || 0 : 0
    out.push({ name, size, modified })
  }
  return out.sort((a, b) => b.modified - a.modified)
}

async function davTest() {
  const t = davTarget()
  if (!t.ready) throw new Error('请先填写服务器、用户名和密码')
  const res = await davFetch(t.dirUrl, {
    method: 'PROPFIND',
    headers: { Depth: '0', 'Content-Type': 'application/xml; charset=utf-8' },
    body: PROPFIND_BODY
  })
  if (res.ok) return '连接成功，目录已就绪'
  if (res.status === 404) {
    await ensureFolder()
    return `连接成功，已创建目录 ${t.dirPath}`
  }
  throw new Error(humanError(res.status))
}

async function davList() {
  const t = davTarget()
  if (!t.ready) throw new Error('WebDAV 还没配置')
  const res = await davFetch(t.dirUrl, {
    method: 'PROPFIND',
    headers: { Depth: '1', 'Content-Type': 'application/xml; charset=utf-8' },
    body: PROPFIND_BODY
  })
  if (!res.ok) throw new Error(humanError(res.status))
  return parseList(await res.text())
}

async function davDownload(name) {
  const t = davTarget()
  const res = await davFetch(t.fileUrl(name), { method: 'GET' })
  if (!res.ok) throw new Error(humanError(res.status))
  return res.text()
}

async function davUpload(name, content) {
  const t = davTarget()
  const put = () => davFetch(t.fileUrl(name), {
    method: 'PUT',
    headers: { 'Content-Type': 'application/json; charset=utf-8' },
    body: content
  })
  let res = await put()
  if (res.status === 404 || res.status === 409) {
    await ensureFolder()
    res = await put()
  }
  if (!res.ok) throw new Error(humanError(res.status))
}

function stampName(now = Date.now()) {
  const d = new Date(now)
  const p = (n) => String(n).padStart(2, '0')
  return `traveljournal-${d.getFullYear()}${p(d.getMonth() + 1)}${p(d.getDate())}-${p(d.getHours())}${p(d.getMinutes())}${p(d.getSeconds())}.json`
}

/* 备份 / 恢复：格式与手机端一致，互相能读 */
function buildBackup(data) {
  return JSON.stringify({
    version: 1,
    app: 'TravelJournal',
    deviceId: data.deviceId,
    exportedAt: Date.now(),
    trips: data.trips
  }, null, 2)
}

/** 兼容旧备份：缺字段补默认值，id 为空的丢掉 */
function sanitizeTrips(list) {
  const strFields = ['id', 'type', 'number', 'fromName', 'toName', 'date', 'note',
    'departTime', 'arriveTime', 'fromTerminal', 'toTerminal']
  const out = []
  for (const raw of Array.isArray(list) ? list : []) {
    if (!raw || typeof raw !== 'object') continue
    const t = { ...raw }
    for (const k of strFields) if (typeof t[k] !== 'string') t[k] = ''
    for (const k of ['fromLat', 'fromLng', 'toLat', 'toLng']) {
      t[k] = Number.isFinite(Number(t[k])) ? Number(t[k]) : 0
    }
    t.arriveDayOffset = Number.isFinite(Number(t.arriveDayOffset)) ? Number(t.arriveDayOffset) : 0
    t.updatedAt = Number.isFinite(Number(t.updatedAt)) ? Number(t.updatedAt) : 0
    t.tornAt = Number.isFinite(Number(t.tornAt)) ? Number(t.tornAt) : 0
    if (!t.id) continue
    out.push(t)
  }
  return out
}

/** 同 id 取 updatedAt 更新的那份，本机独有的保留 */
function mergeTrips(local, incoming) {
  const map = new Map(local.map((t) => [t.id, t]))
  for (const t of incoming) {
    const cur = map.get(t.id)
    if (!cur || (t.updatedAt || 0) > (cur.updatedAt || 0)) map.set(t.id, t)
  }
  return [...map.values()].sort((a, b) => (b.date || '').localeCompare(a.date || ''))
}

/* ---------------- 自定义协议 ---------------- */

/**
 * 页面走 app:// 而不是 file://：ES 模块在 file:// 下会被 CORS 拦住，
 * 而且有真实 origin 之后 CSP 的 'self' 才有意义。
 * 照片走 media://，只允许读数据目录里的文件。
 */
protocol.registerSchemesAsPrivileged([
  { scheme: 'app', privileges: { standard: true, secure: true, supportFetchAPI: true } },
  { scheme: 'media', privileges: { standard: true, secure: true, supportFetchAPI: true, stream: true } }
])

function registerProtocols() {
  const rendererRoot = path.join(__dirname, 'renderer')
  protocol.handle('app', async (request) => {
    const url = new URL(request.url)
    const rel = decodeURIComponent(url.pathname)
    const target = path.normalize(path.join(rendererRoot, rel))
    if (!target.startsWith(rendererRoot)) return new Response('forbidden', { status: 403 })
    const res = await net.fetch(pathToFileURL(target).toString())
    // 本地文件不做缓存，避免升级后仍跑旧版渲染资源
    const headers = new Headers(res.headers)
    headers.set('cache-control', 'no-store')
    return new Response(res.body, { status: res.status, headers })
  })

  protocol.handle('media', (request) => {
    const url = new URL(request.url)
    const file = decodeURIComponent(url.searchParams.get('p') || '')
    const allowed = [PHOTO_DIR, USER_DIR]
    if (!file || !allowed.some((root) => path.normalize(file).startsWith(root))) {
      return new Response('forbidden', { status: 403 })
    }
    return net.fetch(pathToFileURL(file).toString())
  })
}

/* ---------------- 窗口 ---------------- */

let win = null

function createWindow() {
  win = new BrowserWindow({
    width: 1200,
    height: 840,
    minWidth: 1000,
    minHeight: 680,
    backgroundColor: '#F2F6FF',
    title: '行程足迹',
    autoHideMenuBar: true,
    icon: path.join(__dirname, 'icon.png'),
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false,
      spellcheck: false
    }
  })
  win.removeMenu()
  win.loadURL('app://bundle/index.html')
  // 外链一律用系统浏览器打开，不在应用里跳走
  win.webContents.setWindowOpenHandler(({ url }) => {
    if (/^https?:/.test(url)) shell.openExternal(url)
    return { action: 'deny' }
  })
}

app.whenReady().then(() => {
  registerProtocols()
  createWindow()
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow()
  })
})

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit()
})

/* ---------------- IPC ---------------- */

ipcMain.handle('app:init', () => {
  const data = loadData()
  return {
    ...data,
    photos: readJson(PHOTOS_FILE, {}),
    settings: publicSettings(),
    version: app.getVersion()
  }
})

/* 照片只存本地：备份和云端同步都不带图片，避免把几 MB 的二进制塞进 JSON */
ipcMain.handle('photos:all', () => readJson(PHOTOS_FILE, {}))

ipcMain.handle('photos:set', (_e, tripId, list) => {
  const map = readJson(PHOTOS_FILE, {})
  if (Array.isArray(list) && list.length) map[tripId] = list
  else delete map[tripId]
  writeJson(PHOTOS_FILE, map)
  return true
})

ipcMain.handle('trips:save', (_e, trips) => {
  const data = loadData()
  data.trips = sanitizeTrips(trips)
  saveData(data)
  return true
})

ipcMain.handle('settings:save', (_e, patch) => {
  const s = loadSettings()
  if (patch.lang) s.lang = patch.lang
  if (patch.theme) s.theme = patch.theme
  if (patch.quality) s.quality = patch.quality
  if (patch.webdav) {
    const w = patch.webdav
    if (typeof w.server === 'string') s.webdav.server = w.server.trim()
    if (typeof w.user === 'string') s.webdav.user = w.user.trim()
    if (typeof w.folder === 'string') s.webdav.folder = w.folder.trim() || 'TravelJournal'
    if (typeof w.autoDaily === 'boolean') s.webdav.autoDaily = w.autoDaily
    // 密码框留空表示「不改」，避免每次保存设置都把密码清掉
    if (typeof w.password === 'string' && w.password.length > 0) {
      s.webdav.passwordEnc = seal(w.password)
    }
    if (w.clearPassword) s.webdav.passwordEnc = ''
  }
  saveSettings(s)
  return publicSettings()
})

ipcMain.handle('webdav:test', async () => {
  try {
    return { ok: true, message: await davTest() }
  } catch (e) {
    return { ok: false, message: e.message || String(e) }
  }
})

ipcMain.handle('webdav:list', async () => {
  try {
    return { ok: true, files: await davList() }
  } catch (e) {
    return { ok: false, message: e.message || String(e) }
  }
})

ipcMain.handle('webdav:backup', async () => {
  try {
    const data = loadData()
    const name = stampName()
    await davUpload(name, buildBackup(data))
    const s = loadSettings()
    s.webdav.lastBackupAt = Date.now()
    s.webdav.lastBackupName = name
    saveSettings(s)
    return { ok: true, name, count: data.trips.length, at: s.webdav.lastBackupAt }
  } catch (e) {
    return { ok: false, message: e.message || String(e) }
  }
})

ipcMain.handle('webdav:restore', async (_e, name) => {
  try {
    const text = await davDownload(name)
    let parsed
    try {
      parsed = JSON.parse(text)
    } catch {
      return { ok: false, message: '备份文件不是有效的 JSON' }
    }
    const incoming = sanitizeTrips(parsed?.trips)
    if (!incoming.length) return { ok: false, message: '备份里没有可用的行程' }
    const data = loadData()
    const before = data.trips.length
    data.trips = mergeTrips(data.trips, incoming)
    saveData(data)
    return { ok: true, added: data.trips.length - before, total: data.trips.length, trips: data.trips }
  } catch (e) {
    return { ok: false, message: e.message || String(e) }
  }
})

/** 一键同步：拉最新一份云端备份合并，再把合并后的结果推上去 */
ipcMain.handle('sync:now', async () => {
  try {
    const t = davTarget()
    if (!t.ready) return { ok: false, message: '还没配置 WebDAV' }
    const files = await davList()
    let pulled = 0
    let data = loadData()
    if (files.length) {
      const text = await davDownload(files[0].name)
      const parsed = JSON.parse(text)
      const incoming = sanitizeTrips(parsed?.trips)
      const before = data.trips.length
      data.trips = mergeTrips(data.trips, incoming)
      pulled = data.trips.length - before
      saveData(data)
    }
    const name = stampName()
    await davUpload(name, buildBackup(data))
    const s = loadSettings()
    s.webdav.lastBackupAt = Date.now()
    s.webdav.lastBackupName = name
    saveSettings(s)
    return { ok: true, pulled, total: data.trips.length, name, trips: data.trips }
  } catch (e) {
    return { ok: false, message: e.message || String(e) }
  }
})

ipcMain.handle('backup:export', async () => {
  const now = new Date()
  const p = (n) => String(n).padStart(2, '0')
  const name = `traveljournal-${now.getFullYear()}${p(now.getMonth() + 1)}${p(now.getDate())}-${p(now.getHours())}${p(now.getMinutes())}${p(now.getSeconds())}.json`
  const r = await dialog.showSaveDialog(win, {
    title: '导出备份',
    defaultPath: path.join(app.getPath('documents'), name),
    filters: [{ name: '行程备份', extensions: ['json'] }]
  })
  if (r.canceled || !r.filePath) return { ok: false, canceled: true }
  const data = loadData()
  fs.writeFileSync(r.filePath, buildBackup(data), 'utf8')
  return { ok: true, path: r.filePath, count: data.trips.length }
})

ipcMain.handle('backup:import', async () => {
  const r = await dialog.showOpenDialog(win, {
    title: '导入备份',
    properties: ['openFile'],
    filters: [{ name: '行程备份', extensions: ['json'] }]
  })
  if (r.canceled || !r.filePaths.length) return { ok: false, canceled: true }
  try {
    const parsed = JSON.parse(fs.readFileSync(r.filePaths[0], 'utf8'))
    const incoming = sanitizeTrips(parsed?.trips)
    if (!incoming.length) return { ok: false, message: '这个文件里没有行程记录' }
    const data = loadData()
    const before = data.trips.length
    data.trips = mergeTrips(data.trips, incoming)
    saveData(data)
    return { ok: true, added: data.trips.length - before, total: data.trips.length, trips: data.trips }
  } catch (e) {
    return { ok: false, message: '文件读不出来：' + (e.message || e) }
  }
})

ipcMain.handle('poster:save', async (_e, dataUrl) => {
  const r = await dialog.showSaveDialog(win, {
    title: '保存分享卡片',
    defaultPath: path.join(app.getPath('pictures'), `travel-card-${Date.now()}.png`),
    filters: [{ name: 'PNG 图片', extensions: ['png'] }]
  })
  if (r.canceled || !r.filePath) return { ok: false, canceled: true }
  const base64 = String(dataUrl).replace(/^data:image\/png;base64,/, '')
  fs.writeFileSync(r.filePath, Buffer.from(base64, 'base64'))
  return { ok: true, path: r.filePath }
})

ipcMain.handle('photos:import', async () => {
  const r = await dialog.showOpenDialog(win, {
    title: '选择照片',
    properties: ['openFile', 'multiSelections'],
    filters: [{ name: '图片', extensions: ['jpg', 'jpeg', 'png', 'webp', 'bmp'] }]
  })
  if (r.canceled || !r.filePaths.length) return { ok: true, paths: [] }
  fs.mkdirSync(PHOTO_DIR, { recursive: true })
  const saved = []
  for (const src of r.filePaths) {
    const id = crypto.randomUUID()
    const ext = path.extname(src) || '.jpg'
    const dest = path.join(PHOTO_DIR, id + ext)
    fs.copyFileSync(src, dest)
    saved.push(dest)
  }
  return { ok: true, paths: saved }
})

ipcMain.handle('shell:open', (_e, url) => {
  if (/^https?:/.test(url)) shell.openExternal(url)
})

ipcMain.handle('app:reveal', () => {
  shell.openPath(USER_DIR)
})
