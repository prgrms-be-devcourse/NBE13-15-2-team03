import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation } from 'react-router-dom'
import { API_BASE } from '../../api/client.ts'
import { ApiError } from '../../api/types.ts'
import { useAuth } from '../../auth/authStore.ts'
import { homeOf, rememberReturnTo, signIn } from '../../auth/session.ts'
import { Alert } from '../../components/Alert.tsx'
import { Badge } from '../../components/Badge.tsx'
import { Button } from '../../components/Button.tsx'
import { Input } from '../../components/Input.tsx'
import { DEV_TOOLS } from '../../dev/devTools.ts'
import { ROLE_BADGE, type Role } from '../../lib/labels.ts'
import styles from './LoginPage.module.css'

const SEED_PASSWORD: string | undefined = import.meta.env.VITE_SEED_PASSWORD

const SEEDS: { role: Role; loginId: string; who: string }[] = [
  { role: 'GUEST', loginId: 'minjun_k', who: '김민준 · 여행가고싶다 · userId 1' },
  { role: 'GUEST', loginId: 'seoyeon92', who: '이서연 · 제주한달살기 · userId 2' },
  { role: 'HOST', loginId: 'host_youngsu', who: '김영수 · 숙소지기김사장 · userId 21' },
  { role: 'HOST', loginId: 'host_junghee', who: '이정희 · 바다앞펜션지기 · userId 22' },
]

function messageOf(e: unknown): string {
  if (e instanceof ApiError && e.code === 'LOGIN_FAILED') return '아이디 또는 비밀번호가 올바르지 않아요.'
  if (e instanceof ApiError && e.code === 'LOGIN_LOCKED') return '로그인을 여러 번 실패해 잠겼어요. 10분 뒤에 다시 시도해 주세요.'
  if (e instanceof ApiError) return e.message
  return '로그인하지 못했어요.'
}

// 로그인 화면. 개발 도구가 켜져 있으면 시드 계정 빠른 로그인을 함께 보여 준다
export function LoginPage() {
  const location = useLocation()
  const { user } = useAuth()
  const [loginId, setLoginId] = useState<string>(location.state?.loginId ?? '')
  const [password, setPassword] = useState('')
  const [error, setError] = useState<string | null>(null)
  const [pending, setPending] = useState(false)

  if (user) return <Navigate to={location.state?.from ?? homeOf(user.role)} replace />

  async function submit(id: string, pw: string) {
    if (!id || !pw) {
      setError('아이디와 비밀번호를 입력해 주세요.')
      return
    }
    setPending(true)
    setError(null)
    try {
      await signIn(id, pw)
    } catch (e) {
      setError(messageOf(e))
      setPending(false)
    }
  }

  function startSocial(provider: 'kakao' | 'google') {
    rememberReturnTo(location.state?.from)
    window.location.assign(`${API_BASE}/oauth2/authorization/${provider}`)
  }

  function onSubmit(e: FormEvent) {
    e.preventDefault()
    void submit(loginId.trim(), password)
  }

  return (
    <main className={styles.main}>
      <section className={styles.card}>
        <h1 className={styles.title}>로그인</h1>
        {error && <Alert>{error}</Alert>}
        <form className={styles.form} onSubmit={onSubmit}>
          <Input
            label="아이디"
            autoComplete="username"
            value={loginId}
            onChange={(e) => setLoginId(e.target.value)}
          />
          <Input
            label="비밀번호"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            className={error ? styles.invalid : undefined}
          />
          <Button type="submit" size="lg" disabled={pending} style={{ marginTop: 4, fontSize: 16 }}>
            로그인
          </Button>
        </form>
        <div aria-hidden="true" className={styles.divider}>
          <span />
          또는
          <span />
        </div>
        <div className={styles.social}>
          <Button variant="outline" size="lg" onClick={() => startSocial('kakao')}>
            카카오로 계속하기
          </Button>
          <Button variant="outline" size="lg" onClick={() => startSocial('google')}>
            구글로 계속하기
          </Button>
        </div>
        <p className={styles.switch}>
          아직 계정이 없나요? <Link to="/signup">회원가입</Link>
        </p>
      </section>

      {DEV_TOOLS && (
        <section aria-labelledby="seed-title" className={styles.seed}>
          <div className={styles.seedHead}>
            <span className={styles.dev}>DEV</span>
            <h2 id="seed-title" className={styles.seedTitle}>
              시드 계정으로 빠른 로그인
            </h2>
          </div>
          <p className={styles.seedDesc}>
            {SEED_PASSWORD
              ? 'db/02_seed.sql에 들어 있는 계정이에요. 누르면 아이디와 시드 공통 비밀번호로 바로 로그인해요.'
              : 'frontend/.env.local의 VITE_SEED_PASSWORD에 시드 공통 비밀번호를 넣으면 쓸 수 있어요.'}
          </p>
          <ul className={styles.seedList}>
            {SEEDS.map((s) => (
              <li key={s.loginId} className={styles.seedItem}>
                <span className={styles.seedRole}>
                  <Badge tone={ROLE_BADGE[s.role].tone} size="md">
                    {s.role}
                  </Badge>
                </span>
                <div className={styles.seedWho}>
                  <strong className={styles.seedId}>{s.loginId}</strong>
                  <span className={styles.seedMeta}>{s.who}</span>
                </div>
                <Button
                  variant="outline"
                  size="sm"
                  disabled={!SEED_PASSWORD || pending}
                  onClick={() => void submit(s.loginId, SEED_PASSWORD ?? '')}
                >
                  로그인
                </Button>
              </li>
            ))}
          </ul>
        </section>
      )}
    </main>
  )
}
