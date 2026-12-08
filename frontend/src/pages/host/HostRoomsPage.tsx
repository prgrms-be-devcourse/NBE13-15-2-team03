import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useParams } from 'react-router-dom'
import { useReservedDates, type AccommodationDetail, type Room } from '../../api/accommodations.ts'
import { ACCOMMODATIONS_KEY, deleteRoom, updateRoom } from '../../api/host.ts'
import { ApiError } from '../../api/types.ts'
import { Badge } from '../../components/Badge.tsx'
import { Button } from '../../components/Button.tsx'
import { ConfirmModal } from '../../components/ConfirmModal.tsx'
import { NoticeModal } from '../../components/NoticeModal.tsx'
import { Photo } from '../../components/Photo.tsx'
import { Switch } from '../../components/Switch.tsx'
import { addDays, formatStay, isISODate, nightsBetween, todayISO } from '../../lib/dates.ts'
import { formatWon, roomSaleBadge } from '../../lib/labels.ts'
import common from './Host.module.css'
import { AccommodationPicker, HostProblem } from './hostCommon.tsx'
import { useOwnedAccommodation } from './useOwnedAccommodation.ts'
import { RoomModal } from './RoomModal.tsx'
import styles from './HostRoomsPage.module.css'

const MAX_RANGE_DAYS = 90

// 객실 관리 화면: 객실 목록, 판매 전환, 등록·수정·삭제, 객실별 예약된 날짜
export function HostRoomsPage() {
  const { id = '' } = useParams()
  const { accommodation, error, isPending, denied } = useOwnedAccommodation(id)
  const [editing, setEditing] = useState<Room | 'new' | null>(null)

  return (
    <main className={common.main} style={{ gap: 20 }}>
      <div className={common.head}>
        <div className={common.headLeft}>
          <h1>객실 관리</h1>
          <AccommodationPicker id={id} page="rooms" />
        </div>
        <Button style={{ padding: '0 22px' }} disabled={!accommodation} onClick={() => setEditing('new')}>
          <span aria-hidden="true" className={common.plus}>
            +
          </span>
          객실 추가
        </Button>
      </div>

      {!isPending && !accommodation && <HostProblem error={error} denied={denied} />}
      {accommodation && (
        <>
          <Rooms key={accommodation.accommodationId} accommodation={accommodation} onEdit={setEditing} />
          <ReservedDates key={`dates-${accommodation.accommodationId}`} accommodation={accommodation} />
        </>
      )}

      {accommodation && editing && (
        <RoomModal
          accommodationId={accommodation.accommodationId}
          accommodationName={accommodation.name}
          room={editing === 'new' ? undefined : editing}
          onClose={() => setEditing(null)}
        />
      )}
    </main>
  )
}

interface RoomsProps {
  accommodation: AccommodationDetail
  onEdit: (room: Room) => void
}

