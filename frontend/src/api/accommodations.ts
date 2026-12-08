import { keepPreviousData, useQueries, useQuery } from '@tanstack/react-query'
import type {
  AccommodationSort,
  AccommodationType,
  FeatureCategory,
  FeatureTarget,
  ReviewSort,
  RoomGrade,
} from '../lib/labels.ts'
import { api } from './client.ts'
import type { PageData } from './types.ts'

export interface Feature {
  featureId: number
  code: string
  name: string
  category: FeatureCategory
  target?: FeatureTarget
}

export interface AccommodationSummary {
  accommodationId: number
  name: string
  type: AccommodationType
  region: string
  address: string
  thumbnailUrl: string | null
  minPrice: number | null
  averageRating: number
  reviewCount: number
}

export interface AccommodationQuery {
  region?: string
  type?: string
  featureIds?: number[]
  minPrice?: number
  maxPrice?: number
  guestCount?: number
  checkIn?: string
  checkOut?: string
  sort: AccommodationSort
  page: number
  size: number
}

export interface Room {
  roomId: number
  name: string
  description: string | null
  price: number
  grade: RoomGrade
  standardCapacity: number
  maxCapacity: number
  extraPersonFee: number
  isAvailable: boolean
  imageUrls: string[]
  features: Feature[]
}

export interface AccommodationDetail {
  accommodationId: number
  host: { hostId: number; nickname: string }
  name: string
  description: string | null
  type: AccommodationType
  region: string
  address: string
  addressDetail: string
  imageUrls: string[]
  features: Feature[]
  averageRating: number
  reviewCount: number
  rooms: Room[]
  createdAt: string
}

export interface ReservedRange {
  checkInDate: string
  checkOutDate: string
}

export interface ReservedDates {
  accommodationId: number
  from: string
  to: string
  rooms: { roomId: number; name: string; reservedRanges: ReservedRange[] }[]
}

export interface Review {
  reviewId: number
  rating: number
  title: string | null
  body: string | null
  imageUrls: string[]
  author: { userId: number; nickname: string }
  roomName: string
  createdAt: string
}

export interface AccommodationReviews {
  averageRating: number
  reviewCount: number
  reviews: PageData<Review>
}

export function useFeatures(target: FeatureTarget) {
  return useQuery({
    queryKey: ['features', target],
    queryFn: () => api.get<Feature[]>('/api/features', { query: { target } }),
    staleTime: Infinity,
  })
}

export function useAccommodations(query: AccommodationQuery) {
  return useQuery({
    queryKey: ['accommodations', query],
    queryFn: () =>
      api.get<PageData<AccommodationSummary>>('/api/accommodations', {
        query: { ...query, featureIds: query.featureIds?.join(',') },
      }),
    placeholderData: keepPreviousData,
  })
}

export function useAccommodation(id: string, enabled = true) {
  return useQuery({
    queryKey: ['accommodations', id],
    queryFn: () => api.get<AccommodationDetail>(`/api/accommodations/${id}`),
    enabled,
  })
}

export function useAccommodationReviews(id: string, sort: ReviewSort, page: number, size: number) {
  return useQuery({
    queryKey: ['accommodations', id, 'reviews', sort, page, size],
    queryFn: () =>
      api.get<AccommodationReviews>(`/api/accommodations/${id}/reviews`, { query: { sort, page, size } }),
    placeholderData: keepPreviousData,
  })
}

// 6.3 은 한 번에 90일까지만 받으므로 기간을 나눠 부르고 합친다. 실패는 failed 로 알린다
export function useReservedDates(id: string, windows: { from: string; to: string }[]) {
  return useQueries({
    queries: windows.map((w) => ({
      queryKey: ['accommodations', id, 'reserved-dates', w.from, w.to],
      queryFn: () =>
        api.get<ReservedDates>(`/api/accommodations/${id}/reserved-dates`, { query: { from: w.from, to: w.to } }),
    })),
    combine: (results) => {
      const byRoom = new Map<number, ReservedRange[]>()
      for (const r of results) {
        for (const room of r.data?.rooms ?? []) {
          byRoom.set(room.roomId, [...(byRoom.get(room.roomId) ?? []), ...room.reservedRanges])
        }
      }
      return {
        byRoom,
        failed: results.some((r) => r.isError),
        error: results.find((r) => r.error)?.error ?? null,
        pending: results.some((r) => r.isPending),
      }
    },
  })
}
