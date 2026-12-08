import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { useFeatures, type AccommodationDetail } from '../../api/accommodations.ts'
import {
  ACCOMMODATIONS_KEY,
  IMAGE_LIMIT,
  createAccommodation,
  updateAccommodation,
  type AccommodationFields,
} from '../../api/host.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { Photo } from '../../components/Photo.tsx'
import {
  ACCOMMODATION_TYPE_LABEL,
  FEATURE_CATEGORY_LABEL,
  REGION_LABEL,
  toOptions,
  type AccommodationType,
  type FeatureCategory,
} from '../../lib/labels.ts'
import { IMAGE_ACCEPT, useImageUploads } from '../../lib/useImageUploads.ts'
import field from '../../components/Field.module.css'
import common from './Host.module.css'
import { HostProblem } from './hostCommon.tsx'
import { useOwnedAccommodation } from './useOwnedAccommodation.ts'
import styles from './HostEditPage.module.css'

const NAME_MAX = 50
const TEXT_MAX = 255
const CATEGORIES: FeatureCategory[] = ['FACILITY', 'SERVICE', 'AMENITY']

// 숙소 등록·수정 화면. 주소에 숙소 ID 가 있으면 기존 값을 채운 수정 폼이 된다
export function HostEditPage() {
  const { id } = useParams()
  if (!id) return <EditForm />
  return <Loaded id={id} />
}

function Loaded({ id }: { id: string }) {
  const { accommodation, error, isPending, denied } = useOwnedAccommodation(id)
  if (isPending) return <main className={common.main} />
  if (!accommodation) {
    return (
      <main className={common.main}>
        <HostProblem error={error} denied={denied} />
      </main>
    )
  }
  return <EditForm key={accommodation.accommodationId} initial={accommodation} />
}

