import type { ReactNode } from 'react'
import type { BadgeTone } from '../lib/labels.ts'
import styles from './Badge.module.css'

interface BadgeProps {
  tone?: BadgeTone
  size?: 'sm' | 'md' | 'lg'
  mono?: boolean
  children: ReactNode
}

// 상태·유형·역할을 나타내는 알약형 뱃지
export function Badge({ tone = 'neutral', size = 'md', mono = false, children }: BadgeProps) {
  const cls = [styles.badge, styles[tone], styles[size], mono && styles.mono].filter(Boolean).join(' ')
  return <span className={cls}>{children}</span>
}
