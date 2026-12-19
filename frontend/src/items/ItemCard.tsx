import { useState } from 'react'
import type { MouseEvent } from 'react'
import type { WatchedItem } from '../types'
import { money } from '../format'
import { itemStatus } from './itemStatus'
import type { ItemStatus } from './itemStatus'
import BuyLink from './BuyLink'
import { Badge } from '../ui/Badge'
import type { BadgeTone } from '../ui/Badge'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { IconButton } from '../ui/IconButton'
import { Notice } from '../ui/Notice'
// Imported after the ui components so this file's modifiers (e.g. .item-card--at-target) win ties.
import './ItemCard.css'
import { ArrowDownIcon, TrashIcon } from '@phosphor-icons/react'
import ProductLink from './ProductLink'

type Props = {
    item: WatchedItem
    onOpen: (id: number) => void
    onDelete: (id: number) => void
}

const STATUS_TONE: Record<ItemStatus, BadgeTone> = {
    pending: 'pending',
    watching: 'watching',
    'at-target': 'accent',
}

function stop(event: MouseEvent) {
    event.stopPropagation()
}

function ItemCard({ item, onOpen, onDelete }: Props) {
    const [confirmingRemove, setConfirmingRemove] = useState(false)
    const { lastPrice, targetPrice } = item
    const status = itemStatus(item)
    const variantNumber = item.variantId.split('/').pop()

    let badgeText = 'Pending first check'
    if (status === 'at-target') badgeText = item.alerted ? 'Alert sent' : 'At target, email not sent'
    if (status === 'watching' && lastPrice !== null) {
        badgeText = `Watching (needs ${money.format(lastPrice - targetPrice)} drop)`
    }

    return (
        <Card as="article" interactive className={`item-card item-card--${status}`} onClick={() => onOpen(item.id)}>
            <div className="item-card__top">
                <Badge tone={STATUS_TONE[status]}>{badgeText}</Badge>
                {!confirmingRemove && (
                    <IconButton
                        label={`Remove ${item.name}`}
                        title="Remove"
                        icon={<TrashIcon size={16} />}
                        onClick={(event) => {
                            stop(event)
                            setConfirmingRemove(true)
                        }}
                    />
                )}
            </div>

            {confirmingRemove && (
                <Notice
                    tone="accent"
                    className="item-card__confirm"
                    role="alertdialog"
                    aria-label={`Confirm removing ${item.name}`}
                    onClick={stop}
                    onKeyDown={(event) => {
                        if (event.key === 'Escape') setConfirmingRemove(false)
                    }}
                    actions={
                        <>
                            <Button variant="secondary" size="sm" onClick={() => setConfirmingRemove(false)} autoFocus>
                                Cancel
                            </Button>
                            <Button size="sm" onClick={() => onDelete(item.id)}>
                                Remove
                            </Button>
                        </>
                    }
                >
                    Remove this item? Its price history will be deleted too.
                </Notice>
            )}

            <ProductLink url={item.productUrl} name={item.name} className="item-card__name" />

            <div className="item-card__meta">
                <span className="item-card__store">{item.storeDomain}</span>
                <span>Variant #{variantNumber}</span>
            </div>

            <Card variant="inset" className="item-card__prices">
                <div className="item-card__price">
                    <span className="item-card__label">Current price</span>
                    {lastPrice === null ? (
                        <span className="item-card__value item-card__value--empty">Not checked yet</span>
                    ) : (
                        <span className="item-card__value">{money.format(lastPrice)}</span>
                    )}
                    {status === 'at-target' && lastPrice !== null && (
                        <Badge
                            tone="accent"
                            variant="solid"
                            className="item-card__drop"
                            icon={lastPrice < targetPrice ? <ArrowDownIcon size={12} /> : undefined}
                        >
                            {lastPrice < targetPrice
                                ? `${money.format(targetPrice - lastPrice)} below target`
                                : 'At your target'}
                        </Badge>
                    )}
                </div>

                <div className="item-card__price">
                    <span className="item-card__label">Your target</span>
                    <span className="item-card__value item-card__value--target">{money.format(targetPrice)}</span>
                </div>

                {status === 'at-target' && (
                    <BuyLink url={item.productUrl} className="item-card__buy" />
                )}
            </Card>

            <Button
                variant="ghost"
                size="sm"
                className="item-card__details"
                onClick={(event) => {
                    stop(event)
                    onOpen(item.id)
                }}
            >
                Price history
            </Button>
        </Card>
    )
}

export default ItemCard
