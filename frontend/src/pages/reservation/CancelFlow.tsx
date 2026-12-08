import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { POINT_BALANCE_KEY } from '../../api/points.ts'
import { RESERVATIONS_KEY, cancelReservation, useReservation } from '../../api/reservations.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { Modal } from '../../components/Modal.tsx'
import { NoticeModal } from '../../components/NoticeModal.tsx'
import { formatMonthDay, formatStay } from '../../lib/dates.ts'
import { formatPoint, formatWon } from '../../lib/labels.ts'
import { AccommodationThumb } from './AccommodationThumb.tsx'
import { lastCancelDate } from './rules.ts'
import flow from './PaymentFlow.module.css'
import styles from './CancelFlow.module.css'

interface CancelFlowProps {
  reservationId: number
  onClose: () => void
}

// 예약 취소 확인 모달. 409 로 거절되면 안내 모달로 바뀐다
export function CancelFlow({ reservationId, onClose }: CancelFlowProps) {
  const queryClient = useQueryClient()
  const { data: reservation } = useReservation(reservationId)
  const [rejected, setRejected] = useState<ApiError | null>(null)
  const [banner, setBanner] = useState<string | null>(null)
  const [pending, setPending] = useState(false)

  function refresh() {
    void queryClient.invalidateQueries({ queryKey: RESERVATIONS_KEY })
    void queryClient.invalidateQueries({ queryKey: POINT_BALANCE_KEY })
    void queryClient.invalidateQueries({ queryKey: ['accommodations'] })
  }

  async function cancel() {
    setPending(true)
    setBanner(null)
    try {
      await cancelReservation(reservationId)
      refresh()
      onClose()
    } catch (e) {
      if (e instanceof ApiError && (e.code === 'CANCEL_PERIOD_EXPIRED' || e.code === 'RESERVATION_ALREADY_CANCELLED')) {
        setRejected(e)
        refresh()
      } else setBanner(e instanceof ApiError ? e.message : '예약을 취소하지 못했어요.')
      setPending(false)
    }
  }

  if (rejected) {
    const expired = rejected.code === 'CANCEL_PERIOD_EXPIRED'
    return (
      <NoticeModal
        open
        onClose={onClose}
        title={expired ? '지금은 취소할 수 없어요' : '이미 취소됐거나 만료된 예약이에요'}
        body={
          expired
            ? '예약 취소는 체크인 전날까지만 할 수 있어요. 이 예약은 취소할 수 있는 날이 지났어요.'
            : '이 예약은 이미 취소됐거나 결제 기한이 지나 만료됐어요. 예약 상세에서 상태를 확인해 주세요.'
        }
        status={rejected.status}
        code={rejected.code}
        action={
          <Button variant="black" size="lg" to={`/reservations/${reservationId}`} onClick={onClose}>
            예약 상세 보기
          </Button>
        }
      />
    )
  }

  const payment = reservation?.payment?.status === 'PAID' ? reservation.payment : null

  return (
    <Modal open onClose={onClose} title="예약을 취소할까요?" width={520} gap={20} titleSize={28} alert>
      {banner && <Alert>{banner}</Alert>}
      {reservation && (
        <>
          <div className={flow.stay}>
            <AccommodationThumb accommodationId={reservation.accommodation.accommodationId} alt="사진" className={flow.thumb} />
            <div className={flow.stayText}>
              <strong>
                {reservation.accommodation.name} · {reservation.room.name}
              </strong>
              <span>
                {formatStay(reservation.checkInDate, reservation.checkOutDate)} · {reservation.nights}박 ·{' '}
                {reservation.guestCount}명 · 예약번호 {reservation.reservationId}
              </span>
            </div>
          </div>
          <dl className={flow.summary}>
            {payment ? (
              <>
                <div>
                  <dt>취소되는 결제 금액</dt>
                  <dd className={flow.strong}>{formatWon(payment.amount)}</dd>
                </div>
                <div>
                  <dt>돌려받는 포인트</dt>
                  <dd className={`${flow.strong} ${flow.positive}`}>+{formatPoint(payment.usedPoint)}</dd>
                </div>
              </>
            ) : (
              <div>
                <dt>결제 전 예약</dt>
                <dd>환불할 금액이 없어요</dd>
              </div>
            )}
          </dl>
          <p className={styles.note}>
            체크인 전날({formatMonthDay(lastCancelDate(reservation.checkInDate))})까지 취소할 수 있어요. 취소한 예약은
            되돌릴 수 없어요.
          </p>
        </>
      )}
      <div className={styles.actions}>
        <Button variant="outline" size="lg" block onClick={onClose}>
          돌아가기
        </Button>
        <Button size="lg" block disabled={pending || !reservation} onClick={cancel}>
          예약 취소하기
        </Button>
      </div>
    </Modal>
  )
}
