import { useState, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router-dom'
import { signup } from '../../api/auth.ts'
import { ApiError } from '../../api/types.ts'
import { useAuth } from '../../auth/authStore.ts'
import { homeOf } from '../../auth/session.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { Input } from '../../components/Input.tsx'
import type { Role } from '../../lib/labels.ts'
import styles from './SignupPage.module.css'

type FieldName = 'loginId' | 'password' | 'name' | 'nickname' | 'phone' | 'birthDate'

const FIELDS: { name: FieldName; label: string; type: string; hint: string; autoComplete?: string }[] = [
  { name: 'loginId', label: '아이디', type: 'text', hint: '영문 소문자·숫자 4~20자', autoComplete: 'username' },
  { name: 'password', label: '비밀번호', type: 'password', hint: '8~64자, 영문과 숫자 포함', autoComplete: 'new-password' },
  { name: 'name', label: '이름', type: 'text', hint: '1~50자' },
  { name: 'nickname', label: '닉네임', type: 'text', hint: '2~20자' },
  { name: 'phone', label: '전화번호', type: 'tel', hint: '숫자만 10~11자리' },
  { name: 'birthDate', label: '생년월일', type: 'date', hint: '오늘보다 이전 날짜' },
]

const ROLES: { value: Role; label: string; desc: string }[] = [
  { value: 'GUEST', label: '게스트', desc: '숙소를 찾고 예약해요' },
  { value: 'HOST', label: '호스트', desc: '숙소와 객실을 등록해요' },
]

const EMPTY: Record<FieldName, string> = {
  loginId: '',
  password: '',
  name: '',
  nickname: '',
  phone: '',
  birthDate: '',
}

function toErrors(e: unknown): { fields: Record<string, string>; banner: string } {
  if (e instanceof ApiError) {
    if (e.code === 'INVALID_INPUT' && e.errors.length > 0) {
      const fields = e.fieldMap()
      return { fields, banner: `입력값 ${Object.keys(fields).length}개를 다시 확인해 주세요.` }
    }
    if (e.code === 'DUPLICATE_LOGIN_ID') {
      return { fields: { loginId: '이미 사용 중인 아이디예요.' }, banner: '입력값 1개를 다시 확인해 주세요.' }
    }
    if (e.code === 'DUPLICATE_PHONE') {
      return { fields: { phone: '이미 사용 중인 전화번호예요.' }, banner: '입력값 1개를 다시 확인해 주세요.' }
    }
    return { fields: {}, banner: e.message }
  }
  return { fields: {}, banner: '가입하지 못했어요.' }
}

// 회원가입 화면. 검증 실패는 입력창 아래에 서버가 준 사유를 보여 준다
export function SignupPage() {
  const navigate = useNavigate()
  const { user } = useAuth()
  const [role, setRole] = useState<Role>('GUEST')
  const [values, setValues] = useState(EMPTY)
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [banner, setBanner] = useState<string | null>(null)
  const [pending, setPending] = useState(false)

  if (user) return <Navigate to={homeOf(user.role)} replace />

  async function onSubmit(e: FormEvent) {
    e.preventDefault()
    setPending(true)
    try {
      await signup({ ...values, birthDate: values.birthDate || null, role })
      navigate('/login', { state: { loginId: values.loginId } })
    } catch (err) {
      const next = toErrors(err)
      setFieldErrors(next.fields)
      setBanner(next.banner)
      setPending(false)
    }
  }

  return (
    <main className={styles.main}>
      <form className={styles.card} onSubmit={onSubmit} noValidate>
        <h1 className={styles.title}>회원가입</h1>
        {banner && <Alert>{banner}</Alert>}

        <fieldset className={styles.roles}>
          <legend className={styles.legend}>가입 유형</legend>
          <div className={styles.roleGrid}>
            {ROLES.map((r) => (
              <label key={r.value} className={styles.role} data-checked={role === r.value}>
                <span className={styles.roleName}>
                  <input
                    type="radio"
                    name="role"
                    value={r.value}
                    checked={role === r.value}
                    onChange={() => setRole(r.value)}
                  />
                  {r.label}
                </span>
                <span className={styles.roleDesc}>{r.desc}</span>
              </label>
            ))}
          </div>
        </fieldset>

        <div className={styles.fields}>
          {FIELDS.map((f) => (
            <Input
              key={f.name}
              label={f.label}
              type={f.type}
              autoComplete={f.autoComplete}
              hint={f.hint}
              error={fieldErrors[f.name]}
              value={values[f.name]}
              onChange={(e) => setValues({ ...values, [f.name]: e.target.value })}
            />
          ))}
        </div>

        <Button type="submit" size="lg" disabled={pending} style={{ fontSize: 16 }}>
          가입하기
        </Button>
        <p className={styles.switch}>
          이미 계정이 있나요? <Link to="/login">로그인</Link>
        </p>
      </form>
    </main>
  )
}
