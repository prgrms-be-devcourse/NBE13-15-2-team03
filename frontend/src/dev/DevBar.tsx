import { useEffect, useState } from 'react'
import { reissue } from '../api/client.ts'
import { useAuth } from '../auth/authStore.ts'
import { useChatSocketStatus } from '../chat/chatSocket.ts'
import type { ChatSocketStatus } from '../chat/chatSocket.ts'
import { formatCountdown } from '../pages/reservation/rules.ts'
import { useNow } from '../lib/useNow.ts'
import { useApiLog } from './apiLog.ts'
import styles from './DevBar.module.css'

const HEIGHT_VAR = '--devbar-height'
const OPEN_HEIGHT = 168
const CLOSED_HEIGHT = 68
const SOCKET_LABEL: Record<ChatSocketStatus, string> = {
  idle: '꺼짐',
  connecting: '연결 중',
  connected: '연결됨',
  reconnecting: '다시 연결 중',
  stopped: '멈춤',
}

function clock(at: number): string {
  const d = new Date(at)
  return [d.getHours(), d.getMinutes(), d.getSeconds()].map((n) => String(n).padStart(2, '0')).join(':')
}

// 개발 모드에서만 보이는 도구 바: 토큰 남은 시간, 재발급, 실시간 연결 상태, 로그인 계정, 최근 API 호출
export function DevBar() {
  const { accessToken, expiresAt, user } = useAuth()
  const socket = useChatSocketStatus()
  const calls = useApiLog()
  const now = useNow()
  const [open, setOpen] = useState(true)
  const [pending, setPending] = useState(false)

  useEffect(() => {
    document.documentElement.style.setProperty(HEIGHT_VAR, `${open ? OPEN_HEIGHT : CLOSED_HEIGHT}px`)
    return () => {
      document.documentElement.style.removeProperty(HEIGHT_VAR)
    }
  }, [open])

  const left = expiresAt ? Math.max(0, Math.floor((expiresAt - now) / 1000)) : 0

  async function onReissue() {
    setPending(true)
    await reissue().catch(() => undefined)
    setPending(false)
  }

  return (
    <section aria-label="개발 도구" className={styles.bar} data-open={open}>
      <div className={styles.top}>
        <span className={styles.tag}>DEV</span>
        {accessToken ? (
          <div className={styles.token}>
            <span>
              Access 토큰 <strong data-expired={left === 0}>{left > 0 ? formatCountdown(left) : '만료'}</strong>
              {left > 0 && ' 남음'}
            </span>
            <button type="button" className={styles.reissue} disabled={pending} onClick={onReissue}>
              재발급
            </button>
            <span className={styles.dim}>Refresh 쿠키 · HttpOnly라 남은 기간은 볼 수 없어요</span>
          </div>
        ) : (
          <span className={styles.dim}>토큰 없음 · 공개 API만 호출할 수 있어요</span>
        )}
        <span className={styles.socket}>
          실시간 <strong data-status={socket}>{SOCKET_LABEL[socket]}</strong>
        </span>
        <span className={styles.who}>{user ? `${user.loginId} · ${user.role} · userId ${user.userId}` : '비로그인'}</span>
        <button type="button" aria-expanded={open} className={styles.toggle} onClick={() => setOpen(!open)}>
          {open ? 'API 로그 접기' : `API 로그 펼치기 (${calls.length})`}
        </button>
      </div>
      {open && (
        <div role="table" aria-label="최근 API 호출" className={styles.logs}>
          {calls.length === 0 && <span className={styles.none}>아직 API 호출이 없어요</span>}
          {calls.map((c) => (
            <div key={c.id} role="row" className={styles.row}>
              <span role="cell" className={styles.time}>
                {clock(c.at)}
              </span>
              <span role="cell" className={styles.method}>
                {c.method}
              </span>
              <span role="cell" className={styles.path} title={c.path}>
                {c.path}
              </span>
              <span role="cell" className={styles.status} data-ok={c.ok}>
                {c.label}
              </span>
              <span role="cell" className={styles.ms}>
                {c.ms !== null && `${c.ms}ms`}
              </span>
            </div>
          ))}
        </div>
      )}
    </section>
  )
}
