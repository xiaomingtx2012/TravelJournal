/**
 * 行程足迹 · 桌面版渲染层。
 * 没有框架：状态变了就整页重画，数据量小，代码好读。
 */

import * as T from './lib/ticket.js'
import { t, setLang, lang, monthLabel } from './lib/i18n.js'
import { drawPoster, STYLES, gradientOf } from './lib/poster.js'

/* ---------------- 与主进程的连接 ---------------- */

const bridge = window.travel || null

/** 没有 Electron 桥时（浏览器里预览）用内存数据，方便调样式 */
const demoMode = !bridge

const store = {
  async init() {
    if (bridge) return bridge.init()
    return {
      deviceId: 'demo',
      settings: {
        lang: 'zh', theme: 'auto', quality: 'balanced',
        webdav: { server: '', user: '', folder: 'TravelJournal', autoDaily: false, lastBackupAt: 0, lastBackupName: '', hasPassword: false }
      },
      version: '1.0.0'
    }
  },
  async saveTrips(trips) {
    if (bridge) return bridge.saveTrips(trips)
    localStorage.setItem('tj.trips', JSON.stringify(trips))
  },
  async saveSettings(patch) {
    if (bridge) return bridge.saveSettings(patch)
    Object.assign(state.settings, patch)
    return state.settings
  }
}

/* ---------------- 状态 ---------------- */

const state = {
  trips: [],
  photos: {},
  settings: null,
  version: '1.0.0',
  view: 'trips',        // trips | stats | settings | box
  filter: 'all',        // all | upcoming
  query: '',
  searching: false,
  menu: null
}

const $ = (sel, root = document) => root.querySelector(sel)
const el = (tag, cls) => {
  const n = document.createElement(tag)
  if (cls) n.className = cls
  return n
}
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({
  '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
}[c]))

/* ---------------- 图标 ---------------- */

const ICONS = {
  plane: '<path d="M21 16v-2l-8-5V3.5a1.5 1.5 0 0 0-3 0V9l-8 5v2l8-2.5V19l-2 1.5V22l3.5-1 3.5 1v-1.5L13 19v-5.5L21 16z"/>',
  train: '<path d="M12 2c-4 0-7 1-7 5v9a3 3 0 0 0 3 3l-1.5 2v.5h2l1.5-2h4l1.5 2h2V19L16 19a3 3 0 0 0 3-3V7c0-4-3-5-7-5zm-5 5h10v6H7V7zm1.5 11a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3zm7 0a1.5 1.5 0 1 1 0-3 1.5 1.5 0 0 1 0 3z"/>',
  search: '<circle cx="11" cy="11" r="7" fill="none" stroke="currentColor" stroke-width="2"/><path d="m16.5 16.5 4 4" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
  share: '<path d="M18 16.1a3.4 3.4 0 0 0-2.4 1l-5.6-3.3c.1-.3.1-.6.1-.9s0-.6-.1-.9l5.5-3.2A3.4 3.4 0 1 0 15 6.5l-5.6 3.3a3.5 3.5 0 1 0 0 5.4L15 18.5a3.4 3.4 0 1 0 3-2.4z"/>',
  sync: '<path d="M12 4V1L8 5l4 4V6a6 6 0 0 1 5.2 9l1.5 1.5A8 8 0 0 0 12 4zm0 14a6 6 0 0 1-5.2-9L5.3 7.5A8 8 0 0 0 12 20v3l4-4-4-4v3z"/>',
  plus: '<path d="M11 5h2v6h6v2h-6v6h-2v-6H5v-2h6z"/>',
  more: '<circle cx="12" cy="5" r="1.8"/><circle cx="12" cy="12" r="1.8"/><circle cx="12" cy="19" r="1.8"/>',
  ticket: '<path d="M3 7a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2v3a2 2 0 0 0 0 4v3a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-3a2 2 0 0 0 0-4V7zm11-2v14" fill="none" stroke="currentColor" stroke-width="2"/><path d="M14 5v14" stroke="currentColor" stroke-width="2" stroke-dasharray="2 3"/>',
  close: '<path d="m6 6 12 12M18 6 6 18" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
  chevron: '<path d="m9 6 6 6-6 6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  back: '<path d="m15 6-6 6 6 6" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  grip: '<path d="m8 5 8 7-8 7" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>',
  check: '<path d="m5 13 4 4L19 7" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"/>',
  pin: '<path d="M12 2a7 7 0 0 0-7 7c0 5 7 13 7 13s7-8 7-13a7 7 0 0 0-7-7zm0 9.5A2.5 2.5 0 1 1 12 6a2.5 2.5 0 0 1 0 5.5z"/>',
  chart: '<path d="M4 20h16M7 20v-6M12 20V8M17 20v-9" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round"/>',
  gear: '<path d="M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8zm8.4 4a8.4 8.4 0 0 0-.1-1.2l2-1.6-2-3.4-2.4 1a8 8 0 0 0-2-1.2L15.4 3h-4l-.5 2.6a8 8 0 0 0-2 1.2l-2.4-1-2 3.4 2 1.6a8.4 8.4 0 0 0 0 2.4l-2 1.6 2 3.4 2.4-1a8 8 0 0 0 2 1.2l.5 2.6h4l.5-2.6a8 8 0 0 0 2-1.2l2.4 1 2-3.4-2-1.6c.1-.4.1-.8.1-1.2z" fill="none" stroke="currentColor" stroke-width="1.6"/>',
  trash: '<path d="M5 7h14M10 7V5h4v2M7 7l1 12h8l1-12" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"/>',
  edit: '<path d="M4 20h4l10-10-4-4L4 16v4zM14 6l4 4" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/>',
  image: '<rect x="3" y="5" width="18" height="14" rx="2" fill="none" stroke="currentColor" stroke-width="1.8"/><circle cx="8.5" cy="10" r="1.5"/><path d="m5 17 5-5 4 4 3-3 3 3" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/>',
  external: '<path d="M14 4h6v6M20 4 10 14M18 14v4a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V8a2 2 0 0 1 2-2h4" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"/>',
  folder: '<path d="M3 7a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v8a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7z" fill="none" stroke="currentColor" stroke-width="1.8"/>',
  box: '<path d="M4 9h16v10a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V9zM4 9l2-5h12l2 5M9 13h6" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linejoin="round"/>',
  arrow: '<path d="M4 12h15M13.5 6.5 20 12l-6.5 5.5" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"/>'
}

function icon(name, cls = '') {
  return `<svg class="${cls}" viewBox="0 0 24 24" fill="currentColor" aria-hidden="true">${ICONS[name] || ''}</svg>`
}

/* ---------------- 启动 ---------------- */

async function boot() {
  const init = await store.init()
  state.settings = init.settings
  state.version = init.version
  state.trips = Array.isArray(init.trips) ? init.trips : []
  if (bridge) {
    state.photos = await bridge.photosAll()
  } else if (!state.trips.length) {
    state.trips = demoTrips()
  }

  // 浏览器预览用：?view=stats|settings|box&modal=ticket|share&theme=dark
  const params = new URLSearchParams(location.search)
  if (params.get('theme')) state.settings.theme = params.get('theme')
  if (params.get('view')) state.view = params.get('view')

  setLang(state.settings.lang)
  applyChrome()
  bindGlobal()
  render()
  autoBackupIfDue()

  const modal = params.get('modal')
  if (modal === 'ticket') {
    const next = state.trips.find((x) => T.canTear(x))
    if (next) openTicket(next)
  } else if (modal === 'share') {
    openShare()
  } else if (modal === 'form') {
    openForm(null)
  }
}

function applyChrome() {
  const theme = state.settings.theme
  const dark = theme === 'dark' ||
    (theme === 'auto' && window.matchMedia('(prefers-color-scheme: dark)').matches)
  document.documentElement.dataset.theme = dark ? 'dark' : 'light'
  document.documentElement.dataset.quality = state.settings.quality
}

