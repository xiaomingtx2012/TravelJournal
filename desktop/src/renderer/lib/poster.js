/**
 * 分享海报：1080×1440，四种配色，和手机版 ShareCard 同一套版式。
 * 全部用 Canvas 2D 画，不依赖地图 SDK。
 */

import { distanceKm } from './ticket.js'
import { lang } from './i18n.js'

const PALETTES = {
  OCEAN: {
    top: '#0C3F8F', bottom: '#1769C4', fg: '#FFFFFF', dim: 'rgba(255,255,255,.70)',
    flight: '#FFD54F', train: '#8FD8CE', accent: '#FFD54F',
    hero: false, grid: false, panel: false
  },
  MIDNIGHT: {
    top: '#06080D', bottom: '#171D2A', fg: '#F6EFE1', dim: 'rgba(246,239,225,.55)',
    flight: '#E9C97B', train: '#79B9A6', accent: '#E9C97B',
    hero: true, grid: true, panel: false
  },
  PAPER: {
    top: '#F8F3E9', bottom: '#EDE4D3', fg: '#1F1D1A', dim: 'rgba(31,29,26,.60)',
    flight: '#B06A46', train: '#4E6B58', accent: '#1F1D1A',
    hero: true, grid: false, panel: true
  },
  SUNSET: {
    top: '#FF9463', bottom: '#AF2E63', fg: '#FFFFFF', dim: 'rgba(255,255,255,.81)',
    flight: '#FFF1CF', train: '#FFD9A8', accent: '#FFF1CF',
    hero: true, grid: false, panel: false
  }
}

export const STYLES = ['OCEAN', 'MIDNIGHT', 'PAPER', 'SUNSET']

export function gradientOf(style) {
  return [PALETTES[style].top, PALETTES[style].bottom]
}

const FONT = '"Microsoft YaHei UI", "PingFang SC", "Segoe UI", sans-serif'
const MONO = '"Cascadia Mono", Consolas, ui-monospace, monospace'

function font(size, bold = false, mono = false) {
  return `${bold ? '700' : '400'} ${size}px ${mono ? MONO : FONT}`
}

function shortName(name) {
  return (name || '').replace(/(国际机场|机场|火车站|站)$/, '').slice(0, 9)
}

function ellipsize(ctx, text, maxWidth) {
  if (ctx.measureText(text).width <= maxWidth) return text
  let cut = text
  while (cut.length && ctx.measureText(cut + '…').width > maxWidth) cut = cut.slice(0, -1)
  return cut + '…'
}

function roundedLabel(ctx, text, x, baseline, maxWidth, p) {
  const short = ellipsize(ctx, text, maxWidth)
  ctx.lineWidth = 6
  ctx.strokeStyle = p.bottom
  ctx.lineJoin = 'round'
  ctx.strokeText(short, x, baseline)
  ctx.fillStyle = p.dim
  ctx.fillText(short, x, baseline)
}

/**
 * 直接画到传入的 canvas 上。
 * @param {HTMLCanvasElement} canvas 1080×1440
 * @param {Array} trips
 * @param {string} style
 * @param {object} words 文案（标题/页脚/统计标签）
 */
