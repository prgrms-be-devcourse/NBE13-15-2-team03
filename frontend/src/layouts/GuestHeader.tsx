import { Link, useLocation } from 'react-router-dom'
import { useUnreadTotal } from '../api/chat.ts'
import { usePointBalance } from '../api/points.ts'
import { useAuth } from '../auth/authStore.ts'
import { UnreadCount } from '../components/UnreadCount.tsx'
import { formatPoint } from '../lib/labels.ts'
import { Logo } from './Logo.tsx'
import { useLogout } from './useLogout.ts'
import styles from './GuestHeader.module.css'

const NAVS = [
  { to: '/', label: '숙소 찾기', match: (p: string) => p === '/' || p.startsWith('/accommodations') },
  { to: '/reservations', label: '내 예약', match: (p: string) => p.startsWith('/reservations') },
  { to: '/reviews', label: '내 리뷰', match: (p: string) => p.startsWith('/reviews') },
  { to: '/points', label: '포인트', match: (p: string) => p.startsWith('/points') },
]

// 게스트 화면 상단바. 로그인 여부에 따라 오른쪽 영역이 바뀐다
export function GuestHeader() {
  const { pathname } = useLocation()
  const { user } = useAuth()
  const logout = useLogout()
  const { data: point } = usePointBalance(user !== null)
  const unread = useUnreadTotal(user !== null)

  return (
    <header className={styles.header}>
      <Logo to="/" label="304호 홈" />
      <nav aria-label="주 메뉴" className={styles.nav}>
        {NAVS.map((n) => (
          <Link
            key={n.to}
            to={n.to}
            aria-current={n.match(pathname) ? 'page' : undefined}
            className={styles.navItem}
          >
            {n.label}
          </Link>
        ))}
        <Link
          to={user?.role === 'HOST' ? '/host/chats' : '/chats'}
          aria-current={pathname.startsWith('/chats') ? 'page' : undefined}
          className={styles.navItem}
        >
          문의
          <UnreadCount count={unread} />
        </Link>
      </nav>
      {user ? (
        <div className={styles.account}>
          <Link to="/points" className={styles.point}>
            <svg
              width="16"
              height="16"
              viewBox="0 0 24 24"
              fill="none"
              stroke="currentColor"
              strokeWidth="2"
              strokeLinecap="round"
              strokeLinejoin="round"
              aria-hidden="true"
            >
              <circle cx="12" cy="12" r="9" />
              <path d="M10 16V8h3a2.5 2.5 0 010 5h-3" />
            </svg>
            {point ? formatPoint(point.balance) : '포인트'}
          </Link>
          <Link to="/me" className={styles.profile}>
            <span aria-hidden="true" className={styles.avatar}>
              {user.nickname.charAt(0)}
            </span>
            {user.nickname}
          </Link>
          <button type="button" className={styles.logout} onClick={logout}>
            로그아웃
          </button>
        </div>
      ) : (
        <div className={styles.guest}>
          <Link to="/login" className={styles.login}>
            로그인
          </Link>
          <Link to="/signup" className={styles.signup}>
            회원가입
          </Link>
        </div>
      )}
    </header>
  )
}
