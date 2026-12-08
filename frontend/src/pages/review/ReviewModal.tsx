import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { RESERVATIONS_KEY, useReservation } from '../../api/reservations.ts'
import {
  REVIEWS_KEY,
  REVIEW_IMAGE_LIMIT,
  createReview,
  updateReview,
  type MyReview,
  type ReviewFields,
} from '../../api/reviews.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { Modal } from '../../components/Modal.tsx'
import { NoticeModal } from '../../components/NoticeModal.tsx'
import { Photo } from '../../components/Photo.tsx'
import { Star } from '../../components/Star.tsx'
import { formatStay } from '../../lib/dates.ts'
import { IMAGE_ACCEPT, useImageUploads } from '../../lib/useImageUploads.ts'
import styles from './ReviewModal.module.css'

interface ReviewModalProps {
  reservationId: number
  accommodationName: string
  review?: MyReview
  onClose: () => void
}

const TITLE_MAX = 100
const BODY_MAX = 2000
const RATINGS = [1, 2, 3, 4, 5]

const REJECTED: Record<string, { title: string; body: string }> = {
  REVIEW_NOT_ALLOWED: {
    title: '아직 리뷰를 쓸 수 없어요',
    body: '리뷰는 예약이 확정되고 체크아웃 당일이 된 뒤부터 쓸 수 있어요.',
  },
  REVIEW_ALREADY_EXISTS: {
    title: '이미 리뷰를 쓴 예약이에요',
    body: '예약 한 건에 리뷰는 하나예요. 삭제한 리뷰가 있는 예약에도 다시 쓸 수 없어요.',
  },
  RESERVATION_ACCESS_DENIED: { title: '리뷰를 쓸 수 없는 예약이에요', body: '내가 한 예약에만 리뷰를 쓸 수 있어요.' },
  RESERVATION_NOT_FOUND: { title: '예약을 찾을 수 없어요', body: '없는 예약이라 리뷰를 쓸 수 없어요.' },
  NOT_REVIEW_AUTHOR: { title: '수정할 수 없는 리뷰예요', body: '내가 쓴 리뷰만 수정할 수 있어요.' },
  REVIEW_NOT_FOUND: { title: '리뷰를 찾을 수 없어요', body: '이미 삭제된 리뷰예요.' },
}