function Rooms({ accommodation, onEdit }: RoomsProps) {
  const queryClient = useQueryClient()
  const [deleting, setDeleting] = useState<Room | null>(null)
  const [deleteError, setDeleteError] = useState<string | null>(null)
  const [rejected, setRejected] = useState<{ room: Room; error: ApiError } | null>(null)
  const [failure, setFailure] = useState<ApiError | null>(null)
  const [pending, setPending] = useState(false)

  const refresh = () => void queryClient.invalidateQueries({ queryKey: ACCOMMODATIONS_KEY })

  async function setSale(room: Room, isAvailable: boolean) {
    setPending(true)
    try {
      await updateRoom(room.roomId, { isAvailable })
      refresh()
    } catch (e) {
      if (e instanceof ApiError) setFailure(e)
    }
    setPending(false)
  }

  function closeDelete() {
    setDeleting(null)
    setDeleteError(null)
  }

  async function remove(room: Room) {
    setPending(true)
    setDeleteError(null)
    try {
      await deleteRoom(room.roomId)
      closeDelete()
      refresh()
    } catch (e) {
      if (e instanceof ApiError && e.code === 'ROOM_HAS_ACTIVE_RESERVATION') {
        closeDelete()
        setRejected({ room, error: e })
      } else setDeleteError(e instanceof ApiError ? `${e.message} (${e.status} ${e.code})` : '객실을 삭제하지 못했어요.')
    }
    setPending(false)
  }

  return (
    <section className={styles.rooms}>
      {accommodation.rooms.length === 0 && (
        <p className={styles.empty}>아직 객실이 없어요. 객실을 추가하면 바로 예약을 받을 수 있어요.</p>
      )}
      {accommodation.rooms.map((room) => {
        const sale = roomSaleBadge(room.isAvailable)
        return (
          <article key={room.roomId} className={styles.room}>
            <Photo
              src={room.imageUrls[0]}
              alt={room.imageUrls.length > 0 ? `객실 사진 ${room.imageUrls.length}장` : '객실 사진 없음'}
              className={styles.thumb}
            />
            <div className={styles.info}>
              <div className={styles.name}>
                <strong>{room.name}</strong>
                <Badge>{room.grade}</Badge>
                <Badge tone={sale.tone}>{sale.label}</Badge>
              </div>
              <span>
                기준 {room.standardCapacity}인 · 최대 {room.maxCapacity}인 · 추가 인원 1인당 {formatWon(room.extraPersonFee)} ·
                roomId {room.roomId}
              </span>
              <span>
                {room.isAvailable
                  ? room.features.map((f) => f.name).join(' · ') || '등록한 편의시설이 없어요'
                  : '숙소 상세에는 보이지만 새 예약은 받지 않아요. 기존 예약은 그대로 유지돼요.'}
              </span>
            </div>
            <strong className={styles.price}>
              {formatWon(room.price)} <span>/ 1박</span>
            </strong>
            <div className={styles.controls}>
              <div className={styles.sale}>
                판매
                <Switch
                  checked={room.isAvailable}
                  disabled={pending}
                  label={`${room.name} 판매 여부`}
                  onChange={(next) => setSale(room, next)}
                />
              </div>
              <div className={styles.buttons}>
                <Button variant="outline" size="sm" style={{ padding: '0 16px' }} onClick={() => onEdit(room)}>
                  수정
                </Button>
                <Button variant="text" size="sm" onClick={() => setDeleting(room)}>
                  삭제
                </Button>
              </div>
            </div>
          </article>
        )
      })}

      {deleting && (
        <ConfirmModal
          open
          onClose={closeDelete}
          onConfirm={() => remove(deleting)}
          title="객실을 삭제할까요?"
          body={`${accommodation.name}의 ${deleting.name} 객실이 삭제되고, 숙소 상세에서 사라져요.`}
          request={`DELETE /api/rooms/${deleting.roomId}`}
          confirmLabel="객실 삭제"
          pending={pending}
          error={deleteError}
        />
      )}
      {rejected && (
        <NoticeModal
          open
          onClose={() => setRejected(null)}
          title="객실을 삭제할 수 없어요"
          body={`${rejected.room.name}에 체크아웃 전인 예약이 있어요. 새 예약을 막으려면 판매 중지로 바꿔 주세요.`}
          status={rejected.error.status}
          code={rejected.error.code}
          action={
            rejected.room.isAvailable && (
              <Button
                variant="black"
                size="lg"
                onClick={() => {
                  void setSale(rejected.room, false)
                  setRejected(null)
                }}
              >
                판매 중지로 바꾸기
              </Button>
            )
          }
        />
      )}
      <NoticeModal
        open={!!failure}
        onClose={() => setFailure(null)}
        title="판매 여부를 바꾸지 못했어요"
        body={failure?.message}
        status={failure?.status}
        code={failure?.code}
      />
    </section>
  )
}

