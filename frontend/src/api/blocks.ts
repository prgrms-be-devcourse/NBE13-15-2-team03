import { keepPreviousData, useQuery } from '@tanstack/react-query'
import { api } from './client.ts'
import type { PageData } from './types.ts'

export interface HostBlock {
  blockId: number
  guestId: number
  guestNickname: string
  reason: string | null
  createdAt: string
}

export const BLOCKS_KEY = ['host-blocks']
export const BLOCK_REASON_MAX = 255
const ALL_SIZE = 100

export const blockGuest = (guestId: number, reason: string) =>
  api.post<HostBlock>('/api/host/blocks', { body: { guestId, reason: reason.trim() || undefined } })

export const unblockGuest = (guestId: number) => api.delete<null>(`/api/host/blocks/${guestId}`)

export function useMyBlocks(page: number, size: number) {
  return useQuery({
    queryKey: [...BLOCKS_KEY, page, size],
    queryFn: () => api.get<PageData<HostBlock>>('/api/host/blocks', { query: { page, size } }),
    placeholderData: keepPreviousData,
  })
}

// 예약 목록에서 차단 여부를 표시할 때 쓰는 내 차단 전체 목록
export function useAllMyBlocks() {
  return useMyBlocks(0, ALL_SIZE)
}
