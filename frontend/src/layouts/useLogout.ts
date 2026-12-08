import { useNavigate } from 'react-router-dom'
import { logout } from '../api/auth.ts'
import { signOutLocal } from '../auth/session.ts'

// 서버에 로그아웃을 알리고 토큰을 지운 뒤 로그인 화면으로 보낸다
export function useLogout() {
  const navigate = useNavigate()
  return async () => {
    await logout().catch(() => undefined)
    signOutLocal()
    navigate('/login')
  }
}
