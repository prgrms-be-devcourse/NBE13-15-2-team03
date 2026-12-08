import { useState } from 'react'
import { Link, useNavigate, useSearchParams } from 'react-router-dom'
import { useMyReservations, type ReservationSummary } from '../../api/reservations.ts'
import { ApiError } from '../../api/types.ts'
import { useAuth } from '../../auth/authStore.ts'
import { homeOf } from '../../auth/session.ts'
import { Alert } from '../../components/Alert.tsx'
import { Badge } from '../../components/Badge.tsx'
import { Button } from '../../components/Button.tsx'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { NoticeModal } from '../../components/NoticeModal.tsx'
import { Pagination } from '../../components/Pagination.tsx'
import { Segmented } from '../../components/Segmented.tsx'
import { formatMonthDay, formatStay, nightsBetween } from '../../lib/dates.ts'
import { RESERVATION_BADGE, formatWon, type ReservationStatus } from '../../lib/labels.ts'
import { useNow } from '../../lib/useNow.ts'
import { ReviewModal } from '../review/ReviewModal.tsx'
import { AccommodationThumb } from './AccommodationThumb.tsx'
import { CancelFlow } from './CancelFlow.tsx'
import { PaymentFlow, type PayTarget } from './PaymentFlow.tsx'
import { canCancel, deadlineOf, formatCountdown, isStayFinished, lastCancelDate, remainingSeconds } from './rules.ts'
import styles from './MyReservationsPage.module.css'

const PAGE_SIZE = 5

type Tab = 'ALL' | Exclude<ReservationStatus, 'FAILED'>

const TAB_LABEL: Record<Tab, string> = {
  ALL: '전체',
  PENDING: '결제 대기',
  CONFIRMED: '예약 확정',
  CANCELLED: '취소됨',
}

function toPayTarget(r: ReservationSummary): PayTarget {
  return {
    reservationId: r.reservationId,
    accommodationId: r.accommodation.accommodationId,
    accommodationName: r.accommodation.name,
    roomName: r.room.name,
    checkInDate: r.checkInDate,
    checkOutDate: r.checkOutDate,
    nights: nightsBetween(r.checkInDate, r.checkOutDate),
    guestCount: r.guestCount,
    totalPrice: r.totalPrice,
    deadline: deadlineOf(r.createdAt),
  }
}

