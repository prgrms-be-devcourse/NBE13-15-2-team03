import { keepPreviousData, useQuery } from '@tanstack/react-query'
import type { PointType } from '../lib/labels.ts'
import { api } from './client.ts'
import type { PageData } from './types.ts'

export interface PointBalance {
  balance: number
}

export const POINT_BALANCE_KEY = ['points', 'me']

export function usePointBalance(enabled = true) {
  return useQuery({
    queryKey: POINT_BALANCE_KEY,
    queryFn: () => api.get<PointBalance>('/api/points/me'),
    enabled,
  })
}

export interface PointHistory {
  pointHistoryId: number
  type: PointType
  amount: number
  reservationId: number | null
  createdAt: string
}

export function usePointHistory(type: PointType | undefined, page: number, size: number) {
  return useQuery({
    queryKey: [...POINT_BALANCE_KEY, 'history', type ?? 'ALL', page, size],
    queryFn: () => api.get<PageData<PointHistory>>('/api/points/me/history', { query: { type, page, size } }),
    placeholderData: keepPreviousData,
  })
}
