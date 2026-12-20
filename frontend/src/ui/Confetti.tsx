import { useEffect, useMemo } from 'react'
import type { CSSProperties } from 'react'
import './Confetti.css'

type Props = {
    /** Called when the burst has finished, so the parent can remove it. */
    onDone: () => void
    /** Number of pieces. */
    count?: number
}

const DURATION_MS = 1100
// Palette tokens, so the confetti follows whatever palette the site uses.
const COLORS = [
    'var(--color-accent)',
    'var(--color-highlight)',
    'var(--color-status-watching-text)',
    'var(--color-accent-border)',
    'var(--color-status-pending-text)',
]

/**
 * Deterministic "random" number in [0, 1) for piece i. Rendering must stay pure (no Math.random),
 * and a fixed scatter still looks random to the eye.
 */
function noise(i: number, salt: number): number {
    const value = Math.sin(i * 12.9898 + salt * 78.233) * 43758.5453
    return value - Math.floor(value)
}

/**
 * A one-off burst of confetti from the top of its (position: relative) parent. Decorative only:
 * hidden from screen readers, and not shown at all to people who prefer reduced motion.
 */
export function Confetti({ onDone, count = 18 }: Props) {
    // Each piece flies out at its own angle and distance; fixed for the life of the burst.
    const pieces = useMemo(
        () =>
            Array.from({ length: count }, (_, i) => {
                const angle = -160 + (140 * i) / (count - 1) + (noise(i, 1) * 16 - 8) // a fan opening upward
                const distance = 60 + noise(i, 2) * 70
                const radians = (angle * Math.PI) / 180
                return {
                    x: Math.cos(radians) * distance,
                    y: Math.sin(radians) * distance,
                    rotate: noise(i, 3) * 540 - 270,
                    color: COLORS[i % COLORS.length],
                    delay: noise(i, 4) * 120,
                    round: i % 3 === 0,
                }
            }),
        [count],
    )

    useEffect(() => {
        const timer = window.setTimeout(onDone, DURATION_MS + 150)
        return () => window.clearTimeout(timer)
    }, [onDone])

    return (
        <span className="confetti" aria-hidden="true">
            {pieces.map((piece, i) => (
                <span
                    key={i}
                    className={piece.round ? 'confetti__piece confetti__piece--round' : 'confetti__piece'}
                    style={
                        {
                            '--x': `${piece.x}px`,
                            '--y': `${piece.y}px`,
                            '--rotate': `${piece.rotate}deg`,
                            '--color': piece.color,
                            animationDelay: `${piece.delay}ms`,
                            animationDuration: `${DURATION_MS}ms`,
                        } as CSSProperties
                    }
                />
            ))}
        </span>
    )
}
