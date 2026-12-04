import type { InfiniteData } from '@tanstack/react-query'
import {
  CHAT_MESSAGES_KEY,
  CHAT_ROOMS_KEY,
  chatMessagesKey,
  chatRoomKey,
  getChatMessages,
  type ChatMessage,
  type ChatMessagePage,
  type ChatPush,
  type ChatRoomDetail,
  type ChatRoomSummary,
} from '../api/chat.ts'
import type { PageData } from '../api/types.ts'
import { authStore } from '../auth/authStore.ts'
import { queryClient } from '../queryClient.ts'

type MessagesData = InfiniteData<ChatMessagePage, number | null>
type ReadField = 'myLastReadMessageId' | 'counterpartLastReadMessageId'

let activeRoomId: number | null = null
const held = new Map<number, ChatMessage[]>()

// 화면에 열려 있는 방을 기록한다. 방을 닫으면 null 을 넘긴다
export function setActiveRoom(roomId: number | null) {
  activeRoomId = roomId
  held.clear()
}

// 그 방이 열려 있고 탭이 보이는 상태인지 알려 준다
export function isWatching(roomId: number): boolean {
  return activeRoomId === roomId && document.visibilityState === 'visible'
}

// 메시지 캐시의 마지막 페이지에 새 메시지를 붙인다. 캐시가 없으면 false 를 돌려준다
function appendMessages(roomId: number, incoming: ChatMessage[]): boolean {
  const key = chatMessagesKey(roomId)
  const data = queryClient.getQueryData<MessagesData>(key)
  if (!data) return false

  const known = new Set(data.pages.flatMap((page) => page.messages.map((m) => m.messageId)))
  const fresh = incoming.filter((m) => !known.has(m.messageId))
  if (fresh.length === 0) return true

  const last = data.pages.length - 1
  queryClient.setQueryData<MessagesData>(key, {
    ...data,
    pages: data.pages.map((page, i) =>
      i === last
        ? { ...page, messages: [...page.messages, ...fresh].sort((a, b) => a.messageId - b.messageId) }
        : page,
    ),
  })
  return true
}

// 방 목록 캐시에서 그 방의 마지막 메시지를 고치고 맨 위로 올린다. 목록에 없는 방이면 다시 조회한다
function touchRoom(roomId: number, message: ChatMessage, unread: boolean) {
  const data = queryClient.getQueryData<PageData<ChatRoomSummary>>(CHAT_ROOMS_KEY)
  const room = data?.content.find((r) => r.roomId === roomId)
  if (!data || !room) {
    void queryClient.invalidateQueries({ queryKey: CHAT_ROOMS_KEY })
    return
  }
  const touched: ChatRoomSummary = {
    ...room,
    lastMessage: message.content,
    lastMessageAt: message.createdAt,
    unreadCount: room.unreadCount + (unread ? 1 : 0),
  }
  queryClient.setQueryData<PageData<ChatRoomSummary>>(CHAT_ROOMS_KEY, {
    ...data,
    content: [touched, ...data.content.filter((r) => r.roomId !== roomId)],
  })
}

// 방 상세 캐시의 읽은 위치를 앞으로만 옮긴다
function advanceRead(roomId: number, field: ReadField, messageId: number) {
  queryClient.setQueryData<ChatRoomDetail>(
    chatRoomKey(roomId),
    (room) => room && { ...room, [field]: Math.max(room[field] ?? 0, messageId) },
  )
}

// 실시간으로 받은 메시지를 캐시에 반영한다
export function applyPush(push: ChatPush) {
  if (push.type !== 'MESSAGE') return
  const { roomId, data: message } = push
  const mine = message.senderId === authStore.get().user?.userId

  if (!appendMessages(roomId, [message]) && roomId === activeRoomId) {
    held.set(roomId, [...(held.get(roomId) ?? []), message])
  }
  touchRoom(roomId, message, !mine && !isWatching(roomId))
  advanceRead(roomId, mine ? 'myLastReadMessageId' : 'counterpartLastReadMessageId', message.messageId)
}

// 방을 처음 불러오는 동안 받아 둔 메시지를 캐시에 합친다
export function mergeHeld(roomId: number) {
  const messages = held.get(roomId)
  if (!messages) return
  held.delete(roomId)
  appendMessages(roomId, messages)
}

// 내가 보낸 메시지를 캐시에 반영한다
export function applySent(roomId: number, message: ChatMessage) {
  appendMessages(roomId, [message])
  touchRoom(roomId, message, false)
  advanceRead(roomId, 'myLastReadMessageId', message.messageId)
}

// 읽음 처리한 결과를 캐시에 반영한다
export function applyRead(roomId: number, messageId: number) {
  advanceRead(roomId, 'myLastReadMessageId', messageId)
  queryClient.setQueryData<PageData<ChatRoomSummary>>(
    CHAT_ROOMS_KEY,
    (data) =>
      data && { ...data, content: data.content.map((r) => (r.roomId === roomId ? { ...r, unreadCount: 0 } : r)) },
  )
}

// 가진 메시지 뒤에 온 메시지를 모두 받아 붙인다. 가진 메시지가 없으면 처음부터 다시 조회한다
async function catchUp(roomId: number) {
  const data = queryClient.getQueryData<MessagesData>(chatMessagesKey(roomId))
  let after = data?.pages.at(-1)?.messages.at(-1)?.messageId
  if (after === undefined) {
    await queryClient.invalidateQueries({ queryKey: chatMessagesKey(roomId) })
    return
  }
  for (;;) {
    const page = await getChatMessages(roomId, { after })
    appendMessages(roomId, page.messages)
    const last = page.messages.at(-1)?.messageId
    if (!page.hasNext || last === undefined) return
    after = last
  }
}

// 다시 연결된 뒤, 끊긴 동안 놓친 변경을 맞춘다
export async function resync() {
  const roomId = activeRoomId
  void queryClient.invalidateQueries({ queryKey: CHAT_ROOMS_KEY })
  queryClient.removeQueries({ queryKey: CHAT_MESSAGES_KEY, predicate: (query) => query.queryKey[1] !== roomId })
  if (roomId === null) return
  void queryClient.invalidateQueries({ queryKey: chatRoomKey(roomId) })
  await catchUp(roomId)
}
