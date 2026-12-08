import type { ReactNode } from 'react'
import { Alert } from './Alert.tsx'
import { Button } from './Button.tsx'
import { Modal } from './Modal.tsx'
import code from './ErrorCode.module.css'
import styles from './NoticeModal.module.css'

interface ConfirmModalProps {
  open: boolean
  onClose: () => void
  onConfirm: () => void
  title: string
  body: ReactNode
  request: string
  confirmLabel: string
  pending?: boolean
  error?: string | null
}

const TRASH_ICON = (
  <span aria-hidden="true" className={styles.icon}>
    <svg
      width="30"
      height="30"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2.2"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d="M4 7h16M9 7V4h6v3M6 7l1 13h10l1-13M10 11v6M14 11v6" />
    </svg>
  </span>
)

// 삭제 전에 한 번 더 묻는 확인 모달. 보낼 요청을 고정폭 글꼴로 보여 준다
export function ConfirmModal({
  open,
  onClose,
  onConfirm,
  title,
  body,
  request,
  confirmLabel,
  pending = false,
  error,
}: ConfirmModalProps) {
  return (
    <Modal
      open={open}
      onClose={onClose}
      title={title}
      width={400}
      padding={32}
      gap={14}
      align="center"
      icon={TRASH_ICON}
      alert
      hideClose
    >
      <p className={styles.body}>{body}</p>
      <code className={code.code}>{request}</code>
      {error && <Alert>{error}</Alert>}
      <div className={styles.actions}>
        <button type="button" className={styles.close} onClick={onClose}>
          취소
        </button>
        <Button size="lg" disabled={pending} onClick={onConfirm}>
          {confirmLabel}
        </Button>
      </div>
    </Modal>
  )
}
