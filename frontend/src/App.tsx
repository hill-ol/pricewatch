import { useEffect, useState } from 'react'
import type { Me, NewItem, WatchedItem } from './types'
import { ApiError, createItem, deleteItem, describeError, getItems, updateTargetPrice } from './api'
import { FeaturesContext, featuresFor } from './account/features'
import InvitePanel from './account/InvitePanel'
import Header from './components/Header'
import AddItemForm from './components/AddItemForm'
import ItemCard from './items/ItemCard'
import ItemCardSkeleton from './items/ItemCardSkeleton'
import ItemDetails from './items/ItemDetails'
import { isAtTarget } from './items/itemStatus'
import { Button } from './ui/Button'
import { Card } from './ui/Card'
import { Notice } from './ui/Notice'
import './App.css'
import { PackageIcon, WarningCircleIcon } from '@phosphor-icons/react'

type LoadStatus = 'loading' | 'error' | 'ready'

type Props = {
  me: Me
  onSignOut: () => Promise<void>
}

function App({ me, onSignOut }: Props) {
  const [items, setItems] = useState<WatchedItem[]>([])
  const [status, setStatus] = useState<LoadStatus>('loading')
  const [notice, setNotice] = useState<string | null>(null)
  const [selectedId, setSelectedId] = useState<number | null>(null)

  function loadItems() {
    return getItems()
        .then((loaded) => {
          setItems(loaded)
          setStatus('ready')
        })
        .catch(() => setStatus('error'))
  }

  useEffect(() => {
    loadItems()
  }, [])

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
    setNotice(null)
    const removeFromList = () => setItems((prev) => prev.filter((item) => item.id !== id))
    try {
      await deleteItem(id)
      removeFromList()
    } catch (err) {
      if (err instanceof ApiError && err.status === 404) {
        // Already gone (e.g. removed in another tab): the goal is met, so just sync the list.
        removeFromList()
        return
      }
      setNotice(describeError(err, 'Could not remove that item. Is the backend running?'))
    }
  }

  const triggeredCount = items.filter(isAtTarget).length
  const selectedItem = items.find((item) => item.id === selectedId)

  function renderItems() {
    if (status === 'loading') {
      return (
          <>
            <span className="visually-hidden" role="status">Loading your watched items…</span>
            {[0, 1, 2].map((i) => (
                <ItemCardSkeleton key={i} />
            ))}
          </>
      )
    }
    if (status === 'error') {
      return (
          <Card className="empty-state empty-state--error">
            <WarningCircleIcon size={32} weight="duotone" />
            <p className="empty-state__title">Couldn't reach the server</p>
            <p>Make sure the backend is running on port 8080, then try again.</p>
            <Button className="empty-state__retry" onClick={handleRetry}>
              Retry
            </Button>
          </Card>
      )
    }
    if (items.length === 0) {
      return (
          <Card dashed className="empty-state">
            <PackageIcon size={32} weight="duotone" />
            <p className="empty-state__title">Your watchlist is empty, for now</p>
            <p>Paste a product link into the form and we'll keep an eye on the price for you.</p>
          </Card>
      )
    }
    return items.map((item) => (
        <ItemCard key={item.id} item={item} onOpen={setSelectedId} onDelete={handleDelete} />
    ))
  }

  return (
      <FeaturesContext value={featuresFor(me)}>
        <Header me={me} onSignOut={onSignOut} monitoredCount={items.length} triggeredCount={triggeredCount} loading={status === 'loading'} />
        {me.demo && (
            <div className="demo-banner">
              <Notice tone="accent">
                You're in a demo with sample items. Store links are off, no emails are sent, and the
                account is deleted a day after it started.
              </Notice>
            </div>
        )}
        <div className="layout">
          <div className="layout__side">
            <AddItemForm onAdd={handleAdd} />
            {me.admin && <InvitePanel />}
          </div>
          <section className="items" aria-busy={status === 'loading'}>
            {notice && (
                <Notice tone="danger">{notice}</Notice>
            )}
            {renderItems()}
          </section>
        </div>
        {selectedItem && (
            <ItemDetails
                key={selectedItem.id}
                item={selectedItem}
                onClose={() => setSelectedId(null)}
                onUpdateTarget={handleUpdateTarget}
                onItemChange={handleItemChange}
            />
        )}
      </FeaturesContext>
  )
}

export default App
