import { useState } from 'react'
import type { Me } from '../types'
import { Button } from '../ui/Button'
import { Notice } from '../ui/Notice'
import './UserMenu.css'

type Props = {
    me: Me
    onSignOut: () => Promise<void>
}

function Avatar({ name, pictureUrl }: { name: string; pictureUrl: string | null }) {
    const [broken, setBroken] = useState(false)
    if (!pictureUrl || broken) {
        return <span className="user-menu__avatar" aria-hidden="true">{name.charAt(0)}</span>
    }
    // no-referrer: Google's image server can refuse requests that come from another site.
    return <img className="user-menu__avatar" src={pictureUrl} alt="" referrerPolicy="no-referrer" onError={() => setBroken(true)} />
}

export default function UserMenu({ me, onSignOut }: Props) {
    const [busy, setBusy] = useState(false)
    const [failed, setFailed] = useState(false)
    const name = me.name ?? me.email

    async function handleSignOut() {
        setBusy(true)
        setFailed(false)
        try {
            await onSignOut()
        } catch {
            setFailed(true)
            setBusy(false)
        }
    }

    return (
        <div className="user-menu">
            {failed && <Notice tone="danger" variant="inline">Couldn't sign out. Try again.</Notice>}
            <Avatar name={name} pictureUrl={me.pictureUrl} />
            <span className="user-menu__name">{name}</span>
            <Button variant="subtle" size="sm" busy={busy} onClick={handleSignOut}>
                Sign out
            </Button>
        </div>
    )
}
