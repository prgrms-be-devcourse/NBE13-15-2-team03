import { Outlet } from 'react-router-dom'
import { GuestHeader } from './GuestHeader.tsx'
import styles from './Layout.module.css'

// 게스트·계정 화면 공통 틀: 상단바 + 본문
export function GuestLayout() {
  return (
    <div className={styles.guest}>
      <GuestHeader />
      <Outlet />
    </div>
  )
}
