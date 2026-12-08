import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom'
import {
  useAccommodation,
  useReservedDates,
  type AccommodationDetail,
  type Room,
} from '../../api/accommodations.ts'
import { openChatRoom } from '../../api/chat.ts'
import { RESERVATIONS_KEY, createReservation } from '../../api/reservations.ts'
import { ApiError } from '../../api/types.ts'
import { useAuth } from '../../auth/authStore.ts'
import { Badge } from '../../components/Badge.tsx'
import { Button } from '../../components/Button.tsx'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { Modal } from '../../components/Modal.tsx'
import { NoticeModal } from '../../components/NoticeModal.tsx'
import { Photo } from '../../components/Photo.tsx'
import { Star } from '../../components/Star.tsx'
import { addDays, formatMonthDay, isISODate, todayISO } from '../../lib/dates.ts'
import { ACCOMMODATION_TYPE_LABEL, formatNumber, regionLabel } from '../../lib/labels.ts'
import { BOOKING_HORIZON_DAYS, isRangeFree, type BookingDates } from './booking.ts'
import { BookingPanel } from './BookingPanel.tsx'
import { PaymentFlow, type PayTarget } from '../reservation/PaymentFlow.tsx'
import { ReviewSection } from './ReviewSection.tsx'
import styles from './DetailPage.module.css'

const GALLERY_SLOTS = 5
const WINDOW_DAYS = 90

const REJECTED: Record<string, { title: string; body: string }> = {
  RESERVATION_DATE_CONFLICT: { title: '이미 예약된 날짜예요', body: '달력에서 비어 있는 날짜를 골라 주세요.' },
  ROOM_NOT_AVAILABLE: { title: '지금은 예약할 수 없는 객실이에요', body: '판매가 중지된 객실이에요. 다른 객실을 골라 주세요.' },
  ROOM_NOT_FOUND: { title: '객실을 찾을 수 없어요', body: '삭제된 객실이에요. 다른 객실을 골라 주세요.' },
  BLOCKED_BY_HOST: { title: '현재 이 숙소는 예약할 수 없어요', body: '다른 숙소를 찾아봐 주세요.' },
  FORBIDDEN: { title: '게스트 계정만 예약할 수 있어요', body: '호스트 계정으로는 예약할 수 없어요. 게스트 계정으로 로그인해 주세요.' },
}

const INQUIRY_REJECTED: Record<string, { title: string; body: string }> = {
  CHAT_NOT_ALLOWED: { title: '현재 이 숙소에는 문의할 수 없어요', body: '다른 숙소를 찾아봐 주세요.' },
  ACCOMMODATION_NOT_FOUND: { title: '숙소를 찾을 수 없어요', body: '삭제된 숙소예요. 다른 숙소를 찾아봐 주세요.' },
  FORBIDDEN: { title: '게스트 계정만 문의할 수 있어요', body: '게스트 계정으로 로그인해 주세요.' },
}

function reservedWindows(): { from: string; to: string }[] {
  const today = todayISO()
  return Array.from({ length: BOOKING_HORIZON_DAYS / WINDOW_DAYS }, (_, i) => ({
    from: addDays(today, WINDOW_DAYS * i),
    to: addDays(today, WINDOW_DAYS * (i + 1)),
  }))
}

function initialDates(params: URLSearchParams): BookingDates {
  const checkIn = params.get('checkIn')
  const checkOut = params.get('checkOut')
  const valid = isISODate(checkIn) && isISODate(checkOut) && todayISO() <= checkIn && checkIn < checkOut
  return valid ? { checkIn, checkOut } : { checkIn: '', checkOut: '' }
}

