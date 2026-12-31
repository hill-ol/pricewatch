import { use } from 'react'
import { Button, ButtonLink } from '../ui/Button'
import { FeaturesContext } from '../account/features'

type Props = {
    url: string
    /** A working discount code. The link applies it for the shopper before opening the product. */
    code?: string | null
    className?: string
}

// Shopify's /discount/<code> path saves the code in the shopper's session, then redirects to the
// `redirect` path on the same store, so the code is already applied at checkout.
function discountUrl(productUrl: string, code: string): string {
    const url = new URL(productUrl)
    const product = url.pathname + url.search
    return `${url.origin}/discount/${encodeURIComponent(code)}?redirect=${encodeURIComponent(product)}`
}

// Primary "Purchase" call to action, shown wherever an item has hit its target price.
// Stops click propagation so it can sit inside clickable containers like the front page rows.
function BuyLink({ url, code, className }: Props) {
    const label = code ? `Purchase with ${code}` : 'Purchase'
    if (!use(FeaturesContext).storeLinks) {
        return (
            <Button className={className} disabled title="Store links are off in the demo">
                {label}
            </Button>
        )
    }
    return (
        <ButtonLink
            className={className}
            href={code ? discountUrl(url, code) : url}
            target="_blank"
            rel="noreferrer"
            onClick={(event) => event.stopPropagation()}
        >
            {label}
        </ButtonLink>
    )
}

export default BuyLink