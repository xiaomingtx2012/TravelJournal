/**
 * 票根逻辑，从手机版 data/Ticket.kt 一一对应搬过来。
 *
 * 票号、条码、站名缩写都由行程 id 稳定派生：同一条行程在电脑上和在手机上
 * 长得一模一样，票根进了集票箱也不会变样。
 */

/** Java 的 String.hashCode，用来和手机端算出同一个票号 */
export function javaHash(str) {
  let h = 0
  for (let i = 0; i < str.length; i++) {
    h = (Math.imul(31, h) + str.charCodeAt(i)) | 0
  }
  return h
}

const DATE_RE = /^\d{4}-\d{2}-\d{2}$/
const TIME_RE = /^(\d{1,2}):(\d{2})$/

export function isTorn(trip) {
  return (trip.tornAt || 0) > 0
}

/**
 * 这段行程是否还没出发。
 * 只填日期没填时刻的按当天 23:59 算，否则今天要坐的航班一过零点就判成已出行。
 * 日期非法时一律当作出行过，宁可不给撕，也不在一条读不出时间的记录上瞎撕。
 */
export function isUpcoming(date, departTime, now = Date.now()) {
  if (!DATE_RE.test(date || '')) return false
  const [y, m, d] = date.split('-').map(Number)
  const hm = TIME_RE.exec((departTime || '').trim())
  const hour = hm ? Number(hm[1]) : 23
  const minute = hm ? Number(hm[2]) : 59
  if (hour < 0 || hour > 23 || minute < 0 || minute > 59) return false
  const t = new Date(y, m - 1, d, hour, minute, 0, 0)
  // JS 的 Date 也是宽容的：2030-13-40 会滚到 2031 年，回读确认日期没被改写
  if (t.getFullYear() !== y || t.getMonth() !== m - 1 || t.getDate() !== d) return false
  return t.getTime() > now
}

export function canTear(trip, now = Date.now()) {
  return !isTorn(trip) && isUpcoming(trip.date, trip.departTime, now)
}

/** 票号：id 哈希取后 6 位 */
export function ticketNo(id) {
  const h = javaHash(id) >>> 0
  return String(h % 1000000).padStart(6, '0')
}

/** 条码：由 id 派生的黑白条序列，画出来像真的，读不出任何信息 */
export function barcodeBits(id, bars = 64) {
  let seed = (javaHash(id) * 1000003 + 17) | 0
  const rnd = () => {
    // xorshift32，确定性、够均匀
    seed ^= seed << 13
    seed ^= seed >>> 17
    seed ^= seed << 5
    return ((seed >>> 0) % 1000) / 1000
  }
  return Array.from({ length: bars }, () => rnd() < 0.55)
}

/** 站名缩写：英文取前三字母，中文取前两字 */
export function stationCode(name) {
  const text = (name || '').trim()
  if (!text) return '—'
  const latin = text.replace(/[^a-zA-Z]/g, '')
  if (latin.length >= 3) return latin.slice(0, 3).toUpperCase()
  const han = text.replace(/[^\u4e00-\u9fff]/g, '')
  if (han.length >= 2) return han.slice(0, 2)
  if (han.length === 1) return han + '·'
  return text.slice(0, 3).toUpperCase()
}

/** 票箱里的倾斜角：-2.4° ~ 2.4°，同一个 id 永远同一个角度 */
export function ticketTilt(id) {
  const h = (javaHash(id) & 0x7fffffff) % 1000
  return -2.4 + (h / 1000) * 4.8
}

/** 松手判定：拖过 55%，或者拉开一点又甩得很快 */
export function shouldTear(dragPx, stubPx, velocityX) {
  if (!stubPx || stubPx <= 0) return false
  const p = dragPx / stubPx
  return p >= 0.55 || (p >= 0.18 && velocityX >= 900)
}

/** 球面距离，海里改成公里 */
export function distanceKm(lat1, lng1, lat2, lng2) {
  const r = 6371
  const rad = (x) => (x * Math.PI) / 180
  const dLat = rad((lat2 || 0) - (lat1 || 0))
  const dLng = rad((lng2 || 0) - (lng1 || 0))
  const a = Math.sin(dLat / 2) ** 2 +
    Math.cos(rad(lat1 || 0)) * Math.cos(rad(lat2 || 0)) * Math.sin(dLng / 2) ** 2
  return 2 * r * Math.asin(Math.sqrt(Math.min(1, a)))
}

/** 列表里显示的时刻：08:25 → 11:00+1 */
export function timeRange(trip) {
  const d = (trip.departTime || '').trim()
  const a = (trip.arriveTime || '').trim()
  if (!d && !a) return ''
  if (!a) return d
  if (!d) return a
  return `${d} → ${a}${(trip.arriveDayOffset || 0) > 0 ? '+' + trip.arriveDayOffset : ''}`
}

/** 新行程的默认值，字段和手机端保持一致 */
export function blankTrip(type = 'flight') {
  return {
    id: '',
    type,
    number: '',
    fromName: '',
    fromLat: 0,
    fromLng: 0,
    toName: '',
    toLat: 0,
    toLng: 0,
    date: '',
    note: '',
    updatedAt: 0,
    departTime: '',
    arriveTime: '',
    arriveDayOffset: 0,
    fromTerminal: '',
    toTerminal: '',
    tornAt: 0
  }
}
