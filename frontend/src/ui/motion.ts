import { useEffect, useEffectEvent, useState } from 'react'

/** Matches --duration-exit in tokens.css: how long leaving animations run before content is removed. */
export const EXIT_DURATION_MS = 160

export function prefersReducedMotion(): boolean {
    return typeof window !== 'undefined' && window.matchMedia('(prefers-reduced-motion: reduce)').matches
}

export type PresencePhase = 'enter' | 'exit'

/**
 * Keeps content mounted while it animates out. When `open` turns false, `phase` becomes "exit"
 * and `mounted` stays true for EXIT_DURATION_MS (no wait with reduced motion), then turns false
 * and `onExited` runs.
 */
export function usePresence(open: boolean, onExited?: () => void): { mounted: boolean; phase: PresencePhase } {
    const [mounted, setMounted] = useState(open)
    const [phase, setPhase] = useState<PresencePhase>('enter')
    // React to `open` changing while rendering, without an extra effect pass.
    const [previousOpen, setPreviousOpen] = useState(open)
    if (open !== previousOpen) {
        setPreviousOpen(open)
        if (open) {
            setMounted(true)
            setPhase('enter')
        } else {
            setPhase('exit')
        }
    }

    const finishExit = useEffectEvent(() => {
        setMounted(false)
        onExited?.()
    })

    useEffect(() => {
        if (phase !== 'exit') return
        const timer = window.setTimeout(() => finishExit(), prefersReducedMotion() ? 0 : EXIT_DURATION_MS)
        return () => window.clearTimeout(timer)
    }, [phase])

    return { mounted, phase }
}

const SHAKE_MS = 320

/** Shakes an element side to side */
export function shake(element: Element | null) {
    if (!element || prefersReducedMotion()) return
    element.animate(
        [
            { translate: '0' },
            { translate: '-4px' },
            { translate: '4px' },
            { translate: '-3px' },
            { translate: '2px' },
            { translate: '0' },
        ],
        { duration: SHAKE_MS, easing: 'ease-in-out' },
    )
}
