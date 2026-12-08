import type { ReactNode } from 'react'
import styles from './Alert.module.css'

// 폼 위에 띄우는 에러 요약 배너
export function Alert({ children }: { children: ReactNode }) {
  return (
    <p role="alert" className={styles.alert}>
      {children}
    </p>
  )
}
