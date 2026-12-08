import { Navigate, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { NoticeModal } from '../components/NoticeModal.tsx'
import { useAuth } from './authStore.ts'
import { leftBySignOut } from './session.ts'

// HOST 가 아니면 호스트 화면에 들어올 수 없게 막는다
export function RequireHost() {
  const { user } = useAuth()
  const location = useLocation()
  const navigate = useNavigate()
  if (!user) return <Navigate to="/login" replace state={leftBySignOut() ? null : { from: location.pathname + location.search }} />
  if (user.role === 'HOST') return <Outlet />
  return (
    <NoticeModal
      open
      onClose={() => navigate('/', { replace: true })}
      title="호스트 계정만 볼 수 있어요"
      body="호스트 센터는 호스트 계정으로 로그인했을 때만 들어올 수 있어요."
      status={403}
      code="FORBIDDEN"
    />
  )
}
