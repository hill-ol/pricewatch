import type { ReactNode } from 'react'
import './Badge.css'

/** active: needs attention · pending: not started yet · watching: in progress */
export type BadgeTone = 'active' | 'pending' | 'watching'

type Props = {
    tone: BadgeTone
    className?: string
    children: ReactNode
}

export function Badge({ tone, className, children }: Props) {
    return <span className={['badge', `badge--${tone}`, className].filter(Boolean).join(' ')}>{children}</span>
}
