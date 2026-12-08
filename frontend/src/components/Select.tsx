import { useId, type SelectHTMLAttributes } from 'react'
import styles from './Field.module.css'

export interface SelectOption {
  value: string
  label: string
}

interface SelectProps extends SelectHTMLAttributes<HTMLSelectElement> {
  label?: string
  error?: string
  shape?: 'form' | 'pill'
  placeholder?: string
  options: SelectOption[]
}

// 폼용(모서리 14px)과 필터용(알약형) 두 모양의 선택 상자
export function Select({
  label,
  error,
  shape = 'form',
  placeholder,
  options,
  id,
  className,
  ...rest
}: SelectProps) {
  const autoId = useId()
  const selectId = id ?? autoId
  const cls = [styles.control, shape === 'pill' && styles.pill, error && styles.invalid, className]
    .filter(Boolean)
    .join(' ')

  return (
    <div className={styles.field}>
      {label && (
        <label htmlFor={selectId} className={styles.label}>
          {label}
        </label>
      )}
      <select id={selectId} className={cls} aria-invalid={error ? true : undefined} {...rest}>
        {placeholder !== undefined && <option value="">{placeholder}</option>}
        {options.map((o) => (
          <option key={o.value} value={o.value}>
            {o.label}
          </option>
        ))}
      </select>
      {error && (
        <span role="alert" className={styles.error}>
          {error}
        </span>
      )}
    </div>
  )
}
