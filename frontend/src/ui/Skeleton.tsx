import type { CSSProperties } from 'react'
import './Skeleton.css'

type Props = {
    /** CSS width, e.g. 120 (px) or "60%". Defaults to the full width. */
    width?: number | string
    /** CSS height, e.g. 16 (px). */
    height?: number | string
    /**
     * text: a solid block, e.g. a chart or chip · pill: fully rounded, for badges ·
     * line: takes a full line-height (pass the real text's line height) but paints only its middle,
     * so it looks like text while keeping the layout identical to the loaded content
     */
    shape?: 'text' | 'pill' | 'line'
    className?: string
}

/**
 * A placeholder block shown while content loads. It's hidden from screen readers: wrap a group of
 * skeletons in an element with aria-busy="true" and a visually hidden "Loading…" message instead.
 */
export function Skeleton({ width = '100%', height = 14, shape = 'text', className }: Props) {
    const style: CSSProperties = { width, height }
    if (shape === 'line' && typeof height === 'number') {
        // Paint the middle ~70% of the line box; the rest stays as spacing, like real text.
        style.paddingBlock = Math.round(height * 0.15)
    }
    return (
        <span
            className={['skeleton', `skeleton--${shape}`, className].filter(Boolean).join(' ')}
            style={style}
            aria-hidden="true"
        />
    )
}
