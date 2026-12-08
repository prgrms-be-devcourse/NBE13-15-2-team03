import type { ReactNode } from 'react'
import { ErrorCode } from './ErrorCode.tsx'
import { Modal } from './Modal.tsx'
import styles from './NoticeModal.module.css'

interface NoticeModalProps {
  open: boolean
  onClose: () => void
  title: string
  body: ReactNode
  status?: number
  code?: string
  action?: ReactNode
}

const WARN_ICON = (
  <span aria-hidden="true" className={styles.icon}>
    <svg
      width="30"
      height="30"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2.4"
      strokeLinecap="round"
      strokeLinejoin="round"
    >
      <path d="M12 7v6" />
      <path d="M12 17h.01" />
      <circle cx="12" cy="12" r="9.5" />
    </svg>
  </span>
)

// 충돌·거절을 알리는 안내 모달. 에러 코드와 닫기, 다음 행동 버튼을 보여 준다
export function NoticeModal({ open, onClose, title, body, status, code, action }: NoticeModalProps) {
  return (
    <Modal
      open={open}
      onClose={onClose}
      title={title}
      width={400}
      padding={32}
      gap={14}
      align="center"
      icon={WARN_ICON}
      alert
      hideClose
    >
      <p className={styles.body}>{body}</p>
      {status !== undefined && code && <ErrorCode status={status} code={code} />}
      <div className={styles.actions} data-single={!action || undefined}>
        <button type="button" className={styles.close} onClick={onClose}>
          닫기
        </button>
        {action}
      </div>
    </Modal>
  )
}
