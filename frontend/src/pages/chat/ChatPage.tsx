import { useParams } from 'react-router-dom'
import { useChatSocketStatus, type ChatSocketStatus } from '../../chat/chatSocket.ts'
import { Alert } from '../../components/Alert.tsx'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { Conversation } from './Conversation.tsx'
import { RoomList } from './RoomList.tsx'
import styles from './ChatPage.module.css'

interface ChatPageProps {
  area: 'guest' | 'host'
}

const BASE = { guest: '/chats', host: '/host/chats' }

const OFFLINE: Partial<Record<ChatSocketStatus, string>> = {
  reconnecting: '실시간 연결이 끊겨서 다시 연결하고 있어요. 새 메시지가 늦게 보일 수 있어요.',
  stopped: '실시간 연결이 끊겼어요. 새로고침하거나 다시 로그인해 주세요.',
}

// 문의 화면: 왼쪽에 대화방 목록, 오른쪽에 고른 대화
export function ChatPage({ area }: ChatPageProps) {
  const { roomId: raw } = useParams()
  const status = useChatSocketStatus()
  const roomId = raw !== undefined && /^[1-9]\d*$/.test(raw) ? Number(raw) : null
  const offline = OFFLINE[status]

  return (
    <main className={`${styles.main} ${styles[area]}`}>
      <section className={styles.rooms}>
        <h1>문의</h1>
        {offline && <Alert>{offline}</Alert>}
        <RoomList area={area} base={BASE[area]} activeId={roomId} />
      </section>
      <div className={styles.pane}>
        {roomId !== null && <Conversation key={roomId} roomId={roomId} />}
        {roomId === null && raw === undefined && (
          <EmptyState
            icon={EMPTY_ICON.chat}
            title="대화방을 골라 주세요"
            body="왼쪽 목록에서 대화방을 고르면 여기에 대화가 보여요."
          />
        )}
        {roomId === null && raw !== undefined && (
          <EmptyState icon={EMPTY_ICON.chat} title="대화방을 찾을 수 없어요" body="주소의 대화방 번호가 올바르지 않아요." />
        )}
      </div>
    </main>
  )
}