// 숙소 상세 화면: 숙소 정보, 객실 선택, 리뷰, 예약 패널
export function DetailPage() {
  const { id = '' } = useParams()
  const { data, error, isPending } = useAccommodation(id)

  if (isPending) return <main className={styles.state} />
  if (error || !data) {
    const notFound = error instanceof ApiError && error.status === 404
    return (
      <main className={styles.state}>
        <EmptyState
          icon={EMPTY_ICON.house}
          title={notFound ? '숙소를 찾을 수 없어요' : '숙소를 불러오지 못했어요'}
          body={notFound ? '삭제됐거나 주소가 잘못된 숙소예요.' : '잠시 뒤에 다시 시도해 주세요.'}
          action={
            <Button variant="outline" to="/" style={{ padding: '0 22px' }}>
              숙소 목록으로
            </Button>
          }
        />
      </main>
    )
  }
  return <DetailContent key={data.accommodationId} id={id} data={data} />
}

function DetailContent({ id, data }: { id: string; data: AccommodationDetail }) {
  const [params] = useSearchParams()
  const [windows] = useState(reservedWindows)
  const reserved = useReservedDates(id, windows)
  const [roomId, setRoomId] = useState<number | null>(() => {
    const wanted = Number(params.get('roomId'))
    const available = data.rooms.filter((r) => r.isAvailable)
    return (available.find((r) => r.roomId === wanted) ?? available[0])?.roomId ?? null
  })
  const [dates, setDates] = useState<BookingDates>(() => initialDates(params))
  const [guests, setGuests] = useState(
    () => Number(params.get('guestCount')) || data.rooms.find((r) => r.roomId === roomId)?.standardCapacity || 1,
  )
  const [galleryOpen, setGalleryOpen] = useState(false)
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { user } = useAuth()
  const [reserving, setReserving] = useState(false)
  const [reserveError, setReserveError] = useState<string | null>(null)
  const [rejected, setRejected] = useState<ApiError | null>(null)
  const [payTarget, setPayTarget] = useState<PayTarget | null>(null)
  const [inquiring, setInquiring] = useState(false)
  const [inquiryFailed, setInquiryFailed] = useState<ApiError | null>(null)

  const room = data.rooms.find((r) => r.roomId === roomId) ?? null
  const rangesOf = (r: Room) => reserved.byRoom.get(r.roomId) ?? []

  function selectRoom(next: Room) {
    setRoomId(next.roomId)
    setGuests((g) => Math.min(g, next.maxCapacity))
    const { checkIn, checkOut } = dates
    if (checkIn && !isRangeFree(rangesOf(next), checkIn, checkOut || addDays(checkIn, 1))) {
      setDates({ checkIn: '', checkOut: '' })
    }
  }

  async function reserve() {
    if (!room) return
    const { checkIn, checkOut } = dates
    const guestCount = Math.max(1, Math.min(guests, room.maxCapacity))
    if (!checkIn || !checkOut) return setReserveError('체크인과 체크아웃을 골라 주세요.')
    if (!isRangeFree(rangesOf(room), checkIn, checkOut)) {
      return setReserveError('고른 날짜에 이미 예약된 밤이 있어요. 날짜를 다시 골라 주세요.')
    }
    setReserveError(null)
    if (!user) {
      const back = new URLSearchParams({ checkIn, checkOut, guestCount: String(guestCount), roomId: String(room.roomId) })
      return navigate('/login', { state: { from: `/accommodations/${id}?${back}` } })
    }
    setReserving(true)
    try {
      const created = await createReservation({
        roomId: room.roomId,
        checkInDate: checkIn,
        checkOutDate: checkOut,
        guestCount,
      })
      void queryClient.invalidateQueries({ queryKey: RESERVATIONS_KEY })
      void queryClient.invalidateQueries({ queryKey: ['accommodations', id, 'reserved-dates'] })
      setPayTarget({
        reservationId: created.reservationId,
        accommodationId: data.accommodationId,
        accommodationName: data.name,
        roomName: room.name,
        checkInDate: checkIn,
        checkOutDate: checkOut,
        nights: created.nights,
        guestCount,
        totalPrice: created.totalPrice,
        deadline: created.paymentDeadline,
      })
    } catch (e) {
      if (!(e instanceof ApiError)) setReserveError('예약하지 못했어요.')
      else if (e.code in REJECTED) setRejected(e)
      else if (e.code === 'GUEST_COUNT_EXCEEDED') setReserveError('인원이 객실 최대 인원을 넘었어요.')
      else if (e.code === 'INVALID_DATE_RANGE') setReserveError('체크인과 체크아웃 날짜를 다시 확인해 주세요.')
      else setReserveError(e.errors[0]?.reason ?? e.message)
    } finally {
      setReserving(false)
    }
  }

  function closeRejected() {
    if (rejected?.code === 'RESERVATION_DATE_CONFLICT') {
      setDates({ checkIn: '', checkOut: '' })
      void queryClient.invalidateQueries({ queryKey: ['accommodations', id, 'reserved-dates'] })
    }
    if (rejected?.code === 'ROOM_NOT_AVAILABLE') void queryClient.invalidateQueries({ queryKey: ['accommodations', id] })
    setRejected(null)
  }

  async function inquire() {
    if (!user) return navigate('/login', { state: { from: `/accommodations/${id}` } })
    setInquiring(true)
    try {
      const opened = await openChatRoom(data.accommodationId)
      navigate(`/chats/${opened.roomId}`)
    } catch (e) {
      setInquiryFailed(e instanceof ApiError ? e : new ApiError(0, 'UNKNOWN', '잠시 뒤에 다시 시도해 주세요.'))
    } finally {
      setInquiring(false)
    }
  }

  const slots = Array.from({ length: GALLERY_SLOTS }, (_, i) => data.imageUrls[i] ?? null)

  return (
    <>
      <div className={styles.top}>
        <div className={styles.titleRow}>
          <div className={styles.titleBlock}>
            <Link to="/" className={styles.back}>
              ← 숙소 목록으로
            </Link>
            <div className={styles.titleLine}>
              <h1>{data.name}</h1>
              <Badge tone="dark" size="lg">
                {ACCOMMODATION_TYPE_LABEL[data.type] ?? data.type}
              </Badge>
            </div>
            <div className={styles.subLine}>
              <span className={styles.sub}>
                {regionLabel(data.region)} · {[data.address, data.addressDetail].filter(Boolean).join(' ')} · 호스트{' '}
                {data.host.nickname}
              </span>
              {(!user || user.role === 'GUEST') && (
                <Button variant="soft" size="sm" disabled={inquiring} onClick={inquire}>
                  문의하기
                </Button>
              )}
            </div>
          </div>
          <a href="#reviews" className={styles.ratingLink}>
            <Star />
            {data.reviewCount > 0 ? data.averageRating.toFixed(1) : '-'}{' '}
            <span>{data.reviewCount > 0 ? `리뷰 ${data.reviewCount}개` : '리뷰 없음'}</span>
          </a>
        </div>

        <div aria-label="숙소 이미지" className={styles.gallery}>
          {slots.map((url, i) => (
            <Photo
              key={i}
              src={url}
              alt={i === 0 ? '대표 이미지' : `이미지 ${i + 1}`}
              className={i === 0 ? styles.hero : styles.tile}
            >
              {i === GALLERY_SLOTS - 1 && data.imageUrls.length > 0 && (
                <button type="button" className={styles.allPhotos} onClick={() => setGalleryOpen(true)}>
                  사진 모두 보기
                </button>
              )}
            </Photo>
          ))}
        </div>
      </div>

      <main className={styles.main}>
        <div className={styles.column}>
          <section className={styles.card}>
            <h2>숙소 소개</h2>
            <p className={styles.plain}>{data.description || '등록된 소개가 없어요.'}</p>
            {data.features.length > 0 && (
              <>
                <h3>편의시설</h3>
                <div className={styles.features}>
                  {data.features.map((f) => (
                    <span key={f.featureId}>{f.name}</span>
                  ))}
                </div>
              </>
            )}
          </section>

          <section className={styles.rooms}>
            <h2>객실 {data.rooms.length}개</h2>
            {data.rooms.length === 0 && <p className={styles.noRoom}>등록된 객실이 없어요.</p>}
            {data.rooms.map((r) => {
              const selected = r.roomId === roomId
              return (
                <article key={r.roomId} className={styles.room} data-selected={selected || undefined}>
                  <Photo src={r.imageUrls[0]} alt="객실 이미지" className={styles.roomPhoto} />
                  <div className={styles.roomBody}>
                    <div className={styles.roomName}>
                      <strong>{r.name}</strong>
                      <span className={styles.grade}>{r.grade}</span>
                    </div>
                    <span className={styles.roomMeta}>
                      기준 {r.standardCapacity}인 · 최대 {r.maxCapacity}인 · 추가 인원 1인당{' '}
                      {formatNumber(r.extraPersonFee)}원
                    </span>
                    {r.features.length > 0 && (
                      <span className={styles.roomMeta}>{r.features.map((f) => f.name).join(' · ')}</span>
                    )}
                    <div className={styles.roomFoot}>
                      <span className={styles.roomPrice}>
                        <strong>{formatNumber(r.price)}</strong>원 / 1박
                      </span>
                      {!r.isAvailable ? (
                        <Button size="sm" disabled style={{ padding: '0 20px', fontSize: 15 }}>
                          판매 중지
                        </Button>
                      ) : (
                        <Button
                          variant={selected ? 'primary' : 'outline'}
                          size="sm"
                          aria-pressed={selected}
                          style={{ padding: '0 20px', fontSize: 15 }}
                          onClick={() => selectRoom(r)}
                        >
                          {selected ? '선택됨' : '이 객실 선택'}
                        </Button>
                      )}
                    </div>
                  </div>
                </article>
              )
            })}
          </section>

          <ReviewSection accommodationId={id} />
        </div>

        {room ? (
          <BookingPanel
            room={room}
            ranges={rangesOf(room)}
            reservedNotice={
              reserved.failed ? '예약 불가 날짜를 불러오지 못했어요. 지금은 달력에서 날짜를 막지 않아요.' : null
            }
            dates={dates}
            onDatesChange={setDates}
            guests={Math.max(1, Math.min(guests, room.maxCapacity))}
            onGuestsChange={setGuests}
            onReserve={reserve}
            reserving={reserving}
            reserveError={reserveError}
          />
        ) : (
          <aside aria-label="예약" className={styles.noBooking}>
            <h2>예약</h2>
            <p>지금 예약할 수 있는 객실이 없어요.</p>
          </aside>
        )}
      </main>

      {payTarget && <PaymentFlow target={payTarget} onClose={() => setPayTarget(null)} />}
      {rejected && (
        <NoticeModal
          open
          onClose={closeRejected}
          title={REJECTED[rejected.code].title}
          body={
            rejected.code === 'RESERVATION_DATE_CONFLICT' && room
              ? `${formatMonthDay(dates.checkIn)} ~ ${formatMonthDay(dates.checkOut)} 사이에 ${room.name} 객실의 다른 예약이 있어요. 달력에서 비어 있는 날짜를 골라 주세요.`
              : REJECTED[rejected.code].body
          }
          status={rejected.status}
          code={rejected.code}
          action={
            rejected.code === 'RESERVATION_DATE_CONFLICT' ? (
              <Button variant="black" size="lg" onClick={closeRejected}>
                날짜 다시 고르기
              </Button>
            ) : undefined
          }
        />
      )}
      {inquiryFailed && (
        <NoticeModal
          open
          onClose={() => setInquiryFailed(null)}
          title={INQUIRY_REJECTED[inquiryFailed.code]?.title ?? '문의를 시작하지 못했어요'}
          body={INQUIRY_REJECTED[inquiryFailed.code]?.body ?? inquiryFailed.message}
          status={inquiryFailed.status}
          code={inquiryFailed.code}
        />
      )}

      <Modal open={galleryOpen} onClose={() => setGalleryOpen(false)} title="숙소 사진" width={640}>
        <div className={styles.allGrid}>
          {data.imageUrls.map((url, i) => (
            <Photo key={url} src={url} alt={`이미지 ${i + 1}`} className={styles.allItem} />
          ))}
        </div>
      </Modal>
    </>
  )
}
