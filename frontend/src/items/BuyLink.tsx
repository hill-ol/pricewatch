import { ButtonLink } from '../ui/Button'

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
// Stops click propagation so it can sit inside clickable containers like ItemCard.
function BuyLink({ url, code, className }: Props) {
    return (
        <ButtonLink
            className={className}
            href={code ? discountUrl(url, code) : url}
            target="_blank"
            rel="noreferrer"
            onClick={(event) => event.stopPropagation()}
        >
            {code ? `Purchase with ${code}` : 'Purchase'}
        </ButtonLink>
    )
}

export default BuyLink