// 내 예약 화면: 상태 필터, 결제하기, 취소, 리뷰 쓰기
export function MyReservationsPage() {
  const navigate = useNavigate()
  const { user } = useAuth()
  const [params, setParams] = useSearchParams()
  const statusParam = params.get('status')
  const tab: Tab = statusParam && statusParam in TAB_LABEL ? (statusParam as Tab) : 'ALL'
  const page = Math.max(0, Number(params.get('page')) || 0)
  const { data, error, isPending } = useMyReservations(tab === 'ALL' ? undefined : tab, page, PAGE_SIZE)
  const now = useNow()
  const [paying, setPaying] = useState<PayTarget | null>(null)
  const [cancelling, setCancelling] = useState<number | null>(null)
  const [reviewing, setReviewing] = useState<ReservationSummary | null>(null)

  function move(nextTab: Tab, nextPage: number) {
    const next = new URLSearchParams()
    if (nextTab !== 'ALL') next.set('status', nextTab)
    if (nextPage > 0) next.set('page', String(nextPage))
    setParams(next)
  }

  const forbidden = error instanceof ApiError && error.code === 'FORBIDDEN'
  const tabs = (Object.keys(TAB_LABEL) as Tab[]).map((value) => ({
    value,
    label: value === 'ALL' && tab === 'ALL' && data ? `전체 ${data.totalElements}` : TAB_LABEL[value],
  }))

  return (
    <main className={styles.main}>
      <div className={styles.head}>
        <h1>내 예약</h1>
        <Segmented label="예약 상태" options={tabs} value={tab} onChange={(next) => move(next, 0)} />
      </div>

      {error && !forbidden && <Alert>{error instanceof ApiError ? error.message : '예약을 불러오지 못했어요.'}</Alert>}

      {!error && !isPending && data?.content.length === 0 && (
        <EmptyState
          icon={EMPTY_ICON.calendar}
          title={tab === 'ALL' ? '아직 예약이 없어요' : `${TAB_LABEL[tab]} 예약이 없어요`}
          body={tab === 'ALL' ? '마음에 드는 숙소를 찾아 첫 예약을 해 보세요.' : '다른 상태를 골라 보세요.'}
          action={
            <Button variant="outline" to="/" style={{ padding: '0 22px' }}>
              숙소 찾으러 가기
            </Button>
          }
        />
      )}

      {!error &&
        data?.content.map((r) => {
          const pendingLeft = remainingSeconds(deadlineOf(r.createdAt), now)
          const cancellable = canCancel(r.checkInDate)
          const finished = isStayFinished(r.checkOutDate)
          const cancelled = r.status === 'CANCELLED'
          const failed = r.status === 'FAILED'
          const detail = `/reservations/${r.reservationId}`
          return (
            <article key={r.reservationId} className={styles.row} data-status={r.status}>
              <AccommodationThumb accommodationId={r.accommodation.accommodationId} alt="숙소 사진" className={styles.thumb} />
              <div className={styles.info}>
                <div className={styles.state}>
                  <Badge tone={RESERVATION_BADGE[r.status].tone}>{RESERVATION_BADGE[r.status].label}</Badge>
                  {r.status === 'PENDING' && (
                    <span className={styles.urgent}>
                      {pendingLeft > 0 ? `${formatCountdown(pendingLeft)} 안에 결제해야 해요` : '결제 기한이 지났어요'}
                    </span>
                  )}
                  {r.status === 'CONFIRMED' && (
                    <span className={styles.hint}>
                      {finished
                        ? r.hasReview
                          ? '숙박 완료 · 리뷰를 남겼어요'
                          : '숙박 완료 · 리뷰를 남길 수 있어요'
                        : cancellable
                          ? `${formatMonthDay(lastCancelDate(r.checkInDate))}까지 취소할 수 있어요`
                          : '체크인 전날이 지나 취소할 수 없어요'}
                    </span>
                  )}
                  {cancelled && <span className={styles.hint}>취소된 예약이에요</span>}
                  {failed && <span className={styles.hint}>기한 안에 결제하지 않아 만료됐어요</span>}
                </div>
                <Link to={detail} className={styles.name}>
                  {r.accommodation.name} · {r.room.name}
                </Link>
                <span className={styles.meta}>
                  {formatStay(r.checkInDate, r.checkOutDate)} · {nightsBetween(r.checkInDate, r.checkOutDate)}박 ·{' '}
                  {r.guestCount}명 · 예약번호 {r.reservationId}
                </span>
              </div>
              <strong className={styles.price}>{formatWon(r.totalPrice)}</strong>
              <div className={styles.actions}>
                {r.status === 'PENDING' && (
                  <>
                    <Button variant="soft" size="sm" style={{ padding: '0 16px' }} onClick={() => setCancelling(r.reservationId)}>
                      취소
                    </Button>
                    <Button size="sm" style={{ padding: '0 20px' }} onClick={() => setPaying(toPayTarget(r))}>
                      결제하기
                    </Button>
                  </>
                )}
                {r.status === 'CONFIRMED' && !finished && (
                  <>
                    {cancellable && (
                      <Button variant="soft" size="sm" style={{ padding: '0 16px' }} onClick={() => setCancelling(r.reservationId)}>
                        예약 취소
                      </Button>
                    )}
                    <Button variant="black" size="sm" style={{ padding: '0 16px' }} to={detail}>
                      상세 보기
                    </Button>
                  </>
                )}
                {r.status === 'CONFIRMED' && finished && (
                  <>
                    <Button variant="soft" size="sm" style={{ padding: '0 16px' }} to={detail}>
                      상세 보기
                    </Button>
                    <Button
                      variant="black"
                      size="sm"
                      style={{ padding: '0 20px' }}
                      disabled={r.hasReview}
                      onClick={() => setReviewing(r)}
                    >
                      리뷰 쓰기
                    </Button>
                  </>
                )}
                {(cancelled || failed) && (
                  <Button variant="soft" size="sm" style={{ padding: '0 16px' }} to={detail}>
                    상세 보기
                  </Button>
                )}
              </div>
            </article>
          )
        })}

      {!error && data && (
        <div className={styles.pages}>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={(next) => move(tab, next)} />
        </div>
      )}

      {paying && <PaymentFlow key={paying.reservationId} target={paying} onClose={() => setPaying(null)} />}
      {cancelling !== null && <CancelFlow key={cancelling} reservationId={cancelling} onClose={() => setCancelling(null)} />}
      {reviewing && (
        <ReviewModal
          key={reviewing.reservationId}
          reservationId={reviewing.reservationId}
          accommodationName={reviewing.accommodation.name}
          onClose={() => setReviewing(null)}
        />
      )}
      <NoticeModal
        open={forbidden}
        onClose={() => navigate(user ? homeOf(user.role) : '/', { replace: true })}
        title="게스트 계정만 볼 수 있어요"
        body="내 예약은 게스트 계정으로 로그인했을 때만 볼 수 있어요."
        status={403}
        code="FORBIDDEN"
      />
    </main>
  )
}