function bindGlobal() {
  window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', () => {
    if (state.settings.theme === 'auto') { applyChrome(); render() }
  })
  document.addEventListener('click', (e) => {
    if (state.menu && !e.target.closest('.menu') && !e.target.closest('[data-action="menu"]')) closeMenu()
  })
  document.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      if (state.menu) closeMenu()
      else if ($('.modal-root .dialog')) closeModal()
    }
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'n') {
      e.preventDefault()
      openForm(null)
    }
    if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'f') {
      e.preventDefault()
      state.searching = true
      state.view = 'trips'
      render()
      setTimeout(() => $('#search-input')?.focus(), 40)
    }
  })
  window.addEventListener('resize', () => { if (state.menu) closeMenu() })
  if (!demoMode) {
    // 托盘/窗口重新获得焦点时把外部的修改读回来（比如另一台设备刚同步过）
  }
}

/* ---------------- 保存 ---------------- */

async function persistTrips() {
  state.trips.sort((a, b) => (b.date || '').localeCompare(a.date || ''))
  await store.saveTrips(state.trips)
}

async function saveSettings(patch) {
  const next = await store.saveSettings(patch)
  state.settings = next || { ...state.settings, ...patch }
  setLang(state.settings.lang)
  applyChrome()
}

/* ---------------- 通用：无坐标的行程 ---------------- */

function tripKm(trip) {
  return T.distanceKm(trip.fromLat, trip.fromLng, trip.toLat, trip.toLng)
}

function hasCoords(trip) {
  return !!(trip.fromLat || trip.fromLng || trip.toLat || trip.toLng)
}

function nowUpcoming(trip) {
  return T.canTear(trip)
}

function counts() {
  const upcoming = state.trips.filter(nowUpcoming)
  const boxed = state.trips.filter(T.isTorn)
  return { upcoming, boxed }
}

/* ---------------- 渲染：外壳 ---------------- */

function render() {
  renderTopbar()
  renderDock()
  if (state.view === 'trips') renderTrips()
  else if (state.view === 'box') renderBox()
  else if (state.view === 'stats') renderStats()
  else renderSettings()
}

function renderTopbar() {
  const bar = $('#topbar')
  bar.innerHTML = ''

  const titles = el('div', 'titles')
  const h1 = el('h1')
  const p = el('p')

  if (state.view === 'trips') {
    h1.textContent = t('listTitle')
    const totalKm = state.trips.reduce((s, x) => s + tripKm(x), 0)
    p.textContent = state.trips.length
      ? t('listSummary', state.trips.length, Math.round(totalKm).toLocaleString('en-US'))
      : t('listEmptySubtitle')
  } else if (state.view === 'box') {
    h1.textContent = t('boxTitle')
    p.textContent = t('boxSubtitle', state.trips.filter(T.isTorn).length)
  } else if (state.view === 'stats') {
    h1.textContent = t('statsTitle')
    p.textContent = t('statsSubtitle')
  } else {
    h1.textContent = t('settingsTitle')
    p.textContent = t('settingsSubtitle')
  }

  titles.append(h1, p)
  bar.append(titles)

  const actions = el('div', 'topbar-actions')

  if (state.view === 'trips' && state.searching) {
    const box = el('div', 'search-box')
    box.style.cssText = 'display:flex;align-items:center;gap:8px;height:42px;padding:0 16px;border-radius:999px;' +
      'background:rgba(255,255,255,.42);border:1px solid var(--glass-border);min-width:300px;backdrop-filter:blur(12px)'
    box.innerHTML = `<span style="color:var(--ink-4);display:flex">${icon('search')}</span>`
    const input = el('input')
    input.id = 'search-input'
    input.placeholder = t('searchPlaceholder')
    input.value = state.query
    input.style.cssText = 'flex:1;border:0;background:transparent;outline:none;font:inherit;font-size:13.5px;color:var(--ink);user-select:text'
    input.addEventListener('input', () => { state.query = input.value; renderTrips() })
    input.addEventListener('keydown', (e) => { if (e.key === 'Escape') { closeSearch() } })
    box.append(input)
    const close = el('button', 'icon-btn')
    close.style.width = close.style.height = '30px'
    close.innerHTML = icon('close')
    close.onclick = closeSearch
    actions.append(box, close)
  } else if (state.view === 'trips') {
    actions.innerHTML = `
      <button class="icon-btn" data-action="search" title="${esc(t('searchPlaceholder'))}">${icon('search')}</button>
      <button class="icon-btn" data-action="share" title="${esc(t('shareTitle'))}">${icon('share')}</button>
      <button class="icon-btn" data-action="sync" title="${esc(t('syncNow'))}">${icon('sync')}</button>
      <button class="btn primary" data-action="add">${icon('plus')}<span>${esc(t('addTrip'))}</span></button>`
  } else if (state.view === 'box') {
    actions.innerHTML = `<button class="btn" data-action="back-trips">${icon('back')}<span>${esc(t('boxBack'))}</span></button>`
  } else if (state.view === 'stats') {
    actions.innerHTML = `<button class="icon-btn" data-action="share" title="${esc(t('shareTitle'))}">${icon('share')}</button>`
  } else {
    actions.innerHTML = ''
  }

  bar.append(actions)

  bar.querySelectorAll('[data-action]').forEach((btn) => {
    btn.addEventListener('click', () => handleAction(btn.dataset.action, btn))
  })
}

function closeSearch() {
  state.searching = false
  state.query = ''
  render()
}

function renderDock() {
  const dock = $('#dock')
  const tabs = [
    ['trips', 'pin', t('tabTrips')],
    ['stats', 'chart', t('tabStats')],
    ['settings', 'gear', t('tabSettings')]
  ]
  const active = state.view === 'box' ? 'trips' : state.view
  dock.innerHTML = '<div class="dock-lens"></div>' + tabs.map(([id, ic, label]) => `
    <button class="dock-item ${active === id ? 'active' : ''}" data-tab="${id}">
      ${icon(ic)}<span>${esc(label)}</span>
    </button>`).join('')

  dock.querySelectorAll('[data-tab]').forEach((btn) => {
    btn.addEventListener('click', () => {
      state.view = btn.dataset.tab
      state.searching = false
      state.query = ''
      render()
    })
  })

  // 透镜滑到选中项
  const lens = dock.querySelector('.dock-lens')
  const items = [...dock.querySelectorAll('.dock-item')]
  const idx = tabs.findIndex(([id]) => id === active)
  const item = items[idx]
  if (item && lens) {
    requestAnimationFrame(() => {
      lens.style.left = item.offsetLeft + 'px'
      lens.style.width = item.offsetWidth + 'px'
    })
  }
}

/* ---------------- 渲染：行程列表 ---------------- */

