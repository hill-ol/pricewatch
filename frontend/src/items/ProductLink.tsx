import { use } from 'react'
import { FeaturesContext } from '../account/features'
import './ProductLink.css'

type Props = {
    url: string
    name: string
    className?: string
}

// Item name that links out to the product page, used as the title on the card and in the details modal.
// Stops click propagation so it can sit inside clickable containers like ItemCard.
// A soft underline marks it as a link (the typography rules rule out an arrow after links).
function ProductLink({ url, name, className = '' }: Props) {
    if (!use(FeaturesContext).storeLinks) return <span className={className}>{name}</span>
    return (
        <a
            className={`product-link ${className}`.trim()}
            href={url}
            target="_blank"
            rel="noreferrer"
            onClick={(event) => event.stopPropagation()}
        >
            {name}
        </a>
    )
}

export default ProductLink
