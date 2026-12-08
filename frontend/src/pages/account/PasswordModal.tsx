import { useState, type FormEvent } from 'react'
import { useNavigate } from 'react-router-dom'
import { ApiError } from '../../api/types.ts'
import { changePassword } from '../../api/users.ts'
import { signOutLocal } from '../../auth/session.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { Input } from '../../components/Input.tsx'
import { Modal } from '../../components/Modal.tsx'
import styles from './AccountModals.module.css'

interface PasswordModalProps {
  open: boolean
  onClose: () => void
}

function toErrors(e: unknown): { fields: Record<string, string>; banner: string | null } {
  if (e instanceof ApiError) {
    if (e.code === 'PASSWORD_MISMATCH') {
      return { fields: { currentPassword: '현재 비밀번호가 맞지 않아요.' }, banner: null }
    }
    if (e.code === 'PASSWORD_NOT_SET') {
      return { fields: { currentPassword: '소셜 로그인 계정은 비밀번호를 바꿀 수 없어요.' }, banner: null }
    }
    if (e.code === 'INVALID_INPUT' && e.errors.length > 0) return { fields: e.fieldMap(), banner: null }
    return { fields: {}, banner: e.message }
  }
  return { fields: {}, banner: '비밀번호를 바꾸지 못했어요.' }
}

// 비밀번호 변경 모달. 성공하면 토큰을 지우고 로그인 화면으로 보낸다
export function PasswordModal({ open, onClose }: PasswordModalProps) {
  const navigate = useNavigate()
  const [current, setCurrent] = useState('')
  const [next, setNext] = useState('')
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [banner, setBanner] = useState<string | null>(null)
  const [pending, setPending] = useState(false)

  function close() {
    setCurrent('')
    setNext('')
    setFieldErrors({})
    setBanner(null)
    onClose()
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault()
    setPending(true)
    try {
      await changePassword(current, next)
      signOutLocal()
      navigate('/login')
    } catch (err) {
      const errors = toErrors(err)
      setFieldErrors(errors.fields)
      setBanner(errors.banner)
      setPending(false)
    }
  }

  return (
    <Modal open={open} onClose={close} title="비밀번호 변경" width={400} hideClose>
      {banner && <Alert>{banner}</Alert>}
      <form className={styles.form} onSubmit={onSubmit} noValidate>
        <div className={styles.fields}>
          <Input
            label="현재 비밀번호"
            type="password"
            autoComplete="current-password"
            value={current}
            error={fieldErrors.currentPassword}
            onChange={(e) => setCurrent(e.target.value)}
          />
          <Input
            label="새 비밀번호"
            type="password"
            autoComplete="new-password"
            hint="8~64자, 영문과 숫자 포함"
            value={next}
            error={fieldErrors.newPassword}
            onChange={(e) => setNext(e.target.value)}
          />
        </div>
        <p className={styles.note}>변경하면 모든 기기에서 로그아웃돼요.</p>
        <div className={styles.actions}>
          <Button variant="outline" size="lg" block onClick={close}>
            취소
          </Button>
          <Button type="submit" size="lg" block disabled={pending}>
            변경하기
          </Button>
        </div>
      </form>
    </Modal>
  )
}