function renderTrips() {
  const page = $('#page')
  page.innerHTML = ''
  const inner = el('div', 'page-inner')
  const { upcoming, boxed } = counts()

  if (state.trips.length === 0) {
    inner.innerHTML = emptyState(t('emptyTitle'), t('emptyBody'), t('addTrip'))
    page.append(inner)
    bindCommon(inner)
    return
  }

  // 票箱入口：只在列表页出现，箱子空着也在这儿，说明票会去哪
  const entry = el('div', 'box-entry glass')
  entry.dataset.action = 'open-box'
  entry.innerHTML = `
    ${boxArt(boxed.length)}
    <div class="txt">
      <b>${esc(t('boxTitle'))}</b>
      <small>${esc(boxed.length ? t('boxCount', boxed.length) : t('boxEmptyTitle'))}</small>
    </div>
    <span style="color:var(--ink-4);display:flex">${icon('chevron')}</span>`
  inner.append(entry)

  const chips = el('div', 'chips')
  const filteredBase = state.filter === 'upcoming' ? upcoming : state.trips
  chips.innerHTML = `
    <button class="chip ${state.filter === 'all' ? 'on' : ''}" data-filter="all">${esc(t('filterAll'))}</button>
    ${upcoming.length ? `<button class="chip ${state.filter === 'upcoming' ? 'on' : ''}" data-filter="upcoming">${esc(t('filterUpcoming'))} ${upcoming.length}</button>` : ''}
    ${state.view === 'trips' && boxed.length ? `<button class="chip" data-action="open-box">${esc(t('filterBox'))} ${boxed.length}</button>` : ''}`
  inner.append(chips)

  chips.querySelectorAll('[data-filter]').forEach((b) => {
    b.addEventListener('click', () => { state.filter = b.dataset.filter; render() })
  })

  // 搜索
  const q = state.query.trim().toLowerCase()
  const list = q
    ? filteredBase.filter((x) =>
      [x.fromName, x.toName, x.number, x.note, x.date].some((v) => (v || '').toLowerCase().includes(q)))
    : filteredBase

  if (!list.length) {
    inner.insertAdjacentHTML('beforeend',
      emptyState(q ? t('searchEmpty') : t('noUpcomingTitle'),
        q ? t('searchEmptyHint') : t('noUpcomingBody'), q ? '' : t('addTrip')))
    page.append(inner)
    bindCommon(inner)
    return
  }

  // 按月分组：先按日期倒序，月份自然成段
  const groups = new Map()
  for (const trip of list) {
    const key = (trip.date || '').slice(0, 7) || '----'
    if (!groups.has(key)) groups.set(key, [])
    groups.get(key).push(trip)
  }

  for (const [month, items] of groups) {
    const head = el('div', 'month')
    head.innerHTML = `<span>${esc(monthLabel(month))} · ${esc(t('monthCount', items.length))}</span>`
    inner.append(head)
    for (const trip of items) inner.append(tripCard(trip))
  }

  page.append(inner)
  bindCommon(inner)
  inner.querySelectorAll('[data-trip]').forEach((node) => {
    const trip = state.trips.find((x) => x.id === node.dataset.trip)
    node.addEventListener('click', (e) => {
      if (e.target.closest('[data-action]')) return
      openForm(trip)
    })
  })
}

