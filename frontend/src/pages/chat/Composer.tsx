import { useRef, useState, type KeyboardEvent } from 'react'
import { useQueryClient } from '@tanstack/react-query'
import { CHAT_MESSAGE_MAX, chatRoomKey, sendChatMessage } from '../../api/chat.ts'
import { ApiError } from '../../api/types.ts'
import { applySent } from '../../chat/chatSync.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import styles from './Composer.module.css'

interface ComposerProps {
  roomId: number
  canSend: boolean
}

// 메시지 입력창. Enter 로 보내고 Shift+Enter 로 줄을 바꾼다
export function Composer({ roomId, canSend }: ComposerProps) {
  const queryClient = useQueryClient()
  const input = useRef<HTMLTextAreaElement>(null)
  const [text, setText] = useState('')
  const [pending, setPending] = useState(false)
  const [error, setError] = useState<string | null>(null)
  const ready = canSend && !pending && text.trim().length > 0

  async function send() {
    if (!ready) return
    setPending(true)
    setError(null)
    try {
      const message = await sendChatMessage(roomId, text.trim())
      applySent(roomId, message)
      setText('')
    } catch (e) {
      setError(e instanceof ApiError ? `${e.message} (${e.status} ${e.code})` : '메시지를 보내지 못했어요.')
      void queryClient.invalidateQueries({ queryKey: chatRoomKey(roomId) })
    } finally {
      setPending(false)
      input.current?.focus()
    }
  }

  function onKeyDown(e: KeyboardEvent<HTMLTextAreaElement>) {
    if (e.key !== 'Enter' || e.shiftKey || e.nativeEvent.isComposing) return
    e.preventDefault()
    void send()
  }

  return (
    <form
      className={styles.form}
      onSubmit={(e) => {
        e.preventDefault()
        void send()
      }}
    >
      {error && <Alert>{error}</Alert>}
      {!canSend && <p className={styles.closed}>이 대화방에서는 메시지를 보낼 수 없어요.</p>}
      <div className={styles.row}>
        <textarea
          ref={input}
          rows={2}
          maxLength={CHAT_MESSAGE_MAX}
          value={text}
          disabled={!canSend}
          readOnly={pending}
          placeholder="메시지를 입력해 주세요"
          aria-label="메시지"
          className={styles.textarea}
          onChange={(e) => setText(e.target.value)}
          onKeyDown={onKeyDown}
        />
        <Button type="submit" disabled={!ready}>
          보내기
        </Button>
      </div>
      <div className={styles.foot}>
        <span>Enter로 보내고 Shift+Enter로 줄을 바꿔요</span>
        <span>
          {text.length} / {CHAT_MESSAGE_MAX}
        </span>
      </div>
    </form>
  )
}