function ReservedDates({ accommodation }: { accommodation: AccommodationDetail }) {
  const [draft, setDraft] = useState(() => ({ from: todayISO(), to: addDays(todayISO(), MAX_RANGE_DAYS) }))
  const [range, setRange] = useState(draft)
  const [rangeError, setRangeError] = useState<string | null>(null)
  const reserved = useReservedDates(String(accommodation.accommodationId), [range])
  const span = nightsBetween(range.from, range.to)

  function search() {
    if (!isISODate(draft.from) || !isISODate(draft.to)) return setRangeError('조회할 날짜를 골라 주세요.')
    const days = nightsBetween(draft.from, draft.to)
    if (days < 1) return setRangeError('조회 끝 날짜는 시작 날짜보다 뒤여야 해요.')
    if (days > MAX_RANGE_DAYS) return setRangeError(`조회 기간은 최대 ${MAX_RANGE_DAYS}일이에요.`)
    setRangeError(null)
    setRange(draft)
  }

  const months: { label: string; left: number }[] = []
  for (let day = 0; day < span; day++) {
    const date = addDays(range.from, day)
    if (day === 0 || date.endsWith('-01')) months.push({ label: `${Number(date.slice(5, 7))}월`, left: (day / span) * 100 })
  }
  const lanes = accommodation.rooms.map((room) => ({
    room,
    blocks: (reserved.byRoom.get(room.roomId) ?? []).map((r) => {
      const start = Math.max(0, nightsBetween(range.from, r.checkInDate))
      const end = Math.min(span, nightsBetween(range.from, r.checkOutDate))
      return { ...r, left: (start / span) * 100, width: (Math.max(0, end - start) / span) * 100 }
    }),
  }))
  const total = lanes.reduce((sum, l) => sum + l.blocks.length, 0)
  const apiError = reserved.error instanceof ApiError ? reserved.error : null

  return (
    <section className={styles.dates}>
      <div className={styles.datesHead}>
        <div>
          <h2>객실별 예약된 날짜</h2>
          <span>결제 대기와 예약 확정만 표시해요. 조회 기간은 최대 {MAX_RANGE_DAYS}일이에요.</span>
        </div>
        <div className={styles.range}>
          <input type="date" aria-label="조회 시작" value={draft.from} onChange={(e) => setDraft({ ...draft, from: e.target.value })} />
          <span>~</span>
          <input type="date" aria-label="조회 끝" value={draft.to} onChange={(e) => setDraft({ ...draft, to: e.target.value })} />
          <Button variant="black" size="sm" onClick={search}>
            조회
          </Button>
        </div>
      </div>

      {rangeError && (
        <p role="alert" className={styles.problem}>
          {rangeError}
        </p>
      )}
      {reserved.failed ? (
        <p role="alert" className={styles.problem}>
          예약된 날짜를 불러오지 못했어요. 예약 현황에서 확인해 주세요.
          {apiError && ` (${apiError.status} ${apiError.code})`}
        </p>
      ) : (
        <>
          <div className={styles.lanes}>
            <div aria-hidden="true" className={styles.months}>
              {months.map((m) => (
                <span key={`${m.label}-${m.left}`} style={{ left: `${m.left}%` }}>
                  {m.label}
                </span>
              ))}
            </div>
            {lanes.map((l) => (
              <div key={l.room.roomId} className={styles.lane}>
                <strong>{l.room.name}</strong>
                <div className={styles.track}>
                  {l.blocks.map((b) => (
                    <span
                      key={b.checkInDate}
                      title={formatStay(b.checkInDate, b.checkOutDate)}
                      style={{ left: `${b.left}%`, width: `${b.width}%` }}
                    />
                  ))}
                </div>
              </div>
            ))}
          </div>
          {!reserved.pending && total === 0 && <p className={styles.none}>이 기간에 예약된 날짜가 없어요.</p>}
          <ul className={styles.chips}>
            {lanes.flatMap((l) =>
              l.blocks.map((b) => (
                <li key={`${l.room.roomId}-${b.checkInDate}`}>
                  {l.room.name} · {formatStay(b.checkInDate, b.checkOutDate)} ({nightsBetween(b.checkInDate, b.checkOutDate)}박)
                </li>
              )),
            )}
          </ul>
        </>
      )}
    </section>
  )
}
