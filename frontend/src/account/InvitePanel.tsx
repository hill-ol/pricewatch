import { useState } from 'react'
import type { FormEvent } from 'react'
import { LinkIcon } from '@phosphor-icons/react'
import type { Invite } from '../types'
import { createInvite, describeError, getInvites, revokeInvite } from '../api'
import { dateTime } from '../format'
import { Badge } from '../ui/Badge'
import type { BadgeTone } from '../ui/Badge'
import { Button } from '../ui/Button'
import { Card } from '../ui/Card'
import { CopyValue } from '../ui/CopyValue'
import { Field } from '../ui/Field'
import { Notice } from '../ui/Notice'
import { useLoad } from '../ui/useLoad'
import './InvitePanel.css'

const STATUS: Record<Invite['status'], { label: string; tone: BadgeTone }> = {
    OPEN: { label: 'Open', tone: 'accent' },
    USED: { label: 'Used', tone: 'pending' },
    EXPIRED: { label: 'Expired', tone: 'watching' },
}

function detail(invite: Invite): string {
    if (invite.status === 'USED' && invite.usedAt) {
        const used = dateTime.format(new Date(invite.usedAt))
        // A link locked to an email already shows it, so only name who used an open link.
        return invite.usedByEmail === invite.email ? `Used ${used}` : `Used by ${invite.usedByEmail} on ${used}`
    }
    const expires = dateTime.format(new Date(invite.expiresAt))
    return invite.status === 'EXPIRED' ? `Expired ${expires}` : `Expires ${expires}`
}

export default function InvitePanel() {
    const { data: invites, setData: setInvites, failed } = useLoad<Invite[]>(getInvites, [])
    const [email, setEmail] = useState('')
    const [creating, setCreating] = useState(false)
    // The server keeps only a hash of the link, so this is the one chance to copy it.
    const [newLink, setNewLink] = useState<{ id: number; url: string } | null>(null)
    const [error, setError] = useState<string | null>(null)
    const shownError = error ?? (failed ? "Couldn't load your invite links." : null)

    async function handleCreate(e: FormEvent) {
        e.preventDefault()
        setCreating(true)
        setError(null)
        try {
            const created = await createInvite(email)
            setNewLink({ id: created.invite.id, url: created.url })
            setInvites((prev) => [created.invite, ...prev])
            setEmail('')
        } catch (err) {
            setError(describeError(err, "Couldn't make an invite link.", { email: 'Email' }))
        } finally {
            setCreating(false)
        }
    }

    async function handleRevoke(id: number) {
        setError(null)
        try {
            await revokeInvite(id)
            setInvites((prev) => prev.filter((invite) => invite.id !== id))
            if (newLink?.id === id) setNewLink(null)
        } catch (err) {
            setError(describeError(err, "Couldn't revoke that link."))
        }
    }

    return (
        <Card className="invites">
            <h2>Invite people</h2>
            <p className="invites__intro">
                Each link works once and lasts 7 days. Add an email to make it work only for that Google account.
            </p>

            <form className="invites__form" onSubmit={handleCreate}>
                <Field
                    label="Email (optional)"
                    type="email"
                    value={email}
                    onChange={(e) => setEmail(e.target.value)}
                    placeholder="friend@gmail.com"
                />
                <Button type="submit" icon={<LinkIcon size={16} />} busy={creating} disabled={creating}>
                    Make invite link
                </Button>
            </form>

            {newLink && (
                <div className="invites__new">
                    <CopyValue value={newLink.url} truncate />
                    <small className="invites__hint">Copy it now: this link can't be shown again.</small>
                </div>
            )}

            {shownError && <Notice tone="danger" variant="inline">{shownError}</Notice>}

            {invites.length > 0 && (
                <ul className="invites__list">
                    {invites.map((invite) => (
                        <li key={invite.id} className="invites__row">
                            <span className="invites__who" title={invite.email ?? undefined}>
                                {invite.email ?? 'Anyone with the link'}
                            </span>
                            <div className="invites__meta">
                                <span className="invites__detail">{detail(invite)}</span>
                                <Badge tone={STATUS[invite.status].tone}>{STATUS[invite.status].label}</Badge>
                                {invite.status === 'OPEN' && (
                                    <Button variant="subtle" size="xs" onClick={() => handleRevoke(invite.id)}>
                                        Revoke
                                    </Button>
                                )}
                            </div>
                        </li>
                    ))}
                </ul>
            )}
        </Card>
    )
}
