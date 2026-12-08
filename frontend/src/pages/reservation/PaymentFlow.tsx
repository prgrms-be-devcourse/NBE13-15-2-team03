import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { POINT_BALANCE_KEY, usePointBalance } from '../../api/points.ts'
import { RESERVATIONS_KEY, payReservation, type PayResult } from '../../api/reservations.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { ErrorCode } from '../../components/ErrorCode.tsx'
import { Modal } from '../../components/Modal.tsx'
import { NoticeModal } from '../../components/NoticeModal.tsx'
import { formatMonthDay, formatStay, formatTime } from '../../lib/dates.ts'
import { PAYMENT_METHOD_LABEL, formatNumber, formatPoint, formatWon, toOptions, type PaymentMethod } from '../../lib/labels.ts'
import { useNow } from '../../lib/useNow.ts'
import { AccommodationThumb } from './AccommodationThumb.tsx'
import { earnPreview, formatCountdown, remainingSeconds } from './rules.ts'
import styles from './PaymentFlow.module.css'

export interface PayTarget {
  reservationId: number
  accommodationId: number
  accommodationName: string
  roomName: string
  checkInDate: string
  checkOutDate: string
  nights: number
  guestCount: number
  totalPrice: number
  deadline: string
}

interface PaymentFlowProps {
  target: PayTarget
  onClose: () => void
}

type Stage = 'pay' | 'done' | 'expired' | 'insufficient'

const DONE_ICON = (
  <span aria-hidden="true" className={`${styles.icon} ${styles.doneIcon}`}>
    <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.5" strokeLinecap="round" strokeLinejoin="round">
      <path d="M5 12.5l4.5 4.5L19 7.5" />
    </svg>
  </span>
)

const EXPIRED_ICON = (
  <span aria-hidden="true" className={`${styles.icon} ${styles.expiredIcon}`}>
    <svg width="36" height="36" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.2" strokeLinecap="round" strokeLinejoin="round">
      <circle cx="12" cy="12" r="9" />
      <path d="M12 7v5l3 2" />
    </svg>
  </span>
)

