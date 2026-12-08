import { useState, type FormEvent } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import {
  useAccommodations,
  useFeatures,
  type AccommodationQuery,
  type AccommodationSummary,
} from '../../api/accommodations.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { EmptyState } from '../../components/EmptyState.tsx'
import { EMPTY_ICON } from '../../components/emptyIcons.ts'
import { Pagination } from '../../components/Pagination.tsx'
import { Photo } from '../../components/Photo.tsx'
import { Segmented } from '../../components/Segmented.tsx'
import { Star } from '../../components/Star.tsx'
import { formatMonthDay, todayISO } from '../../lib/dates.ts'
import {
  ACCOMMODATION_SORT_LABEL,
  ACCOMMODATION_TYPE_LABEL,
  REGION_LABEL,
  formatNumber,
  regionLabel,
  toOptions,
  type AccommodationSort,
} from '../../lib/labels.ts'
import styles from './MainPage.module.css'

const PAGE_SIZE = 9

interface Draft {
  region: string
  checkIn: string
  checkOut: string
  guestCount: string
  type: string
  minPrice: string
  maxPrice: string
  featureIds: number[]
}

interface Filters extends Draft {
  sort: AccommodationSort
  page: number
}

function readFilters(params: URLSearchParams): Filters {
  const sort = params.get('sort') as AccommodationSort | null
  return {
    region: params.get('region') ?? '',
    checkIn: params.get('checkIn') ?? '',
    checkOut: params.get('checkOut') ?? '',
    guestCount: params.get('guestCount') ?? '',
    type: params.get('type') ?? '',
    minPrice: params.get('minPrice') ?? '',
    maxPrice: params.get('maxPrice') ?? '',
    featureIds: (params.get('featureIds') ?? '').split(',').map(Number).filter((n) => n > 0),
    sort: sort && sort in ACCOMMODATION_SORT_LABEL ? sort : 'LATEST',
    page: Math.max(0, Number(params.get('page')) || 0),
  }
}

function toParams(f: Filters): URLSearchParams {
  const params = new URLSearchParams()
  for (const key of ['region', 'checkIn', 'checkOut', 'guestCount', 'type', 'minPrice', 'maxPrice'] as const) {
    if (f[key]) params.set(key, f[key])
  }
  if (f.featureIds.length > 0) params.set('featureIds', f.featureIds.join(','))
  if (f.sort !== 'LATEST') params.set('sort', f.sort)
  if (f.page > 0) params.set('page', String(f.page))
  return params
}

function toQuery(f: Filters): AccommodationQuery {
  const num = (v: string) => (v === '' ? undefined : Number(v))
  return {
    region: f.region || undefined,
    type: f.type || undefined,
    featureIds: f.featureIds.length > 0 ? f.featureIds : undefined,
    minPrice: num(f.minPrice),
    maxPrice: num(f.maxPrice),
    guestCount: num(f.guestCount),
    checkIn: f.checkIn || undefined,
    checkOut: f.checkOut || undefined,
    sort: f.sort,
    page: f.page,
    size: PAGE_SIZE,
  }
}

function summaryOf(f: Filters): string {
  const parts: string[] = []
  if (f.region) parts.push(regionLabel(f.region))
  if (f.checkIn && f.checkOut) parts.push(`${formatMonthDay(f.checkIn)}~${formatMonthDay(f.checkOut)}`)
  if (f.guestCount) parts.push(`${f.guestCount}명`)
  return parts.join(' · ')
}

const ERROR_MESSAGE: Record<string, string> = {
  INVALID_DATE_RANGE: '체크인과 체크아웃을 함께 고르고, 체크아웃을 체크인보다 뒤로 맞춰 주세요.',
  INVALID_PRICE_RANGE: '최저 가격이 최고 가격보다 클 수 없어요.',
  INVALID_FEATURE: '고를 수 없는 편의시설이 들어 있어요.',
}

