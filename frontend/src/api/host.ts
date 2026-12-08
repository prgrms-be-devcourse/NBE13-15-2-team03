import { keepPreviousData, useQuery } from '@tanstack/react-query'
import type { AccommodationType, ReservationStatus, RoomGrade } from '../lib/labels.ts'
import { api } from './client.ts'
import type { PageData } from './types.ts'

export interface MyAccommodation {
  accommodationId: number
  name: string
  type: AccommodationType
  region: string
  address: string
  thumbnailUrl: string | null
  roomCount: number
  createdAt: string
}

export interface AccommodationFields {
  name: string
  description?: string
  type: AccommodationType
  region: string
  address: string
  addressDetail: string
  imageUrls: string[]
  featureIds: number[]
}

export interface RoomFields {
  name: string
  description?: string
  price: number
  grade: RoomGrade
  standardCapacity: number
  maxCapacity: number
  extraPersonFee: number
  isAvailable: boolean
  imageUrls: string[]
  featureIds: number[]
}

export interface HostReservation {
  reservationId: number
  status: ReservationStatus
  room: { roomId: number; name: string }
  guest: { userId: number; name: string }
  checkInDate: string
  checkOutDate: string
  guestCount: number
  totalPrice: number
  createdAt: string
}

export const ACCOMMODATIONS_KEY = ['accommodations']
export const IMAGE_LIMIT = 10
const ALL_SIZE = 100

export const createAccommodation = (fields: AccommodationFields) =>
  api.post<{ accommodationId: number }>('/api/accommodations', { body: fields })

export const updateAccommodation = (id: number | string, fields: Partial<AccommodationFields>) =>
  api.patch<unknown>(`/api/accommodations/${id}`, { body: fields })

export const deleteAccommodation = (id: number) => api.delete<null>(`/api/accommodations/${id}`)

export const createRoom = (accommodationId: number | string, fields: RoomFields) =>
  api.post<{ roomId: number }>(`/api/accommodations/${accommodationId}/rooms`, { body: fields })

export const updateRoom = (roomId: number, fields: Partial<RoomFields>) =>
  api.patch<unknown>(`/api/rooms/${roomId}`, { body: fields })

export const deleteRoom = (roomId: number) => api.delete<null>(`/api/rooms/${roomId}`)

export function useMyAccommodations(page: number, size: number) {
  return useQuery({
    queryKey: [...ACCOMMODATIONS_KEY, 'me', page, size],
    queryFn: () => api.get<PageData<MyAccommodation>>('/api/accommodations/me', { query: { page, size } }),
    placeholderData: keepPreviousData,
  })
}

// 숙소 선택 상자와 사이드바가 쓰는 내 숙소 전체 목록
export function useAllMyAccommodations() {
  return useMyAccommodations(0, ALL_SIZE)
}

export function useAccommodationReservations(
  id: string,
  status: ReservationStatus | undefined,
  roomId: number | undefined,
  page: number,
  size: number,
) {
  return useQuery({
    queryKey: ['reservations', 'host', id, status ?? 'ALL', roomId ?? 'ALL', page, size],
    queryFn: () =>
      api.get<PageData<HostReservation>>(`/api/accommodations/${id}/reservations`, {
        query: { status, roomId, page, size },
      }),
    placeholderData: keepPreviousData,
  })
}
