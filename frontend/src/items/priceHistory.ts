import type { PricePoint } from '../types'
import { money, shortDate } from '../format'

export type PriceMove = {
    index: number
    at: string
    from: number
    to: number
}

export function priceMoves(points: PricePoint[]): PriceMove[] {
    return points.flatMap((point, index) => {
        if (index === 0) return []
        const from = points[index - 1].price
        return point.price === from ? [] : [{ index, at: point.checkedAt, from, to: point.price }]
    })
}

export function biggestDrop(moves: PriceMove[]): PriceMove | null {
    let best: PriceMove | null = null
    for (const move of moves) {
        const drop = move.from - move.to
        if (drop > 0 && (best === null || drop > best.from - best.to)) best = move
    }
    return best
}

export function extremes(points: PricePoint[]) {
    if (points.length === 0) return null
    const lowest = points.reduce((a, b) => (b.price < a.price ? b : a))
    const highest = points.reduce((a, b) => (b.price > a.price ? b : a))
    return { lowest, highest }
}

export function trendTitle(points: PricePoint[]): string {
    const first = points[0]
    const last = points[points.length - 1]
    const since = shortDate.format(new Date(first.checkedAt))
    const diff = last.price - first.price
    if (diff < 0) return `Down ${money.format(-diff)} since ${since}`
    if (diff > 0) return `Up ${money.format(diff)} since ${since}`
    return `Holding at ${money.format(last.price)} since ${since}`
}