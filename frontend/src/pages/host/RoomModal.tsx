import { useQueryClient } from '@tanstack/react-query'
import { useRef, useState } from 'react'
import { useFeatures, type Room } from '../../api/accommodations.ts'
import { ACCOMMODATIONS_KEY, IMAGE_LIMIT, createRoom, updateRoom, type RoomFields } from '../../api/host.ts'
import { ApiError } from '../../api/types.ts'
import { Alert } from '../../components/Alert.tsx'
import { Button } from '../../components/Button.tsx'
import { Modal } from '../../components/Modal.tsx'
import { Photo } from '../../components/Photo.tsx'
import { Switch } from '../../components/Switch.tsx'
import { ROOM_GRADES, type RoomGrade } from '../../lib/labels.ts'
import { IMAGE_ACCEPT, useImageUploads } from '../../lib/useImageUploads.ts'
import field from '../../components/Field.module.css'
import styles from './RoomModal.module.css'

interface RoomModalProps {
  accommodationId: number
  accommodationName: string
  room?: Room
  onClose: () => void
}

const NAME_MAX = 50
const TEXT_MAX = 255

// 객실 등록·수정 모달. room 을 주면 값이 채워진 수정 모달이 된다
export function RoomModal({ accommodationId, accommodationName, room, onClose }: RoomModalProps) {
  const queryClient = useQueryClient()
  const { data: features } = useFeatures('ROOM')
  const fileRef = useRef<HTMLInputElement>(null)
  const [name, setName] = useState(room?.name ?? '')
  const [grade, setGrade] = useState<RoomGrade>(room?.grade ?? 'STANDARD')
  const [description, setDescription] = useState(room?.description ?? '')
  const [price, setPrice] = useState(room ? String(room.price) : '')
  const [extraPersonFee, setExtraPersonFee] = useState(String(room?.extraPersonFee ?? 0))
  const [standardCapacity, setStandardCapacity] = useState(String(room?.standardCapacity ?? 2))
  const [maxCapacity, setMaxCapacity] = useState(String(room?.maxCapacity ?? 2))
  const [isAvailable, setIsAvailable] = useState(room?.isAvailable ?? true)
  const [featureIds, setFeatureIds] = useState<number[]>(room?.features.map((f) => f.featureId) ?? [])
  const photos = useImageUploads(room?.imageUrls ?? [], IMAGE_LIMIT)
  const [errors, setErrors] = useState<Record<string, string>>({})
  const [banner, setBanner] = useState<string | null>(null)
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
    const numbers = {
      price: Number(price),
      extraPersonFee: Number(extraPersonFee),
      standardCapacity: Number(standardCapacity),
      maxCapacity: Number(maxCapacity),
    }
    const next: Record<string, string> = {}
    if (!name.trim()) next.name = `객실명은 1~${NAME_MAX}자로 입력해 주세요.`
    if (price === '' || !Number.isInteger(numbers.price) || numbers.price < 0) next.price = '0 이상으로 입력해 주세요.'
    if (!Number.isInteger(numbers.extraPersonFee) || numbers.extraPersonFee < 0) next.extraPersonFee = '0 이상으로 입력해 주세요.'
    if (!Number.isInteger(numbers.standardCapacity) || numbers.standardCapacity < 1) next.standardCapacity = '1 이상으로 입력해 주세요.'
    else if (!Number.isInteger(numbers.maxCapacity) || numbers.maxCapacity < numbers.standardCapacity)
      next.maxCapacity = `최대 인원은 기준 인원(${numbers.standardCapacity}명)보다 작을 수 없어요.`
    setErrors(next)
    if (Object.keys(next).length > 0) return

    const fields: RoomFields = { name: name.trim(), grade, ...numbers, isAvailable, imageUrls: photos.images, featureIds }
    if (description.trim() || room?.description) fields.description = description.trim()

    setPending(true)
    setBanner(null)
    try {
      if (room) await updateRoom(room.roomId, fields)
      else await createRoom(accommodationId, fields)
      void queryClient.invalidateQueries({ queryKey: ACCOMMODATIONS_KEY })
      onClose()
    } catch (e) {
      if (!(e instanceof ApiError)) setBanner('객실을 저장하지 못했어요.')
      else if (e.code === 'INVALID_INPUT' && e.errors.length > 0) setErrors(e.fieldMap())
      else if (e.code === 'INVALID_CAPACITY')
        setErrors({ maxCapacity: `최대 인원은 기준 인원(${numbers.standardCapacity}명)보다 작을 수 없어요. (${e.status} ${e.code})` })
      else if (e.code === 'INVALID_FEATURE')
        setErrors({ featureIds: `객실에 쓸 수 없는 편의시설이 들어 있어요. (${e.status} ${e.code})` })
      else setBanner(`${e.message} (${e.status} ${e.code})`)
      setPending(false)
    }
  }

  const numberField = (id: string, key: string, label: string, value: string, set: (v: string) => void, min: number) => (
    <div className={field.field}>
      <label htmlFor={id} className={field.label}>
        {label}
      </label>
      <input
        id={id}
        type="number"
        min={min}
        value={value}
        aria-invalid={errors[key] ? true : undefined}
        className={`${field.control} ${errors[key] ? field.invalid : ''}`}
        onChange={(e) => {
          set(e.target.value)
          clearError(key)
        }}
      />
    </div>
  )
  const numberError = errors.price || errors.extraPersonFee || errors.standardCapacity || errors.maxCapacity

  return (
    <Modal open onClose={onClose} title={room ? '객실 수정' : '객실 추가'} width={640} padding="24px 28px" gap={14} titleSize={28}>
      <span className={styles.where}>
        {accommodationName}
        {room && ` · roomId ${room.roomId}`}
      </span>
      {banner && <Alert>{banner}</Alert>}

      <div className={styles.nameRow}>
        <div className={field.field}>
          <label htmlFor="rm-name" className={field.label}>
            객실명
          </label>
          <input
            id="rm-name"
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
          <label htmlFor="rm-grade" className={field.label}>
            등급
          </label>
          <select id="rm-grade" value={grade} className={field.control} onChange={(e) => setGrade(e.target.value as RoomGrade)}>
            {ROOM_GRADES.map((g) => (
              <option key={g}>{g}</option>
            ))}
          </select>
        </div>
      </div>

      <div className={field.field}>
        <label htmlFor="rm-desc" className={field.label}>
          설명 <span className={styles.optional}>선택 · {TEXT_MAX}자까지</span>
        </label>
        <input
          id="rm-desc"
          type="text"
          maxLength={TEXT_MAX}
          value={description}
          aria-invalid={errors.description ? true : undefined}
          className={`${field.control} ${errors.description ? field.invalid : ''}`}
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

      <div className={styles.numbers}>
        {numberField('rm-price', 'price', '1박 가격 (원)', price, setPrice, 0)}
        {numberField('rm-extra', 'extraPersonFee', '추가 인원 요금', extraPersonFee, setExtraPersonFee, 0)}
        {numberField('rm-std', 'standardCapacity', '기준 인원', standardCapacity, setStandardCapacity, 1)}
        {numberField('rm-max', 'maxCapacity', '최대 인원', maxCapacity, setMaxCapacity, 1)}
      </div>
      {numberError && (
        <p role="alert" className={styles.numberError}>
          {numberError}
        </p>
      )}

      <div className={styles.sale}>
        <div>
          <strong>판매 여부</strong>
          <span>끄면 숙소 상세에는 보이지만 예약은 받지 않아요</span>
        </div>
        <Switch checked={isAvailable} onChange={setIsAvailable} label="판매 여부" />
      </div>

      <div className={styles.photoGroup}>
        <strong className={styles.groupLabel}>
          사진{' '}
          <span className={styles.optional}>
            {photos.images.length} / {IMAGE_LIMIT} · 첫 번째가 대표 이미지
          </span>
        </strong>
        <div className={styles.photos}>
          {photos.images.map((url, i) => (
            <div key={url} className={styles.photoItem}>
              <Photo src={url} alt={`사진 ${i + 1}`} className={styles.photo} />
              <button type="button" aria-label={`사진 ${i + 1} 삭제`} className={styles.remove} onClick={() => photos.remove(url)}>
                <span>×</span>
              </button>
            </div>
          ))}
          {!photos.full && (
            <button type="button" className={styles.add} disabled={photos.uploading} onClick={() => fileRef.current?.click()}>
              <span aria-hidden="true">+</span>
              {photos.uploading ? '올리는 중' : '추가'}
            </button>
          )}
          <input ref={fileRef} type="file" accept={IMAGE_ACCEPT} multiple hidden onChange={photos.onFiles} />
        </div>
        {(photos.error ?? errors.imageUrls) && (
          <p role="alert" className={styles.photoError}>
            {photos.error ?? errors.imageUrls}
          </p>
        )}
      </div>

      <fieldset className={styles.features}>
        <legend>
          객실 편의시설{' '}
          <span className={styles.optional}>
            {featureIds.length}개 선택 · 객실용 {features?.length ?? 0}개 중
          </span>
        </legend>
        <div className={styles.checks}>
          {features?.map((f) => (
            <label key={f.featureId}>
              <input type="checkbox" checked={featureIds.includes(f.featureId)} onChange={() => toggleFeature(f.featureId)} />
              {f.name}
            </label>
          ))}
        </div>
        {errors.featureIds && (
          <span role="alert" className={field.error}>
            {errors.featureIds}
          </span>
        )}
      </fieldset>

      <div className={styles.actions}>
        <Button variant="outline" size="lg" block onClick={onClose}>
          취소
        </Button>
        <Button size="lg" block disabled={pending || photos.uploading} onClick={save}>
          저장
        </Button>
      </div>
    </Modal>
  )
}
