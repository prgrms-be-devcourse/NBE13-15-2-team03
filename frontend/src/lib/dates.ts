const DAY_MS = 86_400_000

// 로컬 날짜를 YYYY-MM-DD 로 바꾼다
export function toISODate(date: Date): string {
  const y = date.getFullYear()
  const m = String(date.getMonth() + 1).padStart(2, '0')
  const d = String(date.getDate()).padStart(2, '0')
  return `${y}-${m}-${d}`
}

export function parseISODate(iso: string): Date {
  const [y, m, d] = iso.split('-').map(Number)
  return new Date(y, m - 1, d)
}

export function isISODate(value: string | null | undefined): value is string {
  return !!value && /^\d{4}-\d{2}-\d{2}$/.test(value) && !Number.isNaN(parseISODate(value).getTime())
}

export function todayISO(): string {
  return toISODate(new Date())
}

export function addDays(iso: string, days: number): string {
  const date = parseISODate(iso)
  date.setDate(date.getDate() + days)
  return toISODate(date)
}

// 체크인부터 체크아웃까지의 박 수
export function nightsBetween(checkIn: string, checkOut: string): number {
  return Math.round((parseISODate(checkOut).getTime() - parseISODate(checkIn).getTime()) / DAY_MS)
}

// 2026-12-24 → 12.24
export function formatMonthDay(iso: string): string {
  return `${Number(iso.slice(5, 7))}.${iso.slice(8, 10)}`
}

// 2026-11-20T10:00:00 → 2026.11.20
export function formatDate(iso: string): string {
  return iso.slice(0, 10).replaceAll('-', '.')
}

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

// 2026-12-31 → 2026.12.31 (목)
export function formatDateWithDay(iso: string): string {
  return `${formatDate(iso)} (${WEEKDAYS[parseISODate(iso.slice(0, 10)).getDay()]})`
}

// 2026-12-01T15:03:00 → 2026.12.01 15:03
export function formatDateTime(iso: string): string {
  return `${formatDate(iso)} ${formatTime(iso)}`
}

// 2026-12-01T15:03:00 → 15:03
export function formatTime(iso: string): string {
  return iso.slice(11, 16)
}

// 같은 해면 뒤쪽 연도를 줄인다: 2026.12.24 ~ 12.26
export function formatStay(checkIn: string, checkOut: string): string {
  const end = checkIn.slice(0, 4) === checkOut.slice(0, 4) ? formatDate(checkOut).slice(5) : formatDate(checkOut)
  return `${formatDate(checkIn)} ~ ${end}`
}
