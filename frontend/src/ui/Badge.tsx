import type { ReactNode } from 'react'
import './Badge.css'

/** accent: needs attention / good news · pending: not started yet · watching: in progress */
export type BadgeTone = 'accent' | 'pending' | 'watching'
/** soft: tinted pill for statuses · solid: filled tag for a value worth highlighting */
export type BadgeVariant = 'soft' | 'solid'

type Props = {
    tone: BadgeTone
    variant?: BadgeVariant
    /** Optional leading icon, e.g. <ArrowDownIcon size={12} />. */
    icon?: ReactNode
    className?: string
    children: ReactNode
}

export function Badge({ tone, variant = 'soft', icon, className, children }: Props) {
    return (
        <span className={['badge', `badge--${tone}`, `badge--${variant}`, className].filter(Boolean).join(' ')}>
            {icon}
            {children}
        </span>
    )
}
