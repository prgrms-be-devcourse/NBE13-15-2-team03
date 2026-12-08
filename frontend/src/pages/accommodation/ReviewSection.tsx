import { useState } from 'react'
import { useAccommodationReviews } from '../../api/accommodations.ts'
import { Pagination } from '../../components/Pagination.tsx'
import { Photo } from '../../components/Photo.tsx'
import { Select } from '../../components/Select.tsx'
import { Star } from '../../components/Star.tsx'
import { formatDate } from '../../lib/dates.ts'
import { REVIEW_SORT_LABEL, toOptions, type ReviewSort } from '../../lib/labels.ts'
import styles from './ReviewSection.module.css'

const PAGE_SIZE = 5

// 숙소 상세의 리뷰 영역: 평균 평점, 정렬, 리뷰 목록
export function ReviewSection({ accommodationId }: { accommodationId: string }) {
  const [sort, setSort] = useState<ReviewSort>('LATEST')
  const [page, setPage] = useState(0)
  const { data, error } = useAccommodationReviews(accommodationId, sort, page, PAGE_SIZE)

  return (
    <section id="reviews" className={styles.section}>
      <div className={styles.head}>
        <div className={styles.summary}>
          <h2>리뷰</h2>
          {data && data.reviewCount > 0 && <span className={styles.average}>{data.averageRating.toFixed(1)}</span>}
          <span className={styles.count}>{data ? `${data.reviewCount}개의 리뷰` : ''}</span>
        </div>
        <Select
          aria-label="리뷰 정렬"
          shape="pill"
          options={toOptions(REVIEW_SORT_LABEL)}
          value={sort}
          onChange={(e) => {
            setSort(e.target.value as ReviewSort)
            setPage(0)
          }}
        />
      </div>

      {error && <p className={styles.empty}>리뷰를 불러오지 못했어요.</p>}
      {data && data.reviewCount === 0 && <p className={styles.empty}>아직 리뷰가 없어요.</p>}

      {data?.reviews.content.map((r) => (
        <article key={r.reviewId} className={styles.review}>
          <div className={styles.reviewHead}>
            <div className={styles.author}>
              <span aria-hidden="true" className={styles.avatar}>
                {r.author.nickname.charAt(0)}
              </span>
              <div className={styles.authorText}>
                <strong>{r.author.nickname}</strong>
                <span>
                  {r.roomName} · {formatDate(r.createdAt)}
                </span>
              </div>
            </div>
            <span role="img" aria-label={`평점 ${r.rating}점`} className={styles.rating}>
              <Star />
              {r.rating}
            </span>
          </div>
          {r.title && <strong>{r.title}</strong>}
          {r.body && <p className={styles.body}>{r.body}</p>}
          {r.imageUrls.length > 0 && (
            <div className={styles.photos}>
              {r.imageUrls.map((url) => (
                <Photo key={url} src={url} alt="리뷰 사진" className={styles.photo} />
              ))}
            </div>
          )}
        </article>
      ))}

      {data && <Pagination page={data.reviews.page} totalPages={data.reviews.totalPages} onChange={setPage} />}
    </section>
  )
}
