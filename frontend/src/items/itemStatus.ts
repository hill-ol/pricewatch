import type { WatchedItem } from '../types'
import { money } from '../format'

// 'at-target' is based on the price itself, not on whether the alert email went out:
// `alerted` only flips to true after a successful send, so a failed email would
// otherwise hide a live deal.
export type ItemStatus = 'pending' | 'at-target' | 'watching'

/** What you'd pay now */
export function currentPrice(item: WatchedItem): number | null {
    return item.effectivePrice ?? item.lastPrice
}

/** True when the current price comes from a discount code rather than the store's own price. */
export function usesCode(item: WatchedItem): boolean {
    const price = currentPrice(item)
    return item.bestCode !== null && price !== null && item.lastPrice !== null && price < item.lastPrice
}

export function itemStatus(item: WatchedItem): ItemStatus {
    const price = currentPrice(item)
    if (price === null) return 'pending'
    return price <= item.targetPrice ? 'at-target' : 'watching'
}

export function isAtTarget(item: WatchedItem): boolean {
    return itemStatus(item) === 'at-target'
}

export function gap(item: WatchedItem): number | null {
    const price = currentPrice(item)
    return price === null ? null : price - item.targetPrice
}

export function statusLine(item: WatchedItem): string {
    const distance = gap(item)
    if (distance === null) return 'First check on its way'
    if (distance < 0) return `Below target by ${money.format(-distance)}`
    if (distance === 0) return 'At your target'
    return `${money.format(distance)} to go`
}

const GROUP: Record<ItemStatus, number> = {
    'at-target': 0,
    watching: 1,
    pending: 2,
}

export function orderWatchlist(items: WatchedItem[]): WatchedItem[] {
    return items.toSorted((a, b) => {
        const byGroup = GROUP[itemStatus(a)] - GROUP[itemStatus(b)]
        if (byGroup !== 0) return byGroup
        return (gap(a) ?? 0) - (gap(b) ?? 0)
    })
}