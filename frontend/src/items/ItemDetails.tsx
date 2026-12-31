import { use, useEffect, useRef, useState } from 'react'
import type { MouseEvent, SyntheticEvent } from 'react'
import { ArrowDownIcon, ArrowUpIcon, CaretDownIcon, CaretUpIcon, XIcon } from '@phosphor-icons/react'
import type { PricePoint, WatchedItem } from '../types'
import { describeError, getPriceHistory } from '../api'
import { FeaturesContext } from '../account/features'
import { dateTime, money, shopDomain, shortDate } from '../format'
import { currentPrice, isAtTarget, usesCode } from './itemStatus'
import BuyLink from './BuyLink'
import { Button } from '../ui/Button'
import { Collapse } from '../ui/Collapse'
import { Card } from '../ui/Card'
import { IconButton } from '../ui/IconButton'
import { Notice } from '../ui/Notice'
import { Skeleton } from '../ui/Skeleton'
import { EXIT_DURATION_MS, prefersReducedMotion } from '../ui/motion'
import PriceChart from './PriceChart'
import PromoCodes from './PromoCodes'
import StoreEmails from './StoreEmails'
import ProductLink from './ProductLink'
import { productLabel, supportsCodes } from './platform'
import TargetPriceEditor from './TargetPriceEditor'
import './ItemDetails.css'

const CHANGES_PREVIEW_COUNT = 5

type Props = {
    item: WatchedItem
    onClose: () => void
    onUpdateTarget: (id: number, newTarget: number) => Promise<void>
    onItemChange: (item: WatchedItem) => void
    onRemove: (id: number) => Promise<void>
}

type PriceChange = {
    point: PricePoint
    delta: number | null
}

function priceChanges(points: PricePoint[]): PriceChange[] {
    const changes: PriceChange[] = []
    points.forEach((point, i) => {
        if (i === 0) {
            changes.push({ point, delta: null })
        } else if (point.price !== points[i - 1].price) {
            changes.push({ point, delta: point.price - points[i - 1].price })
        }
    })
    return changes.reverse()
}

/** Placeholder for a stat value and its date while the history loads. */
function StatSkeleton() {
    return (
        <>
            <Skeleton width={72} height={26} />
            <Skeleton width={44} height={12} />
        </>
    )
}

