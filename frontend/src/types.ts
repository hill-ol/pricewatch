export type WatchedItem = {
    id: number
    name: string
    productUrl: string
    platform: 'SHOPIFY' | 'WOOCOMMERCE'
    storeDomain: string
    productRef: string
    targetPrice: number
    /** The first price ever seen, where the ruler starts. Null before the first check. */
    firstPrice: number | null
    lastPrice: number | null
    alerted: boolean
    /** Cheapest working discount code, and the price with it. Null when none works. */
    bestCode: string | null
    bestCodePrice: number | null
    /** What you'd pay now: the price with the best code when lower, otherwise lastPrice. */
    effectivePrice: number | null
}

export type PromoCodeStatus = 'VALID' | 'NOT_APPLICABLE' | 'INVALID' | 'EXPIRED'

export type PromoCodeSource = 'MANUAL' | 'EMAIL'

/** A store's email address and latest email. */
export type StoreEmail = {
    /** False without Gmail settings on the backend. */
    enabled: boolean
    address: string | null
    lastEmailAt: string | null
    lastSubject: string | null
    /** Set while the latest email asks you to confirm. */
    confirmLink: string | null
}

export type PromoCode = {
    id: number
    code: string
    status: PromoCodeStatus
    source: PromoCodeSource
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
    targetPrice: number
}

/** GET /me */
export type Me = {
    name: string | null
    email: string
    pictureUrl: string | null
    admin: boolean
    /** A throwaway demo account, deleted a day after it started. */
    demo: boolean
}

export type InviteStatus = 'OPEN' | 'USED' | 'EXPIRED'

export type Invite = {
    id: number
    /** Only this Google account can use the link; null means anyone with it. */
    email: string | null
    status: InviteStatus
    createdAt: string
    expiresAt: string
    usedByEmail: string | null
    usedAt: string | null
}
