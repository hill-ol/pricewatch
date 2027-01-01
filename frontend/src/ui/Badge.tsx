import type { ReactNode } from 'react'
import './Badge.css'

/** strong: the state that matters most · neutral: an ordinary state · muted: a finished or inactive one */
export type BadgeTone = 'strong' | 'neutral' | 'muted'

type Props = {
    tone: BadgeTone
    className?: string
    children: ReactNode
}

export function Badge({ tone, className, children }: Props) {
    return <span className={['badge', `badge--${tone}`, className].filter(Boolean).join(' ')}>{children}</span>
}
