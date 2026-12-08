import { useQueryClient } from '@tanstack/react-query'
import { useState, type FormEvent } from 'react'
import { useLocation } from 'react-router-dom'
import { usePointBalance } from '../../api/points.ts'
import { ApiError } from '../../api/types.ts'
import { ME_KEY, updateMe, useMe, type Me, type UpdateMeRequest } from '../../api/users.ts'
import { authStore } from '../../auth/authStore.ts'
import { toAuthUser } from '../../auth/session.ts'
import { Alert } from '../../components/Alert.tsx'
import { Badge } from '../../components/Badge.tsx'
import { Button } from '../../components/Button.tsx'
import { Input } from '../../components/Input.tsx'
import { formatDate } from '../../lib/dates.ts'
import { ROLE_BADGE, formatPoint } from '../../lib/labels.ts'
import { PasswordModal } from './PasswordModal.tsx'
import { WithdrawModal } from './WithdrawModal.tsx'
import styles from './MyPage.module.css'

const PROVIDER_LABEL: Record<string, string> = { KAKAO: '카카오', GOOGLE: '구글' }

type EditField = 'name' | 'nickname' | 'phone' | 'birthDate'
type EditValues = Record<EditField, string>

function toValues(me: Me): EditValues {
  return { name: me.name, nickname: me.nickname, phone: me.phone ?? '', birthDate: me.birthDate ?? '' }
}

function changed(me: Me, values: EditValues): UpdateMeRequest {
  const before = toValues(me)
  const body: UpdateMeRequest = {}
  for (const key of Object.keys(values) as EditField[]) {
    if (values[key] !== before[key]) body[key] = values[key]
  }
  return body
}

// 내 정보 화면: 프로필 요약, 정보 수정, 비밀번호 변경, 탈퇴
export function MyPage() {
  const { data: me, isPending, error } = useMe()

  if (isPending) return <main className={styles.main} />
  if (error || !me) {
    return (
      <main className={styles.main}>
        <Alert>내 정보를 불러오지 못했어요.</Alert>
      </main>
    )
  }
  return <MyPageContent me={me} />
}

function MyPageContent({ me }: { me: Me }) {
  const queryClient = useQueryClient()
  const location = useLocation()
  const { data: point } = usePointBalance()
  const [values, setValues] = useState(() => toValues(me))
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({})
  const [banner, setBanner] = useState<string | null>(null)
  const [saved, setSaved] = useState(false)
  const [pending, setPending] = useState(false)
  const [modal, setModal] = useState<'password' | 'withdraw' | null>(null)

  const body = changed(me, values)
  const dirty = Object.keys(body).length > 0

  function onChange(field: EditField, value: string) {
    setValues({ ...values, [field]: value })
    setSaved(false)
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault()
    setPending(true)
    setFieldErrors({})
    setBanner(null)
    try {
      const next = await updateMe(body)
      queryClient.setQueryData(ME_KEY, next)
      authStore.setUser(toAuthUser(next))
      setValues(toValues(next))
      setSaved(true)
    } catch (err) {
      if (err instanceof ApiError && err.code === 'INVALID_INPUT' && err.errors.length > 0) {
        const fields = err.fieldMap()
        setFieldErrors(fields)
        setBanner(`입력값 ${Object.keys(fields).length}개를 다시 확인해 주세요.`)
      } else if (err instanceof ApiError && err.code === 'DUPLICATE_PHONE') {
        setFieldErrors({ phone: '이미 사용 중인 전화번호예요.' })
      } else {
        setBanner(err instanceof ApiError ? err.message : '저장하지 못했어요.')
      }
    } finally {
      setPending(false)
    }
  }

  const social = me.socialProviders.map((p) => PROVIDER_LABEL[p] ?? p).join(', ') || '없음'

  return (
    <main className={styles.main}>
      <aside className={styles.profile}>
        <span aria-hidden="true" className={styles.avatar}>
          {me.nickname.charAt(0)}
        </span>
        <h1 className={styles.nickname}>{me.nickname}</h1>
        <span className={styles.ids}>
          {me.loginId} · userId {me.userId}
        </span>
        <Badge tone={ROLE_BADGE[me.role].tone} size="lg">
          {me.role}
        </Badge>
        <dl className={styles.facts}>
          <div>
            <dt>가입일</dt>
            <dd>{formatDate(me.createdAt)}</dd>
          </div>
          <div>
            <dt>소셜 연결</dt>
            <dd>{social}</dd>
          </div>
          <div>
            <dt>포인트</dt>
            <dd className={styles.strong}>{point ? formatPoint(point.balance) : '-'}</dd>
          </div>
        </dl>
      </aside>

      <div className={styles.sections}>
        <section className={styles.card}>
          <h2 className={styles.cardTitle}>내 정보 수정</h2>
          {location.state?.newUser && (!me.phone || !me.birthDate) && (
            <p role="status" className={styles.welcome}>
              가입을 환영해요. 예약에 필요한 전화번호와 생년월일을 입력해 주세요.
            </p>
          )}
          {banner && <Alert>{banner}</Alert>}
          <form className={styles.form} onSubmit={onSubmit} noValidate>
            <Input
              label={
                <>
                  아이디 <span className={styles.fixed}>바꿀 수 없어요</span>
                </>
              }
              value={me.loginId}
              readOnly
            />
            <Input
              label="이름"
              value={values.name}
              error={fieldErrors.name}
              onChange={(e) => onChange('name', e.target.value)}
            />
            <Input
              label="닉네임"
              value={values.nickname}
              error={fieldErrors.nickname}
              onChange={(e) => onChange('nickname', e.target.value)}
            />
            <Input
              label="전화번호"
              type="tel"
              value={values.phone}
              error={fieldErrors.phone}
              onChange={(e) => onChange('phone', e.target.value)}
            />
            <Input
              label="생년월일"
              type="date"
              value={values.birthDate}
              error={fieldErrors.birthDate}
              onChange={(e) => onChange('birthDate', e.target.value)}
            />
            <div className={styles.save}>
              {saved && (
                <span role="status" className={styles.saved}>
                  저장했어요.
                </span>
              )}
              <Button type="submit" disabled={!dirty || pending} style={{ padding: '0 28px' }}>
                변경 내용 저장
              </Button>
            </div>
          </form>
        </section>

        <section className={styles.rowCard}>
          <div className={styles.rowText}>
            <h2 className={styles.rowTitle}>비밀번호 변경</h2>
            <span className={styles.rowDesc}>
              바꾸면 모든 기기에서 로그아웃되고 새 비밀번호로 다시 로그인해야 해요.
            </span>
          </div>
          <Button variant="outline" style={{ padding: '0 22px' }} onClick={() => setModal('password')}>
            비밀번호 변경
          </Button>
        </section>

        <section className={styles.rowCard}>
          <div className={styles.rowText}>
            <h2 className={styles.rowTitle}>회원 탈퇴</h2>
            <span className={styles.rowDesc}>
              체크아웃 전인 예약이 남아 있으면 탈퇴할 수 없어요. 탈퇴한 아이디와 전화번호는 다시 쓸 수 없어요.
            </span>
          </div>
          <button type="button" className={styles.withdraw} onClick={() => setModal('withdraw')}>
            탈퇴하기
          </button>
        </section>
      </div>

      <PasswordModal open={modal === 'password'} onClose={() => setModal(null)} />
      <WithdrawModal me={me} open={modal === 'withdraw'} onClose={() => setModal(null)} />
    </main>
  )
}
