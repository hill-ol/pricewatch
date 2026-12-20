import { useEffect, useState } from 'react'
import { CheckIcon, CopyIcon } from '@phosphor-icons/react'
import type { StoreEmail, WatchedItem } from '../types'
import { getStoreEmail } from '../api'
import { dateTime } from '../format'
import { Button, ButtonLink } from '../ui/Button'
import { Skeleton } from '../ui/Skeleton'
import './StoreEmails.css'

type Props = {
    item: WatchedItem
}

const COPIED_MS = 2000

/** Anyone can email a store address, so the confirm button says which site it opens. */
function linkHost(url: string): string {
    try {
        return new URL(url).hostname.replace(/^www\./, '')
    } catch {
        return 'the linked site'
    }
}

/** The address to sign up for a store's emails with. Codes that work are added to the item. */
function StoreEmails({ item }: Props) {
    const [info, setInfo] = useState<StoreEmail | null>(null)
    const [failed, setFailed] = useState(false)
    const [copied, setCopied] = useState(false)
    const [openedLink, setOpenedLink] = useState<string | null>(null)

    useEffect(() => {
        let cancelled = false
        getStoreEmail(item.id)
            .then((loaded) => {
                if (!cancelled) setInfo(loaded)
            })
            .catch(() => {
                if (!cancelled) setFailed(true)
            })
        return () => {
            cancelled = true
        }
    }, [item.id])

    useEffect(() => {
        if (!copied) return
        const timer = setTimeout(() => setCopied(false), COPIED_MS)
        return () => clearTimeout(timer)
    }, [copied])

    async function copy(address: string) {
        try {
            await navigator.clipboard.writeText(address)
            setCopied(true)
        } catch {
            // Clipboard blocked: the address is on screen to copy.
        }
    }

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
        const address = info.address
        const confirmLink = info.confirmLink !== openedLink ? info.confirmLink : null
        body = (
            <>
                <p className="store-emails__text">
                    Sign up for {item.storeDomain}'s emails with this address. Codes that work for this item are
                    added below automatically.
                </p>
                <div className="store-emails__address">
                    <span className="store-emails__value">{address}</span>
                    <Button
                        variant="secondary"
                        size="sm"
                        icon={copied ? <CheckIcon size={16} /> : <CopyIcon size={16} />}
                        onClick={() => copy(address)}
                    >
                        {copied ? 'Copied' : 'Copy'}
                    </Button>
                </div>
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
                            <span className="details__sub">Opens {linkHost(confirmLink)}</span>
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