// 결제 모달에서 시작해 결제 완료·기한 만료·포인트 부족 안내까지 이어지는 흐름
export function PaymentFlow({ target, onClose }: PaymentFlowProps) {
  const queryClient = useQueryClient()
  const now = useNow()
  const { data: point } = usePointBalance()
  const [stage, setStage] = useState<Stage>('pay')
  const [method, setMethod] = useState<PaymentMethod>('CARD')
  const [pointInput, setPointInput] = useState('')
  const [pointError, setPointError] = useState<string | null>(null)
  const [banner, setBanner] = useState<string | null>(null)
  const [pending, setPending] = useState(false)
  const [result, setResult] = useState<PayResult | null>(null)

  const remaining = remainingSeconds(target.deadline, now)
  const shown: Stage = stage === 'pay' && remaining === 0 && !pending ? 'expired' : stage
  const usePoint = Math.max(0, Math.floor(Number(pointInput) || 0))
  const amount = Math.max(0, target.totalPrice - usePoint)
  const balance = point?.balance ?? 0
  const stay = `${target.accommodationName} · ${target.roomName}`

  async function pay() {
    setPending(true)
    setPointError(null)
    setBanner(null)
    try {
      const paid = await payReservation(target.reservationId, { method, usePoint })
      setResult(paid)
      setStage('done')
      void queryClient.invalidateQueries({ queryKey: RESERVATIONS_KEY })
      void queryClient.invalidateQueries({ queryKey: POINT_BALANCE_KEY })
    } catch (e) {
      if (!(e instanceof ApiError)) setBanner('결제하지 못했어요.')
      else if (e.code === 'INSUFFICIENT_POINT') setStage('insufficient')
      else if (e.code === 'RESERVATION_NOT_PAYABLE') {
        setStage('expired')
        void queryClient.invalidateQueries({ queryKey: RESERVATIONS_KEY })
      } else if (e.code === 'INVALID_POINT_AMOUNT') {
        setPointError('사용할 포인트는 0 이상, 총 금액 이하로 입력해 주세요.')
      } else if (e.code === 'INVALID_INPUT' && e.fieldMap().usePoint) setPointError(e.fieldMap().usePoint)
      else setBanner(e.message)
    } finally {
      setPending(false)
    }
  }

  if (shown === 'done' && result) {
    return (
      <Modal open onClose={onClose} title="예약이 확정됐어요" width={480} padding={32} titleSize={28} align="center" icon={DONE_ICON} hideClose>
        <p className={styles.sub}>
          {stay} · {formatMonthDay(target.checkInDate)} ~ {formatMonthDay(target.checkOutDate)}
        </p>
        <dl className={`${styles.summary} ${styles.left}`}>
          <div>
            <dt>결제 금액 ({PAYMENT_METHOD_LABEL[result.method]})</dt>
            <dd className={styles.strong}>{formatWon(result.amount)}</dd>
          </div>
          <div>
            <dt>사용한 포인트</dt>
            <dd>{formatPoint(result.usedPoint)}</dd>
          </div>
          <div className={styles.positive}>
            <dt>적립 예정 포인트 (체크아웃 다음날)</dt>
            <dd className={styles.strong}>+{formatPoint(result.earnedPoint)}</dd>
          </div>
          <div className={styles.muted}>
            <dt>결제번호</dt>
            <dd>
              {result.paymentId} · {formatTime(result.paidAt)}
            </dd>
          </div>
        </dl>
        <div className={styles.actions}>
          <Button variant="soft" size="lg" block to="/" onClick={onClose}>
            숙소 더 보기
          </Button>
          <Button size="lg" block to={`/reservations/${target.reservationId}`} onClick={onClose}>
            예약 상세 보기
          </Button>
        </div>
      </Modal>
    )
  }

  if (shown === 'expired') {
    return (
      <Modal open onClose={onClose} title="결제 기한이 지났어요" width={480} padding={32} titleSize={28} align="center" icon={EXPIRED_ICON} alert hideClose>
        <p className={styles.sub}>
          예약 후 10분 안에 결제하지 않아 예약번호 {target.reservationId} 예약이 만료됐어요. 같은 날짜가 비어 있다면
          다시 예약할 수 있어요.
        </p>
        <ErrorCode status={409} code="RESERVATION_NOT_PAYABLE" />
        <div className={styles.actions}>
          <Button variant="soft" size="lg" block onClick={onClose}>
            닫기
          </Button>
          <Button variant="black" size="lg" block to={`/accommodations/${target.accommodationId}`} onClick={onClose}>
            다시 예약하기
          </Button>
        </div>
      </Modal>
    )
  }

  if (shown === 'insufficient') {
    return (
      <NoticeModal
        open
        onClose={onClose}
        title="포인트가 부족해요"
        body={`보유한 ${formatPoint(balance)}보다 많은 ${formatPoint(usePoint)}를 입력했어요. 사용할 포인트를 다시 입력해 주세요.`}
        status={409}
        code="INSUFFICIENT_POINT"
        action={
          <Button variant="black" size="lg" onClick={() => setStage('pay')}>
            포인트 다시 입력
          </Button>
        }
      />
    )
  }

  return (
    <Modal open onClose={onClose} title="결제하기" width={520} gap={20} titleSize={28}>
      <div role="timer" className={styles.timer}>
        <span>
          결제 기한 <strong>{formatTime(target.deadline)}</strong>까지 · 지나면 예약이 만료돼요
        </span>
        <strong className={styles.countdown}>{formatCountdown(remaining)}</strong>
      </div>

      <div className={styles.stay}>
        <AccommodationThumb accommodationId={target.accommodationId} alt="사진" className={styles.thumb} />
        <div className={styles.stayText}>
          <strong>{stay}</strong>
          <span>
            {formatStay(target.checkInDate, target.checkOutDate)} · {target.nights}박 · {target.guestCount}명 · 예약번호{' '}
            {target.reservationId}
          </span>
        </div>
      </div>

      {banner && <Alert>{banner}</Alert>}

      <div className={styles.point}>
        <div className={styles.pointHead}>
          <label htmlFor="pay-point">포인트 사용</label>
          <span>보유 {formatPoint(balance)}</span>
        </div>
        <div className={styles.pointRow}>
          <input
            id="pay-point"
            type="number"
            min={0}
            step={1}
            placeholder="0"
            value={pointInput}
            aria-invalid={pointError ? true : undefined}
            onChange={(e) => setPointInput(e.target.value)}
          />
          <button type="button" onClick={() => setPointInput(String(Math.min(balance, target.totalPrice)))}>
            전액 사용
          </button>
        </div>
        {pointError && (
          <span role="alert" className={styles.error}>
            {pointError}
          </span>
        )}
      </div>

      <fieldset className={styles.methods}>
        <legend>결제 수단</legend>
        <div>
          {toOptions(PAYMENT_METHOD_LABEL).map((m) => (
            <label key={m.value} data-checked={method === m.value}>
              <input type="radio" name="method" value={m.value} checked={method === m.value} onChange={() => setMethod(m.value)} />
              {m.label}
            </label>
          ))}
        </div>
      </fieldset>

      <dl className={styles.summary}>
        <div>
          <dt>총 금액</dt>
          <dd>{formatWon(target.totalPrice)}</dd>
        </div>
        <div>
          <dt>포인트 사용</dt>
          <dd className={styles.minus}>−{formatPoint(usePoint)}</dd>
        </div>
        <div className={styles.total}>
          <dt>결제 금액</dt>
          <dd>{formatWon(amount)}</dd>
        </div>
        <div className={styles.positive}>
          <dt>적립 예정 (5%)</dt>
          <dd className={styles.strong}>+{formatPoint(earnPreview(amount))}</dd>
        </div>
      </dl>

      <Button size="lg" disabled={pending} style={{ height: 56, borderRadius: 28, fontSize: 17 }} onClick={pay}>
        {formatNumber(amount)}원 결제하기
      </Button>
      <p className={styles.mock}>모의 결제예요. 실제로 돈이 빠져나가지 않아요.</p>
    </Modal>
  )
}
