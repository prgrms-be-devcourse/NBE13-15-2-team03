import { useQueryClient } from '@tanstack/react-query'
import { useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { REVIEWS_KEY, deleteReview, useMyReviews, type MyReview } from '../../api/reviews.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { ConfirmModal } from '../../components/ConfirmModal.tsx'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { Pagination } from '../../components/Pagination.tsx'
import { Photo } from '../../components/Photo.tsx'
import { Star } from '../../components/Star.tsx'
import { formatDate } from '../../lib/dates.ts'
import { ReviewModal } from './ReviewModal.tsx'
import styles from './MyReviewsPage.module.css'

const PAGE_SIZE = 5

// 내 리뷰 화면: 내가 쓴 리뷰 목록, 수정, 삭제
export function MyReviewsPage() {
  const queryClient = useQueryClient()
  const [params, setParams] = useSearchParams()
  const page = Math.max(0, Number(params.get('page')) || 0)
  const { data, error, isPending } = useMyReviews(page, PAGE_SIZE)
  const [editing, setEditing] = useState<MyReview | null>(null)
  const [deleting, setDeleting] = useState<MyReview | null>(null)
  const [deleteError, setDeleteError] = useState<string | null>(null)
  const [pending, setPending] = useState(false)

  function move(next: number) {
    setParams(next > 0 ? { page: String(next) } : {})
  }

  function closeDelete() {
    setDeleting(null)
    setDeleteError(null)
  }

  async function remove(review: MyReview) {
    setPending(true)
    setDeleteError(null)
    try {
      await deleteReview(review.reviewId)
      closeDelete()
      if (data && data.content.length === 1 && page > 0) move(page - 1)
    } catch (e) {
      if (e instanceof ApiError && e.code === 'REVIEW_NOT_FOUND') closeDelete()
      else setDeleteError(e instanceof ApiError ? `${e.message} (${e.status} ${e.code})` : '리뷰를 삭제하지 못했어요.')
    }
    void queryClient.invalidateQueries({ queryKey: REVIEWS_KEY })
    void queryClient.invalidateQueries({ queryKey: ['accommodations'] })
    setPending(false)
  }

  return (
    <main className={styles.main}>
      <div className={styles.head}>
        <h1>
          내 리뷰 {data && <span>{data.totalElements}</span>}
        </h1>
        <span className={styles.caution}>리뷰를 삭제하면 그 예약에는 다시 쓸 수 없어요</span>
      </div>

      {error && <Alert>{error instanceof ApiError ? error.message : '리뷰를 불러오지 못했어요.'}</Alert>}

      {!error && !isPending && data?.content.length === 0 && (
        <EmptyState
          icon={EMPTY_ICON.star}
          title="작성한 리뷰가 없어요"
          body="체크아웃한 날부터 그 예약의 리뷰를 쓸 수 있어요."
          action={
            <Button variant="outline" to="/reservations" style={{ padding: '0 22px' }}>
              내 예약 보기
            </Button>
          }
        />
      )}

      {!error &&
        data?.content.map((r) => (
          <article key={r.reviewId} className={styles.review}>
            <div className={styles.text}>
              <div className={styles.meta}>
                <span role="img" aria-label={`평점 ${r.rating}점`} className={styles.rating}>
                  <Star size={14} />
                  {r.rating}
                </span>
                <Link to={`/accommodations/${r.accommodation.accommodationId}`} className={styles.place}>
                  {r.accommodation.name}
                </Link>
                <span className={styles.date}>
                  {formatDate(r.createdAt)} · 예약번호 {r.reservationId}
                </span>
              </div>
              {r.title && <strong className={styles.title}>{r.title}</strong>}
              {r.body && <p className={styles.body}>{r.body}</p>}
            </div>
            {r.imageUrls.length > 0 && (
              <div className={styles.photos}>
                {r.imageUrls.map((url) => (
                  <Photo key={url} src={url} alt="사진" className={styles.photo} />
                ))}
              </div>
            )}
            <div className={styles.actions}>
              <Button variant="soft" size="sm" onClick={() => setEditing(r)}>
                수정
              </Button>
              <Button variant="text" size="sm" style={{ padding: '0 18px' }} onClick={() => setDeleting(r)}>
                삭제
              </Button>
            </div>
          </article>
        ))}

      {!error && data && (
        <div className={styles.pages}>
          <Pagination page={data.page} totalPages={data.totalPages} onChange={move} />
        </div>
      )}

      {editing && (
        <ReviewModal
          key={editing.reviewId}
          reservationId={editing.reservationId}
          accommodationName={editing.accommodation.name}
          review={editing}
          onClose={() => setEditing(null)}
        />
      )}
      {deleting && (
        <ConfirmModal
          open
          onClose={closeDelete}
          onConfirm={() => remove(deleting)}
          title="리뷰를 삭제할까요?"
          body={`${deleting.accommodation.name}에 쓴 리뷰가 삭제돼요. 삭제한 리뷰는 되돌릴 수 없고, 이 예약에는 다시 쓸 수 없어요.`}
          request={`DELETE /api/reviews/${deleting.reviewId}`}
          confirmLabel="리뷰 삭제"
          pending={pending}
          error={deleteError}
        />
      )}
    </main>
  )
}
