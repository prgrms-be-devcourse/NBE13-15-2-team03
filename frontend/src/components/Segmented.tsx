import styles from './Segmented.module.css'

interface SegmentedProps<T extends string> {
  label: string
  options: { value: T; label: string }[]
  value: T
  onChange: (value: T) => void
  surface?: 'card' | 'bg'
}

// 하나만 고르는 세그먼트(정렬, 상태 필터)
export function Segmented<T extends string>({ label, options, value, onChange, surface = 'card' }: SegmentedProps<T>) {
  return (
    <div role="group" aria-label={label} className={styles.group} data-surface={surface}>
      {options.map((o) => (
        <button
          key={o.value}
          type="button"
          aria-pressed={o.value === value}
          className={styles.item}
          onClick={() => onChange(o.value)}
        >
          {o.label}
        </button>
      ))}
    </div>
  )
}
