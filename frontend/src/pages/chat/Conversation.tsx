import { useEffect, useMemo, useRef } from 'react'
import { Link } from 'react-router-dom'
import { useAccommodation } from '../../api/accommodations.ts'
import { readChatRoom, useChatMessages, useChatRoom } from '../../api/chat.ts'
import type { ChatAccommodation } from '../../api/chat.ts'
import { ApiError } from '../../api/types.ts'
import { useAuth } from '../../auth/authStore.ts'
import { applyRead, mergeHeld, setActiveRoom } from '../../chat/chatSync.ts'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { ErrorCode } from '../../components/ErrorCode.tsx'
import { usePageVisible } from '../../lib/usePageVisible.ts'
import { Composer } from './Composer.tsx'
import { MessageList } from './MessageList.tsx'
import styles from './Conversation.module.css'

const FAILED: Record<string, string> = {
  CHAT_ROOM_NOT_FOUND: '대화방을 찾을 수 없어요',
  CHAT_ROOM_ACCESS_DENIED: '볼 수 없는 대화방이에요',
}

// 대화방을 열 수 없을 때 이유와 에러 코드를 보여 준다
function Failure({ error }: { error: Error }) {
  const api = error instanceof ApiError ? error : null
  return (
    <EmptyState
      icon={EMPTY_ICON.chat}
      title={(api && FAILED[api.code]) ?? '대화를 불러오지 못했어요'}
      body={api?.message ?? '잠시 뒤에 다시 시도해 주세요.'}
      action={api && <ErrorCode status={api.status} code={api.code} />}
    />
  )
}

// 숙소 이름. 보낼 수 없는 방이면 숙소가 남아 있는지 확인하고, 확인된 숙소에만 링크를 건다
function AccommodationName({ accommodation, closed }: { accommodation: ChatAccommodation; closed: boolean }) {
  const alive = useAccommodation(String(accommodation.id), closed).isSuccess
  if (closed && !alive) return <span className={styles.accommodation}>{accommodation.name}</span>
  return (
    <Link to={`/accommodations/${accommodation.id}`} className={styles.accommodation}>
      {accommodation.name}
    </Link>
  )
}

// 대화방 하나: 상대 정보, 메시지 목록, 입력창. 열려 있는 동안 받은 메시지를 읽음 처리한다
export function Conversation({ roomId }: { roomId: number }) {
  const { user } = useAuth()
  const room = useChatRoom(roomId)
  const messages = useChatMessages(roomId)
  const visible = usePageVisible()
  const requested = useRef(0)

  const list = useMemo(() => messages.data?.pages.flatMap((page) => page.messages) ?? [], [messages.data])
  const loaded = messages.data !== undefined
  const lastId = list.at(-1)?.messageId
  const myRead = room.data ? (room.data.myLastReadMessageId ?? 0) : null

  useEffect(() => {
    setActiveRoom(roomId)
    return () => setActiveRoom(null)
  }, [roomId])

  useEffect(() => {
    if (loaded) mergeHeld(roomId)
  }, [loaded, roomId])

  useEffect(() => {
    if (!visible || lastId === undefined || myRead === null) return
    if (lastId <= myRead || lastId <= requested.current) return
    requested.current = lastId
    readChatRoom(roomId, lastId).then(
      () => applyRead(roomId, lastId),
      () => {
        requested.current = 0
      },
    )
  }, [visible, lastId, myRead, roomId])

  const failure = (room.data ? null : room.error) ?? (loaded ? null : messages.error)
  if (failure) return <Failure error={failure} />
  if (!user || !room.data || !loaded) return <section className={styles.box} />

  return (
    <section className={styles.box}>
      <header className={styles.head}>
        <strong className={styles.nickname}>{room.data.counterpart.nickname}</strong>
        <AccommodationName accommodation={room.data.accommodation} closed={!room.data.canSend} />
      </header>
      <MessageList
        messages={list}
        myId={user.userId}
        readUpTo={room.data.counterpartLastReadMessageId ?? 0}
        hasPrevious={messages.hasPreviousPage}
        loadingPrevious={messages.isFetchingPreviousPage}
        failedPrevious={messages.isFetchPreviousPageError}
        onLoadPrevious={messages.fetchPreviousPage}
      />
      <Composer roomId={roomId} canSend={room.data.canSend} />
    </section>
  )
}
