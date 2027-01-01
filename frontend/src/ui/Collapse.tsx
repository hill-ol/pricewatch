import type { ReactNode } from 'react'
import { usePresence } from './motion'
import './Collapse.css'

type Props = {
    open: boolean
    className?: string
    onExited?: () => void
    children: ReactNode
}

/**
 * Shows or hides its content by smoothly growing or shrinking its height (and fading), so the
 * content below slides instead of jumping. The content stays mounted until it has finished closing.
 */
export function Collapse({ open, className, onExited, children }: Props) {
    const { mounted, phase } = usePresence(open, onExited)
    if (!mounted) return null
    return (
        <div className={['collapse', `collapse--${phase}`, className].filter(Boolean).join(' ')}>
            <div className="collapse__inner">{children}</div>
        </div>
    )
}
