import { use, useEffect, useRef, useState } from 'react'
import type { MouseEvent, SyntheticEvent } from 'react'
import { XIcon } from '@phosphor-icons/react'
import type { PricePoint, WatchedItem } from '../types'
import { describeError, getPriceHistory } from '../api'
import { FeaturesContext } from '../account/features'
import { dateTime, money, shopDomain, shortDate } from '../format'
import { currentPrice, isAtTarget, statusLine, usesCode } from './itemStatus'
import BuyLink from './BuyLink'
import { Button } from '../ui/Button'
import { Collapse } from '../ui/Collapse'
import { DisplayPrice } from '../ui/DisplayPrice'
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
import { extremes, priceMoves, trendTitle } from './priceHistory'
import type { PriceMove } from './priceHistory'
import './ItemDetails.css'

const CHANGES_PREVIEW_COUNT = 5

type Props = {
    item: WatchedItem
    onClose: () => void
    onUpdateTarget: (id: number, newTarget: number) => Promise<void>
    onItemChange: (item: WatchedItem) => void
    onRemove: (id: number) => Promise<void>
}

type ChangeRow = {
    at: string
    price: number
    note: string
    drop: boolean
}

// Newest first, ending with the first check.
function changeRows(points: PricePoint[], moves: PriceMove[]): ChangeRow[] {
    if (points.length === 0) return []
    const rows = moves.toReversed().map((move) => ({
        at: move.at,
        price: move.to,
        note: `${move.to < move.from ? '−' : '+'}${money.format(Math.abs(move.to - move.from))}`,
        drop: move.to < move.from,
    }))
    return [...rows, { at: points[0].checkedAt, price: points[0].price, note: 'Started tracking', drop: false }]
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

    const price = currentPrice(item)
    const loading = !failed && points === null
    const moves = points ? priceMoves(points) : []
    const lastMove = moves.at(-1)
    const range = points ? extremes(points) : null
    const changes = points ? changeRows(points, moves) : []
    const hiddenChangeCount = changes.length - CHANGES_PREVIEW_COUNT
    const renderChange = (row: ChangeRow) => (
        <li key={row.at}>
            <span className="details__change-date">{dateTime.format(new Date(row.at))}</span>
            <span className="details__change-price">{money.format(row.price)}</span>
            <span className={row.drop ? 'details__delta details__delta--down' : 'details__delta'}>{row.note}</span>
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
                        icon={<XIcon size={18} />}
                        onClick={close}
                    />
                </header>

                <section className="details__price" aria-label="Price">
                    <div className="details__now">
                        {price !== null && (
                            <DisplayPrice
                                value={price}
                                className={isAtTarget(item) ? 'details__big details__big--deal' : 'details__big'}
                            />
                        )}
                        {usesCode(item) && item.lastPrice !== null && (
                            <p className="details__note">{money.format(item.lastPrice)} without {item.bestCode}</p>
                        )}
                        {lastMove && (
                            <p className="details__note">
                                Was {money.format(lastMove.from)} until {shortDate.format(new Date(lastMove.at))}.
                            </p>
                        )}
                        <p className="details__status">{statusLine(item)}</p>
                    </div>
                    <div className="details__target">
                        <span className="details__label">Target</span>
                        <TargetPriceEditor
                            value={item.targetPrice}
                            onSave={(newTarget) => onUpdateTarget(item.id, newTarget)}
                        />
                    </div>
                </section>

                <section className="details__section">
                    <div className="details__section-heading">
                        <h3>{points && points.length >= 2 ? trendTitle(points) : 'Price history'}</h3>
                        {points && points.length > 0 && (
                            <span className="details__sub">
                                {points.length} {points.length === 1 ? 'check' : 'checks'}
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
                    {range && range.lowest.price !== range.highest.price && (
                        <p className="details__sub">
                            Lowest {money.format(range.lowest.price)} on {shortDate.format(new Date(range.lowest.checkedAt))}.
                            Highest {money.format(range.highest.price)} on {shortDate.format(new Date(range.highest.checkedAt))}.
                        </p>
                    )}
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
                                onClick={() => setShowAllChanges((shown) => !shown)}
                                aria-expanded={showAllChanges}
                            >
                                {showAllChanges ? 'Show fewer' : `Show all ${changes.length} changes`}
                            </Button>
                        )}
                        {moves.length === 0 && (
                            <p className="details__sub">Holding steady so far: no price changes since tracking started.</p>
                        )}
                    </section>
                )}

                {storeEmails && supportsCodes(item) && <StoreEmails item={item} />}

                {supportsCodes(item) && <PromoCodes item={item} onItemChange={onItemChange} />}

                <footer className="details__footer">
                    {confirmingRemove ? (
                        <Notice
                            tone="note"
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
