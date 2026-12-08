import type { ReactNode } from 'react'
import styles from './EmptyState.module.css'

interface EmptyStateProps {
  icon: string
  title: string
  body: string
  action?: ReactNode
}

// 목록이 비었거나 대상을 찾을 수 없을 때 보여 주는 안내 카드
export function EmptyState({ icon, title, body, action }: EmptyStateProps) {
  return (
    <section className={styles.card}>
      <span aria-hidden="true" className={styles.icon}>
        <svg
          width="32"
          height="32"
          viewBox="0 0 24 24"
          fill="none"
          stroke="currentColor"
          strokeWidth="1.8"
          strokeLinecap="round"
          strokeLinejoin="round"
        >
          <path d={icon} />
        </svg>
      </span>
      <h2 className={styles.title}>{title}</h2>
      <p className={styles.body}>{body}</p>
      {action}
    </section>
  )
}
