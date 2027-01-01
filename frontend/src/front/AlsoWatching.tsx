import type { MouseEvent } from 'react'
import type { WatchedItem } from '../types'
import { shopDomain } from '../format'
import { DisplayPrice } from '../ui/DisplayPrice'
import { currentPrice, isAtTarget, statusLine } from '../items/itemStatus'
import './AlsoWatching.css'

type Props = {
    items: WatchedItem[]
    onOpen: (id: number) => void
}

function AlsoWatching({ items, onOpen }: Props) {
    if (items.length === 0) return null

    return (
        <section className="side-section" aria-labelledby="also-title">
            <h2 id="also-title" className="side-section__title">Also watching</h2>
            <ul className="also__list">
                {items.map((item) => {
                    const price = currentPrice(item)
                    const open = (event: MouseEvent) => {
                        event.stopPropagation()
                        onOpen(item.id)
                    }
                    return (
                        <li
                            key={item.id}
                            className={isAtTarget(item) ? 'also__row also__row--deal' : 'also__row'}
                            onClick={() => onOpen(item.id)}
                        >
                            <div>
                                <button type="button" className="also__open" onClick={open}>
                                    {item.name}
                                </button>
                                <span className="also__store">{shopDomain(item)}</span>
                            </div>
                            <div className="also__price">
                                {price !== null && <DisplayPrice value={price} />}
                                <span className="also__status">{statusLine(item)}</span>
                            </div>
                        </li>
                    )
                })}
            </ul>
        </section>
    )
}

export default AlsoWatching