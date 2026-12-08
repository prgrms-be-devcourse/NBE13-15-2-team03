import { addDays, todayISO } from '../../lib/dates.ts'

export const PAYMENT_WINDOW_MINUTES = 10
export const EARN_RATE = 0.05

// 목록·상세 응답에는 결제 기한이 없어 예약 생성 시각 + 10분으로 구한다
export function deadlineOf(createdAt: string): string {
  const date = new Date(createdAt)
  date.setMinutes(date.getMinutes() + PAYMENT_WINDOW_MINUTES)
  const pad = (n: number) => String(n).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`
}

export function remainingSeconds(deadline: string, now: number): number {
  return Math.max(0, Math.floor((new Date(deadline).getTime() - now) / 1000))
}

// 초 → MM:SS
export function formatCountdown(seconds: number): string {
  return `${String(Math.floor(seconds / 60)).padStart(2, '0')}:${String(seconds % 60).padStart(2, '0')}`
}

// 체크인 전날까지 취소할 수 있다
export function canCancel(checkInDate: string): boolean {
  return todayISO() < checkInDate
}

export function lastCancelDate(checkInDate: string): string {
  return addDays(checkInDate, -1)
}

export function isStayFinished(checkOutDate: string): boolean {
  return todayISO() >= checkOutDate
}

export function earnPreview(amount: number): number {
  return Math.floor(amount * EARN_RATE)
}
