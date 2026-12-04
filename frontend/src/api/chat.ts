import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { api } from './client.ts'
import type { PageData } from './types.ts'

export interface ChatMessage {
  messageId: number
  senderId: number
  content: string
  createdAt: string
}

export interface ChatMessagePage {
  messages: ChatMessage[]
  hasNext: boolean
}

export interface ChatAccommodation {
  id: number
  name: string
}

export interface ChatCounterpart {
  userId: number
  nickname: string
}

export interface ChatRoomSummary {
  roomId: number
  accommodation: ChatAccommodation
  counterpart: ChatCounterpart
  lastMessage: string | null
  lastMessageAt: string | null
  unreadCount: number
  canSend: boolean
}

export interface ChatRoomDetail {
  roomId: number
  accommodation: ChatAccommodation
  counterpart: ChatCounterpart
  myLastReadMessageId: number | null
  counterpartLastReadMessageId: number | null
  canSend: boolean
}

export interface ChatRoomOpened {
  roomId: number
  created: boolean
}

export interface ChatPush {
  type: 'MESSAGE'
  roomId: number
  data: ChatMessage
}

export type ChatMessageCursor = { before: number; after?: never } | { after: number; before?: never }

export const CHAT_ROOMS_KEY = ['chat-rooms']
export const CHAT_MESSAGES_KEY = ['chat-messages']
export const CHAT_MESSAGE_MAX = 500
const ROOMS_SIZE = 100

export const chatRoomKey = (roomId: number) => ['chat-room', roomId]
export const chatMessagesKey = (roomId: number) => [...CHAT_MESSAGES_KEY, roomId]

export const openChatRoom = (accommodationId: number) =>
  api.post<ChatRoomOpened>('/api/chat-rooms', { body: { accommodationId } })

export const getChatRooms = () =>
  api.get<PageData<ChatRoomSummary>>('/api/chat-rooms/me', { query: { page: 0, size: ROOMS_SIZE } })

export const getChatRoom = (roomId: number) => api.get<ChatRoomDetail>(`/api/chat-rooms/${roomId}`)

export const getChatMessages = (roomId: number, cursor?: ChatMessageCursor) =>
  api.get<ChatMessagePage>(`/api/chat-rooms/${roomId}/messages`, { query: cursor })

export const sendChatMessage = (roomId: number, content: string) =>
  api.post<ChatMessage>(`/api/chat-rooms/${roomId}/messages`, { body: { content } })

export const readChatRoom = (roomId: number, lastReadMessageId: number) =>
  api.post<null>(`/api/chat-rooms/${roomId}/read`, { body: { lastReadMessageId } })

// 최근 대화순 내 대화방 목록. 앞 100개까지만 받는다
export function useChatRooms(enabled = true) {
  return useQuery({ queryKey: CHAT_ROOMS_KEY, queryFn: getChatRooms, enabled })
}

// 메뉴 배지에 쓰는 안 읽은 메시지 수 합계
export function useUnreadTotal(enabled = true): number {
  const { data } = useChatRooms(enabled)
  return data?.content.reduce((sum, room) => sum + room.unreadCount, 0) ?? 0
}

export function useChatRoom(roomId: number, enabled = true) {
  return useQuery({ queryKey: chatRoomKey(roomId), queryFn: () => getChatRoom(roomId), enabled })
}

// 최신 메시지부터 받고 이전 페이지를 앞에 붙여 가는 메시지 목록
export function useChatMessages(roomId: number, enabled = true) {
  return useInfiniteQuery({
    queryKey: chatMessagesKey(roomId),
    queryFn: ({ pageParam }) => getChatMessages(roomId, pageParam === null ? undefined : { before: pageParam }),
    initialPageParam: null as number | null,
    getNextPageParam: () => undefined,
    getPreviousPageParam: (first) => (first.hasNext ? first.messages[0]?.messageId : undefined),
    staleTime: Infinity,
    enabled,
  })
}
