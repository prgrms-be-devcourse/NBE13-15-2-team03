import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { api } from './client.ts'
import type { PageData } from './types.ts'

export interface MyReview {
  reviewId: number
  reservationId: number
  accommodation: { accommodationId: number; name: string }
  rating: number
  title: string | null
  body: string | null
  imageUrls: string[]
  createdAt: string
}

export interface ReviewFields {
  rating: number
  title?: string
  body?: string
  imageUrls: string[]
}

export const REVIEWS_KEY = ['reviews']
export const REVIEW_IMAGE_LIMIT = 5

export const createReview = (reservationId: number, fields: ReviewFields) =>
  api.post<{ reviewId: number }>('/api/reviews', { body: { reservationId, ...fields } })

export const updateReview = (reviewId: number, fields: ReviewFields) =>
  api.patch<MyReview>(`/api/reviews/${reviewId}`, { body: fields })

export const deleteReview = (reviewId: number) => api.delete<null>(`/api/reviews/${reviewId}`)

export function useMyReviews(page: number, size: number, enabled = true) {
  return useQuery({
    queryKey: [...REVIEWS_KEY, 'me', page, size],
    queryFn: () => api.get<PageData<MyReview>>('/api/reviews/me', { query: { page, size } }),
    placeholderData: keepPreviousData,
    enabled,
  })
}