export function drawPoster(canvas, trips, style, words) {
  const p = PALETTES[style] || PALETTES.OCEAN
  const w = 1080
  const h = 1440
  const pad = 64
  canvas.width = w
  canvas.height = h
  const ctx = canvas.getContext('2d')
  const zh = lang.current === 'zh'

  ctx.setTransform(1, 0, 0, 1, 0, 0)
  ctx.clearRect(0, 0, w, h)

  // 背景
  const bg = ctx.createLinearGradient(0, 0, w * 0.35, h)
  bg.addColorStop(0, p.top)
  bg.addColorStop(1, p.bottom)
  ctx.fillStyle = bg
  ctx.fillRect(0, 0, w, h)

  if (style === 'SUNSET') {
    ctx.fillStyle = 'rgba(255,255,255,.06)'
    ctx.beginPath(); ctx.arc(w * 0.86, 190, 260, 0, Math.PI * 2); ctx.fill()
    ctx.fillStyle = 'rgba(255,255,255,.04)'
    ctx.beginPath(); ctx.arc(-40, h * 0.62, 300, 0, Math.PI * 2); ctx.fill()
  }

  if (p.grid) {
    ctx.strokeStyle = zh ? 'rgba(246,239,225,.05)' : 'rgba(246,239,225,.05)'
    ctx.lineWidth = 1
    for (let x = pad; x < w - pad; x += 64) {
      ctx.beginPath(); ctx.moveTo(x, 220); ctx.lineTo(x, h - 150); ctx.stroke()
    }
    for (let y = 220; y < h - 150; y += 64) {
      ctx.beginPath(); ctx.moveTo(pad, y); ctx.lineTo(w - pad, y); ctx.stroke()
    }
  }

  const flights = trips.filter((x) => x.type === 'flight').length
  const trains = trips.filter((x) => x.type === 'train').length
  const cities = new Set(trips.flatMap((x) => [x.fromName, x.toName]).filter(Boolean)).size
  const km = Math.round(trips.reduce((s, x) => s + distanceKm(x.fromLat, x.fromLng, x.toLat, x.toLng), 0))
  const kmText = km.toLocaleString('en-US')

  const summary = p.hero
    ? (zh ? `${trips.length} 段行程 · ${flights} 次飞行 · ${trains} 次火车`
          : `${trips.length} trips · ${flights} flights · ${trains} trains`)
    : (zh ? `共 ${trips.length} 段 · ${flights} 次飞行 · ${trains} 次火车 · ${kmText} 公里`
          : `${trips.length} trips · ${flights} flights · ${trains} trains · ${kmText} km`)

  // 标题
  ctx.textAlign = 'left'
  ctx.textBaseline = 'alphabetic'
  ctx.fillStyle = p.fg
  ctx.font = font(style === 'PAPER' ? 60 : 58, true)
  ctx.fillText(words.title, pad, 136)

  if (style === 'PAPER') {
    ctx.strokeStyle = 'rgba(31,29,26,.16)'
    ctx.lineWidth = 2
    ctx.beginPath(); ctx.moveTo(pad, 168); ctx.lineTo(w - pad, 168); ctx.stroke()
  }

  let mapTop = 262
  let mapBottom = 1118

  if (p.hero) {
    ctx.fillStyle = p.fg
    ctx.font = font(150, true)
    ctx.fillText(kmText, pad, 372)
    const numW = ctx.measureText(kmText).width
    ctx.fillStyle = p.dim
    ctx.font = font(34, true)
    ctx.fillText('km', pad + numW + 16, 372)
    ctx.font = font(27)
    ctx.fillText(summary, pad, 424)
    mapTop = 476
    mapBottom = 1112
  } else {
    ctx.fillStyle = p.dim
    ctx.font = font(27)
    ctx.fillText(summary, pad, 186)
  }

  drawMap(ctx, trips, p, pad, mapTop, w - pad * 2, mapBottom - mapTop, zh)
  if (style === 'PAPER') {
    ctx.strokeStyle = 'rgba(31,29,26,.16)'
    ctx.lineWidth = 2
    ctx.strokeRect(pad - 26, mapTop - 26, w - pad * 2 + 52, mapBottom - mapTop + 52)
  }

  const bottomTop = mapBottom + 44
  if (p.hero) {
    const cols = [
      [zh ? '飞行' : 'FLIGHTS', String(flights)],
      [zh ? '火车' : 'TRAINS', String(trains)],
      [zh ? '城市' : 'CITIES', String(cities)]
    ]
    const colW = (w - pad * 2) / cols.length
    cols.forEach(([label, value], i) => {
      const x = pad + colW * i
      ctx.fillStyle = p.fg
      ctx.font = font(46, true)
      ctx.fillText(value, x, bottomTop + 48)
      ctx.fillStyle = p.dim
      ctx.font = font(22)
      ctx.fillText(label, x, bottomTop + 82)
    })
    if (p.panel) {
      ctx.strokeStyle = 'rgba(31,29,26,.13)'
      ctx.lineWidth = 1.5
      ctx.beginPath(); ctx.moveTo(pad, bottomTop - 22); ctx.lineTo(w - pad, bottomTop - 22); ctx.stroke()
    }
  } else {
    let y = bottomTop + 10
    for (const trip of trips.slice(0, 3)) {
      const icon = trip.type === 'flight' ? '✈' : '🚄'
      ctx.fillStyle = p.fg
      ctx.globalAlpha = 0.88
      ctx.font = font(30)
      const line = `${icon}  ${trip.date}  ${trip.fromName} → ${trip.toName}`
      ctx.fillText(ellipsize(ctx, line, w - pad * 2), pad, y)
      ctx.globalAlpha = 1
      y += 48
    }
  }

  ctx.fillStyle = p.dim
  ctx.font = font(26)
  ctx.fillText(words.footer, pad, h - 42)
}

