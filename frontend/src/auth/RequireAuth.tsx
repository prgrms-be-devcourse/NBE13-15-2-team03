import { Navigate, Outlet, useLocation } from 'react-router-dom'
import { useAuth } from './authStore.ts'
import { leftBySignOut } from './session.ts'

// 로그인하지 않았으면 로그인 화면으로 보내고, 로그인 뒤 돌아올 주소를 넘긴다
export function RequireAuth() {
  const { user } = useAuth()
  const location = useLocation()
  if (user) return <Outlet />
  return <Navigate to="/login" replace state={leftBySignOut() ? null : { from: location.pathname + location.search }} />
}
