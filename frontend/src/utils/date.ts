export function toDateString(date: Date): string {
  const y = date.getFullYear()
  const m = `${date.getMonth() + 1}`.padStart(2, '0')
  const d = `${date.getDate()}`.padStart(2, '0')
  return `${y}-${m}-${d}`
}

export function daysAgo(days: number): string {
  const date = new Date()
  date.setDate(date.getDate() - days)
  return toDateString(date)
}

export function today(): string {
  return toDateString(new Date())
}

export function formatDateTime(value?: string): string {
  if (!value) {
    return '-'
  }
  const normalized = value.includes('T') ? value : value.replace(' ', 'T')
  const date = new Date(normalized)
  if (Number.isNaN(date.getTime())) {
    return value
  }
  return date.toLocaleString('zh-CN', { hour12: false })
}

export function formatDay(value?: string): string {
  return value ? value.slice(0, 10) : '-'
}

export function uuid(): string {
  return crypto.randomUUID().replace(/-/g, '')
}