function ItemDetails({ item, onClose, onUpdateTarget, onItemChange, onRemove }: Props) {
    const { storeEmails } = use(FeaturesContext)
    const dialogRef = useRef<HTMLDialogElement>(null)
    const [points, setPoints] = useState<PricePoint[] | null>(null)
    const [failed, setFailed] = useState(false)
    const [showAllChanges, setShowAllChanges] = useState(false)
    const [confirmingRemove, setConfirmingRemove] = useState(false)
    const [removing, setRemoving] = useState(false)
    const [removeError, setRemoveError] = useState<string | null>(null)

    async function remove() {
        setRemoving(true)
        setRemoveError(null)
        try {
            await onRemove(item.id)
        } catch (err) {
            setRemoveError(describeError(err, 'Could not remove this item. Try again.'))
            setRemoving(false)
        }
    }

    useEffect(() => {
        const dialog = dialogRef.current
        dialog?.showModal()
        // Focus the dialog itself so the first link doesn't open with a focus ring.
        dialog?.focus()
    }, [])

    useEffect(() => {
        getPriceHistory(item.id)
            .then(setPoints)
            .catch(() => setFailed(true))
    }, [item.id])

    // Closing plays the exit animation first, then really closes the dialog (which unmounts it).
    // A timer, not animationend, decides when: it still fires if the animation is skipped or throttled.
    const [closing, setClosing] = useState(false)
    const closeTimer = useRef<number | undefined>(undefined)
    useEffect(() => () => window.clearTimeout(closeTimer.current), [])

    // Close the dialog and tell the parent right away. The dialog's own "close" event can arrive
    // hundreds of milliseconds later, which would leave an invisible dialog mounted in the meantime.
    function finishClosing() {
        dialogRef.current?.close()
        onClose()
    }

    function close() {
        if (!dialogRef.current || closing) return
        if (prefersReducedMotion()) {
            finishClosing()
            return
        }
        setClosing(true)
        closeTimer.current = window.setTimeout(finishClosing, EXIT_DURATION_MS)
    }

    function handleCancel(event: SyntheticEvent<HTMLDialogElement>) {
        // Esc would close the dialog instantly; animate it out like the other ways of closing.
        event.preventDefault()
        close()
    }

    function handleBackdropClick(event: MouseEvent<HTMLDialogElement>) {
        if (event.target === event.currentTarget) close()
    }

    const lowest = points?.length ? points.reduce((a, b) => (b.price < a.price ? b : a)) : null
    const highest = points?.length ? points.reduce((a, b) => (b.price > a.price ? b : a)) : null
    const loading = !failed && points === null
    const changes = points ? priceChanges(points) : []
    const hiddenChangeCount = changes.length - CHANGES_PREVIEW_COUNT
    // One row of the price changes list; the first few always show, the rest expand with "Show all".
    const renderChange = ({ point, delta }: PriceChange) => (
        <li key={point.checkedAt}>
            <span className="details__change-date">{dateTime.format(new Date(point.checkedAt))}</span>
            <span className="details__change-price">{money.format(point.price)}</span>
            {delta === null ? (
                <span className="details__delta">Started tracking</span>
            ) : (
                <span className={`details__delta ${delta < 0 ? 'details__delta--down' : ''}`}>
                    {delta < 0 ? <ArrowDownIcon size={12} /> : <ArrowUpIcon size={12} />}
                    {money.format(Math.abs(delta))}
                </span>
            )}
        </li>
    )

    return (
        <dialog
            ref={dialogRef}
            className={closing ? 'details details--closing' : 'details'}
            tabIndex={-1}
            aria-labelledby="details-title"
            onClose={onClose}
            onCancel={handleCancel}
            onClick={handleBackdropClick}
        >
            <div className="details__body">
                <header className="details__header">
                    <div>
                        <h2 id="details-title" className="details__title">
                            <ProductLink url={item.productUrl} name={item.name} />
                        </h2>
                        <div className="details__meta">
                            <span className="details__store">{shopDomain(item)}</span>
                            <span>{productLabel(item)}</span>
                        </div>
                    </div>
                    <IconButton
                        label="Close"
                        size="md"
                        className="details__close"
                        icon={<XIcon size={20} />}
                        onClick={close}
                    />
                </header>

                <div className="details__stats">
                    <Card variant="inset" className="details__stat">
                        <span className="details__label">Current</span>
                        <span className={isAtTarget(item) ? 'details__value details__value--accent' : 'details__value'}>
                            {item.lastPrice === null ? '—' : money.format(item.lastPrice)}
                        </span>
                        {usesCode(item) && (
                            <span className="details__sub">
                                {money.format(currentPrice(item) ?? 0)} with {item.bestCode}
                            </span>
                        )}
                    </Card>
                    <Card variant="inset" className="details__stat">
                        <span className="details__label">Target</span>
                        <TargetPriceEditor
                            value={item.targetPrice}
                            onSave={(newTarget) => onUpdateTarget(item.id, newTarget)}
                        />
                    </Card>
                    <Card variant="inset" className="details__stat">
                        <span className="details__label">Lowest seen</span>
                        {loading ? (
                            <StatSkeleton />
                        ) : (
                            <>
                                <span className="details__value">{lowest ? money.format(lowest.price) : '—'}</span>
                                {lowest && <span className="details__sub">{shortDate.format(new Date(lowest.checkedAt))}</span>}
                            </>
                        )}
                    </Card>
                    <Card variant="inset" className="details__stat">
                        <span className="details__label">Highest seen</span>
                        {loading ? (
                            <StatSkeleton />
                        ) : (
                            <>
                                <span className="details__value">{highest ? money.format(highest.price) : '—'}</span>
                                {highest && <span className="details__sub">{shortDate.format(new Date(highest.checkedAt))}</span>}
                            </>
                        )}
                    </Card>
                </div>

                <section className="details__section">
                    <div className="details__section-heading">
                        <h3>Price history</h3>
                        {points && points.length > 0 && (
                            <span className="details__sub">
                                {points.length} checks since {shortDate.format(new Date(points[0].checkedAt))}
                            </span>
                        )}
                    </div>
                    {failed && <p className="details__empty">Couldn't load price history.</p>}
                    {loading && (
                        <div aria-busy="true">
                            <span className="visually-hidden" role="status">Loading price history…</span>
                            {/* Same proportions as PriceChart (600 × 220), so nothing jumps when it loads. */}
                            <Skeleton height="auto" className="details__chart-skeleton" />
                        </div>
                    )}
                    {points && points.length < 2 && (
                        <p className="details__empty">The chart fills in after a couple of price checks. Check back soon.</p>
                    )}
                    {points && points.length >= 2 && <PriceChart points={points} targetPrice={item.targetPrice} />}
                </section>

                {changes.length > 0 && (
                    <section className="details__section">
                        <h3>Price changes</h3>
                        <ul className="details__changes">
                            {changes.slice(0, CHANGES_PREVIEW_COUNT).map(renderChange)}
                        </ul>
                        <Collapse open={showAllChanges} className="details__more-collapse">
                            <ul className="details__changes details__changes--more">
                                {changes.slice(CHANGES_PREVIEW_COUNT).map(renderChange)}
                            </ul>
                        </Collapse>
                        {hiddenChangeCount > 0 && (
                            <Button
                                variant="ghost"
                                size="sm"
                                className="details__show-all"
                                iconEnd={showAllChanges ? <CaretUpIcon size={16} /> : <CaretDownIcon size={16} />}
                                onClick={() => setShowAllChanges((shown) => !shown)}
                                aria-expanded={showAllChanges}
                            >
                                {showAllChanges ? 'Show fewer' : `Show all ${changes.length} changes`}
                            </Button>
                        )}
                        {changes.length === 1 && (
                            <p className="details__sub">Holding steady so far: no price changes since tracking started.</p>
                        )}
                    </section>
                )}

                {storeEmails && supportsCodes(item) && <StoreEmails item={item} />}

                {supportsCodes(item) && <PromoCodes item={item} onItemChange={onItemChange} />}

                <footer className="details__footer">
                    {confirmingRemove ? (
                        <Notice
                            tone="accent"
                            role="alertdialog"
                            aria-label={`Confirm removing ${item.name}`}
                            className="details__confirm"
                            actions={
                                <>
                                    <Button variant="secondary" size="sm" onClick={() => setConfirmingRemove(false)} autoFocus>
                                        Cancel
                                    </Button>
                                    <Button size="sm" busy={removing} onClick={remove}>
                                        Remove
                                    </Button>
                                </>
                            }
                        >
                            Remove this item? Its price history will be deleted too.
                        </Notice>
                    ) : (
                        <Button variant="subtle" onClick={() => setConfirmingRemove(true)}>
                            Remove from watchlist
                        </Button>
                    )}
                    {isAtTarget(item) && (
                        <BuyLink url={item.productUrl} code={usesCode(item) ? item.bestCode : null} />
                    )}
                    {removeError && (
                        <Notice tone="danger" variant="inline" className="details__confirm">
                            {removeError}
                        </Notice>
                    )}
                </footer>
            </div>
        </dialog>
    )
}

export default ItemDetails
