import type { CSSProperties } from 'react'
import { money } from '../format'
import './TargetRuler.css'

type Props = {
    start: number
    current: number
    target: number
    className?: string
}

/** Labels near an edge align to it instead of hanging off. */
function labelAt(x: number): CSSProperties {
    const shift = x < 15 ? '0' : x > 85 ? '-100%' : '-50%'
    return { left: `${x}%`, transform: `translateX(${shift})` }
}

/** How far the price has come from where it started toward the target. Cheaper is further right. */
export function TargetRuler({ start, current, target, className }: Props) {
    const high = Math.max(start, current, target)
    const low = Math.min(start, current, target)
    const at = (price: number) => (high === low ? 50 : 4 + ((high - price) / (high - low)) * 92)
    const between = (a: number, b: number): CSSProperties => ({
        left: `${Math.min(at(a), at(b))}%`,
        width: `${Math.abs(at(a) - at(b))}%`,
    })
    const deal = current <= target

    return (
        <div
            role="img"
            aria-label={`Started at ${money.format(start)}, now ${money.format(current)}, target ${money.format(target)}`}
            className={['target-ruler', deal && 'target-ruler--deal', className].filter(Boolean).join(' ')}
        >
            <span className="target-ruler__label target-ruler__label--target" style={labelAt(at(target))} aria-hidden="true">
                Target {money.format(target)}
            </span>
            <div className="target-ruler__track" aria-hidden="true">
                {!deal && <span className="target-ruler__left" style={between(current, target)} />}
                <span className="target-ruler__done" style={between(start, current)} />
                <span className="target-ruler__target" style={{ left: `${at(target)}%` }} />
                <span className="target-ruler__dot" style={{ left: `${at(current)}%` }} />
            </div>
            <span className="target-ruler__label target-ruler__label--from" style={labelAt(at(start))} aria-hidden="true">
                From {money.format(start)}
            </span>
        </div>
    )
}
