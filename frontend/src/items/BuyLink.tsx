import { ButtonLink } from '../ui/Button'

type Props = {
    url: string
    className?: string
}

// Primary "Purchase" call to action, shown wherever an item has hit its target price.
// Stops click propagation so it can sit inside clickable containers like ItemCard.
function BuyLink({ url, className }: Props) {
    return (
        <ButtonLink
            className={className}
            href={url}
            target="_blank"
            rel="noreferrer"
            onClick={(event) => event.stopPropagation()}
        >
            Purchase
        </ButtonLink>
    )
}

export default BuyLink
