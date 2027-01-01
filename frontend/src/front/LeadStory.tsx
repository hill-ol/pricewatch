import type { MouseEvent } from 'react'
import type { WatchedItem } from '../types'
import { money, shopDomain } from '../format'
import { DisplayPrice } from '../ui/DisplayPrice'
import BuyLink from '../items/BuyLink'
import { currentPrice, isAtTarget, statusLine, usesCode } from '../items/itemStatus'
import { TargetRuler } from './TargetRuler'
import './LeadStory.css'

type Props = {
    item: WatchedItem
    onOpen: (id: number) => void
}

function kicker(item: WatchedItem): string {
    if (isAtTarget(item)) return 'The deal today'
    return currentPrice(item) === null ? 'Waiting on the first check' : 'Closest to your target'
}

function LeadStory({ item, onOpen }: Props) {
    const price = currentPrice(item)
    const deal = isAtTarget(item)
    const open = (event: MouseEvent) => {
        event.stopPropagation()
        onOpen(item.id)
    }

    return (
        <article className={deal ? 'lead lead--deal' : 'lead'} onClick={() => onOpen(item.id)}>
            <p className="lead__kicker">{kicker(item)}</p>
            <h2 className="lead__name">
                <button type="button" className="lead__open" onClick={open}>
                    {item.name}
                </button>
            </h2>
            <p className="lead__muted">{shopDomain(item)}</p>
            {price !== null && <DisplayPrice value={price} className="lead__price" />}
            <p className="lead__muted">
                Target {money.format(item.targetPrice)}
                {usesCode(item) && item.lastPrice !== null && `. ${money.format(item.lastPrice)} without ${item.bestCode}.`}
            </p>
            <p className="lead__status">{statusLine(item)}</p>
            {price !== null && (
                <TargetRuler start={item.firstPrice ?? price} current={price} target={item.targetPrice} />
            )}
            {deal && <BuyLink url={item.productUrl} code={usesCode(item) ? item.bestCode : null} className="lead__buy" />}
        </article>
    )
}

export default LeadStory