// 숙소 목록 화면. 검색 조건·필터·정렬·페이지를 URL 쿼리에 둔다
export function MainPage() {
  const [params, setParams] = useSearchParams()
  const key = params.toString()
  const filters = readFilters(params)
  const [draft, setDraft] = useState<Draft>(filters)
  const [syncedKey, setSyncedKey] = useState(key)
  if (key !== syncedKey) {
    setSyncedKey(key)
    setDraft(filters)
  }

  const { data: features } = useFeatures('ACCOMMODATION')
  const { data, error, isPending } = useAccommodations(toQuery(filters))

  const code = error instanceof ApiError ? error.code : null
  const errorMessage = error
    ? ((code && ERROR_MESSAGE[code]) ??
      (error instanceof ApiError ? (error.errors[0]?.reason ?? error.message) : '숙소를 불러오지 못했어요.'))
    : null

  function apply(e?: FormEvent) {
    e?.preventDefault()
    setParams(toParams({ ...draft, sort: filters.sort, page: 0 }))
  }

  function reset() {
    setParams(new URLSearchParams())
  }

  function toggleFeature(id: number) {
    const has = draft.featureIds.includes(id)
    setDraft({ ...draft, featureIds: has ? draft.featureIds.filter((f) => f !== id) : [...draft.featureIds, id] })
  }

  function detailLink(a: AccommodationSummary): string {
    const carry = new URLSearchParams()
    if (filters.checkIn && filters.checkOut) {
      carry.set('checkIn', filters.checkIn)
      carry.set('checkOut', filters.checkOut)
    }
    if (filters.guestCount) carry.set('guestCount', filters.guestCount)
    const qs = carry.toString()
    return `/accommodations/${a.accommodationId}${qs ? `?${qs}` : ''}`
  }

  const summary = summaryOf(filters)

  return (
    <>
      <section className={styles.search}>
        <h1 className={styles.title}>숙소 검색</h1>
        <form className={styles.searchForm} onSubmit={apply}>
          <div className={styles.searchField} style={{ width: 220 }}>
            <label htmlFor="q-region">지역</label>
            <select
              id="q-region"
              value={draft.region}
              onChange={(e) => setDraft({ ...draft, region: e.target.value })}
            >
              <option value="">전체 지역</option>
              {toOptions(REGION_LABEL).map((o) => (
                <option key={o.value} value={o.value}>
                  {o.label}
                </option>
              ))}
            </select>
          </div>
          <div className={styles.searchField} style={{ width: 180 }}>
            <label htmlFor="q-in">체크인</label>
            <input
              id="q-in"
              type="date"
              min={todayISO()}
              value={draft.checkIn}
              onChange={(e) => setDraft({ ...draft, checkIn: e.target.value })}
            />
          </div>
          <div className={styles.searchField} style={{ width: 180 }}>
            <label htmlFor="q-out">체크아웃</label>
            <input
              id="q-out"
              type="date"
              min={draft.checkIn || todayISO()}
              value={draft.checkOut}
              onChange={(e) => setDraft({ ...draft, checkOut: e.target.value })}
            />
          </div>
          <div className={styles.searchField} style={{ width: 120 }}>
            <label htmlFor="q-guest">인원</label>
            <input
              id="q-guest"
              type="number"
              min={1}
              value={draft.guestCount}
              onChange={(e) => setDraft({ ...draft, guestCount: e.target.value })}
            />
          </div>
          <Button type="submit" style={{ padding: '0 28px' }}>
            숙소 검색
          </Button>
        </form>
        {code === 'INVALID_DATE_RANGE' && (
          <span role="alert" className={styles.fieldError}>
            {errorMessage}
          </span>
        )}
      </section>

      <main className={styles.main}>
        <aside aria-label="필터" className={styles.filter}>
          <div className={styles.filterHead}>
            <h2>필터</h2>
            <button type="button" className={styles.reset} onClick={reset}>
              초기화
            </button>
          </div>

          <fieldset className={styles.group}>
            <legend>숙소 유형</legend>
            <div className={styles.chips}>
              {toOptions(ACCOMMODATION_TYPE_LABEL).map((t) => (
                <button
                  key={t.value}
                  type="button"
                  aria-pressed={draft.type === t.value}
                  className={styles.chip}
                  onClick={() => setDraft({ ...draft, type: draft.type === t.value ? '' : t.value })}
                >
                  {t.label}
                </button>
              ))}
            </div>
          </fieldset>

          <fieldset className={styles.group}>
            <legend>1박 가격 (원)</legend>
            <div className={styles.price}>
              <input
                type="number"
                aria-label="최저 가격"
                min={0}
                value={draft.minPrice}
                onChange={(e) => setDraft({ ...draft, minPrice: e.target.value })}
              />
              <span>~</span>
              <input
                type="number"
                aria-label="최고 가격"
                min={0}
                value={draft.maxPrice}
                onChange={(e) => setDraft({ ...draft, maxPrice: e.target.value })}
              />
            </div>
            {code === 'INVALID_PRICE_RANGE' && (
              <span role="alert" className={styles.fieldError}>
                {errorMessage}
              </span>
            )}
          </fieldset>

          <fieldset className={styles.group}>
            <legend className={styles.tight}>숙소 편의시설</legend>
            <p className={styles.groupHint}>고른 시설을 모두 갖춘 숙소만 보여요</p>
            <div className={styles.features}>
              {features?.map((f) => (
                <label key={f.featureId}>
                  <input
                    type="checkbox"
                    checked={draft.featureIds.includes(f.featureId)}
                    onChange={() => toggleFeature(f.featureId)}
                  />
                  {f.name}
                </label>
              ))}
            </div>
            {code === 'INVALID_FEATURE' && (
              <span role="alert" className={styles.fieldError}>
                {errorMessage}
              </span>
            )}
          </fieldset>

          <Button variant="black" onClick={() => apply()}>
            필터 적용
          </Button>
        </aside>

        <section className={styles.results}>
          <div className={styles.resultHead}>
            <div className={styles.resultTitle}>
              <h2>숙소 {formatNumber(data?.totalElements ?? 0)}곳</h2>
              {summary && <span className={styles.summary}>{summary}</span>}
            </div>
            <Segmented
              label="정렬"
              options={toOptions(ACCOMMODATION_SORT_LABEL)}
              value={filters.sort}
              onChange={(sort) => setParams(toParams({ ...filters, sort, page: 0 }))}
            />
          </div>

          {errorMessage ? (
            <Alert>{code && ERROR_MESSAGE[code] ? '검색 조건을 다시 확인해 주세요.' : errorMessage}</Alert>
          ) : isPending ? null : data && data.content.length > 0 ? (
            <>
              <div className={styles.grid}>
                {data.content.map((a) => (
                  <Link key={a.accommodationId} to={detailLink(a)} className={styles.card}>
                    <Photo src={a.thumbnailUrl} alt="대표 이미지" className={styles.thumb}>
                      <span className={styles.type}>{ACCOMMODATION_TYPE_LABEL[a.type] ?? a.type}</span>
                    </Photo>
                    <div className={styles.cardBody}>
                      <strong className={styles.name}>{a.name}</strong>
                      <span className={styles.addr}>
                        {regionLabel(a.region)} · {a.address}
                      </span>
                      <div className={styles.cardFoot}>
                        {a.reviewCount > 0 ? (
                          <span className={styles.rating}>
                            <Star size={14} />
                            {a.averageRating.toFixed(1)} <span className={styles.count}>({a.reviewCount})</span>
                          </span>
                        ) : (
                          <span className={styles.addr}>리뷰 없음</span>
                        )}
                        {a.minPrice !== null ? (
                          <span className={styles.addr}>
                            <strong className={styles.amount}>{formatNumber(a.minPrice)}</strong>원~ / 1박
                          </span>
                        ) : (
                          <span className={styles.addr}>객실 준비 중</span>
                        )}
                      </div>
                    </div>
                  </Link>
                ))}
              </div>
              <div className={styles.pages}>
                <Pagination
                  page={data.page}
                  totalPages={data.totalPages}
                  onChange={(page) => setParams(toParams({ ...filters, page }))}
                />
              </div>
            </>
          ) : (
            <EmptyState
              icon={EMPTY_ICON.search}
              title="조건에 맞는 숙소가 없어요"
              body="날짜나 인원, 편의시설 조건을 줄이면 더 많은 숙소를 볼 수 있어요."
              action={
                <Button variant="outline" style={{ padding: '0 22px' }} onClick={reset}>
                  필터 초기화
                </Button>
              }
            />
          )}
        </section>
      </main>
    </>
  )
}
