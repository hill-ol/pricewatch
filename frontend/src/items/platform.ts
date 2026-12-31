import type { WatchedItem } from '../types'

type Platform = WatchedItem['platform']

/** A Record, so a new platform fails the build until it's added here. */
const PLATFORMS: Record<Platform, { codes: boolean; refLabel: string }> = {
    SHOPIFY: { codes: true, refLabel: 'Variant' },
    WOOCOMMERCE: { codes: false, refLabel: 'Product' },
}

export function supportsCodes(item: WatchedItem): boolean {
    return PLATFORMS[item.platform].codes
}

/** Shopify refs are gids, so only the last part is shown. */
export function productLabel(item: WatchedItem): string {
    return `${PLATFORMS[item.platform].refLabel} #${item.productRef.split('/').pop()}`
}