function drawMap(ctx, trips, p, left, top, width, height, zh) {
  const pts = trips.filter((x) => (x.fromLat || x.toLat) && (x.fromLng || x.toLng))
  if (!pts.length) {
    const cx = left + width / 2
    const cy = top + height / 2
    ctx.save()
    // 虚线圆 + 定位针，避免大片白
    ctx.strokeStyle = p.dim
    ctx.globalAlpha = 0.32
    ctx.lineWidth = 3
    ctx.setLineDash([11, 15])
    ctx.beginPath(); ctx.arc(cx, cy - 26, 104, 0, Math.PI * 2); ctx.stroke()
    ctx.setLineDash([])
    ctx.globalAlpha = 0.62
    ctx.lineCap = 'round'
    ctx.beginPath(); ctx.arc(cx, cy - 62, 27, 0, Math.PI * 2); ctx.stroke()
    ctx.beginPath(); ctx.moveTo(cx - 18, cy - 41); ctx.lineTo(cx, cy - 8); ctx.lineTo(cx + 18, cy - 41); ctx.stroke()
    ctx.globalAlpha = 0.9
    ctx.beginPath(); ctx.arc(cx, cy - 62, 6, 0, Math.PI * 2); ctx.fillStyle = p.dim; ctx.fill()
    ctx.restore()

    ctx.textAlign = 'center'
    ctx.fillStyle = p.dim
    ctx.font = font(31, true)
    ctx.fillText(zh ? '还没有坐标' : 'No coordinates yet', cx, cy + 132)
    ctx.font = font(24)
    ctx.fillText(zh ? '补上经纬度，就能画出走过的航线' : 'Add coordinates to draw your routes', cx, cy + 178)
    ctx.textAlign = 'left'
    return
  }

  const lats = pts.flatMap((x) => [x.fromLat, x.toLat])
  const lngs = pts.flatMap((x) => [x.fromLng, x.toLng])
  const minLat = Math.min(...lats) - 2.4
  const maxLat = Math.max(...lats) + 2.4
  const minLng = Math.min(...lngs) - 3.4
  const maxLng = Math.max(...lngs) + 3.4
  const spanLat = maxLat - minLat > 0.01 ? maxLat - minLat : 1
  const spanLng = maxLng - minLng > 0.01 ? maxLng - minLng : 1

  const px = (lat, lng) => [
    left + ((lng - minLng) / spanLng) * width,
    top + (1 - (lat - minLat) / spanLat) * height
  ]

  // 航线：飞机虚线、火车实线，弧度轻微
  for (const trip of pts) {
    const [x1, y1] = px(trip.fromLat, trip.fromLng)
    const [x2, y2] = px(trip.toLat, trip.toLng)
    const isFlight = trip.type === 'flight'
    const mx = (x1 + x2) / 2
    const my = (y1 + y2) / 2
    const dx = x2 - x1
    const dy = y2 - y1
    const cx = mx - dy * 0.16
    const cy = my + dx * 0.16
    ctx.beginPath()
    ctx.moveTo(x1, y1)
    ctx.quadraticCurveTo(cx, cy, x2, y2)
    ctx.strokeStyle = isFlight ? p.flight : p.train
    ctx.lineWidth = isFlight ? 4.5 : 6
    ctx.lineCap = 'round'
    ctx.setLineDash(isFlight ? [18, 13] : [])
    ctx.stroke()
    ctx.setLineDash([])
  }

  // 端点 + 地名：坐标重合的标签只留第一个，避免叠字
  const placed = []
  const seen = new Set()
  const labels = pts.flatMap((x) => [
    [px(x.fromLat, x.fromLng), x.fromName],
    [px(x.toLat, x.toLng), x.toName]
  ])
  for (const [pt, name] of labels) {
    const key = `${Math.round(pt[0])},${Math.round(pt[1])}`
    if (seen.has(key)) continue
    seen.add(key)
    ctx.fillStyle = p.fg
    ctx.globalAlpha = 0.18
    ctx.beginPath(); ctx.arc(pt[0], pt[1], 15, 0, Math.PI * 2); ctx.fill()
    ctx.globalAlpha = 1
    ctx.beginPath(); ctx.arc(pt[0], pt[1], 6.5, 0, Math.PI * 2); ctx.fill()

    const short = shortName(name)
    if (!short) continue
    ctx.font = font(21)
    const tw = ctx.measureText(short).width
    const right = pt[0] + tw + 26 < left + width
    const x = right ? pt[0] + 14 : pt[0] - 14 - tw
    const baseline = pt[1] + 7
    const box = { x: x - 5, y: baseline - 20, w: tw + 10, h: 27 }
    if (placed.some((r) => !(box.x > r.x + r.w || box.x + box.w < r.x || box.y > r.y + r.h || box.y + box.h < r.y))) {
      continue
    }
    placed.push(box)
    roundedLabel(ctx, short, x, baseline, width, p)
  }
}