function tripCard(trip) {
  const card = el('article', 'trip glass')
  card.dataset.trip = trip.id
  const flight = trip.type === 'flight'
  const accent = flight ? 'var(--accent)' : 'var(--green)'
  const pending = nowUpcoming(trip)
  const kept = T.isTorn(trip)
  const photos = state.photos[trip.id] || []
  const km = hasCoords(trip) ? t('km') : ''

  const meta = [
    (trip.date || '').slice(5),
    trip.number || '',
    hasCoords(trip) ? `${Math.round(tripKm(trip)).toLocaleString('en-US')} ${km}` : ''
  ].filter(Boolean).join(' · ')

  card.innerHTML = `
    <div class="trip-top">
      <div class="badge ${flight ? 'flight' : 'train'}">${icon(flight ? 'plane' : 'train')}</div>
      <div class="route">
        <span class="from">${esc(trip.fromName || '—')}</span>
        <span class="arrow">${icon('arrow')}</span>
        <span class="to">${esc(trip.toName || '—')}</span>
      </div>
      <div class="trip-meta">
        ${T.timeRange(trip) ? `<span class="time">${esc(T.timeRange(trip))}</span>` : ''}
        <span class="meta-text">${esc(meta)}</span>
      </div>
      ${photos.length ? `<div class="photo-thumb"><img src="${esc(fileUrl(photos[0]))}" alt=""></div>` : ''}
      ${pending ? `<span class="pill pending" data-action="tear">${icon('ticket')}${esc(t('tripPending'))}</span>` : ''}
      ${kept ? `<span class="pill kept">${icon('ticket')}#${T.ticketNo(trip.id)}</span>` : ''}
      <button class="more" data-action="menu" title="…">${icon('more')}</button>
    </div>
    ${trip.note ? `<div class="trip-note">${esc(trip.note)}</div>` : ''}
  `

  card.querySelector('[data-action="menu"]').addEventListener('click', (e) => {
    e.stopPropagation()
    openMenu(e.currentTarget, trip)
  })
  card.querySelector('[data-action="tear"]')?.addEventListener('click', (e) => {
    e.stopPropagation()
    openTicket(trip)
  })
  return card
}

function emptyState(title, body, action) {
  return `
    <div class="empty glass">
      <div class="halo">${icon('pin')}</div>
      <h3>${esc(title)}</h3>
      ${body ? `<p>${esc(body)}</p>` : ''}
      ${action ? `<button class="btn primary" data-action="add">${icon('plus')}<span>${esc(action)}</span></button>` : ''}
    </div>`
}

function bindCommon(root) {
  root.querySelectorAll('[data-action]').forEach((node) => {
    if (node.classList.contains('menu')) return
    node.addEventListener('click', (e) => {
      if (node.dataset.action === 'menu') return
      handleAction(node.dataset.action, node)
    })
  })
}

/* ---------------- 票箱插画 ---------------- */

function boxArt(count) {
  const n = count <= 0 ? 0 : count === 1 ? 1 : count === 2 ? 2 : 3
  let tickets = ''
  for (let i = 0; i < n; i++) {
    const rel = i - (n - 1) / 2
    const x = 50 + rel * 17
    const rot = rel * 8
    const y = 12 - i * 1.4
    tickets += `<g transform="rotate(${rot} ${x} 40)">
      <rect x="${x - 6.5}" y="${y}" width="13" height="28" rx="2.2" fill="#fff"
            stroke="#0A84FF" stroke-opacity=".14"/>
      <rect x="${x - 6.5}" y="${y}" width="13" height="2.8" rx="1.3" fill="#0A84FF" opacity=".8"/>
      <rect x="${x - 4.6}" y="${y + 8}" width="9.2" height="1.3" rx=".65" fill="#243447" opacity=".2"/>
      <rect x="${x - 4.6}" y="${y + 12}" width="6" height="1.3" rx=".65" fill="#243447" opacity=".12"/>
    </g>`
  }
  if (!n) {
    for (let i = -1; i <= 1; i++) {
      tickets += `<g transform="rotate(${i * 8} 50 32)">
        <rect x="${50 + i * 11 - 7}" y="12" width="14" height="26" rx="2.4" fill="none"
              stroke="#0A84FF" stroke-opacity=".32" stroke-width="1.2" stroke-dasharray="3 3"/></g>`
    }
  }
  return `<svg class="art" viewBox="0 0 100 76" aria-hidden="true">
    <ellipse cx="50" cy="66" rx="33" ry="3.4" fill="#0A1220" opacity=".10"/>
    ${tickets}
    <defs><linearGradient id="bx" x1="0" y1="0" x2="0" y2="1">
      <stop offset="0" stop-color="#3A9DFF"/><stop offset="1" stop-color="#0A84FF" stop-opacity=".8"/>
    </linearGradient></defs>
    <rect x="8" y="38" width="84" height="30" rx="8" fill="url(#bx)"/>
    <rect x="8" y="38" width="84" height="7" rx="3.5" fill="#fff" opacity=".24"/>
    <rect x="26" y="41" width="48" height="4.2" rx="2.1" fill="#060D18" opacity=".5"/>
    <rect x="8" y="38" width="84" height="30" rx="8" fill="none" stroke="#fff" stroke-opacity=".35"/>
  </svg>`
}

/* ---------------- 票箱页 ---------------- */

function renderBox() {
  const page = $('#page')
  page.innerHTML = ''
  const inner = el('div', 'page-inner')
  const boxed = state.trips.filter(T.isTorn)

  if (!boxed.length) {
    inner.innerHTML = `
      <div class="empty glass">
        <div style="width:150px;height:96px;margin:0 auto 16px">${boxArt(0)}</div>
        <h3>${esc(t('boxEmptyTitle'))}</h3>
        <p>${esc(t('boxEmptyBody'))}</p>
        <button class="btn" data-action="back-trips">${esc(t('boxBack'))}</button>
      </div>`
    page.append(inner)
    bindCommon(inner)
    return
  }

  const grid = el('div', 'box-grid')
  const order = boxed.slice().sort((a, b) => (b.tornAt || 0) - (a.tornAt || 0))
  for (const trip of order) {
    const stub = el('article', 'stub-card')
    const flight = trip.type === 'flight'
    const tilt = T.ticketTilt(trip.id)
    stub.style.transform = `rotate(${tilt}deg)`
    const day = new Date(trip.tornAt || Date.now())
    const dayText = `${String(day.getMonth() + 1).padStart(2, '0')}-${String(day.getDate()).padStart(2, '0')}`
    stub.innerHTML = `
      <div class="accent-bar" style="background:${flight ? 'var(--accent)' : 'var(--green)'}"></div>
      <div class="top">
        <span class="no">#${T.ticketNo(trip.id)}</span>
        <span class="date">${esc(t('tornAt', dayText))}</span>
      </div>
      <div class="codes">
        <b>${esc(T.stationCode(trip.fromName))}</b>
        <span>···</span>
        <b>${esc(T.stationCode(trip.toName))}</b>
      </div>
      <div class="route2">
        <span>${esc(trip.fromName)}</span>
        <span>${esc(trip.toName)}</span>
      </div>
      <div class="meta2">
        <span>${esc((trip.date || '').slice(5))}</span>
        <span>${esc(trip.number || '')}</span>
      </div>`
    stub.addEventListener('click', () => askTakeBack(trip))
    grid.append(stub)
  }
  inner.append(grid)
  page.append(inner)
}

/* ---------------- 统计页 ---------------- */

function renderStats() {
  const page = $('#page')
  page.innerHTML = ''
  const inner = el('div', 'page-inner wide')
  const trips = state.trips
  const flights = trips.filter((x) => x.type === 'flight').length
  const trains = trips.length - flights
  const cities = new Set(trips.flatMap((x) => [x.fromName, x.toName]).filter(Boolean)).size
  const km = Math.round(trips.reduce((s, x) => s + tripKm(x), 0))

  const grid = el('div', 'stat-grid')
  const stats = [
    [trips.length, t('sTrips'), ''],
    [km.toLocaleString('en-US'), t('sKm'), 'km'],
    [flights, t('sFlights'), ''],
    [trains, t('sTrains'), '']
  ]
  for (const [num, label, unit] of stats) {
    const card = el('div', 'stat glass')
    card.innerHTML = `<div class="num">${esc(String(num))}${unit ? `<small>${unit}</small>` : ''}</div><div class="lbl">${esc(label)}</div>`
    grid.append(card)
  }
  inner.append(grid)

  // 每月行程数（最近 10 个月，含空月）
  const chart = el('div', 'chart glass')
  chart.innerHTML = `<h4>${esc(t('byMonth'))}</h4>`
  const bars = el('div', 'bars')
  const months = []
  const base = new Date()
  for (let i = 9; i >= 0; i--) {
    const d = new Date(base.getFullYear(), base.getMonth() - i, 1)
    const key = `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}`
    months.push({ key, label: `${d.getMonth() + 1}月`, n: trips.filter((x) => (x.date || '').startsWith(key)).length })
  }
  const max = Math.max(1, ...months.map((m) => m.n))
  for (const m of months) {
    const col = el('div', 'bar-col')
    col.innerHTML = `<div class="bar ${m.n ? '' : 'zero'}" style="height:${m.n ? Math.max(6, (m.n / max) * 118) : 4}px" title="${m.n}"></div><small>${esc(m.label)}</small>`
    bars.append(col)
  }
  chart.append(bars)
  inner.append(chart)

  // 最常走的路线
  const block = el('div', 'block glass')
  block.innerHTML = `<h4>${esc(t('topRoutes'))}</h4>`
  const routes = new Map()
  for (const trip of trips) {
    const key = `${trip.fromName} → ${trip.toName}`
    routes.set(key, (routes.get(key) || 0) + 1)
  }
  const top = [...routes.entries()].sort((a, b) => b[1] - a[1]).slice(0, 6)
  if (!top.length) {
    block.innerHTML += `<div class="muted tiny">${esc(t('noStats'))}</div>`
  } else {
    const list = el('div', 'row-list')
    top.forEach(([name, n], i) => {
      const row = el('div', 'row-item')
      row.innerHTML = `<span class="rank">${i + 1}</span><span class="name">${esc(name)}</span><span class="val">${esc(t('times', n))}</span>`
      list.append(row)
    })
    block.append(list)
  }
  inner.append(block)

  page.append(inner)
}

/* ---------------- 设置页 ---------------- */

function renderSettings() {
  const page = $('#page')
  page.innerHTML = ''
  const inner = el('div', 'page-inner')
  const s = state.settings

  // 外观
  const look = el('section', 'settings-section glass')
  look.innerHTML = `
    <h3>${esc(t('secLook'))}</h3>
    <p class="desc">${esc(t('lookDesc'))}</p>
    <div class="setting-row">
      <div class="label"><b>${esc(t('langLabel'))}</b><small>${esc(t('langDesc'))}</small></div>
      <div class="seg" data-seg="lang">
        <button data-v="zh" class="${s.lang === 'zh' ? 'on' : ''}">中文</button>
        <button data-v="en" class="${s.lang === 'en' ? 'on' : ''}">English</button>
      </div>
    </div>
    <div class="setting-row">
      <div class="label"><b>${esc(t('themeLabel'))}</b><small>${esc(t('themeDesc'))}</small></div>
      <div class="seg" data-seg="theme">
        <button data-v="auto" class="${s.theme === 'auto' ? 'on' : ''}">${esc(t('themeAuto'))}</button>
        <button data-v="light" class="${s.theme === 'light' ? 'on' : ''}">${esc(t('themeLight'))}</button>
        <button data-v="dark" class="${s.theme === 'dark' ? 'on' : ''}">${esc(t('themeDark'))}</button>
      </div>
    </div>
    <div class="setting-row">
      <div class="label"><b>${esc(t('qualityLabel'))}</b><small>${esc(t('qualityDesc'))}</small></div>
      <div class="seg" data-seg="quality">
        <button data-v="smooth" class="${s.quality === 'smooth' ? 'on' : ''}">${esc(t('qualitySmooth'))}</button>
        <button data-v="balanced" class="${s.quality === 'balanced' ? 'on' : ''}">${esc(t('qualityBalanced'))}</button>
        <button data-v="rich" class="${s.quality === 'rich' ? 'on' : ''}">${esc(t('qualityRich'))}</button>
      </div>
    </div>`
  inner.append(look)

  // WebDAV
  const w = s.webdav
  const dav = el('section', 'settings-section glass')
  dav.innerHTML = `
    <h3>${esc(t('secDav'))}</h3>
    <p class="desc">${esc(t('davDesc'))}</p>
    <div class="field">
      <label>${esc(t('davServer'))}</label>
      <input id="dav-server" value="${esc(w.server)}" placeholder="${esc(t('davServerHint'))}">
    </div>
    <div class="grid2">
      <div class="field">
        <label>${esc(t('davUser'))}</label>
        <input id="dav-user" value="${esc(w.user)}" autocomplete="off">
      </div>
      <div class="field">
        <label>${esc(t('davPass'))}</label>
        <input id="dav-pass" type="password" autocomplete="new-password"
               placeholder="${w.hasPassword ? esc(t('davPassKeep')) : ''}">
      </div>
    </div>
    <div class="field">
      <label>${esc(t('davFolder'))}</label>
      <input id="dav-folder" value="${esc(w.folder)}" placeholder="TravelJournal">
      <div class="hint">${esc(t('davFolderHint'))}</div>
    </div>
    <div class="setting-row" style="padding-top:4px">
      <div class="label"><b>${esc(t('davAuto'))}</b><small>${esc(t('davAutoDesc'))}</small></div>
      <button class="switch ${w.autoDaily ? 'on' : ''}" id="dav-auto"></button>
    </div>
    <div style="display:flex;gap:9px;margin-top:14px;flex-wrap:wrap">
      <button class="btn" id="dav-test">${esc(t('davTest'))}</button>
      <button class="btn primary" id="dav-backup">${esc(t('davBackup'))}</button>
      <button class="btn" id="dav-restore">${esc(t('davRestore'))}</button>
    </div>
    <div class="hint tiny" id="dav-status" style="margin-top:12px;color:var(--ink-3)">
      ${esc(w.lastBackupAt ? t('davLast', new Date(w.lastBackupAt).toLocaleString(), w.lastBackupName) : t('davNever'))}
    </div>`
  inner.append(dav)

  // 数据
  const data = el('section', 'settings-section glass')
  data.innerHTML = `
    <h3>${esc(t('secData'))}</h3>
    <div class="setting-row">
      <div class="label"><b>${esc(t('exportLabel'))}</b><small>${esc(t('exportDesc'))}</small></div>
      <button class="btn" id="btn-export">${esc(t('exportLabel'))}</button>
    </div>
    <div class="setting-row">
      <div class="label"><b>${esc(t('importLabel'))}</b><small>${esc(t('importDesc'))}</small></div>
      <button class="btn" id="btn-import">${esc(t('importLabel'))}</button>
    </div>
    <div class="setting-row">
      <div class="label"><b>${esc(t('dataFolder'))}</b><small class="tiny">%APPDATA%\\行程足迹</small></div>
      <button class="btn" id="btn-folder">${esc(t('openFolder'))}</button>
    </div>`
  inner.append(data)

  // 关于
  const about = el('section', 'settings-section glass')
  about.innerHTML = `
    <h3>${esc(t('secAbout'))}</h3>
    <p class="desc">${esc(t('aboutDesc'))}</p>
    <div class="setting-row">
      <div class="label"><b>${esc(t('appName'))}</b><small>${esc(t('version', state.version))} · Windows</small></div>
      <button class="btn ghost" id="btn-repo">${esc(t('repo'))} ${icon('external')}</button>
    </div>`
  inner.append(about)

  page.append(inner)

  // 事件
  inner.querySelectorAll('[data-seg]').forEach((seg) => {
    seg.querySelectorAll('button').forEach((btn) => {
      btn.addEventListener('click', async () => {
        const key = seg.dataset.seg
        await saveSettings({ [key]: btn.dataset.v })
        render()
      })
    })
  })

  const readDav = () => ({
    server: $('#dav-server').value,
    user: $('#dav-user').value,
    password: $('#dav-pass').value,
    folder: $('#dav-folder').value
  })

  const saveDav = async () => {
    const patch = readDav()
    await saveSettings({ webdav: patch })
    $('#dav-pass').value = ''
    $('#dav-pass').placeholder = t('davPassKeep')
  }

  $('#dav-auto').addEventListener('click', async (e) => {
    const on = !e.currentTarget.classList.contains('on')
    e.currentTarget.classList.toggle('on', on)
    await saveSettings({ webdav: { autoDaily: on } })
  })

  $('#dav-test').addEventListener('click', async (e) => {
    await saveDav()
    const status = $('#dav-status')
    status.textContent = t('davTesting')
    e.currentTarget.disabled = true
    const r = await bridge.testDav()
    e.currentTarget.disabled = false
    status.textContent = r.message
    status.style.color = r.ok ? 'var(--green)' : 'var(--red)'
  })

  $('#dav-backup').addEventListener('click', async (e) => {
    await saveDav()
    e.currentTarget.disabled = true
    const r = await bridge.backupDav()
    e.currentTarget.disabled = false
    if (r.ok) {
      toast(t('backupDone', r.count))
      $('#dav-status').textContent = t('davLast', new Date(r.at).toLocaleString(), r.name)
      state.settings = await bridge.init().then((x) => x.settings)
    } else {
      toast(t('backupFail', r.message))
    }
  })

  $('#dav-restore').addEventListener('click', async () => {
    const r = await bridge.listDav()
    if (!r.ok) return toast(r.message)
    openRestoreList(r.files)
  })

  $('#btn-export').addEventListener('click', async () => {
    const r = await bridge.exportBackup()
    if (r.ok) toast(t('exported', r.count))
    else if (!r.canceled) toast(r.message || '')
  })

  $('#btn-import').addEventListener('click', async () => {
    const r = await bridge.importBackup()
    if (r.ok) {
      state.trips = r.trips
      toast(t('imported', r.added))
      render()
    } else if (!r.canceled) toast(r.message || '')
  })

  $('#btn-folder').addEventListener('click', () => bridge.revealData())
  $('#btn-repo').addEventListener('click', () => bridge.openExternal('https://github.com/xiaomingtx2012/TravelJournal'))
}

function openRestoreList(files) {
  const body = files.length
    ? `<div class="remote-list">${files.map((f) => `
        <div class="remote-item">
          <span class="n">${esc(f.name)}</span>
          <span class="s">${f.modified ? new Date(f.modified).toLocaleString() : ''}</span>
          <button class="btn" style="height:30px;padding:0 12px;font-size:12px" data-name="${esc(f.name)}">${esc(t('davRestoreOne'))}</button>
        </div>`).join('')}</div>
      <p class="sub" style="margin-top:12px">${esc(t('davRestoreHint'))}</p>`
    : `<p class="sub">${esc(t('davEmpty'))}</p>`

  const dlg = openModal({
    title: t('davListTitle'),
    body,
    actions: [{ text: t('cancel'), onClick: closeModal }]
  })
  dlg.querySelectorAll('[data-name]').forEach((btn) => {
    btn.addEventListener('click', async () => {
      btn.disabled = true
      const r = await bridge.restoreDav(btn.dataset.name)
      btn.disabled = false
      if (r.ok) {
        state.trips = r.trips
        closeModal()
        toast(t('davRestored', r.added))
        render()
      } else {
        toast(r.message)
      }
    })
  })
}

/* ---------------- 操作分发 ---------------- */

function handleAction(action, node) {
  switch (action) {
    case 'add': openForm(null); break
    case 'search': state.searching = true; render(); setTimeout(() => $('#search-input')?.focus(), 40); break
    case 'share': openShare(); break
    case 'sync': doSync(node); break
    case 'open-box': state.view = 'box'; render(); break
    case 'back-trips': state.view = 'trips'; render(); break
    default: break
  }
}

async function doSync(btn) {
  if (!bridge) return toast('浏览器预览不支持同步')
  btn.disabled = true
  const r = await bridge.syncNow()
  btn.disabled = false
  if (r.ok) {
    state.trips = r.trips
    render()
    toast(t('syncDone', r.pulled, r.total))
  } else {
    toast(t('syncFail', r.message))
  }
}

/* ---------------- 菜单 ---------------- */

function openMenu(anchor, trip) {
  closeMenu()
  const rect = anchor.getBoundingClientRect()
  const menu = el('div', 'menu')
  menu.innerHTML = `
    ${nowUpcoming(trip) ? `<button data-m="tear">${esc(t('menuCheckin'))}</button>` : ''}
    <button data-m="edit">${esc(t('menuEdit'))}</button>
    <button data-m="delete" class="danger">${esc(t('menuDelete'))}</button>`
  document.body.append(menu)
  const mw = 150
  menu.style.top = Math.min(rect.bottom + 6, window.innerHeight - 140) + 'px'
  menu.style.left = Math.min(rect.right - mw, window.innerWidth - mw - 12) + 'px'
  menu.querySelectorAll('[data-m]').forEach((b) => {
    b.addEventListener('click', () => {
      const m = b.dataset.m
      closeMenu()
      if (m === 'tear') openTicket(trip)
      if (m === 'edit') openForm(trip)
      if (m === 'delete') askDelete(trip)
    })
  })
  state.menu = menu
}

function closeMenu() {
  state.menu?.remove()
  state.menu = null
}

/* ---------------- 弹窗基础 ---------------- */

function openModal({ title, sub, body, actions = [], wide = false, cls = '', onMount }) {
  const root = $('#modal-root')
  root.innerHTML = ''
  root.style.pointerEvents = 'auto'

  const scrim = el('div', 'scrim')
  const wrap = el('div', 'dialog-wrap')
  const dlg = el('div', 'dialog' + (wide ? ' wide' : '') + (cls ? ' ' + cls : ''))
  dlg.innerHTML = `
    <div class="dialog-head">
      <div class="grow">
        <h2>${esc(title)}</h2>
        ${sub ? `<p class="sub">${esc(sub)}</p>` : ''}
      </div>
      <button class="close-x" data-close>${icon('close')}</button>
    </div>
    <div class="dialog-body"></div>`

  const bodyEl = dlg.querySelector('.dialog-body')
  if (typeof body === 'string') bodyEl.innerHTML = body
  else if (body) bodyEl.append(body)

  if (actions.length) {
    const row = el('div', 'dialog-actions')
    for (const a of actions) {
      const b = el('button', 'btn' + (a.primary ? ' primary' : '') + (a.danger ? ' danger' : ''))
      b.textContent = a.text
      b.addEventListener('click', a.onClick)
      row.append(b)
    }
    dlg.append(row)
  }

  wrap.append(dlg)
  root.append(scrim, wrap)
  requestAnimationFrame(() => { scrim.classList.add('in'); dlg.classList.add('in') })
  scrim.addEventListener('click', closeModal)
  dlg.querySelector('[data-close]').addEventListener('click', closeModal)
  onMount?.(dlg)
  return dlg
}

function closeModal() {
  const root = $('#modal-root')
  const scrim = root.querySelector('.scrim')
  const dlg = root.querySelector('.dialog')
  if (!dlg) return
  scrim?.classList.remove('in')
  dlg.classList.remove('in')
  setTimeout(() => { root.innerHTML = ''; root.style.pointerEvents = 'none' }, 220)
}

/* ---------------- 删除 / 取回 ---------------- */

function askDelete(trip) {
  openModal({
    title: t('deleteTitle'),
    body: `<p class="sub">${esc(t('deleteBody', `${trip.fromName} → ${trip.toName}`))}</p>`,
    actions: [
      { text: t('cancel'), onClick: closeModal },
      {
        text: t('delete'), danger: true, onClick: async () => {
          state.trips = state.trips.filter((x) => x.id !== trip.id)
          await persistTrips()
          closeModal()
          render()
          toast(t('deleted'))
        }
      }
    ]
  })
}

function askTakeBack(trip) {
  openModal({
    title: t('takeBack'),
    body: `<p class="sub">${esc(t('takeBackBody', `${trip.fromName} → ${trip.toName}`))}</p>`,
    actions: [
      { text: t('cancel'), onClick: closeModal },
      {
        text: t('confirmTake'), primary: true, onClick: async () => {
          const target = state.trips.find((x) => x.id === trip.id)
          if (target) {
            target.tornAt = 0
            target.updatedAt = Date.now()
          }
          await persistTrips()
          closeModal()
          render()
          toast(t('takenBack'))
        }
      }
    ]
  })
}

/* ---------------- 新增 / 编辑 ---------------- */

function openForm(existing) {
  const trip = existing ? { ...existing } : T.blankTrip('flight')
  const isNew = !existing

  const form = el('form')
  form.autocomplete = 'off'
  form.innerHTML = `
    <div class="field" style="display:flex;align-items:center">
      <div class="seg" id="type-seg">
        <button type="button" data-type="flight" class="${trip.type === 'flight' ? 'on' : ''}">${esc(t('typeFlight'))}</button>
        <button type="button" data-type="train" class="${trip.type === 'train' ? 'on' : ''}">${esc(t('typeTrain'))}</button>
      </div>
    </div>
    <div class="grid2">
      <div class="field">
        <label>${esc(t('fFrom'))}</label>
        <input name="fromName" value="${esc(trip.fromName)}" placeholder="${esc(t('fFromHint'))}">
      </div>
      <div class="field">
        <label>${esc(t('fTo'))}</label>
        <input name="toName" value="${esc(trip.toName)}" placeholder="${esc(t('fToHint'))}">
      </div>
    </div>
    <div class="grid3">
      <div class="field">
        <label>${esc(t('fDate'))}</label>
        <input name="date" type="date" value="${esc(trip.date)}">
      </div>
      <div class="field">
        <label>${esc(t('fDepart'))}</label>
        <input name="departTime" type="time" value="${esc(trip.departTime)}">
      </div>
      <div class="field">
        <label>${esc(t('fArrive'))}</label>
        <input name="arriveTime" type="time" value="${esc(trip.arriveTime)}">
      </div>
    </div>
    <div class="grid2">
      <div class="field">
        <label>${esc(t('fNumber'))}</label>
        <input name="number" value="${esc(trip.number)}" placeholder="${esc(t('fNumberHint'))}">
      </div>
      <div class="field">
        <label>${esc(t('fNote'))}</label>
        <input name="note" value="${esc(trip.note)}" placeholder="${esc(t('fNoteHint'))}">
      </div>
    </div>
    <div class="grid2">
      <div class="field">
        <label>${esc(t('fTerminalFrom'))}</label>
        <input name="fromTerminal" value="${esc(trip.fromTerminal)}">
      </div>
      <div class="field">
        <label>${esc(t('fTerminalTo'))}</label>
        <input name="toTerminal" value="${esc(trip.toTerminal)}">
      </div>
    </div>
    <details style="margin-bottom:4px">
      <summary class="tiny muted" style="cursor:pointer;padding:4px 0">${esc(t('fCoords'))}</summary>
      <div class="grid2" style="margin-top:8px">
        <div class="field">
          <label>${esc(t('fLat'))} / ${esc(t('fLng'))}</label>
          <div style="display:flex;gap:8px">
            <input name="fromLat" type="number" step="0.0001" value="${trip.fromLat || ''}" placeholder="${esc(t('fLat'))}">
            <input name="fromLng" type="number" step="0.0001" value="${trip.fromLng || ''}" placeholder="${esc(t('fLng'))}">
          </div>
        </div>
        <div class="field">
          <label>${esc(t('fLat'))} / ${esc(t('fLng'))}</label>
          <div style="display:flex;gap:8px">
            <input name="toLat" type="number" step="0.0001" value="${trip.toLat || ''}" placeholder="${esc(t('fLat'))}">
            <input name="toLng" type="number" step="0.0001" value="${trip.toLng || ''}" placeholder="${esc(t('fLng'))}">
          </div>
        </div>
      </div>
      <div class="hint">${esc(t('fCoordsHint'))}</div>
    </details>
    <div class="field">
      <label>${esc(t('photos'))}</label>
      <div id="photo-row" style="display:flex;gap:8px;flex-wrap:wrap"></div>
      <button type="button" class="btn" style="margin-top:8px" id="add-photo">${icon('image')}<span>${esc(t('photoAdd'))}</span></button>
    </div>
    <p class="sub" id="form-error" style="color:var(--red);display:none"></p>`

  const photos = [...(state.photos[trip.id] || [])]
  const photoRow = form.querySelector('#photo-row')
  const paintPhotos = () => {
    photoRow.innerHTML = photos.map((p, i) => `
      <div style="position:relative;width:64px;height:64px;border-radius:12px;overflow:hidden;border:1px solid rgba(255,255,255,.6)">
        <img src="${esc(fileUrl(p))}" style="width:100%;height:100%;object-fit:cover">
        <button type="button" data-del="${i}" style="position:absolute;top:2px;right:2px;width:18px;height:18px;border:0;border-radius:50%;background:rgba(0,0,0,.55);color:#fff;cursor:pointer;font-size:11px">×</button>
      </div>`).join('')
    photoRow.querySelectorAll('[data-del]').forEach((b) => {
      b.addEventListener('click', () => { photos.splice(Number(b.dataset.del), 1); paintPhotos() })
    })
  }
  paintPhotos()

  form.querySelector('#add-photo').addEventListener('click', async () => {
    if (!bridge) return
    const r = await bridge.importPhotos()
    if (r.ok && r.paths.length) { photos.push(...r.paths); paintPhotos() }
  })

  form.querySelector('#type-seg').addEventListener('click', (e) => {
    const btn = e.target.closest('[data-type]')
    if (!btn) return
    trip.type = btn.dataset.type
    form.querySelectorAll('#type-seg button').forEach((b) => b.classList.toggle('on', b === btn))
  })

  const dlg = openModal({
    title: isNew ? t('formNew') : t('formEdit'),
    body: form,
    wide: true,
    actions: [
      { text: t('cancel'), onClick: closeModal },
      {
        text: t('save'), primary: true, onClick: async () => {
          const data = Object.fromEntries(new FormData(form).entries())
          if (!data.fromName.trim() || !data.toName.trim() || !data.date) {
            const err = form.querySelector('#form-error')
            err.textContent = t('requiredHint')
            err.style.display = 'block'
            return
          }
          const next = {
            ...trip,
            type: trip.type,
            number: (data.number || '').trim(),
            fromName: data.fromName.trim(),
            toName: data.toName.trim(),
            date: data.date,
            note: (data.note || '').trim(),
            departTime: data.departTime || '',
            arriveTime: data.arriveTime || '',
            fromTerminal: (data.fromTerminal || '').trim(),
            toTerminal: (data.toTerminal || '').trim(),
            fromLat: Number(data.fromLat) || 0,
            fromLng: Number(data.fromLng) || 0,
            toLat: Number(data.toLat) || 0,
            toLng: Number(data.toLng) || 0,
            updatedAt: Date.now()
          }
          if (!next.id) next.id = crypto.randomUUID()

          const idx = state.trips.findIndex((x) => x.id === next.id)
          if (idx >= 0) state.trips[idx] = next
          else state.trips.unshift(next)
          if (bridge) await bridge.photosSet(next.id, photos)
          state.photos[next.id] = photos
          await persistTrips()
          closeModal()
          render()
          toast(t('saved'))
        }
      }
    ]
  })
  setTimeout(() => dlg.querySelector('input[name="fromName"]')?.focus(), 60)
}

/* ---------------- 检票 · 撕票 ---------------- */

function openTicket(trip) {
  const flight = trip.type === 'flight'
  const boxed = state.trips.filter(T.isTorn).length

  const body = el('div')
  body.innerHTML = `
    <div class="ticket-stage">
      <div class="pass" id="pass">
        <div class="pass-main" id="pass-main">
          <div class="pass-head">
            <div>
              <div class="kind">${flight ? t('passKindFlight') : t('passKindTrain')}</div>
              <div class="kind-zh">${flight ? t('passFlight') : t('passTrain')}</div>
            </div>
            <div class="no">#${T.ticketNo(trip.id)}</div>
          </div>
          <div class="pass-route">
            <div>
              <div class="code">${esc(T.stationCode(trip.fromName))}</div>
              <div class="names" style="margin-top:3px"><span>${esc(trip.fromName)}</span></div>
            </div>
            <div class="arrow"></div>
            <div style="text-align:right">
              <div class="code">${esc(T.stationCode(trip.toName))}</div>
              <div class="names" style="margin-top:3px"><span>${esc(trip.toName)}</span></div>
            </div>
          </div>
          <div class="pass-fields">
            <div class="f"><small>${esc(t('passDate'))}</small><b>${esc((trip.date || '').slice(5))}</b></div>
            <div class="f"><small>${esc(t('passNo'))}</small><b>${esc(trip.number || '—')}</b></div>
            <div class="f"><small>${esc(t('passTime'))}</small><b>${esc(T.timeRange(trip) || '—')}</b></div>
            ${trip.note ? `<div class="f" style="min-width:0"><small>${esc(t('passSeat'))}</small><b style="max-width:120px">${esc(trip.note)}</b></div>` : ''}
          </div>
          <div class="pass-barcode">${T.barcodeBits(trip.id, 64).map((on, i) => `<i style="height:${on ? 100 : 42}%;opacity:${on ? 1 : .35}"></i>`).join('')}</div>
        </div>
        <div class="pass-stub" id="pass-stub">
          <div class="perf"></div>
          <div class="rot">${esc(t('stubLabel'))}</div>
          <div class="sc">${esc(T.stationCode(trip.toName))}</div>
          <div class="no2">#${T.ticketNo(trip.id)}</div>
          <div class="grip">${icon('grip')}</div>
        </div>
      </div>
    </div>
    <div class="tear-hint">
      <span id="tear-label">${esc(t('tearHint'))}</span>
      <span class="track"><i id="tear-fill"></i></span>
    </div>`

  openModal({
    title: t('menuCheckin'),
    sub: `${trip.fromName} → ${trip.toName}`,
    body,
    wide: false,
    cls: 'ticket-dialog',
    onMount: (dlg) => attachTear(dlg, trip, boxed)
  })
}

function attachTear(dlg, trip, boxed) {
  const stub = dlg.querySelector('#pass-stub')
  const main = dlg.querySelector('#pass-main')
  const fill = dlg.querySelector('#tear-fill')
  const label = dlg.querySelector('#tear-label')
  let dragging = false
  let startX = 0
  let dx = 0
  let startedAt = 0
  let lastX = 0
  let lastT = 0
  let velocity = 0
  let done = false

  stub.addEventListener('pointerdown', (e) => {
    if (done) return
    dragging = true
    startX = e.clientX
    lastX = e.clientX
    lastT = performance.now()
    startedAt = lastT
    stub.setPointerCapture(e.pointerId)
    stub.style.transition = 'none'
  })

  stub.addEventListener('pointermove', (e) => {
    if (!dragging) return
    const raw = e.clientX - startX
    // 往左不让拖，往右超过副票宽度后加阻尼，像拉一根有弹性的纸
    const stubW = stub.offsetWidth
    dx = raw <= 0 ? raw * 0.25 : Math.min(raw, stubW * 1.15) + Math.max(0, raw - stubW * 1.15) * 0.28
    const progress = Math.min(1, Math.max(0, dx / stubW))
    if (progress > 0.08 && !stub.dataset.torn) {
      stub.dataset.torn = '1'
      applyTornEdge(stub, 'left')
      applyTornEdge(main, 'right')
    }
    stub.style.transform = `translateX(${dx}px) rotate(${dx * 0.012}deg)`
    fill.style.width = Math.round(progress * 100) + '%'
    label.textContent = progress > 0.34 ? t('tearHintAlmost') : t('tearHint')

    const now = performance.now()
    if (now - lastT > 12) {
      velocity = ((e.clientX - lastX) / (now - lastT)) * 1000
      lastX = e.clientX
      lastT = now
    }
  })

  const finish = (e) => {
    if (!dragging) return
    dragging = false
    try { stub.releasePointerCapture(e.pointerId) } catch { /* 忽略 */ }
    const stubW = stub.offsetWidth
    if (T.shouldTear(dx, stubW, velocity)) {
      tearApart()
    } else {
      stub.style.transition = 'transform .42s cubic-bezier(.2,1.4,.4,1)'
      stub.style.transform = 'translateX(0) rotate(0)'
      fill.style.width = '0%'
      label.textContent = t('tearHint')
      dx = 0
    }
  }
  stub.addEventListener('pointerup', finish)
  stub.addEventListener('pointercancel', finish)

  function tearApart() {
    if (done) return
    done = true
    const stubW = stub.offsetWidth
    // 两片同时换成锯齿边，像是真的从纸纤维上裂开
    applyTornEdge(stub, 'left')
    applyTornEdge(main, 'right')

    stub.style.transition = 'transform .5s cubic-bezier(.4,0,.7,1), opacity .5s'
    stub.style.transform = `translateX(${stubW * 1.9}px) rotate(26deg)`
    stub.style.opacity = '0'

    setTimeout(() => {
      main.style.transition = 'transform .55s cubic-bezier(.5,0,.75,0), opacity .55s'
      main.style.transform = 'translateY(64px) scale(.72)'
      main.style.opacity = '0'
    }, 160)

    setTimeout(() => {
      const target = state.trips.find((x) => x.id === trip.id)
      if (target && !target.tornAt) {
        target.tornAt = Date.now()
        target.updatedAt = Date.now()
        persistTrips()
      }
      showTornPanel(trip, boxed + 1)
    }, 660)
  }
}

function applyTornEdge(node, side) {
  const amp = 7
  const seg = 16
  const pts = []
  if (side === 'left') {
    pts.push('0 0', '100% 0', '100% 100%', '0 100%')
    // 左侧从下往上锯齿
    for (let i = seg; i >= 0; i--) {
      const y = (i / seg) * 100
      const x = i % 2 ? amp : 0
      pts.push(`${x}px ${y}%`)
    }
  } else {
    pts.push('0 0')
    for (let i = 0; i <= seg; i++) {
      const y = (i / seg) * 100
      const x = i % 2 ? `calc(100% - ${amp}px)` : '100%'
      pts.push(`${x} ${y}%`)
    }
    pts.push('0 100%')
  }
  node.style.clipPath = `polygon(${pts.join(',')})`
}

function showTornPanel(trip, count) {
  const dlg = $('.modal-root .dialog')
  if (!dlg) return
  const body = dlg.querySelector('.dialog-body')
  body.innerHTML = `
    <div style="display:grid;place-items:center;padding:8px 0 2px">
      <div style="width:54px;height:54px;border-radius:50%;display:grid;place-items:center;color:#fff;
                  background:linear-gradient(160deg,#4bd07a,#30b85c);box-shadow:0 16px 30px -16px rgba(48,184,92,.9)">
        <svg viewBox="0 0 24 24" style="width:26px;height:26px" fill="none" stroke="currentColor" stroke-width="2.4"
             stroke-linecap="round" stroke-linejoin="round"><path d="m5 13 4 4L19 7"/></svg>
      </div>
      <p class="sub" style="text-align:center;margin-top:14px;max-width:330px;white-space:pre-line">
        ${esc(t('tornBody', `${T.stationCode(trip.fromName)} → ${T.stationCode(trip.toName)}`))}
      </p>
      <div style="width:132px;height:80px;margin-top:14px">${boxArt(count)}</div>
      <div class="tiny muted" style="margin-top:8px">${esc(t('ticketCount', count))}</div>
    </div>`

  const head = dlg.querySelector('.dialog-head .grow')
  if (head) {
    head.querySelector('h2').textContent = t('tornTitle')
    const subNode = head.querySelector('.sub')
    if (subNode) subNode.remove()
  }

  let actions = dlg.querySelector('.dialog-actions')
  if (!actions) {
    actions = el('div', 'dialog-actions')
    dlg.append(actions)
  }
  actions.innerHTML = ''
  const openBox = el('button', 'btn primary')
  openBox.textContent = t('openBox')
  openBox.onclick = () => { closeModal(); state.view = 'box'; render() }
  const done = el('button', 'btn')
  done.textContent = t('close')
  done.onclick = () => { closeModal(); render() }
  actions.append(done, openBox)
}

/* ---------------- 分享 ---------------- */

function openShare() {
  if (!state.trips.length) return toast(t('dataEmpty'))
  let style = 'OCEAN'

  const body = el('div')
  body.innerHTML = `
    <div class="style-row" id="style-row"></div>
    <div class="poster-wrap"><canvas id="poster-preview"></canvas></div>`

  const row = body.querySelector('#style-row')
  row.innerHTML = STYLES.map((s) => `
    <button class="style-chip ${s === style ? 'on' : ''}" data-style="${s}">
      <div class="sw" style="background:linear-gradient(150deg,${gradientOf(s)[0]},${gradientOf(s)[1]})"></div>
      <small>${esc(t('shareStyles')[s])}</small>
    </button>`).join('')

  const canvas = body.querySelector('#poster-preview')

  const paint = () => {
    drawPoster(canvas, state.trips, style, {
      title: t('shareHeading'),
      footer: t('shareFooter')
    })
    // 整张卡片缩进预览框，比例和导出的完全一致
  }
  paint()

  row.addEventListener('click', (e) => {
    const chip = e.target.closest('[data-style]')
    if (!chip) return
    style = chip.dataset.style
    row.querySelectorAll('.style-chip').forEach((c) => c.classList.toggle('on', c === chip))
    paint()
  })

  openModal({
    title: t('shareTitle'),
    sub: t('shareHint'),
    body,
    wide: true,
    actions: [
      { text: t('cancel'), onClick: closeModal },
      {
        text: t('shareSave'), primary: true, onClick: async () => {
          if (!bridge) return
          const out = document.createElement('canvas')
          drawPoster(out, state.trips, style, { title: t('shareHeading'), footer: t('shareFooter') })
          const r = await bridge.savePoster(out.toDataURL('image/png'))
          if (r.ok) { toast(t('shareSaved')); closeModal() }
          else if (!r.canceled) toast(r.message || '')
        }
      }
    ]
  })
}

/* ---------------- 其它 ---------------- */

function fileUrl(p) {
  if (!p) return ''
  return 'media://photo/?p=' + encodeURIComponent(p)
}

let toastTimer = null
function toast(msg) {
  const node = $('#toast')
  node.textContent = msg
  node.classList.add('in')
  clearTimeout(toastTimer)
  toastTimer = setTimeout(() => node.classList.remove('in'), 2400)
}

async function autoBackupIfDue() {
  if (!bridge) return
  const w = state.settings.webdav
  if (!w.autoDaily || !w.server || !w.hasPassword) return
  if (Date.now() - (w.lastBackupAt || 0) < 24 * 3600 * 1000) return
  const r = await bridge.backupDav()
  if (r.ok) toast(t('backupDone', r.count))
}

/* ---------------- 演示数据（浏览器预览用） ---------------- */

function demoTrips() {
  const now = Date.now()
  return [
    {
      id: 'a1b2c3d4-0001', type: 'flight', number: 'MU5103',
      fromName: '上海虹桥国际机场', fromLat: 31.1979, fromLng: 121.3363,
      toName: '北京首都国际机场', toLat: 40.0801, toLng: 116.5846,
      date: '2026-12-18', note: '37A 靠窗', updatedAt: now,
      departTime: '08:25', arriveTime: '10:40', arriveDayOffset: 0,
      fromTerminal: '2', toTerminal: '3', tornAt: 0
    },
    {
      id: 'a1b2c3d4-0002', type: 'train', number: 'G1',
      fromName: '北京南站', fromLat: 39.865, fromLng: 116.3789,
      toName: '南京南站', toLat: 31.9695, toLng: 118.7975,
      date: '2026-12-22', note: '商务座', updatedAt: now,
      departTime: '09:00', arriveTime: '12:38', arriveDayOffset: 0,
      fromTerminal: '', toTerminal: '', tornAt: 0
    },
    {
      id: 'a1b2c3d4-0003', type: 'flight', number: 'CA1832',
      fromName: '广州白云国际机场', fromLat: 23.3924, fromLng: 113.2988,
      toName: '成都天府国际机场', toLat: 30.319, toLng: 104.441,
      date: '2026-11-20', note: '', updatedAt: now - 1000,
      departTime: '13:10', arriveTime: '15:45', arriveDayOffset: 0,
      fromTerminal: '1', toTerminal: '2', tornAt: now - 3600_000
    },
    {
      id: 'a1b2c3d4-0004', type: 'train', number: 'G7',
      fromName: '上海虹桥站', fromLat: 31.1945, fromLng: 121.3199,
      toName: '杭州东站', toLat: 30.2905, toLng: 120.2128,
      date: '2026-11-03', note: '', updatedAt: now - 2000,
      departTime: '18:12', arriveTime: '19:05', arriveDayOffset: 0,
      fromTerminal: '', toTerminal: '', tornAt: now - 7200_000
    }
  ]
}

boot()
