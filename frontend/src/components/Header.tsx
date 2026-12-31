import type { Me } from '../types'
import UserMenu from '../account/UserMenu'
import { longDate } from '../format'
import { Skeleton } from '../ui/Skeleton'
import './Header.css'

type Props = {
    me: Me
    onSignOut: () => Promise<void>
    dealCount: number
    watchingCount: number
    loading?: boolean
}

function Header({ me, onSignOut, dealCount, watchingCount, loading = false }: Props) {
    return (
        <header>
            <div className="topbar">
                <span className="topbar__title">PriceWatch</span>
                <UserMenu me={me} onSignOut={onSignOut} />
            </div>
            <div className="masthead">
                <h1 className="masthead__title">Watchlist</h1>
                <p className="masthead__dateline">
                    <span>{longDate.format(new Date())}</span>
                    {loading ? (
                        <Skeleton shape="line" width={220} height={23} />
                    ) : (
                        <span>
                            <strong className={dealCount > 0 ? 'masthead__deals' : undefined}>
                                {dealCount} at or under target.
                            </strong>{' '}
                            {watchingCount} watching.
                        </span>
                    )}
                </p>
            </div>
        </header>
    )
}

export default Header