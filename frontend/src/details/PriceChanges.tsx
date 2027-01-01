import { useState } from 'react'
import type { PricePoint } from '../types'
import { dateTime, money } from '../format'
import { Button } from '../ui/Button'
import { Collapse } from '../ui/Collapse'
import { priceMoves } from '../items/priceHistory'
import './PriceChanges.css'

const PREVIEW_COUNT = 5

type Row = {
    at: string
    price: number
    note: string
    drop: boolean
}

// Newest first, ending with the first check.
function rows(points: PricePoint[]): Row[] {
    const moves = priceMoves(points)
        .toReversed()
        .map((move) => ({
            at: move.at,
            price: move.to,
            note: `${move.to < move.from ? '−' : '+'}${money.format(Math.abs(move.to - move.from))}`,
            drop: move.to < move.from,
        }))
    return [...moves, { at: points[0].checkedAt, price: points[0].price, note: 'Started tracking', drop: false }]
}

type Props = {
    points: PricePoint[]
}

function PriceChanges({ points }: Props) {
    const [showAll, setShowAll] = useState(false)
    if (points.length === 0) return null

    const all = rows(points)
    const renderRow = (row: Row) => (
        <li key={row.at}>
            <span className="price-changes__date">{dateTime.format(new Date(row.at))}</span>
            <span className="price-changes__price">{money.format(row.price)}</span>
            <span className={row.drop ? 'price-changes__delta price-changes__delta--down' : 'price-changes__delta'}>
                {row.note}
            </span>
        </li>
    )

    return (
        <section className="details__section">
            <h3>Price changes</h3>
            <ul className="price-changes__list">{all.slice(0, PREVIEW_COUNT).map(renderRow)}</ul>
            <Collapse open={showAll} className="price-changes__more">
                <ul className="price-changes__list price-changes__list--more">{all.slice(PREVIEW_COUNT).map(renderRow)}</ul>
            </Collapse>
            {all.length > PREVIEW_COUNT && (
                <Button
                    variant="ghost"
                    size="sm"
                    className="price-changes__toggle"
                    onClick={() => setShowAll((shown) => !shown)}
                    aria-expanded={showAll}
                >
                    {showAll ? 'Show fewer' : `Show all ${all.length} changes`}
                </Button>
            )}
            {all.length === 1 && (
                <p className="details__sub">Holding steady so far: no price changes since tracking started.</p>
            )}
        </section>
    )
}

export default PriceChanges
