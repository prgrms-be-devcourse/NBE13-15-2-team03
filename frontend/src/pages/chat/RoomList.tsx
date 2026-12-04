import { Link } from 'react-router-dom'
import { useChatRooms } from '../../api/chat.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { UnreadCount } from '../../components/UnreadCount.tsx'
import { formatDate, formatMonthDay, formatTime, todayISO } from '../../lib/dates.ts'
import styles from './RoomList.module.css'

interface RoomListProps {
  area: 'guest' | 'host'
  base: string
  activeId: number | null
}

const EMPTY = {
  guest: '아직 문의한 대화가 없어요. 숙소 상세에서 문의하기를 누르면 대화가 시작돼요.',
  host: '아직 받은 문의가 없어요. 게스트가 문의를 보내면 여기에 보여요.',
}

// 오늘이면 시각, 올해면 월.일, 그 밖에는 연.월.일로 보여 준다
function formatWhen(iso: string): string {
  const today = todayISO()
  if (iso.slice(0, 10) === today) return formatTime(iso)
  return iso.slice(0, 4) === today.slice(0, 4) ? formatMonthDay(iso) : formatDate(iso)
}

// 최근 대화순 대화방 목록. 지금 열린 방을 표시한다
export function RoomList({ area, base, activeId }: RoomListProps) {
  const { data, error, isPending } = useChatRooms()

  if (error) {
    return (
      <Alert>
        {error instanceof ApiError ? `${error.message} (${error.status} ${error.code})` : '대화방 목록을 불러오지 못했어요.'}
      </Alert>
    )
  }
  if (isPending) return null
  if (data.content.length === 0) return <p className={styles.empty}>{EMPTY[area]}</p>

  return (
    <ul className={styles.list}>
      {data.content.map((room) => (
        <li key={room.roomId}>
          <Link
            to={`${base}/${room.roomId}`}
            aria-current={room.roomId === activeId ? 'page' : undefined}
            className={styles.room}
          >
            <span className={styles.line}>
              <strong className={styles.nickname}>{room.counterpart.nickname}</strong>
              {room.lastMessageAt && <span className={styles.when}>{formatWhen(room.lastMessageAt)}</span>}
            </span>
            <span className={styles.accommodation}>{room.accommodation.name}</span>
            <span className={styles.line}>
              <span className={styles.last}>{room.lastMessage}</span>
              <UnreadCount count={room.unreadCount} />
            </span>
          </Link>
        </li>
      ))}
    </ul>
  )
}
