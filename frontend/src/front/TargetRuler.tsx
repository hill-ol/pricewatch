import type { CSSProperties } from 'react'
import { money } from '../format'
import { priceScale } from '../items/priceScale'
import './TargetRuler.css'

type Props = {
    current: number
    target: number
    className?: string
}

/** Labels near an edge align to it instead of hanging off. */
function labelAt(x: number): CSSProperties {
    const shift = x < 8 ? '0' : x > 92 ? '-100%' : '-50%'
    return { left: `${x}%`, transform: `translateX(${shift})` }
}

/** A price line, cheap on the left, with the zone at or under your target shaded. */
export function TargetRuler({ current, target, className }: Props) {
    const { min, max, step, ticks } = priceScale(current, target)
    const at = (price: number) => ((price - min) / (max - min)) * 100
    const deal = current <= target
    // Skip the "Now" label when it would crowd the target's.
    const labelNow = Math.abs(at(current) - at(target)) > 12
    // With many ticks, label every other one, picking the rounder values.
    const labeled = (tick: number) => ticks.length <= 5 || Math.round(tick / step) % 2 === 0

    return (
        <div
            role="img"
            aria-label={`Now ${money.format(current)}, target ${money.format(target)}`}
            className={['target-ruler', className].filter(Boolean).join(' ')}
        >
            <span className="target-ruler__label target-ruler__label--target" style={labelAt(at(target))} aria-hidden="true">
                Target {money.format(target)}
            </span>
            {labelNow && (
                <span className="target-ruler__label target-ruler__label--now" style={labelAt(at(current))} aria-hidden="true">
                    Now
                </span>
            )}
            <div className="target-ruler__track" aria-hidden="true">
                <span className="target-ruler__zone" style={{ width: `${at(target)}%` }} />
                {ticks.map((tick) => (
                    <span key={tick} className="target-ruler__tick" style={{ left: `${at(tick)}%` }} />
                ))}
                {!deal && (
                    <span
                        className="target-ruler__gap"
                        style={{ left: `${at(target)}%`, width: `${at(current) - at(target)}%` }}
                    />
                )}
                <span className="target-ruler__target" style={{ left: `${at(target)}%` }} />
                <span className="target-ruler__dot" style={{ left: `${at(current)}%` }} />
            </div>
            {ticks.map((tick) =>
                labeled(tick) ? (
                    <span
                        key={tick}
                        className="target-ruler__label target-ruler__label--tick"
                        style={labelAt(at(tick))}
                        aria-hidden="true"
                    >
                        {money.format(tick)}
                    </span>
                ) : null,
            )}
        </div>
    )
}