// 리뷰 작성·수정 모달. review 를 주면 값이 채워진 수정 모달이 된다
export function ReviewModal({ reservationId, accommodationName, review, onClose }: ReviewModalProps) {
  const queryClient = useQueryClient()
  const { data: reservation } = useReservation(reservationId)
  const fileRef = useRef<HTMLInputElement>(null)
  const [rating, setRating] = useState(review?.rating ?? 0)
  const [title, setTitle] = useState(review?.title ?? '')
  const [body, setBody] = useState(review?.body ?? '')
  const photos = useImageUploads(review?.imageUrls ?? [], REVIEW_IMAGE_LIMIT)
  const { images, uploading, error: photoError } = photos
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [banner, setBanner] = useState<string | null>(null)
  const [rejected, setRejected] = useState<ApiError | null>(null)
  const [pending, setPending] = useState(false)

  const editing = !!review
  const stay = reservation
    ? `${reservation.accommodation.name} · ${reservation.room.name} · ${formatStay(reservation.checkInDate, reservation.checkOutDate)}`
    : accommodationName

  async function submit() {
    const next: Record<string, string> = {}
    if (rating === 0) next.rating = '평점을 골라 주세요.'
    if (review?.title && !title.trim()) next.title = '이미 쓴 제목은 비울 수 없어요. 다른 내용으로 바꿔 주세요.'
    if (review?.body && !body.trim()) next.body = '이미 쓴 내용은 비울 수 없어요. 다른 내용으로 바꿔 주세요.'
    setErrors(next)
    if (Object.keys(next).length > 0) return

    const fields: ReviewFields = { rating, imageUrls: images }
    if (title.trim()) fields.title = title.trim()
    if (body.trim()) fields.body = body.trim()

    setPending(true)
    setBanner(null)
    try {
      if (review) await updateReview(review.reviewId, fields)
      else await createReview(reservationId, fields)
      void queryClient.invalidateQueries({ queryKey: REVIEWS_KEY })
      void queryClient.invalidateQueries({ queryKey: RESERVATIONS_KEY })
      void queryClient.invalidateQueries({ queryKey: ['accommodations'] })
      onClose()
    } catch (e) {
      if (e instanceof ApiError && e.code in REJECTED) {
        setRejected(e)
        void queryClient.invalidateQueries({ queryKey: REVIEWS_KEY })
        void queryClient.invalidateQueries({ queryKey: RESERVATIONS_KEY })
      } else if (e instanceof ApiError && e.code === 'INVALID_INPUT' && e.errors.length > 0) setErrors(e.fieldMap())
      else setBanner(e instanceof ApiError ? e.message : '리뷰를 저장하지 못했어요.')
      setPending(false)
    }
  }

  if (rejected) {
    return (
      <NoticeModal
        open
        onClose={onClose}
        title={REJECTED[rejected.code].title}
        body={REJECTED[rejected.code].body}
        status={rejected.status}
        code={rejected.code}
        action={
          rejected.code === 'REVIEW_ALREADY_EXISTS' && (
            <Button variant="black" size="lg" to="/reviews" onClick={onClose}>
              내 리뷰 보기
            </Button>
          )
        }
      />
    )
  }

  return (
    <Modal open onClose={onClose} title={editing ? '리뷰 수정' : '리뷰 쓰기'} width={560} gap={20} titleSize={28}>
      <span className={styles.stay}>
        {stay} · 예약번호 {reservationId}
      </span>
      {banner && <Alert>{banner}</Alert>}

      <div className={styles.group}>
        <fieldset className={styles.rating}>
          <legend>평점</legend>
          <div className={styles.stars}>
            {RATINGS.map((n) => (
              <button
                key={n}
                type="button"
                aria-label={`${n}점`}
                aria-pressed={n <= rating}
                className={styles.star}
                onClick={() => {
                  setRating(n)
                  setErrors((prev) => ({ ...prev, rating: '' }))
                }}
              >
                <Star size={32} />
              </button>
            ))}
            <strong className={styles.score}>{rating > 0 ? `${rating}점` : '-'}</strong>
          </div>
        </fieldset>
        {errors.rating && (
          <span role="alert" className={styles.error}>
            {errors.rating}
          </span>
        )}
      </div>

      <div className={styles.group}>
        <label htmlFor="rv-title" className={styles.label}>
          제목 <span>선택 · {TITLE_MAX}자까지</span>
        </label>
        <input
          id="rv-title"
          type="text"
          maxLength={TITLE_MAX}
          value={title}
          aria-invalid={errors.title ? true : undefined}
          className={styles.control}
          onChange={(e) => setTitle(e.target.value)}
        />
        {errors.title && (
          <span role="alert" className={styles.error}>
            {errors.title}
          </span>
        )}
      </div>

      <div className={styles.group}>
        <div className={styles.labelRow}>
          <label htmlFor="rv-body" className={styles.label}>
            내용 <span>선택</span>
          </label>
          <span className={styles.count}>
            {body.length} / {BODY_MAX}
          </span>
        </div>
        <textarea
          id="rv-body"
          rows={4}
          maxLength={BODY_MAX}
          value={body}
          aria-invalid={errors.body ? true : undefined}
          className={styles.textarea}
          onChange={(e) => setBody(e.target.value)}
        />
        {errors.body && (
          <span role="alert" className={styles.error}>
            {errors.body}
          </span>
        )}
      </div>

      <div className={styles.photoGroup}>
        <strong className={styles.label}>
          사진{' '}
          <span>
            {images.length} / {REVIEW_IMAGE_LIMIT} · jpg, png, webp · 장당 5MB까지
          </span>
        </strong>
        <div className={styles.photos}>
          {images.map((url, i) => (
            <div key={url} className={styles.photoItem}>
              <Photo src={url} alt={`사진 ${i + 1}`} className={styles.photo} />
              <button
                type="button"
                aria-label={`사진 ${i + 1} 삭제`}
                className={styles.remove}
                onClick={() => photos.remove(url)}
              >
                <span>×</span>
              </button>
            </div>
          ))}
          {!photos.full && (
            <button type="button" className={styles.add} disabled={uploading} onClick={() => fileRef.current?.click()}>
              <span aria-hidden="true">+</span>
              {uploading ? '올리는 중' : '사진 추가'}
            </button>
          )}
          <input
            ref={fileRef}
            type="file"
            accept={IMAGE_ACCEPT}
            multiple
            hidden
            onChange={photos.onFiles}
          />
        </div>
        {(photoError ?? errors.imageUrls) && (
          <p role="alert" className={styles.error}>
            {photoError ?? errors.imageUrls}
          </p>
        )}
      </div>

      <div className={styles.actions}>
        <Button variant="outline" size="lg" block onClick={onClose}>
          취소
        </Button>
        <Button size="lg" block disabled={pending || uploading} onClick={submit}>
          {editing ? '리뷰 수정' : '리뷰 등록'}
        </Button>
      </div>
      <p className={styles.note}>예약 한 건에 리뷰는 하나예요. 삭제하면 다시 쓸 수 없어요.</p>
    </Modal>
  )
}
