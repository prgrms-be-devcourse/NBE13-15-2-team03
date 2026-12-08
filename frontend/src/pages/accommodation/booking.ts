import type { ReservedRange } from '../../api/accommodations.ts'

export const BOOKING_HORIZON_DAYS = 180

export interface BookingDates {
  checkIn: string
  checkOut: string
}

export function isNightReserved(ranges: ReservedRange[], iso: string): boolean {
  return ranges.some((r) => r.checkInDate <= iso && iso < r.checkOutDate)
}

// checkIn 부터 checkOut 전날까지 예약된 밤이 하나도 없는지
export function isRangeFree(ranges: ReservedRange[], checkIn: string, checkOut: string): boolean {
  return !ranges.some((r) => r.checkInDate < checkOut && r.checkOutDate > checkIn)
}
