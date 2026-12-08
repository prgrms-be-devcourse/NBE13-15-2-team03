import { useState } from 'react'
import type { ReservedRange, Room } from '../../api/accommodations.ts'
import { Button } from '../../components/Button.tsx'
import { addDays, nightsBetween, parseISODate, todayISO } from '../../lib/dates.ts'
import { formatWon } from '../../lib/labels.ts'
import { Calendar, type DayState } from './Calendar.tsx'
import { BOOKING_HORIZON_DAYS, isNightReserved, isRangeFree, type BookingDates } from './booking.ts'
import styles from './BookingPanel.module.css'

interface BookingPanelProps {
  room: Room
  ranges: ReservedRange[]
  reservedNotice: string | null
  dates: BookingDates
  onDatesChange: (dates: BookingDates) => void
  guests: number
  onGuestsChange: (guests: number) => void
  onReserve: () => void
  reserving: boolean
  reserveError: string | null
}

// 숙소 상세 우측 예약 패널: 달력, 날짜, 인원, 금액 미리 보기
export function BookingPanel({
  room,
  ranges,
  reservedNotice,
  dates,
  onDatesChange,
  guests,
  onGuestsChange,
  onReserve,
  reserving,
  reserveError,
}: BookingPanelProps) {
  const today = todayISO()
  const last = addDays(today, BOOKING_HORIZON_DAYS)
  const { checkIn, checkOut } = dates
  const [view, setView] = useState(() => {
    const base = parseISODate(checkIn || today)
    return { year: base.getFullYear(), month: base.getMonth() }
  })
  const [inputError, setInputError] = useState<string | null>(null)

  const pickingEnd = checkIn !== '' && checkOut === ''

  function dayState(iso: string): DayState {
    const reserved = isNightReserved(ranges, iso)
    const blocked = pickingEnd && iso > checkIn ? !isRangeFree(ranges, checkIn, iso) : reserved
    return {
      disabled: iso < today || iso > last || blocked,
      reserved,
      picked: iso === checkIn || iso === checkOut,
      between: checkIn !== '' && checkOut !== '' && checkIn < iso && iso < checkOut,
    }
  }

  function pick(iso: string) {
    setInputError(null)
    if (pickingEnd && iso > checkIn && isRangeFree(ranges, checkIn, iso)) {
      onDatesChange({ checkIn, checkOut: iso })
    } else {
      onDatesChange({ checkIn: iso, checkOut: '' })
    }
  }

  function show(iso: string) {
    const date = parseISODate(iso)
    setView({ year: date.getFullYear(), month: date.getMonth() })
  }

  function onCheckInInput(value: string) {
    if (value === '') return onDatesChange({ checkIn: '', checkOut: '' })
    if (value < today || value > last || isNightReserved(ranges, value)) {
      return setInputError('선택할 수 없는 체크인 날짜예요.')
    }
    setInputError(null)
    const keep = checkOut !== '' && value < checkOut && isRangeFree(ranges, value, checkOut)
    onDatesChange({ checkIn: value, checkOut: keep ? checkOut : '' })
    show(value)
  }

  function onCheckOutInput(value: string) {
    if (value === '') return onDatesChange({ checkIn, checkOut: '' })
    if (checkIn === '' || value <= checkIn || value > last || !isRangeFree(ranges, checkIn, value)) {
      return setInputError(
        checkIn === '' ? '체크인 날짜를 먼저 골라 주세요.' : '선택할 수 없는 체크아웃 날짜예요.',
      )
    }
    setInputError(null)
    onDatesChange({ checkIn, checkOut: value })
    show(value)
  }

  function move(delta: number) {
    const next = new Date(view.year, view.month + delta, 1)
    setView({ year: next.getFullYear(), month: next.getMonth() })
  }

  const firstOfView = new Date(view.year, view.month, 1)
  const todayDate = parseISODate(today)
  const lastDate = parseISODate(last)
  const canPrev = firstOfView > new Date(todayDate.getFullYear(), todayDate.getMonth(), 1)
  const canNext = firstOfView < new Date(lastDate.getFullYear(), lastDate.getMonth(), 1)

  const nights = checkIn && checkOut ? nightsBetween(checkIn, checkOut) : 0
  const extra = Math.max(0, guests - room.standardCapacity)
  const roomTotal = room.price * nights
  const extraTotal = room.extraPersonFee * extra * nights

  return (
    <aside aria-label="예약" className={styles.panel}>
      <div className={styles.head}>
        <h2>{room.name} 예약</h2>
        <span>{formatWon(room.price)} / 1박</span>
      </div>

      <Calendar
        year={view.year}
        month={view.month}
        canPrev={canPrev}
        canNext={canNext}
        onMove={move}
        dayState={dayState}
        onPick={pick}
      />
      {reservedNotice && (
        <p role="status" className={styles.notice}>
          {reservedNotice}
        </p>
      )}

      <div className={styles.dates}>
        <div className={styles.dateField}>
          <label htmlFor="b-in">체크인</label>
          <input
            id="b-in"
            type="date"
            min={today}
            max={last}
            value={checkIn}
            onChange={(e) => onCheckInInput(e.target.value)}
          />
        </div>
        <div className={styles.dateField}>
          <label htmlFor="b-out">체크아웃</label>
          <input
            id="b-out"
            type="date"
            min={checkIn ? addDays(checkIn, 1) : today}
            max={last}
            value={checkOut}
            onChange={(e) => onCheckOutInput(e.target.value)}
          />
        </div>
      </div>
      {inputError && (
        <span role="alert" className={styles.error}>
          {inputError}
        </span>
      )}

      <div className={styles.guests}>
        <div className={styles.guestLabel}>
          <span>인원</span>
          <span>
            기준 {room.standardCapacity}인 · 최대 {room.maxCapacity}인
          </span>
        </div>
        <div className={styles.stepper}>
          <button
            type="button"
            aria-label="인원 줄이기"
            disabled={guests <= 1}
            onClick={() => onGuestsChange(guests - 1)}
          >
            −
          </button>
          <strong>{guests}</strong>
          <button
            type="button"
            aria-label="인원 늘리기"
            disabled={guests >= room.maxCapacity}
            onClick={() => onGuestsChange(guests + 1)}
          >
            +
          </button>
        </div>
      </div>

      {nights > 0 ? (
        <dl className={styles.price}>
          <div>
            <dt>
              {formatWon(room.price)} × {nights}박
            </dt>
            <dd>{formatWon(roomTotal)}</dd>
          </div>
          {extra > 0 && (
            <div>
              <dt>
                추가 {extra}명 × {formatWon(room.extraPersonFee)} × {nights}박
              </dt>
              <dd>{formatWon(extraTotal)}</dd>
            </div>
          )}
          <div className={styles.total}>
            <dt>총 금액</dt>
            <dd>{formatWon(roomTotal + extraTotal)}</dd>
          </div>
        </dl>
      ) : (
        <p className={styles.pricePlaceholder}>체크인과 체크아웃을 고르면 금액을 미리 볼 수 있어요.</p>
      )}

      {reserveError && (
        <span role="alert" className={styles.error} style={{ marginTop: 0 }}>
          {reserveError}
        </span>
      )}
      <Button size="lg" style={{ fontSize: 16 }} disabled={reserving} onClick={onReserve}>
        예약하기
      </Button>
      <p className={styles.note}>예약 후 10분 안에 결제해야 확정돼요. 결제 금액의 5%가 포인트로 쌓여요.</p>
    </aside>
  )
}
