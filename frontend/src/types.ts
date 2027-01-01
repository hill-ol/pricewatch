export type WatchedItem = {
    id: number
    name: string
    productUrl: string
    platform: 'SHOPIFY' | 'WOOCOMMERCE'
    storeDomain: string
    productRef: string
    targetPrice: number
    firstPrice: number | null
    lastPrice: number | null
    alerted: boolean
    bestCode: string | null
    bestCodePrice: number | null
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
    /** Only this Google account can use this account */
    email: string | null
    status: InviteStatus
    createdAt: string
    expiresAt: string
    usedByEmail: string | null
    usedAt: string | null
}