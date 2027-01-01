import type { WatchedItem } from './types'

export const money = new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    trailingZeroDisplay: 'stripIfInteger',
})

export const shortDate = new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
})

export const shortTime = new Intl.DateTimeFormat('en-US', {
    hour: 'numeric',
    minute: '2-digit',
})

export const dateTime = new Intl.DateTimeFormat('en-US', {
    month: 'short',
    day: 'numeric',
    hour: 'numeric',
    minute: '2-digit',
})

export const longDate = new Intl.DateTimeFormat('en-US', {
    weekday: 'long',
    month: 'long',
    day: 'numeric',
    year: 'numeric',
})

const weekday = new Intl.DateTimeFormat('en-US', { weekday: 'long' })

const DAY = 24 * 60 * 60 * 1000

// Calendar days, not 24-hour spans, so "Friday" never means today's weekday a week ago.
// Rounding absorbs daylight saving shifts.
export function daysSince(at: string, now: Date): number {
    const then = new Date(at)
    then.setHours(0, 0, 0, 0)
    const today = new Date(now)
    today.setHours(0, 0, 0, 0)
    return Math.round((today.getTime() - then.getTime()) / DAY)
}

/** "Tuesday" within the past week, else "Dec 20". */
export function dayName(at: string, now: Date): string {
    return daysSince(at, now) < 7 ? weekday.format(new Date(at)) : shortDate.format(new Date(at))
}

/** "https://www.lolablankets.com/x" gives "lolablankets.com"; null if it isn't a URL. */
export function host(url: string): string | null {
    try {
        return new URL(url).hostname.replace(/^www\./, '')
    } catch {
        return null
    }
}

/** The shop's own domain from its product link, rather than its .myshopify.com address. */
export function shopDomain(item: WatchedItem): string {
    return host(item.productUrl) ?? item.storeDomain
}
