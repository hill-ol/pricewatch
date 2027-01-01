import { useState } from 'react'
import type { StoreEmail, WatchedItem } from '../types'
import { getStoreEmail } from '../api'
import { dateTime, host, shopDomain } from '../format'
import { ButtonLink } from '../ui/Button'
import { CopyValue } from '../ui/CopyValue'
import { Skeleton } from '../ui/Skeleton'
import { useLoad } from '../ui/useLoad'
import './StoreEmails.css'

type Props = {
    item: WatchedItem
}

/** The address to sign up for a store's emails with. Codes that work are added to the item. */
function StoreEmails({ item }: Props) {
    const { data: info, failed } = useLoad<StoreEmail | null>(() => getStoreEmail(item.id), null, item.id)
    const [openedLink, setOpenedLink] = useState<string | null>(null)

    let body
    if (failed) {
        body = <p className="details__sub">Couldn't load this store's email address.</p>
    } else if (info === null) {
        body = <Skeleton height={44} />
    } else if (!info.enabled || info.address === null) {
        body = (
            <p className="store-emails__text">
                Set MAIL_USERNAME and MAIL_PASSWORD on the backend and PriceWatch will give each store its own
                address, then pick up the codes they email.
            </p>
        )
    } else {
        const confirmLink = info.confirmLink !== openedLink ? info.confirmLink : null
        body = (
            <>
                <p className="store-emails__text">
                    Sign up for {shopDomain(item)}'s emails with this address. Codes that work for this item are
                    added below automatically.
                </p>
                <CopyValue value={info.address} />
                {confirmLink && (
                    <div className="store-emails__confirm">
                        <span className="store-emails__text">An email asks you to confirm the subscription.</span>
                        <div className="store-emails__action">
                            <ButtonLink
                                href={confirmLink}
                                target="_blank"
                                rel="noreferrer"
                                size="sm"
                                onClick={() => setOpenedLink(confirmLink)}
                            >
                                Confirm subscription
                            </ButtonLink>
                            <span className="details__sub">Opens {host(confirmLink) ?? 'the linked site'}</span>
                        </div>
                    </div>
                )}
                <p className="details__sub">
                    {info.lastEmailAt
                        ? `Last email ${dateTime.format(new Date(info.lastEmailAt))}: “${info.lastSubject ?? '(no subject)'}”`
                        : 'No emails from this store yet.'}
                </p>
            </>
        )
    }

    return (
        <section className="details__section">
            <h3>Store emails</h3>
            {body}
        </section>
    )
}

export default StoreEmails
