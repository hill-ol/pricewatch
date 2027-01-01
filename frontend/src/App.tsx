import { useCallback, useEffect, useState } from 'react'
import type { Me, NewItem, WatchedItem } from './types'
import { ApiError, createItem, deleteItem, getItems, updateTargetPrice } from './api'
import { FeaturesContext, featuresFor } from './account/features'
import InvitePanel from './account/InvitePanel'
import Header from './front/Header'
import AddItemForm from './front/AddItemForm'
import AlsoWatching from './front/AlsoWatching'
import FrontPageSkeleton from './front/FrontPageSkeleton'
import ItemDetails from './details/ItemDetails'
import LeadStory from './front/LeadStory'
import Notes from './front/Notes'
import { recordVisit } from './front/lastVisit'
import { isAtTarget, orderWatchlist } from './items/itemStatus'
import { Button } from './ui/Button'
import { Notice } from './ui/Notice'
import './App.css'

type LoadStatus = 'loading' | 'error' | 'ready'

type Props = {
    me: Me
    onSignOut: () => Promise<void>
}

function App({ me, onSignOut }: Props) {
    const [items, setItems] = useState<WatchedItem[]>([])
    const [status, setStatus] = useState<LoadStatus>('loading')
    const [selectedId, setSelectedId] = useState<number | null>(null)
    const [sinceLastVisit, setSinceLastVisit] = useState<string | null>(null)

    const loadItems = useCallback(() => {
        return getItems()
            .then((loaded) => {
                setItems(loaded)
                setSinceLastVisit(recordVisit(me.email, loaded))
                setStatus('ready')
            })
            .catch(() => setStatus('error'))
    }, [me.email])

    useEffect(() => {
        loadItems()
    }, [loadItems])

    function handleRetry() {
        setStatus('loading')
        loadItems()
    }

    async function handleAdd(newItem: NewItem) {
        const created = await createItem(newItem)
        setItems((prev) => [...prev, created])
    }

    async function handleUpdateTarget(id: number, targetPrice: number) {
        const updated = await updateTargetPrice(id, targetPrice)
        setItems((prev) => prev.map((item) => (item.id === id ? updated : item)))
    }

    function handleItemChange(updated: WatchedItem) {
        setItems((prev) => prev.map((item) => (item.id === updated.id ? updated : item)))
    }

    async function handleDelete(id: number) {
        try {
            await deleteItem(id)
        } catch (err) {
            // A 404 means it's already gone (e.g. removed in another tab), which is what we wanted.
            if (!(err instanceof ApiError && err.status === 404)) throw err
        }
        setItems((prev) => prev.filter((item) => item.id !== id))
    }

    const ordered = orderWatchlist(items)
    const [lead, ...rest] = ordered
    const dealCount = items.filter(isAtTarget).length
    const selectedItem = items.find((item) => item.id === selectedId)

    function renderFront() {
        if (status === 'loading') return <FrontPageSkeleton />
        if (status === 'error') {
            return (
                <div className="front__message" role="alert">
                    <h2>Couldn't load your watchlist</h2>
                    <p>Check your connection, then try again.</p>
                    <Button variant="secondary" onClick={handleRetry}>
                        Try again
                    </Button>
                </div>
            )
        }
        if (!lead) {
            return (
                <div className="front__message">
                    <h2>Nothing on your watchlist yet</h2>
                    <p>Paste a product link above and we'll keep an eye on the price for you.</p>
                </div>
            )
        }
        return (
            <>
                <LeadStory item={lead} onOpen={setSelectedId} />
                <aside className="front__side">
                    <AlsoWatching items={rest} onOpen={setSelectedId} />
                    <Notes items={ordered} onOpen={setSelectedId} />
                </aside>
            </>
        )
    }

    return (
        <FeaturesContext value={featuresFor(me)}>
            <Header
                me={me}
                onSignOut={onSignOut}
                dealCount={dealCount}
                watchingCount={items.length}
                sinceLastVisit={sinceLastVisit}
                loading={status === 'loading'}
            />
            {me.demo && (
                <div className="demo-banner">
                    <Notice tone="note">
                        You're in a demo with sample items. Store links are off, no emails are sent, and the
                        account is deleted a day after it started.
                    </Notice>
                </div>
            )}
            <main className="page">
                <AddItemForm onAdd={handleAdd} />
                <div className="front" aria-busy={status === 'loading'}>
                    {renderFront()}
                </div>
                {me.admin && <InvitePanel />}
            </main>
            {selectedItem && (
                <ItemDetails
                    key={selectedItem.id}
                    item={selectedItem}
                    onClose={() => setSelectedId(null)}
                    onUpdateTarget={handleUpdateTarget}
                    onItemChange={handleItemChange}
                    onRemove={handleDelete}
                />
            )}
        </FeaturesContext>
    )
}

export default App