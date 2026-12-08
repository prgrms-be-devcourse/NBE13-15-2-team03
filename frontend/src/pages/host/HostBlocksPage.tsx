import { useState } from 'react'
import { useSearchParams } from 'react-router-dom'
import { useQueryClient } from '@tanstack/react-query'
import { BLOCKS_KEY, unblockGuest, useMyBlocks, type HostBlock } from '../../api/blocks.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { ConfirmModal } from '../../components/ConfirmModal.tsx'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { Pagination } from '../../components/Pagination.tsx'
import { formatDateTime } from '../../lib/dates.ts'
import common from './Host.module.css'
import styles from './HostBlocksPage.module.css'

const PAGE_SIZE = 10

// 호스트 차단 관리 화면: 내가 차단한 게스트 목록과 해제
export function HostBlocksPage() {
  const queryClient = useQueryClient()
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number(params.get('page')) || 0)
  const { data, error, isPending } = useMyBlocks(page, PAGE_SIZE)
  const [releasing, setReleasing] = useState<HostBlock | null>(null)
  const [releaseError, setReleaseError] = useState<string | null>(null)
  const [pending, setPending] = useState(false)

  function move(nextPage: number) {
    setParams(nextPage > 0 ? { page: String(nextPage) } : {})
  }

  function closeRelease() {
    setReleasing(null)
    setReleaseError(null)
  }

  async function release(target: HostBlock) {
    setPending(true)
    setReleaseError(null)
    try {
      await unblockGuest(target.guestId)
      closeRelease()
      void queryClient.invalidateQueries({ queryKey: BLOCKS_KEY })
    } catch (e) {
      if (e instanceof ApiError && e.code === 'BLOCK_NOT_FOUND') {
        closeRelease()
        void queryClient.invalidateQueries({ queryKey: BLOCKS_KEY })
      } else setReleaseError(e instanceof ApiError ? `${e.message} (${e.status} ${e.code})` : '차단을 해제하지 못했어요.')
    } finally {
      setPending(false)
    }
  }

  return (
    <main className={common.main}>
      <div className={common.head}>
        <div className={common.headLeft}>
          <h1>차단 관리</h1>
          {data && <span className={common.sub}>차단한 게스트 {data.totalElements}명</span>}
        </div>
      </div>

      <p className={styles.guide}>
        차단한 게스트는 내 숙소를 새로 예약할 수 없어요. 이미 잡힌 예약은 그대로 유지돼요. 차단은 예약 현황의 예약 상세에서
        할 수 있어요.
      </p>

      {error && <Alert>{error instanceof ApiError ? error.message : '차단 목록을 불러오지 못했어요.'}</Alert>}

      {!error && !isPending && data?.content.length === 0 && (
        <EmptyState icon={EMPTY_ICON.search} title="차단한 게스트가 없어요" body="예약 현황에서 예약자를 차단하면 여기에 보여요." />
      )}

      {!error && data && data.content.length > 0 && (
        <div className={styles.card}>
          <div role="table" aria-label="차단 목록" className={styles.table}>
            <div role="row" className={styles.headRow}>
              <span role="columnheader">회원 번호</span>
              <span role="columnheader">닉네임</span>
              <span role="columnheader">사유</span>
              <span role="columnheader">차단 일시</span>
              <span role="columnheader" aria-label="해제" />
            </div>
            {data.content.map((b) => (
              <div key={b.blockId} role="row" className={styles.row}>
                <span role="cell" className={styles.mono}>
                  {b.guestId}
                </span>
                <span role="cell" className={styles.nickname}>
                  {b.guestNickname}
                </span>
                <span role="cell" className={styles.reason} title={b.reason ?? undefined}>
                  {b.reason || '-'}
                </span>
                <span role="cell">{formatDateTime(b.createdAt)}</span>
                <span role="cell" className={styles.end}>
                  <Button
                    variant="soft"
                    size="sm"
                    style={{ padding: '0 14px', fontSize: 13 }}
                    onClick={() => setReleasing(b)}
                  >
                    해제
                  </Button>
                </span>
              </div>
            ))}
          </div>
        </div>
      )}

      {!error && data && <Pagination page={data.page} totalPages={data.totalPages} onChange={move} />}

      {releasing && (
        <ConfirmModal
          open
          onClose={closeRelease}
          onConfirm={() => release(releasing)}
          title="차단을 해제할까요?"
          body={`${releasing.guestNickname} 님이 내 숙소를 다시 예약할 수 있게 돼요.`}
          request={`DELETE /api/host/blocks/${releasing.guestId}`}
          confirmLabel="차단 해제"
          pending={pending}
          error={releaseError}
        />
      )}
    </main>
  )
}
