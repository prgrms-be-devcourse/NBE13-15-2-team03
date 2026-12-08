import { useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { usePayments, useReservation, type Payment, type ReservationDetail } from '../../api/reservations.ts'
import { useMyReviews } from '../../api/reviews.ts'
import { ApiError } from '../../api/types.ts'
import { useAuth } from '../../auth/authStore.ts'
import { Badge } from '../../components/Badge.tsx'
import { Button } from '../../components/Button.tsx'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { NoticeModal } from '../../components/NoticeModal.tsx'
import { formatDateTime, formatDateWithDay, formatMonthDay } from '../../lib/dates.ts'
import { PAYMENT_BADGE, PAYMENT_METHOD_LABEL, RESERVATION_BADGE, formatPoint, formatWon } from '../../lib/labels.ts'
import { ReviewModal } from '../review/ReviewModal.tsx'
import { AccommodationThumb } from './AccommodationThumb.tsx'
import { CancelFlow } from './CancelFlow.tsx'
import { PaymentFlow } from './PaymentFlow.tsx'
import { canCancel, deadlineOf, earnPreview, isStayFinished, lastCancelDate } from './rules.ts'
import styles from './ReservationDetailPage.module.css'

// 예약 상세(9.3)에는 hasReview 가 없어 내 리뷰 목록에서 이 예약의 리뷰를 찾는다
const REVIEW_LOOKUP_SIZE = 100

// 예약 상세 화면: 예약 정보, 결제 금액, 결제 내역
export function ReservationDetailPage() {
  const { id = '' } = useParams()
  const navigate = useNavigate()
  const { data, error, isPending } = useReservation(id)

  if (isPending) return <main className={styles.main} />
  if (error || !data) {
    const code = error instanceof ApiError ? error.code : null
    if (code === 'RESERVATION_ACCESS_DENIED' || code === 'FORBIDDEN') {
      return (
        <main className={styles.main}>
          <NoticeModal
            open
            onClose={() => navigate('/reservations', { replace: true })}
            title="볼 수 없는 예약이에요"
            body="예약자 본인과 그 숙소의 호스트만 볼 수 있어요."
            status={403}
            code={code}
          />
        </main>
      )
    }
    return (
      <main className={styles.main}>
        <EmptyState
          icon={EMPTY_ICON.calendar}
          title={code === 'RESERVATION_NOT_FOUND' ? '예약을 찾을 수 없어요' : '예약을 불러오지 못했어요'}
          body={code === 'RESERVATION_NOT_FOUND' ? '없는 예약번호예요.' : '잠시 뒤에 다시 시도해 주세요.'}
          action={
            <Button variant="outline" to="/reservations" style={{ padding: '0 22px' }}>
              내 예약 보기
            </Button>
          }
        />
      </main>
    )
  }
  return <Content data={data} />
}

function Content({ data }: { data: ReservationDetail }) {
  const { user } = useAuth()
  const { data: fetched } = usePayments(data.reservationId, data.payment !== null)
  const [paying, setPaying] = useState(false)
  const [cancelling, setCancelling] = useState(false)
  const [reviewing, setReviewing] = useState(false)

  const payments: Payment[] = fetched && fetched.length > 0 ? fetched : data.payment ? [data.payment] : []
  const payment = data.payment
  const mine = user?.userId === data.guest.userId
  const active = data.status === 'PENDING' || data.status === 'CONFIRMED'
  const failed = data.status === 'FAILED'
  const cancellable = active && canCancel(data.checkInDate)
  const finished = isStayFinished(data.checkOutDate)
  const badge = RESERVATION_BADGE[data.status]
  const reviewable = mine && data.status === 'CONFIRMED' && finished
  const { data: myReviews } = useMyReviews(0, REVIEW_LOOKUP_SIZE, reviewable)
  const reviewed = !!myReviews?.content.some((r) => r.reservationId === data.reservationId)

  return (
    <main className={styles.main}>
      <Link to="/reservations" className={styles.back}>
        ← 내 예약으로
      </Link>
      <div className={styles.titleRow}>
        <h1>예약 상세</h1>
        <Badge tone={badge.tone} size="lg">
          {badge.label}
        </Badge>
        <span className={styles.number}>예약번호 {data.reservationId}</span>
      </div>

      <div className={styles.columns}>
        <section className={styles.card}>
          <div className={styles.place}>
            <AccommodationThumb accommodationId={data.accommodation.accommodationId} alt="숙소 사진" className={styles.thumb} />
            <div className={styles.placeText}>
              <Link to={`/accommodations/${data.accommodation.accommodationId}`}>{data.accommodation.name}</Link>
              <span className={styles.address}>{data.accommodation.address}</span>
              <span className={styles.room}>{data.room.name}</span>
            </div>
          </div>
          <dl className={styles.facts}>
            <div>
              <dt>체크인</dt>
              <dd>{formatDateWithDay(data.checkInDate)}</dd>
            </div>
            <div>
              <dt>체크아웃</dt>
              <dd>
                {formatDateWithDay(data.checkOutDate)} · {data.nights}박
              </dd>
            </div>
            <div>
              <dt>예약자</dt>
              <dd>
                {data.guest.name} · {data.guestCount}명
              </dd>
            </div>
            <div>
              <dt>{data.cancelledAt ? '취소 일시' : '예약 생성'}</dt>
              <dd>{formatDateTime(data.cancelledAt ?? data.createdAt)}</dd>
            </div>
          </dl>
          <div className={styles.foot}>
            <span className={styles.rules}>
              {active ? (
                <>
                  {cancellable
                    ? `체크인 전날(${formatMonthDay(lastCancelDate(data.checkInDate))})까지 취소할 수 있어요.`
                    : '체크인 전날이 지나 취소할 수 없어요.'}
                  <br />
                  리뷰는 체크아웃 당일({formatMonthDay(data.checkOutDate)})부터 쓸 수 있어요.
                </>
              ) : failed ? (
                '기한 안에 결제하지 않아 만료된 예약이에요.'
              ) : (
                '취소된 예약이에요.'
              )}
            </span>
            {mine && active && (
              <div className={styles.actions}>
                {cancellable && (
                  <Button variant="soft" size="sm" style={{ fontSize: 15 }} onClick={() => setCancelling(true)}>
                    예약 취소
                  </Button>
                )}
                {data.status === 'PENDING' ? (
                  <Button size="sm" style={{ fontSize: 15 }} onClick={() => setPaying(true)}>
                    결제하기
                  </Button>
                ) : (
                  <Button
                    variant="black"
                    size="sm"
                    style={{ fontSize: 15 }}
                    disabled={!finished || reviewed}
                    onClick={() => setReviewing(true)}
                  >
                    {reviewed ? '리뷰 작성 완료' : '리뷰 쓰기'}
                  </Button>
                )}
              </div>
            )}
          </div>
        </section>

        <aside className={styles.side}>
          <section className={styles.sideCard}>
            <h2>결제 금액</h2>
            <dl className={styles.amounts}>
              <div>
                <dt>총 금액 ({data.nights}박)</dt>
                <dd>{formatWon(data.totalPrice)}</dd>
              </div>
              {payment && (
                <>
                  <div>
                    <dt>포인트 사용</dt>
                    <dd className={styles.minus}>−{formatPoint(payment.usedPoint)}</dd>
                  </div>
                  <div className={styles.total}>
                    <dt>{payment.status === 'CANCELLED' ? '취소된 결제 금액' : '결제한 금액'}</dt>
                    <dd>{formatWon(payment.amount)}</dd>
                  </div>
                </>
              )}
            </dl>
            {payment?.status === 'PAID' && (
              <span className={styles.earned}>체크아웃 다음날 적립 {formatPoint(earnPreview(payment.amount))}</span>
            )}
            {!payment && (
              <span className={styles.note}>
                {active ? '아직 결제하지 않았어요.' : failed ? '결제 없이 만료됐어요.' : '결제 없이 취소됐어요.'}
              </span>
            )}
          </section>

          <section className={styles.sideCard}>
            <h2>결제 내역</h2>
            {payments.length === 0 && <span className={styles.note}>결제 내역이 없어요.</span>}
            {payments.map((p) => (
              <div key={p.paymentId} className={styles.payment}>
                <div>
                  <strong>
                    {PAYMENT_METHOD_LABEL[p.method] ?? p.method} · {formatWon(p.amount)}
                  </strong>
                  <Badge tone={PAYMENT_BADGE[p.status].tone} size="sm">
                    {PAYMENT_BADGE[p.status].label}
                  </Badge>
                </div>
                <span>
                  결제번호 {p.paymentId} · {formatDateTime(p.cancelledAt ?? p.paidAt ?? p.createdAt)}
                </span>
              </div>
            ))}
          </section>
        </aside>
      </div>

      {paying && (
        <PaymentFlow
          target={{
            reservationId: data.reservationId,
            accommodationId: data.accommodation.accommodationId,
            accommodationName: data.accommodation.name,
            roomName: data.room.name,
            checkInDate: data.checkInDate,
            checkOutDate: data.checkOutDate,
            nights: data.nights,
            guestCount: data.guestCount,
            totalPrice: data.totalPrice,
            deadline: deadlineOf(data.createdAt),
          }}
          onClose={() => setPaying(false)}
        />
      )}
      {cancelling && <CancelFlow reservationId={data.reservationId} onClose={() => setCancelling(false)} />}
      {reviewing && (
        <ReviewModal
          reservationId={data.reservationId}
          accommodationName={data.accommodation.name}
          onClose={() => setReviewing(false)}
        />
      )}
    </main>
  )
}
