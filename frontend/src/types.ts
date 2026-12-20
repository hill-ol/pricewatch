export type WatchedItem = {
    id: number
    name: string
    productUrl: string
    storeDomain: string
    variantId: string
    targetPrice: number
    lastPrice: number | null
    alerted: boolean
    /** Cheapest working discount code, and the price with it. Null when none works. */
    bestCode: string | null
    bestCodePrice: number | null
    /** What you'd pay now: the price with the best code when lower, otherwise lastPrice. */
    effectivePrice: number | null
}

export type PromoCodeStatus = 'VALID' | 'NOT_APPLICABLE' | 'INVALID' | 'EXPIRED'

export type PromoCode = {
    id: number
    code: string
    status: PromoCodeStatus
    discountedPrice: number | null
    checkedAt: string
}

export type PricePoint = {
    price: number
    checkedAt: string
}

export type NewItem = {
    name: string
    productUrl: string
    storeDomain: string
    variantId: string
    targetPrice: number
}