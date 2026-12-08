import { useEffect } from 'react'
import { Navigate, useSearchParams } from 'react-router-dom'
import { useAuth } from '../../auth/authStore.ts'
import { homeOf, readReturnTo, rememberReturnTo } from '../../auth/session.ts'
import { Button } from '../../components/Button.tsx'
import styles from './OAuthCallbackPage.module.css'

// 소셜 로그인을 마치고 돌아오는 화면. 로그인 복구는 앱 시작 때 이미 끝나 있다
export function OAuthCallbackPage() {
  const [params] = useSearchParams()
  const { user } = useAuth()
  const returnTo = readReturnTo()

  useEffect(() => rememberReturnTo(undefined), [])

  if (user && !params.has('error')) {
    if (params.get('newUser') === 'true') return <Navigate to="/me" replace state={{ newUser: true }} />
    return <Navigate to={returnTo ?? homeOf(user.role)} replace />
  }

  return (
    <main className={styles.main}>
      <section className={styles.card}>
        <h1 className={styles.title}>로그인하지 못했어요</h1>
        <p className={styles.desc}>
          소셜 로그인이 취소됐거나 계정을 확인할 수 없어요. 잠시 후 다시 시도해 주세요.
        </p>
        <Button to="/login" size="lg">
          로그인으로 돌아가기
        </Button>
      </section>
    </main>
  )
}
