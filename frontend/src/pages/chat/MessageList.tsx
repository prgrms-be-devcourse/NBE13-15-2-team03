import { Fragment, useEffect, useLayoutEffect, useRef, useState } from 'react'
import type { ChatMessage } from '../../api/chat.ts'
import { formatDateWithDay, formatTime } from '../../lib/dates.ts'
import styles from './MessageList.module.css'

interface MessageListProps {
  messages: ChatMessage[]
  myId: number
  readUpTo: number
  hasPrevious: boolean
  loadingPrevious: boolean
  failedPrevious: boolean
  onLoadPrevious: () => unknown
}

interface Snapshot {
  firstId?: number
  lastId?: number
  height: number
}

const NEAR_BOTTOM = 80

// 메시지 목록. 맨 위에 닿으면 이전 메시지를 불러오고, 맨 아래를 보고 있으면 새 메시지를 따라 내려간다
export function MessageList({
  messages,
  myId,
  readUpTo,
  hasPrevious,
  loadingPrevious,
  failedPrevious,
  onLoadPrevious,
}: MessageListProps) {
  const scroller = useRef<HTMLDivElement>(null)
  const sentinel = useRef<HTMLDivElement>(null)
  const drawn = useRef<Snapshot>({ height: 0 })
  const stuck = useRef(true)
  const [hasNew, setHasNew] = useState(false)

  const firstId = messages[0]?.messageId
  const last = messages.at(-1)
  const lastId = last?.messageId
  const lastMine = last?.senderId === myId

  useLayoutEffect(() => {
    const el = scroller.current
    if (!el || lastId === undefined) return
    const before = drawn.current
    const appended = lastId !== before.lastId
    if (before.lastId === undefined || (appended && (stuck.current || lastMine))) {
      el.scrollTop = el.scrollHeight
    } else {
      if (firstId !== before.firstId) el.scrollTop += el.scrollHeight - before.height
      if (appended) setHasNew(true)
    }
    drawn.current = { firstId, lastId, height: el.scrollHeight }
  }, [firstId, lastId, lastMine])

  useLayoutEffect(() => {
    if (scroller.current) drawn.current.height = scroller.current.scrollHeight
  })

  useEffect(() => {
    const target = sentinel.current
    if (!target || !hasPrevious || loadingPrevious || failedPrevious) return
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (entry?.isIntersecting) void onLoadPrevious()
      },
      { root: scroller.current },
    )
    observer.observe(target)
    return () => observer.disconnect()
  }, [hasPrevious, loadingPrevious, failedPrevious, onLoadPrevious])

  function follow() {
    const el = scroller.current
    if (!el) return
    stuck.current = el.scrollHeight - el.scrollTop - el.clientHeight < NEAR_BOTTOM
    if (stuck.current) setHasNew(false)
  }

  function toBottom() {
    const el = scroller.current
    if (el) el.scrollTop = el.scrollHeight
    setHasNew(false)
  }

  return (
    <div className={styles.wrap}>
      <div ref={scroller} className={styles.scroller} onScroll={follow}>
        <div ref={sentinel} className={styles.sentinel}>
          {loadingPrevious && '이전 메시지를 불러오고 있어요'}
          {failedPrevious && !loadingPrevious && (
            <button type="button" className={styles.retry} onClick={() => void onLoadPrevious()}>
              이전 메시지를 불러오지 못했어요. 다시 시도
            </button>
          )}
        </div>
        {messages.length === 0 && <p className={styles.empty}>아직 주고받은 메시지가 없어요.</p>}
        <ol className={styles.list}>
          {messages.map((message, i) => {
            const day = message.createdAt.slice(0, 10)
            const mine = message.senderId === myId
            return (
              <Fragment key={message.messageId}>
                {day !== messages[i - 1]?.createdAt.slice(0, 10) && (
                  <li className={styles.day}>{formatDateWithDay(day)}</li>
                )}
                <li className={styles.item} data-mine={mine}>
                  <p className={styles.bubble}>{message.content}</p>
                  <span className={styles.meta}>
                    {mine && message.messageId <= readUpTo && <span>읽음</span>}
                    <time dateTime={message.createdAt}>{formatTime(message.createdAt)}</time>
                  </span>
                </li>
              </Fragment>
            )
          })}
        </ol>
      </div>
      {hasNew && (
        <button type="button" className={styles.fresh} onClick={toBottom}>
          새 메시지 보기
        </button>
      )}
    </div>
  )
}
