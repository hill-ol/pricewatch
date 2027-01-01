import { useEffect, useState } from 'react'
import type { PricePoint, WatchedItem } from '../types'
import { getPriceHistory } from '../api'
import { pickNotes } from './historyNotes'
import './Notes.css'

// One history request per item, so cap it for big watchlists.
const MAX_FETCHED = 25

type Props = {
    items: WatchedItem[]
    onOpen: (id: number) => void
}

function Notes({ items, onOpen }: Props) {
    const [histories, setHistories] = useState<Map<number, PricePoint[]> | null>(null)
    const fetched = items.slice(0, MAX_FETCHED)
    const idsKey = fetched.map((item) => item.id).join(',')

    useEffect(() => {
        let cancelled = false
        const ids = idsKey === '' ? [] : idsKey.split(',').map(Number)
        Promise.allSettled(ids.map(getPriceHistory)).then((results) => {
            if (cancelled) return
            const loaded = new Map<number, PricePoint[]>()
            results.forEach((result, i) => {
                if (result.status === 'fulfilled') loaded.set(ids[i], result.value)
            })
            setHistories(loaded)
        })
        return () => {
            cancelled = true
        }
    }, [idsKey])

    if (histories === null) return null

    const notes = pickNotes(
        fetched.flatMap((item) => {
            const points = histories.get(item.id)
            return points ? [{ item, points }] : []
        }),
        new Date(),
    )

    return (
        <section className="side-section" aria-labelledby="notes-title">
            <h2 id="notes-title" className="side-section__title">Notes</h2>
            {notes.length === 0 ? (
                <p className="notes__empty">
                    Notes show up here once prices have a week or so of history. We check a few times a day.
                </p>
            ) : (
                <ul className="notes__list">
                    {notes.map((note) => (
                        <li key={note.item.id} className={note.kind === 'drop' ? 'notes__row notes__row--drop' : 'notes__row'}>
                            <button type="button" className="notes__open" onClick={() => onOpen(note.item.id)}>
                                {note.item.name}
                            </button>
                            <p className="notes__text">{note.text}</p>
                        </li>
                    ))}
                </ul>
            )}
        </section>
    )
}

export default Notes
