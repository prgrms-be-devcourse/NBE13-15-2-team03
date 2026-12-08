import styles from './UnreadCount.module.css'

const MAX = 99

// 안 읽은 메시지 수 배지. 0이면 그리지 않고 99를 넘으면 99+로 줄인다
export function UnreadCount({ count }: { count: number }) {
  if (count <= 0) return null
  return (
    <span className={styles.count} aria-label={`안 읽은 메시지 ${count}개`}>
      {count > MAX ? `${MAX}+` : count}
    </span>
  )
}
