import { use, useCallback, useEffect, useState } from 'react'
import type { MouseEvent } from 'react'
import type { WatchedItem } from '../types'
import { FeaturesContext } from '../account/features'
import { money, shopDomain } from '../format'
import { celebrationKey, hasCelebrated, markCelebrated } from './celebrations'
import { currentPrice, itemStatus, usesCode } from './itemStatus'
import type { ItemStatus } from './itemStatus'
import BuyLink from './BuyLink'
import { Badge } from '../ui/Badge'
import type { BadgeTone } from '../ui/Badge'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { Collapse } from '../ui/Collapse'
import { Confetti } from '../ui/Confetti'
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
    const { emailAlerts } = use(FeaturesContext)
    const [confirmingRemove, setConfirmingRemove] = useState(false)
    const { lastPrice, targetPrice } = item
    const price = currentPrice(item)
    const withCode = usesCode(item)
    const status = itemStatus(item)
    const variantNumber = item.productRef.split('/').pop()

    // Celebrate once per drop: when this card reaches its target at a price it hasn't celebrated yet.
    // The "adjust state while rendering" pattern reacts to the key changing without an extra effect pass.
    const dropKey = status === 'at-target' && price !== null ? celebrationKey(item.id, price) : null
    const [seenDropKey, setSeenDropKey] = useState<string | null>(null)
    const [celebrating, setCelebrating] = useState<string | null>(null)
    if (dropKey !== seenDropKey) {
        setSeenDropKey(dropKey)
        if (dropKey && !hasCelebrated(dropKey)) setCelebrating(dropKey)
    }
    useEffect(() => {
        if (celebrating) markCelebrated(celebrating)
    }, [celebrating])
    const endCelebration = useCallback(() => setCelebrating(null), [])

    let badgeText = 'First check on its way'
    if (status === 'at-target') {
        if (!emailAlerts) badgeText = 'At your price'
        else badgeText = item.alerted ? 'Deal alert sent!' : 'At your price (email not sent)'
    }
    if (status === 'watching' && price !== null) {
        badgeText = `Watching: ${money.format(price - targetPrice)} to go`
    }

    const classes = ['item-card', `item-card--${status}`, celebrating && 'item-card--celebrating'].filter(Boolean).join(' ')

    return (
        <Card as="article" interactive className={classes} onClick={() => onOpen(item.id)}>
            {celebrating && <Confetti onDone={endCelebration} />}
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

            <Collapse open={confirmingRemove} className="item-card__confirm-collapse">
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
            </Collapse>

            <ProductLink url={item.productUrl} name={item.name} className="item-card__name" />

            <div className="item-card__meta">
                <span className="item-card__store">{shopDomain(item)}</span>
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
                    {withCode && price !== null && (
                        <span className="item-card__code">
                            {money.format(price)} with {item.bestCode}
                        </span>
                    )}
                    {status === 'at-target' && price !== null && (
                        <Badge
                            tone="accent"
                            variant="solid"
                            className="item-card__drop"
                            icon={price < targetPrice ? <ArrowDownIcon size={12} /> : undefined}
                        >
                            {price < targetPrice
                                ? `${money.format(targetPrice - price)} below target`
                                : 'At your target'}
                        </Badge>
                    )}
                </div>

                <div className="item-card__price">
                    <span className="item-card__label">Your target</span>
                    <span className="item-card__value item-card__value--target">{money.format(targetPrice)}</span>
                </div>

                {status === 'at-target' && (
                    <BuyLink url={item.productUrl} code={withCode ? item.bestCode : null} className="item-card__buy" />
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
