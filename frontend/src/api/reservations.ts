import { keepPreviousData, useQuery } from '@tanstack/react-query'
import type { PaymentMethod, PaymentStatus, ReservationStatus } from '../lib/labels.ts'
import { api } from './client.ts'
import { ApiError, type PageData } from './types.ts'

export interface CreateReservationRequest {
  roomId: number
  checkInDate: string
  checkOutDate: string
  guestCount: number
}

export interface CreatedReservation {
  reservationId: number
  status: ReservationStatus
  totalPrice: number
  nights: number
  paymentDeadline: string
}

export interface ReservationSummary {
  reservationId: number
  status: ReservationStatus
  accommodation: { accommodationId: number; name: string }
  room: { roomId: number; name: string }
  checkInDate: string
  checkOutDate: string
  guestCount: number
  totalPrice: number
  hasReview: boolean
  createdAt: string
}

export interface Payment {
  paymentId: number
  method: PaymentMethod
  status: PaymentStatus
  amount: number
  usedPoint: number
  createdAt: string
  paidAt: string | null
  cancelledAt: string | null
}

export interface ReservationDetail {
  reservationId: number
  status: ReservationStatus
  guest: { userId: number; name: string }
  accommodation: { accommodationId: number; name: string; address: string }
  room: { roomId: number; name: string }
  checkInDate: string
  checkOutDate: string
  nights: number
  guestCount: number
  totalPrice: number
  payment: Payment | null
  createdAt: string
  cancelledAt: string | null
}

export interface PayRequest {
  method: PaymentMethod
  usePoint: number
}

export interface PayResult {
  paymentId: number
  reservationId: number
  reservationStatus: ReservationStatus
  method: PaymentMethod
  status: PaymentStatus
  amount: number
  usedPoint: number
  earnedPoint: number
  paidAt: string
}

export interface CancelResult {
  reservationId: number
  status: ReservationStatus
  cancelledAt: string
  refund: { amount: number; refundedPoint: number } | null
}

export const RESERVATIONS_KEY = ['reservations']
const STATUSES: ReservationStatus[] = ['PENDING', 'CONFIRMED', 'CANCELLED', 'FAILED']
const MERGE_SIZE = 100

export const createReservation = (body: CreateReservationRequest) =>
  api.post<CreatedReservation>('/api/reservations', { body })

export const payReservation = (id: number, body: PayRequest) =>
  api.post<PayResult>(`/api/reservations/${id}/payments`, { body })

export const cancelReservation = (id: number) => api.post<CancelResult>(`/api/reservations/${id}/cancel`)

const fetchMine = (status: ReservationStatus | undefined, page: number, size: number) =>
  api.get<PageData<ReservationSummary>>('/api/reservations/me', { query: { status, page, size } })

// 서버가 status 없는 조회를 400 으로 거절하면 상태별로 받아 합친다
async function fetchAllMine(page: number, size: number): Promise<PageData<ReservationSummary>> {
  try {
    return await fetchMine(undefined, page, size)
  } catch (e) {
    if (!(e instanceof ApiError && e.code === 'INVALID_INPUT' && e.fieldMap().status)) throw e
  }
  const pages = await Promise.all(STATUSES.map((s) => fetchMine(s, 0, MERGE_SIZE)))
  const all = pages.flatMap((p) => p.content).sort((a, b) => b.createdAt.localeCompare(a.createdAt))
  const totalPages = Math.ceil(all.length / size)
  return {
    content: all.slice(page * size, (page + 1) * size),
    page,
    size,
    totalElements: all.length,
    totalPages,
    hasNext: page + 1 < totalPages,
  }
}

export function useMyReservations(status: ReservationStatus | undefined, page: number, size: number) {
  return useQuery({
    queryKey: [...RESERVATIONS_KEY, 'me', status ?? 'ALL', page, size],
    queryFn: () => (status ? fetchMine(status, page, size) : fetchAllMine(page, size)),
    placeholderData: keepPreviousData,
  })
}

export function useReservation(id: number | string) {
  return useQuery({
    queryKey: [...RESERVATIONS_KEY, String(id)],
    queryFn: () => api.get<ReservationDetail>(`/api/reservations/${id}`),
  })
}

// 10.2 는 배열이 명세지만 객체 하나로 오는 경우도 받아 준다
export function usePayments(id: number | string, enabled: boolean) {
  return useQuery({
    queryKey: [...RESERVATIONS_KEY, String(id), 'payments'],
    queryFn: async () => {
      const data = await api.get<Payment[] | Payment | null>(`/api/reservations/${id}/payments`)
      return Array.isArray(data) ? data : data ? [data] : []
    },
    enabled,
  })
}
