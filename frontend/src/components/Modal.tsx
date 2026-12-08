import { useEffect, useId, useRef, type ReactNode } from 'react'
import { createPortal } from 'react-dom'
import styles from './Modal.module.css'

interface ModalProps {
  open: boolean
  onClose: () => void
  title: string
  width?: number
  padding?: number | string
  align?: 'start' | 'center'
  alert?: boolean
  hideClose?: boolean
  icon?: ReactNode
  gap?: number
  titleSize?: 26 | 28
  children: ReactNode
}

// 화면 가운데에 뜨는 모달. Esc 와 배경 클릭으로 닫힌다
export function Modal({
  open,
  onClose,
  title,
  width = 480,
  padding = 28,
  align = 'start',
  alert = false,
  hideClose = false,
  icon,
  gap = 16,
  titleSize = 26,
  children,
}: ModalProps) {
  const titleId = useId()
  const dialogRef = useRef<HTMLDivElement>(null)

  const onCloseRef = useRef(onClose)

  useEffect(() => {
    onCloseRef.current = onClose
  })

  useEffect(() => {
    if (!open) return
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') onCloseRef.current()
    }
    const prevOverflow = document.body.style.overflow
    document.body.style.overflow = 'hidden'
    document.addEventListener('keydown', onKey)
    dialogRef.current?.focus()
    return () => {
      document.body.style.overflow = prevOverflow
      document.removeEventListener('keydown', onKey)
    }
  }, [open])

  if (!open) return null

  return createPortal(
    <div
      className={styles.overlay}
      onMouseDown={(e) => {
        if (e.target === e.currentTarget) onClose()
      }}
    >
      <div
        ref={dialogRef}
        role={alert ? 'alertdialog' : 'dialog'}
        aria-modal="true"
        aria-labelledby={titleId}
        tabIndex={-1}
        className={[styles.dialog, align === 'center' && styles.center].filter(Boolean).join(' ')}
        style={{ width, padding, gap }}
      >
        {icon}
        <div className={styles.header}>
          <h2 id={titleId} className={styles.title} style={{ fontSize: titleSize }}>
            {title}
          </h2>
          {!hideClose && (
            <button type="button" aria-label="닫기" className={styles.close} onClick={onClose}>
              <svg
                width="18"
                height="18"
                viewBox="0 0 24 24"
                fill="none"
                stroke="currentColor"
                strokeWidth="2"
                strokeLinecap="round"
                aria-hidden="true"
              >
                <path d="M6 6l12 12M18 6L6 18" />
              </svg>
            </button>
          )}
        </div>
        {children}
      </div>
    </div>,
    document.body,
  )
}
