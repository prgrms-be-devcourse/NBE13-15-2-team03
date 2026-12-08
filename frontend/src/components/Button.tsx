import type { ButtonHTMLAttributes, ReactNode } from 'react'
import { Link } from 'react-router-dom'
import styles from './Button.module.css'

export type ButtonVariant = 'primary' | 'black' | 'outline' | 'soft' | 'text'
export type ButtonSize = 'sm' | 'md' | 'lg'

interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant
  size?: ButtonSize
  block?: boolean
  to?: string
  children: ReactNode
}

// 주·검정·테두리·옅은 테두리·글자 버튼. to 를 주면 링크로 그린다
export function Button({
  variant = 'primary',
  size = 'md',
  block = false,
  to,
  className,
  children,
  type = 'button',
  ...rest
}: ButtonProps) {
  const cls = [styles.button, styles[variant], styles[size], block && styles.block, className]
    .filter(Boolean)
    .join(' ')

  if (to && !rest.disabled) {
    return (
      <Link to={to} className={cls} style={rest.style} onClick={rest.onClick as (() => void) | undefined}>
        {children}
      </Link>
    )
  }
  return (
    <button type={type} className={cls} {...rest}>
      {children}
    </button>
  )
}
