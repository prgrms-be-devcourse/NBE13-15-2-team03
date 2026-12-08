import { toISODate } from '../../lib/dates.ts'
import styles from './Calendar.module.css'

export interface DayState {
  disabled: boolean
  reserved: boolean
  picked: boolean
  between: boolean
}

interface CalendarProps {
  year: number
  month: number
  canPrev: boolean
  canNext: boolean
  onMove: (delta: number) => void
  dayState: (iso: string) => DayState
  onPick: (iso: string) => void
}

const WEEKDAYS = ['일', '월', '화', '수', '목', '금', '토']

// 한 달짜리 달력. 날짜별 상태는 dayState 로 받아 그린다
export function Calendar({ year, month, canPrev, canNext, onMove, dayState, onPick }: CalendarProps) {
  const blanks = new Date(year, month, 1).getDay()
  const count = new Date(year, month + 1, 0).getDate()
  const days = Array.from({ length: count }, (_, i) => i + 1)

  return (
    <div className={styles.calendar}>
      <div className={styles.head}>
        <button type="button" aria-label="이전 달" disabled={!canPrev} onClick={() => onMove(-1)}>
          ‹
        </button>
        <strong>
          {year}년 {month + 1}월
        </strong>
        <button type="button" aria-label="다음 달" disabled={!canNext} onClick={() => onMove(1)}>
          ›
        </button>
      </div>
      <div aria-hidden="true" className={styles.weekdays}>
        {WEEKDAYS.map((w) => (
          <span key={w}>{w}</span>
        ))}
      </div>
      <div className={styles.days}>
        {Array.from({ length: blanks }, (_, i) => (
          <span key={`b${i}`} />
        ))}
        {days.map((n) => {
          const iso = toISODate(new Date(year, month, n))
          const s = dayState(iso)
          const suffix = s.disabled && s.reserved ? ' 예약 불가' : s.picked ? ' 선택됨' : ''
          return (
            <button
              key={n}
              type="button"
              disabled={s.disabled}
              aria-label={`${month + 1}월 ${n}일${suffix}`}
              data-picked={s.picked || undefined}
              data-between={s.between || undefined}
              data-reserved={(s.disabled && s.reserved) || undefined}
              className={styles.day}
              onClick={() => onPick(iso)}
            >
              {n}
            </button>
          )
        })}
      </div>
      <div className={styles.legend}>
        <span>
          <span aria-hidden="true" className={styles.swatch} />
          체크인·체크아웃
        </span>
        <span>
          <span className={styles.struck}>12</span> 예약 불가
        </span>
      </div>
    </div>
  )
}
