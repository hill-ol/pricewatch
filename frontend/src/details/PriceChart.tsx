import { useState } from 'react'
import type { PointerEvent } from 'react'
import type { PricePoint } from '../types'
import { dateTime, money, shortDate, shortTime } from '../format'
import { biggestDrop, priceMoves } from '../items/priceHistory'
import { spreadLabels } from './spreadLabels'
import './PriceChart.css'

type Props = {
    points: PricePoint[]
    targetPrice: number
    /** Today's price with a discount code. History only has store prices. */
    code?: { name: string; price: number }
}

const WIDTH = 600
const HEIGHT = 220
const MARGIN = { top: 16, right: 16, bottom: 28, left: 56 }
const DAY_MS = 24 * 60 * 60 * 1000

// Round tick values (e.g. $320, $340, $360) that fall inside [min, max].
function niceTicks(min: number, max: number, target = 4): number[] {
    const rough = (max - min) / target
    const magnitude = 10 ** Math.floor(Math.log10(rough))
    const step = [1, 2, 2.5, 5, 10].map((m) => m * magnitude).find((s) => s >= rough) ?? rough
    const ticks: number[] = []
    for (let tick = Math.ceil(min / step) * step; tick <= max; tick += step) {
        ticks.push(Number(tick.toFixed(2)))
    }
    return ticks
}

function PriceChart({ points, targetPrice, code }: Props) {
    const [hovered, setHovered] = useState<number | null>(null)

    const times = points.map((p) => new Date(p.checkedAt).getTime())
    const prices = points.map((p) => p.price)

    const low = Math.min(...prices, targetPrice, code?.price ?? Infinity)
    const high = Math.max(...prices, targetPrice)
    const pad = (high - low) * 0.15 || high * 0.05 || 1
    const yMin = low - pad
    const yMax = high + pad

    const t0 = times[0]
    const tEnd = times[times.length - 1]
    const timeSpan = tEnd - t0 || 1

    const plotLeft = MARGIN.left
    const plotRight = WIDTH - MARGIN.right
    const plotTop = MARGIN.top
    const plotBottom = HEIGHT - MARGIN.bottom

    const x = (t: number) => plotLeft + ((t - t0) / timeSpan) * (plotRight - plotLeft)
    const y = (price: number) => plotBottom - ((price - yMin) / (yMax - yMin)) * (plotBottom - plotTop)

    const coords = points.map((p, i) => [x(times[i]), y(p.price)] as const)
    const linePath = coords.map(([cx, cy], i) => `${i === 0 ? 'M' : 'L'}${cx},${cy}`).join(' ')
    const drop = biggestDrop(priceMoves(points))
    const [nowX, nowY] = coords[coords.length - 1]

    const yTicks = niceTicks(yMin, yMax)
    const xTicks = [t0, t0 + timeSpan / 2, tEnd]
    const formatTick = timeSpan < 1.5 * DAY_MS ? shortTime : shortDate
    const targetY = y(targetPrice)
    const storeNow = points[points.length - 1].price
    const codeY = code ? y(code.price) : null
    // The price you'd pay: the code price when there is one.
    const payY = codeY ?? nowY
    const payAbove = payY <= targetY
    // Start each label on the side away from the others, then spread any that still collide.
    const [targetLabelY, payLabelY, storeLabelY] = spreadLabels(
        [
            payAbove ? targetY + 16 : targetY - 6,
            code ? payY + 18 : payAbove ? payY - 10 : payY + 20,
            ...(code ? [nowY - 10] : []),
        ],
        20,
        plotTop + 10,
        plotBottom - 4,
    )

    function handlePointerMove(event: PointerEvent<SVGSVGElement>) {
        const rect = event.currentTarget.getBoundingClientRect()
        const viewX = ((event.clientX - rect.left) / rect.width) * WIDTH
        let nearest = 0
        coords.forEach(([cx], i) => {
            if (Math.abs(cx - viewX) < Math.abs(coords[nearest][0] - viewX)) nearest = i
        })
        setHovered(nearest)
    }

    const active = hovered === null ? null : { point: points[hovered], cx: coords[hovered][0], cy: coords[hovered][1] }
    const tooltipAlign = active === null ? '' : active.cx > WIDTH * 0.75 ? 'right' : active.cx < WIDTH * 0.25 ? 'left' : ''

    return (
        <div className="price-chart">
            <svg
                viewBox={`0 0 ${WIDTH} ${HEIGHT}`}
                className="price-chart__svg"
                onPointerMove={handlePointerMove}
                onPointerLeave={() => setHovered(null)}
                role="img"
                aria-label={`Price history chart with ${points.length} checks${code ? `. ${money.format(code.price)} today with ${code.name}` : ''}`}
            >
                {yTicks.map((tick) => (
                    <g key={tick}>
                        <line className="price-chart__grid" x1={plotLeft} x2={plotRight} y1={y(tick)} y2={y(tick)} />
                        <text className="price-chart__axis" x={plotLeft - 10} y={y(tick)} textAnchor="end" dominantBaseline="middle">
                            {money.format(tick)}
                        </text>
                    </g>
                ))}

                {xTicks.map((tick, i) => (
                    <text
                        key={tick}
                        className="price-chart__axis"
                        x={x(tick)}
                        y={HEIGHT - 8}
                        textAnchor={i === 0 ? 'start' : i === xTicks.length - 1 ? 'end' : 'middle'}
                    >
                        {formatTick.format(tick)}
                    </text>
                ))}

                <line className="price-chart__target" x1={plotLeft} x2={plotRight} y1={targetY} y2={targetY} />

                <path className="price-chart__line" d={linePath} />

                {drop && (
                    <line
                        className="price-chart__drop"
                        x1={coords[drop.index - 1][0]}
                        y1={coords[drop.index - 1][1]}
                        x2={coords[drop.index][0]}
                        y2={coords[drop.index][1]}
                    />
                )}
                <circle className="price-chart__now" cx={nowX} cy={nowY} r={3.5} />
                {code && codeY !== null && (
                    <>
                        <line className="price-chart__code-drop" x1={nowX} x2={nowX} y1={nowY} y2={codeY} />
                        <circle
                            className={code.price <= targetPrice ? 'price-chart__code price-chart__code--deal' : 'price-chart__code'}
                            cx={nowX}
                            cy={codeY}
                            r={4.5}
                        />
                        <text className="price-chart__store-label" x={nowX} y={storeLabelY} textAnchor="end">
                            Store {money.format(storeNow)}
                        </text>
                    </>
                )}
                <text className="price-chart__now-label" x={nowX} y={payLabelY} textAnchor="end">
                    Now {money.format(code?.price ?? storeNow)}
                    {code && ` with ${code.name}`}
                </text>
                <text className="price-chart__target-label" x={plotRight} y={targetLabelY} textAnchor="end">
                    Target {money.format(targetPrice)}
                </text>

                {active && (
                    <g>
                        <line className="price-chart__guide" x1={active.cx} x2={active.cx} y1={plotTop} y2={plotBottom} />
                        <circle className="price-chart__dot" cx={active.cx} cy={active.cy} r={5} />
                    </g>
                )}
            </svg>

            {active && (
                <div
                    className={`price-chart__tooltip price-chart__tooltip--${tooltipAlign || 'center'}`}
                    style={{ left: `${(active.cx / WIDTH) * 100}%`, top: `${(active.cy / HEIGHT) * 100}%` }}
                >
                    <strong>{money.format(active.point.price)}</strong>
                    <span>{dateTime.format(new Date(active.point.checkedAt))}</span>
                </div>
            )}
        </div>
    )
}

export default PriceChart
