import { useState, type ReactNode } from 'react'
import styles from './Photo.module.css'

interface PhotoProps {
  src: string | null | undefined
  alt: string
  className?: string
  children?: ReactNode
}

// 이미지 URL 이 없거나 불러오지 못하면 회색 상자를 보여 준다
export function Photo({ src, alt, className, children }: PhotoProps) {
  const [failed, setFailed] = useState(false)
  const show = !!src && !failed

  return (
    <div className={[styles.box, className].filter(Boolean).join(' ')}>
      {show ? (
        <img src={src} alt={alt} loading="lazy" className={styles.img} onError={() => setFailed(true)} />
      ) : (
        <span className={styles.placeholder}>{alt}</span>
      )}
      {children}
    </div>
  )
}
