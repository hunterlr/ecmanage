/**
 * 电商页面的显示格式化。
 */

/** 金额：保留两位小数；空值显示 -。 */
export function formatPrice(value) {
  if (value === null || value === undefined || value === '') return '-'
  const num = Number(value)
  return Number.isNaN(num) ? '-' : num.toFixed(2)
}

/** 平台字典值转显示文案；字典未加载或没有该项时原样返回。 */
export function platformLabel(platform, platformOptions) {
  if (!platform) return ''
  const hit = (platformOptions || []).find((item) => String(item.dictValue) === String(platform))
  return hit ? hit.dictLabel : platform
}

/** 店铺显示：店铺名 · 平台。 */
export function shopLabel(name, platform, platformOptions) {
  const label = platformLabel(platform, platformOptions)
  return label ? `${name || ''} · ${label}` : name || ''
}

/** 今天（不含时间）。 */
function today() {
  const d = new Date()
  d.setHours(0, 0, 0, 0)
  return d
}

/**
 * 工单截止日期的提示。
 *
 * @param {string|null} dueDate yyyy-MM-dd
 * @param {string} status 工单状态，2 = 处理完成
 * @returns {{ kind: 'overdue'|'today'|'normal', days: number }}
 */
export function dueInfo(dueDate, status) {
  if (!dueDate || status === '2') return { kind: 'normal', days: 0 }
  const due = new Date(`${dueDate}T00:00:00`)
  if (Number.isNaN(due.getTime())) return { kind: 'normal', days: 0 }
  const diff = Math.round((today().getTime() - due.getTime()) / 86400000)
  if (diff > 0) return { kind: 'overdue', days: diff }
  if (diff === 0) return { kind: 'today', days: 0 }
  return { kind: 'normal', days: 0 }
}
