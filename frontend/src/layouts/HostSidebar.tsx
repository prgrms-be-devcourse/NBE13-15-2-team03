import { Link, useLocation, useParams } from 'react-router-dom'
import { useUnreadTotal } from '../api/chat.ts'
import { useAllMyAccommodations } from '../api/host.ts'
import { useAuth } from '../auth/authStore.ts'
import { UnreadCount } from '../components/UnreadCount.tsx'
import { Logo } from './Logo.tsx'
import { useLogout } from './useLogout.ts'
import styles from './HostSidebar.module.css'

// 호스트 화면 좌측 사이드바
export function HostSidebar() {
  const { pathname } = useLocation()
  const params = useParams()
  const { data: mine } = useAllMyAccommodations()
  const id = params.id ?? mine?.content[0]?.accommodationId
  const { user } = useAuth()
  const logout = useLogout()
  const unread = useUnreadTotal(user !== null)

  const navs = [
    { to: '/host', label: '내 숙소', current: pathname === '/host' },
    {
      to: '/host/accommodations/new',
      label: '숙소 등록·수정',
      current: pathname.endsWith('/new') || pathname.endsWith('/edit'),
    },
    {
      to: id ? `/host/accommodations/${id}/rooms` : '/host',
      label: '객실 관리',
      current: pathname.endsWith('/rooms'),
    },
    {
      to: id ? `/host/accommodations/${id}/reservations` : '/host',
      label: '예약 현황',
      current: pathname.endsWith('/reservations'),
    },
    { to: '/host/blocks', label: '차단 관리', current: pathname === '/host/blocks' },
    { to: '/host/chats', label: '문의', current: pathname.startsWith('/host/chats'), unread },
  ]

  return (
    <aside className={styles.sidebar}>
      <div className={styles.brand}>
        <Logo to="/host" label="304호 호스트 센터 홈" />
        <span className={styles.brandText}>호스트 센터</span>
      </div>
      <nav aria-label="호스트 메뉴" className={styles.nav}>
        {navs.map((n) => (
          <Link
            key={n.label}
            to={n.to}
            aria-current={n.current ? 'page' : undefined}
            className={styles.navItem}
          >
            {n.label}
            {n.unread !== undefined && <UnreadCount count={n.unread} />}
          </Link>
        ))}
      </nav>
      <div className={styles.account}>
        {user && (
          <div className={styles.who}>
            <span aria-hidden="true" className={styles.avatar}>
              {user.nickname.charAt(0)}
            </span>
            <div className={styles.whoText}>
              <strong className={styles.nickname}>{user.nickname}</strong>
              <span className={styles.role}>
                {user.loginId} · {user.role}
              </span>
            </div>
          </div>
        )}
        <div className={styles.actions}>
          <Link to="/me" className={styles.action}>
            내 정보
          </Link>
          <button type="button" className={`${styles.action} ${styles.logout}`} onClick={logout}>
            로그아웃
          </button>
        </div>
      </div>
    </aside>
  )
}
