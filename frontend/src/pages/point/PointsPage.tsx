import { Link, useSearchParams } from 'react-router-dom'
import { usePointBalance, usePointHistory } from '../../api/points.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Badge } from '../../components/Badge.tsx'
import { Pagination } from '../../components/Pagination.tsx'
import { Segmented } from '../../components/Segmented.tsx'
import { formatDateTime } from '../../lib/dates.ts'
import { POINT_BADGE, formatPoint, type PointType } from '../../lib/labels.ts'
import styles from './PointsPage.module.css'

const PAGE_SIZE = 10

type Tab = 'ALL' | PointType

const TABS: { value: Tab; label: string }[] = [
  { value: 'ALL', label: '전체' },
  { value: 'EARN', label: POINT_BADGE.EARN.label },
  { value: 'USE', label: POINT_BADGE.USE.label },
  { value: 'REFUND', label: POINT_BADGE.REFUND.label },
]

const DESCRIPTION: Record<PointType, string> = {
  EARN: '체크아웃 후 적립',
  USE: '결제에 사용',
  REFUND: '예약 취소로 사용분 환불',
}

// 포인트 화면: 잔액과 유형별 내역
export function PointsPage() {
  const [params, setParams] = useSearchParams()
  const typeParam = params.get('type')
  const tab: Tab = typeParam && typeParam in POINT_BADGE ? (typeParam as PointType) : 'ALL'
  const page = Math.max(0, Number(params.get('page')) || 0)
  const balance = usePointBalance()
  const { data, error, isPending } = usePointHistory(tab === 'ALL' ? undefined : tab, page, PAGE_SIZE)

  function move(nextTab: Tab, nextPage: number) {
    const next = new URLSearchParams()
    if (nextTab !== 'ALL') next.set('type', nextTab)
    if (nextPage > 0) next.set('page', String(nextPage))
    setParams(next)
  }

  return (
    <main className={styles.main}>
      <section className={styles.balance}>
        <h1>내 포인트</h1>
        <strong>{balance.data ? formatPoint(balance.data.balance) : balance.error ? '-' : ''}</strong>
        <ul>
          <li>1P = 1원, 1P 단위로 쓸 수 있어요</li>
          <li>결제 금액의 5%가 체크아웃 다음날 적립돼요</li>
          <li>예약을 취소하면 쓴 포인트를 돌려받아요</li>
        </ul>
      </section>

      <section className={styles.history}>
        <div className={styles.head}>
          <h2>포인트 내역</h2>
          <Segmented label="내역 유형" surface="bg" options={TABS} value={tab} onChange={(next) => move(next, 0)} />
        </div>

        {(error ?? balance.error) && (
          <Alert>
            {[error, balance.error].find((e) => e instanceof ApiError)?.message ?? '포인트를 불러오지 못했어요.'}
          </Alert>
        )}
        {!error && !isPending && data?.content.length === 0 && (
          <p className={styles.empty}>
            {tab === 'ALL' ? '아직 포인트 내역이 없어요.' : `${POINT_BADGE[tab].label} 내역이 없어요.`}
          </p>
        )}

        {!error && data && data.content.length > 0 && (
          <ul className={styles.rows}>
            {data.content.map((p) => {
              const text = DESCRIPTION[p.type] ?? p.type
              return (
                <li key={p.pointHistoryId}>
                  <span className={styles.type}>
                    <Badge tone={POINT_BADGE[p.type]?.tone}>{POINT_BADGE[p.type]?.label ?? p.type}</Badge>
                  </span>
                  <div className={styles.text}>
                    {p.reservationId !== null ? (
                      <Link to={`/reservations/${p.reservationId}`}>
                        {text} · 예약번호 {p.reservationId}
                      </Link>
                    ) : (
                      <span>{text}</span>
                    )}
                    <span className={styles.date}>{formatDateTime(p.createdAt)}</span>
                  </div>
                  <strong className={styles.amount} data-type={p.type}>
                    {p.type === 'USE' ? '−' : '+'}
                    {formatPoint(p.amount)}
                  </strong>
                </li>
              )
            })}
          </ul>
        )}

        {!error && data && (
          <div className={styles.pages}>
            <Pagination page={data.page} totalPages={data.totalPages} onChange={(next) => move(tab, next)} />
          </div>
        )}
      </section>
    </main>
  )
}
