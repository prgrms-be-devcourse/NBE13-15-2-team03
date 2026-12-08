import { useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { ApiError } from '../../api/types.ts'
import { withdraw, type Me } from '../../api/users.ts'
import { signOutLocal } from '../../auth/session.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { ErrorCode } from '../../components/ErrorCode.tsx'
import { Modal } from '../../components/Modal.tsx'
import styles from './AccountModals.module.css'

interface WithdrawModalProps {
  me: Me
  open: boolean
  onClose: () => void
}

const WARN_ICON = (
  <span aria-hidden="true" className={styles.warnIcon}>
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

// 탈퇴 확인 모달. 409 로 거절되면 거절 안내 모달로 바뀐다
export function WithdrawModal({ me, open, onClose }: WithdrawModalProps) {
  const navigate = useNavigate()
  const [agreed, setAgreed] = useState(false)
  const [rejected, setRejected] = useState<ApiError | null>(null)
  const [banner, setBanner] = useState<string | null>(null)
  const [pending, setPending] = useState(false)

  function close() {
    setAgreed(false)
    setRejected(null)
    setBanner(null)
    onClose()
  }

  async function onWithdraw() {
    setPending(true)
    setBanner(null)
    try {
      await withdraw()
      signOutLocal()
      navigate('/login')
    } catch (err) {
      if (err instanceof ApiError && err.code === 'USER_HAS_ACTIVE_RESERVATION') setRejected(err)
      else setBanner(err instanceof ApiError ? err.message : '탈퇴하지 못했어요.')
      setPending(false)
    }
  }

  if (rejected) {
    const host = me.role === 'HOST'
    return (
      <Modal
        open={open}
        onClose={close}
        title="지금은 탈퇴할 수 없어요"
        width={400}
        padding={32}
        gap={14}
        align="center"
        icon={WARN_ICON}
        alert
        hideClose
      >
        <p className={styles.reason}>
          체크아웃 전인 예약이 남아 있어요. 예약을 취소하거나 숙박을 마친 뒤 다시 시도해 주세요.
        </p>
        <ErrorCode status={rejected.status} code={rejected.code} />
        <div className={`${styles.actions} ${styles.rejectedActions}`}>
          <Button variant="soft" size="lg" onClick={close}>
            닫기
          </Button>
          <Button variant="black" size="lg" to={host ? '/host' : '/reservations'}>
            {host ? '내 숙소 보기' : '내 예약 보기'}
          </Button>
        </div>
      </Modal>
    )
  }

  return (
    <Modal open={open} onClose={close} title="정말 탈퇴할까요?" width={400} alert hideClose>
      {banner && <Alert>{banner}</Alert>}
      <ul className={styles.list}>
        <li>아이디 {me.loginId}와 전화번호는 다시 쓸 수 없어요</li>
        <li>탈퇴한 계정으로는 다시 로그인할 수 없어요</li>
        <li>모든 기기에서 바로 로그아웃돼요</li>
      </ul>
      <label className={styles.agree}>
        <input type="checkbox" checked={agreed} onChange={(e) => setAgreed(e.target.checked)} />
        위 내용을 확인했어요
      </label>
      <div className={styles.actions}>
        <Button variant="outline" size="lg" block onClick={close}>
          계속 이용하기
        </Button>
        <Button size="lg" block disabled={!agreed || pending} onClick={onWithdraw}>
          탈퇴하기
        </Button>
      </div>
    </Modal>
  )
}
