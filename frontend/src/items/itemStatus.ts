import type { WatchedItem } from '../types'

// 'at-target' is based on the price itself, not on whether the alert email went out:
// `alerted` only flips to true after a successful send, so a failed email would
// otherwise hide a live deal.
export type ItemStatus = 'pending' | 'at-target' | 'watching'

/** What you'd pay now: the price with the best working code when that's lower, otherwise the regular price. */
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
