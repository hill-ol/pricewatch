import type { WatchedItem } from '../types'
import { dayName, daysSince } from '../format'
import { currentPrice } from '../items/itemStatus'

export type Snapshot = { at: string; prices: Record<number, number> }

/** The latest load, and the visit before it to compare against. */
export type Visits = { latest: Snapshot; previous: Snapshot | null }

// Loads this close together are one visit, so a reload keeps the line.
const SAME_VISIT_MS = 30 * 60 * 1000

function snapshot(items: WatchedItem[], now: Date): Snapshot {
    const prices: Record<number, number> = {}
    for (const item of items) {
        const price = currentPrice(item)
        if (price !== null) prices[item.id] = price
    }
    return { at: now.toISOString(), prices }
}

function since(at: string, now: Date): string {
    const days = daysSince(at, now)
    if (days === 0) return 'earlier today'
    if (days === 1) return 'yesterday'
    return dayName(at, now)
}

/** What changed since the last visit, and what to store for the next one. */
export function compareVisit(
    stored: Visits | null,
    items: WatchedItem[],
    now: Date,
): { line: string | null; next: Visits } {
    const latest = snapshot(items, now)
    if (!stored) return { line: null, next: { latest, previous: null } }

    const sameVisit = now.getTime() - Date.parse(stored.latest.at) < SAME_VISIT_MS
    const previous = sameVisit ? stored.previous : stored.latest
    const next = { latest, previous }
    if (!previous) return { line: null, next }

    const drops = Object.entries(latest.prices).filter(([id, price]) => {
        const before = previous.prices[Number(id)]
        return before !== undefined && price < before
    }).length
    if (drops === 0) return { line: null, next }
    const what = drops === 1 ? '1 price' : `${drops} prices`
    return { line: `${what} dropped since ${since(previous.at, now)}.`, next }
}

/** Compares with this browser's last visit for the account, then records this one. */
export function recordVisit(account: string, items: WatchedItem[]): string | null {
    const key = `pricewatch.visits.${account}`
    let stored: Visits | null = null
    try {
        stored = JSON.parse(localStorage.getItem(key) ?? 'null')
    } catch {
        // Unreadable means start over.
    }
    const { line, next } = compareVisit(stored, items, new Date())
    try {
        localStorage.setItem(key, JSON.stringify(next))
    } catch {
        // Storage can be full or blocked. The line is a nicety, so carry on.
    }
    return line
}
