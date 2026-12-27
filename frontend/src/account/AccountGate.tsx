import { useCallback, useEffect, useState } from 'react'
import type { Me } from '../types'
import { getMe, setUnauthorizedHandler, signOut } from '../api'
import App from '../App'
import SignIn from './SignIn'

type Account =
    | { status: 'loading' }
    | { status: 'unreachable' }
    | { status: 'signed-out' }
    | { status: 'signed-in'; me: Me }

export default function AccountGate() {
    const [account, setAccount] = useState<Account>({ status: 'loading' })
    // Why the last sign-in was refused (?signin=<code>), read once, then cleared from the address bar.
    const [refusal] = useState(() => new URLSearchParams(window.location.search).get('signin'))

    useEffect(() => {
        if (refusal) window.history.replaceState(null, '', window.location.pathname)
    }, [refusal])

    const load = useCallback(() => {
        getMe()
            .then((me) => setAccount(me ? { status: 'signed-in', me } : { status: 'signed-out' }))
            .catch(() => setAccount({ status: 'unreachable' }))
    }, [])

    useEffect(() => {
        setUnauthorizedHandler(() => setAccount({ status: 'signed-out' }))
        load()
    }, [load])

    function reload() {
        setAccount({ status: 'loading' })
        load()
    }

    // Only leaves the app once the server has ended the session: if sign-out fails, UserMenu says so.
    async function handleSignOut() {
        await signOut()
        setAccount({ status: 'signed-out' })
    }

    switch (account.status) {
        case 'loading':
            return null
        case 'signed-in':
            return <App me={account.me} onSignOut={handleSignOut} />
        default:
            return (
                <SignIn
                    refusal={refusal}
                    unreachable={account.status === 'unreachable'}
                    onRetry={reload}
                    onDemoStarted={reload}
                />
            )
    }
}
