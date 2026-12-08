import styles from './Pagination.module.css'

interface PaginationProps {
  page: number
  totalPages: number
  onChange: (page: number) => void
}

const WINDOW = 5

// 0부터 세는 page 를 받아 1부터 보여 주는 페이지 이동
export function Pagination({ page, totalPages, onChange }: PaginationProps) {
  if (totalPages <= 1) return null

  const start = Math.max(0, Math.min(page - Math.floor(WINDOW / 2), totalPages - WINDOW))
  const pages = Array.from({ length: Math.min(WINDOW, totalPages) }, (_, i) => start + i)

  return (
    <nav aria-label="페이지" className={styles.nav}>
      <button type="button" className={styles.step} disabled={page <= 0} onClick={() => onChange(page - 1)}>
        이전
      </button>
      {pages.map((p) => (
        <button
          key={p}
          type="button"
          className={styles.page}
          aria-current={p === page ? 'page' : undefined}
          onClick={() => onChange(p)}
        >
          {p + 1}
        </button>
      ))}
      <button
        type="button"
        className={styles.step}
        disabled={page >= totalPages - 1}
        onClick={() => onChange(page + 1)}
      >
        다음
      </button>
    </nav>
  )
}
