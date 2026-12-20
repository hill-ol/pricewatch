import type { WatchedItem } from './types'

export const money = new Intl.NumberFormat('en-US', {
    style: 'currency',
    currency: 'USD',
    minimumFractionDigits: 0,
    maximumFractionDigits: 2,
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
