import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { ACCOMMODATIONS_KEY, deleteAccommodation, useMyAccommodations, type MyAccommodation } from '../../api/host.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Badge } from '../../components/Badge.tsx'
import { Button } from '../../components/Button.tsx'
import { ConfirmModal } from '../../components/ConfirmModal.tsx'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { NoticeModal } from '../../components/NoticeModal.tsx'
import { Pagination } from '../../components/Pagination.tsx'
import { Photo } from '../../components/Photo.tsx'
import { formatDate } from '../../lib/dates.ts'
import { ACCOMMODATION_TYPE_LABEL, regionLabel } from '../../lib/labels.ts'
import common from './Host.module.css'
import styles from './HostHomePage.module.css'

const PAGE_SIZE = 6

// 호스트 내 숙소 화면: 등록한 숙소 목록과 삭제
export function HostHomePage() {
  const queryClient = useQueryClient()
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number(params.get('page')) || 0)
  const { data, error, isPending } = useMyAccommodations(page, PAGE_SIZE)
  const [deleting, setDeleting] = useState<MyAccommodation | null>(null)
  const [deleteError, setDeleteError] = useState<string | null>(null)
  const [rejected, setRejected] = useState<{ target: MyAccommodation; error: ApiError } | null>(null)
  const [pending, setPending] = useState(false)

  function move(next: number) {
    setParams(next > 0 ? { page: String(next) } : {})
  }

  function closeDelete() {
    setDeleting(null)
    setDeleteError(null)
  }

  async function remove(target: MyAccommodation) {
    setPending(true)
    setDeleteError(null)
    try {
      await deleteAccommodation(target.accommodationId)
      closeDelete()
      if (data && data.content.length === 1 && page > 0) move(page - 1)
      void queryClient.invalidateQueries({ queryKey: ACCOMMODATIONS_KEY })
    } catch (e) {
      if (e instanceof ApiError && e.code === 'ACCOMMODATION_HAS_ACTIVE_RESERVATION') {
        closeDelete()
        setRejected({ target, error: e })
      } else if (e instanceof ApiError && e.code === 'ACCOMMODATION_NOT_FOUND') {
        closeDelete()
        void queryClient.invalidateQueries({ queryKey: ACCOMMODATIONS_KEY })
      } else setDeleteError(e instanceof ApiError ? `${e.message} (${e.status} ${e.code})` : '숙소를 삭제하지 못했어요.')
    }
    setPending(false)
  }

  return (
    <main className={common.main}>
      <div className={common.head}>
        <h1>
          내 숙소 {data && <span>{data.totalElements}</span>}
        </h1>
        <Button to="/host/accommodations/new" style={{ padding: '0 22px' }}>
          <span aria-hidden="true" className={common.plus}>
            +
          </span>
          숙소 등록
        </Button>
      </div>

      {error && <Alert>{error instanceof ApiError ? error.message : '숙소를 불러오지 못했어요.'}</Alert>}

      {!error && !isPending && data?.content.length === 0 && (
        <EmptyState
          icon={EMPTY_ICON.house}
          title="등록한 숙소가 없어요"
          body="숙소를 등록하고 객실을 추가하면 바로 예약을 받을 수 있어요."
          action={
            <Button variant="outline" to="/host/accommodations/new" style={{ padding: '0 22px' }}>
              첫 숙소 등록하기
            </Button>
          }
        />
      )}

      {!error && data && data.content.length > 0 && (
        <ul className={styles.list}>
          {data.content.map((a) => {
            const base = `/host/accommodations/${a.accommodationId}`
            return (
              <li key={a.accommodationId}>
                <Photo src={a.thumbnailUrl} alt="대표 사진" className={styles.thumb} />
                <div className={styles.info}>
                  <div className={styles.name}>
                    <strong>{a.name}</strong>
                    <Badge size="sm">{ACCOMMODATION_TYPE_LABEL[a.type] ?? a.type}</Badge>
                  </div>
                  <span className={styles.meta}>
                    {regionLabel(a.region)} · {a.address} · 등록 {formatDate(a.createdAt)}
                  </span>
                </div>
                <span className={styles.rooms}>
                  <strong>{a.roomCount}</strong>개 객실
                </span>
                <div className={styles.actions}>
                  <Button variant="outline" size="sm" style={{ padding: '0 14px' }} to={`${base}/rooms`}>
                    객실 관리
                  </Button>
                  <Button variant="soft" size="sm" style={{ padding: '0 14px' }} to={`${base}/reservations`}>
                    예약 현황
                  </Button>
                  <Button variant="soft" size="sm" style={{ padding: '0 14px' }} to={`${base}/edit`}>
                    수정
                  </Button>
                  <Button variant="text" size="sm" onClick={() => setDeleting(a)}>
                    삭제
                  </Button>
                </div>
              </li>
            )
          })}
        </ul>
      )}

      {!error && data && <Pagination page={data.page} totalPages={data.totalPages} onChange={move} />}

      {deleting && (
        <ConfirmModal
          open
          onClose={closeDelete}
          onConfirm={() => remove(deleting)}
          title="숙소를 삭제할까요?"
          body={`${deleting.name} 숙소와 소속 객실 ${deleting.roomCount}개가 함께 삭제되고, 숙소 목록과 검색에서 사라져요.`}
          request={`DELETE /api/accommodations/${deleting.accommodationId}`}
          confirmLabel="숙소 삭제"
          pending={pending}
          error={deleteError}
        />
      )}
      {rejected && (
        <NoticeModal
          open
          onClose={() => setRejected(null)}
          title="지금은 삭제할 수 없어요"
          body={`${rejected.target.name}에 체크아웃 전인 예약이 남아 있어요. 예약이 모두 끝난 뒤에 삭제할 수 있어요.`}
          status={rejected.error.status}
          code={rejected.error.code}
          action={
            <Button variant="black" size="lg" to={`/host/accommodations/${rejected.target.accommodationId}/reservations`}>
              예약 현황 보기
            </Button>
          }
        />
      )}
    </main>
  )
}
