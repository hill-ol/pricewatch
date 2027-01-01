import type { PricePoint, WatchedItem } from '../types'
import { dayName, daysSince, money, shortDate } from '../format'
import { currentPrice } from '../items/itemStatus'
import { extremes, priceMoves } from '../items/priceHistory'

export type NoteKind = 'drop' | 'been-there' | 'out-of-reach' | 'quiet'

export type Note = { item: WatchedItem; kind: NoteKind; text: string }

export type ItemHistory = { item: WatchedItem; points: PricePoint[] }

// Earlier kinds are more worth acting on.
const RANK: NoteKind[] = ['drop', 'been-there', 'out-of-reach', 'quiet']

const RECENT_DAYS = 7
const QUIET_DAYS = 14
// A target only a little under the lowest price is still in play.
const OUT_OF_REACH = 0.9

function when(at: string, now: Date): string {
    const days = daysSince(at, now)
    if (days === 0) return 'today'
    if (days === 1) return 'yesterday'
    return `on ${dayName(at, now)}`
}

type Scored = Note & { weight: number }

function noteFor({ item, points }: ItemHistory, now: Date): Scored | null {
    const range = extremes(points)
    if (!range) return null
    const lowest = range.lowest.price
    const last = priceMoves(points).at(-1)

    if (last && last.to < last.from && daysSince(last.at, now) < RECENT_DAYS) {
        const record = last.to <= lowest ? ' Lowest it\'s been.' : ''
        return {
            item,
            kind: 'drop',
            text: `Dropped ${money.format(last.from - last.to)} ${when(last.at, now)}.${record}`,
            weight: (last.from - last.to) / last.from,
        }
    }

    const price = currentPrice(item)
    if (price !== null && price > item.targetPrice && lowest <= item.targetPrice) {
        const on = shortDate.format(new Date(range.lowest.checkedAt))
        return {
            item,
            kind: 'been-there',
            text: `Was ${money.format(lowest)} on ${on}, within your target. It could get there again.`,
            weight: 0,
        }
    }

    // History holds store prices, so a discount code can beat the lowest one.
    const best = price === null ? lowest : Math.min(lowest, price)
    const tracked = daysSince(points[0].checkedAt, now)
    if (tracked >= QUIET_DAYS && item.targetPrice < best * OUT_OF_REACH) {
        return {
            item,
            kind: 'out-of-reach',
            text: `Never below ${money.format(best)} in ${tracked} days. Your target may be out of reach.`,
            weight: 0,
        }
    }

    const still = daysSince(last?.at ?? points[0].checkedAt, now)
    if (still >= QUIET_DAYS) {
        return { item, kind: 'quiet', text: `Hasn't moved in ${still} days.`, weight: 0 }
    }
    return null
}

/** The few history facts most worth acting on, at most one per item. */
export function pickNotes(histories: ItemHistory[], now: Date, limit = 3): Note[] {
    return histories
        .flatMap((history) => noteFor(history, now) ?? [])
        .toSorted((a, b) => RANK.indexOf(a.kind) - RANK.indexOf(b.kind) || b.weight - a.weight)
        .slice(0, limit)
        .map(({ item, kind, text }) => ({ item, kind, text }))
}
