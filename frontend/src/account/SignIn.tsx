import { Button, ButtonLink } from '../ui/Button'
import { Card } from '../ui/Card'
import { LogoMark } from '../ui/LogoMark'
import { Notice } from '../ui/Notice'
import './SignIn.css'

// The codes the backend sends in ?signin= (SignInRefusedException.Reason, plus Google's own).
const REFUSALS: Record<string, string> = {
    not_invited: 'PriceWatch is invite-only. Ask the person who runs it for an invite link.',
    invite_used: 'That invite link has already been used. Ask for a new one.',
    invite_expired: 'That invite link has expired. Links last 7 days, so ask for a new one.',
    wrong_account: 'That invite is for a different Google account. Sign in with the account it was sent to.',
    email_not_verified: "Google hasn't verified this account's email address, so it can't sign in.",
    access_denied: 'Sign-in was cancelled.',
}

type Props = {
    refusal: string | null
    unreachable: boolean
    onRetry: () => void
}

export default function SignIn({ refusal, unreachable, onRetry }: Props) {
    return (
        <main className="sign-in">
            <Card className="sign-in__card">
                <LogoMark size="lg" />
                <h1>PriceWatch</h1>
                <p>Watch prices on Shopify stores and get an email when one drops to your target.</p>
                {unreachable ? (
                    <>
                        <Notice tone="danger">Couldn't reach the server. Make sure the backend is running, then try again.</Notice>
                        <Button onClick={onRetry}>Retry</Button>
                    </>
                ) : (
                    <>
                        {refusal && <Notice tone="danger">{REFUSALS[refusal] ?? "Sign-in didn't work. Please try again."}</Notice>}
                        <ButtonLink href="/oauth2/authorization/google" size="lg">
                            Sign in with Google
                        </ButtonLink>
                    </>
                )}
            </Card>
        </main>
    )
}
