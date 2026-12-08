import { Outlet } from 'react-router-dom'
import { HostSidebar } from './HostSidebar.tsx'
import styles from './Layout.module.css'

// 호스트 화면 공통 틀: 사이드바 + 본문
export function HostLayout() {
  return (
    <div className={styles.host}>
      <HostSidebar />
      <div className={styles.hostBody}>
        <Outlet />
      </div>
    </div>
  )
}