function EditForm({ initial }: { initial?: AccommodationDetail }) {
  const navigate = useNavigate()
  const queryClient = useQueryClient()
  const { data: features } = useFeatures('ACCOMMODATION')
  const fileRef = useRef<HTMLInputElement>(null)
  const dragFrom = useRef<number | null>(null)
  const [name, setName] = useState(initial?.name ?? '')
  const [description, setDescription] = useState(initial?.description ?? '')
  const [type, setType] = useState<AccommodationType | ''>(initial?.type ?? '')
  const [region, setRegion] = useState(initial?.region ?? '')
  const [address, setAddress] = useState(initial?.address ?? '')
  const [addressDetail, setAddressDetail] = useState(initial?.addressDetail ?? '')
  const [featureIds, setFeatureIds] = useState<number[]>(initial?.features.map((f) => f.featureId) ?? [])
  const photos = useImageUploads(initial?.imageUrls ?? [], IMAGE_LIMIT)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [banner, setBanner] = useState<string | null>(null)
  const [denied, setDenied] = useState<ApiError | null>(null)
  const [pending, setPending] = useState(false)

  // 값을 고치면 그 입력창의 에러 문구를 지운다
  function clearError(key: string) {
    setErrors((prev) => (prev[key] ? { ...prev, [key]: '' } : prev))
  }

  function toggleFeature(featureId: number) {
    clearError('featureIds')
    setFeatureIds((prev) => (prev.includes(featureId) ? prev.filter((f) => f !== featureId) : [...prev, featureId]))
  }

  async function save() {
    const next: Record<string, string> = {}
    if (!name.trim()) next.name = `숙소명은 1~${NAME_MAX}자로 입력해 주세요.`
    if (!type) next.type = '숙소 유형을 골라 주세요.'
    if (!region) next.region = '지역을 골라 주세요.'
    if (!address.trim()) next.address = `주소는 1~${TEXT_MAX}자로 입력해 주세요.`
    if (!addressDetail.trim()) next.addressDetail = `상세 주소는 1~${TEXT_MAX}자로 입력해 주세요.`
    setErrors(next)
    if (!type || Object.keys(next).length > 0) {
      setBanner('입력한 내용을 다시 확인해 주세요.')
      return
    }

    const fields: AccommodationFields = {
      name: name.trim(),
      type,
      region,
      address: address.trim(),
      addressDetail: addressDetail.trim(),
      imageUrls: photos.images,
      featureIds,
    }
    if (description.trim() || initial?.description) fields.description = description.trim()

    setPending(true)
    setBanner(null)
    try {
      if (initial) {
        await updateAccommodation(initial.accommodationId, fields)
        void queryClient.invalidateQueries({ queryKey: ACCOMMODATIONS_KEY })
        navigate('/host')
      } else {
        const created = await createAccommodation(fields)
        void queryClient.invalidateQueries({ queryKey: ACCOMMODATIONS_KEY })
        navigate(`/host/accommodations/${created.accommodationId}/rooms`)
      }
    } catch (e) {
      if (!(e instanceof ApiError)) setBanner('숙소를 저장하지 못했어요.')
      else if (e.code === 'INVALID_INPUT' && e.errors.length > 0) {
        setErrors(e.fieldMap())
        setBanner('입력한 내용을 다시 확인해 주세요.')
      } else if (e.code === 'INVALID_FEATURE') {
        setErrors({ featureIds: `숙소에 쓸 수 없는 편의시설이 들어 있어요. (${e.status} ${e.code})` })
        setBanner('입력한 내용을 다시 확인해 주세요.')
      } else if (e.code === 'NOT_ACCOMMODATION_OWNER' || e.code === 'FORBIDDEN' || e.code === 'ACCOMMODATION_NOT_FOUND') {
        setDenied(e)
      } else setBanner(`${e.message} (${e.status} ${e.code})`)
      setPending(false)
    }
  }

  const [cover, ...rest] = photos.images
  const drag = (index: number) => ({
    draggable: true,
    onDragStart: () => {
      dragFrom.current = index
    },
    onDragOver: (e: React.DragEvent) => e.preventDefault(),
    onDrop: () => {
      if (dragFrom.current !== null && dragFrom.current !== index) photos.move(dragFrom.current, index)
      dragFrom.current = null
    },
  })
  const removeButton = (url: string, index: number, corner: string) => (
    <button type="button" aria-label={`사진 ${index + 1} 삭제`} className={`${styles.remove} ${corner}`} onClick={() => photos.remove(url)}>
      <span>×</span>
    </button>
  )

  return (
    <main className={common.main} style={{ gap: 20 }}>
      <div className={common.head}>
        <div className={common.headLeft} style={{ alignItems: 'baseline', gap: 12 }}>
          <h1>{initial ? '숙소 수정' : '숙소 등록'}</h1>
          {initial && (
            <span className={common.sub}>
              {initial.name} · accommodationId {initial.accommodationId}
            </span>
          )}
        </div>
        <div className={styles.headActions}>
          <Button variant="outline" to="/host" style={{ padding: '0 22px' }}>
            취소
          </Button>
          <Button style={{ padding: '0 28px' }} disabled={pending || photos.uploading} onClick={save}>
            저장
          </Button>
        </div>
      </div>

      {banner && <Alert>{banner}</Alert>}
      {denied && <HostProblem error={denied} />}

      <form className={styles.form} onSubmit={(e) => e.preventDefault()}>
        <div className={styles.left}>
          <section className={styles.card}>
            <h2>기본 정보</h2>
            <div className={field.field}>
              <div className={styles.labelRow}>
                <label htmlFor="ac-name" className={field.label}>
                  숙소명
                </label>
                <span className={styles.count}>
                  {name.length} / {NAME_MAX}
                </span>
              </div>
              <input
                id="ac-name"
                type="text"
                maxLength={NAME_MAX}
                value={name}
                aria-invalid={errors.name ? true : undefined}
                className={`${field.control} ${errors.name ? field.invalid : ''}`}
                onChange={(e) => {
                  setName(e.target.value)
                  clearError('name')
                }}
              />
              {errors.name && (
                <span role="alert" className={field.error}>
                  {errors.name}
                </span>
              )}
            </div>
            <div className={field.field}>
              <div className={styles.labelRow}>
                <label htmlFor="ac-desc" className={field.label}>
                  숙소 설명 <span className={styles.optional}>선택</span>
                </label>
                <span className={styles.count}>
                  {description.length} / {TEXT_MAX}
                </span>
              </div>
              <textarea
                id="ac-desc"
                rows={3}
                maxLength={TEXT_MAX}
                value={description}
                aria-invalid={errors.description ? true : undefined}
                className={styles.textarea}
                onChange={(e) => {
                  setDescription(e.target.value)
                  clearError('description')
                }}
              />
              {errors.description && (
                <span role="alert" className={field.error}>
                  {errors.description}
                </span>
              )}
            </div>
            <fieldset className={styles.fieldset}>
              <legend className={styles.legend}>숙소 유형</legend>
              <div className={styles.chips}>
                {toOptions(ACCOMMODATION_TYPE_LABEL).map((t) => (
                  <button
                    key={t.value}
                    type="button"
                    aria-pressed={t.value === type}
                    className={styles.chip}
                    onClick={() => {
                      setType(t.value)
                      clearError('type')
                    }}
                  >
                    {t.label}
                  </button>
                ))}
              </div>
              {errors.type && (
                <span role="alert" className={`${field.error} ${styles.below}`}>
                  {errors.type}
                </span>
              )}
            </fieldset>
          </section>

          <section className={styles.card}>
            <h2>위치</h2>
            <div className={styles.location}>
              <div className={field.field}>
                <label htmlFor="ac-region" className={field.label}>
                  지역 (시·도)
                </label>
                <select
                  id="ac-region"
                  value={region}
                  aria-invalid={errors.region ? true : undefined}
                  className={`${field.control} ${errors.region ? field.invalid : ''}`}
                  onChange={(e) => {
                  setRegion(e.target.value)
                  clearError('region')
                }}
                >
                  <option value="">선택</option>
                  {toOptions(REGION_LABEL).map((r) => (
                    <option key={r.value} value={r.value}>
                      {r.label}
                    </option>
                  ))}
                </select>
                {errors.region && (
                  <span role="alert" className={field.error}>
                    {errors.region}
                  </span>
                )}
              </div>
              <div className={field.field}>
                <label htmlFor="ac-addr" className={field.label}>
                  주소
                </label>
                <input
                  id="ac-addr"
                  type="text"
                  maxLength={TEXT_MAX}
                  value={address}
                  aria-invalid={errors.address ? true : undefined}
                  className={`${field.control} ${errors.address ? field.invalid : ''}`}
                  onChange={(e) => {
                  setAddress(e.target.value)
                  clearError('address')
                }}
                />
                {errors.address && (
                  <span role="alert" className={field.error}>
                    {errors.address}
                  </span>
                )}
              </div>
            </div>
            <div className={field.field}>
              <label htmlFor="ac-addr2" className={field.label}>
                상세 주소
              </label>
              <input
                id="ac-addr2"
                type="text"
                maxLength={TEXT_MAX}
                value={addressDetail}
                aria-invalid={errors.addressDetail ? true : undefined}
                className={`${field.control} ${errors.addressDetail ? field.invalid : ''}`}
                onChange={(e) => {
                  setAddressDetail(e.target.value)
                  clearError('addressDetail')
                }}
              />
              {errors.addressDetail && (
                <span role="alert" className={field.error}>
                  {errors.addressDetail}
                </span>
              )}
            </div>
          </section>

          <section className={styles.card} style={{ gap: 12 }}>
            <div className={styles.cardHead}>
              <h2>편의시설</h2>
              <span className={styles.count}>
                {featureIds.length}개 선택 · 숙소용 {features?.length ?? 0}개 중
              </span>
            </div>
            {CATEGORIES.map((category) => {
              const items = features?.filter((f) => f.category === category) ?? []
              if (items.length === 0) return null
              return (
                <fieldset key={category} className={styles.fieldset}>
                  <legend className={styles.groupName}>{FEATURE_CATEGORY_LABEL[category]}</legend>
                  <div className={styles.checks}>
                    {items.map((f) => (
                      <label key={f.featureId}>
                        <input
                          type="checkbox"
                          checked={featureIds.includes(f.featureId)}
                          onChange={() => toggleFeature(f.featureId)}
                        />
                        {f.name}
                      </label>
                    ))}
                  </div>
                </fieldset>
              )
            })}
            {errors.featureIds && (
              <span role="alert" className={field.error}>
                {errors.featureIds}
              </span>
            )}
          </section>
        </div>

        <section className={styles.photoCard}>
          <div className={styles.cardHead}>
            <h2>사진</h2>
            <span className={styles.count}>
              {photos.images.length} / {IMAGE_LIMIT}
            </span>
          </div>
          <p className={styles.photoHint}>첫 번째 사진이 대표 이미지가 돼요. jpg, png, webp · 장당 5MB까지.</p>
          {cover && (
            <div className={styles.cover} {...drag(0)}>
              <Photo src={cover} alt="사진 1" className={styles.coverPhoto} />
              <span className={styles.coverBadge}>대표</span>
              {removeButton(cover, 0, styles.inside)}
            </div>
          )}
          <div className={styles.grid}>
            {rest.map((url, i) => (
              <div key={url} className={styles.tile} {...drag(i + 1)}>
                <Photo src={url} alt={`사진 ${i + 2}`} className={styles.tilePhoto} />
                {removeButton(url, i + 1, styles.outside)}
              </div>
            ))}
            {photos.uploading && <div className={styles.uploading}>올리는 중</div>}
            {!photos.full && !photos.uploading && (
              <button type="button" className={styles.add} onClick={() => fileRef.current?.click()}>
                <span aria-hidden="true">+</span>
                사진 추가
              </button>
            )}
          </div>
          <input ref={fileRef} type="file" accept={IMAGE_ACCEPT} multiple hidden onChange={photos.onFiles} />
          {(photos.error ?? errors.imageUrls) && (
            <p role="alert" className={styles.photoError}>
              {photos.error ?? errors.imageUrls}
            </p>
          )}
          <p className={styles.photoNote}>
            순서를 바꾸려면 사진을 끌어서 옮겨요. 저장하면 사진 목록 전체가 지금 순서로 교체돼요.
          </p>
        </section>
      </form>
    </main>
  )
}
