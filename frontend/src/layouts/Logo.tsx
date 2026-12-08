import { Link } from 'react-router-dom'
import styles from './Logo.module.css'

interface LogoProps {
  to: string
  label: string
}

// 상단바와 사이드바가 함께 쓰는 304호 로고
export function Logo({ to, label }: LogoProps) {
  return (
    <Link to={to} aria-label={label} className={styles.logo}>
      304호
    </Link>
  )
}
