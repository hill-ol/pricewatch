import { ArchiveIcon, BellRingingIcon, TrendDownIcon } from '@phosphor-icons/react'
import { Skeleton } from '../ui/Skeleton'
import './Header.css'

type Props = {
    monitoredCount: number
    triggeredCount: number
    /** While the list loads the counts aren't known yet, so show placeholders instead of "0". */
    loading?: boolean
}

/** A count with its noun, e.g. "1 Item" / "3 Items", or a placeholder while loading. */
function Count({ value, singular, plural, loading }: { value: number; singular: string; plural: string; loading: boolean }) {
    if (loading) return <Skeleton shape="line" width={72} height={27} />
    return (
        <>
            {value} {value === 1 ? singular : plural}
        </>
    )
}

function Header({ monitoredCount, triggeredCount, loading = false }: Props) {
    return (
        <header>
            <div className="topbar">
        <span className="topbar__logo">
          <BellRingingIcon size={18} weight="duotone" />
        </span>
                <span className="topbar__title">Pricewatch</span>
            </div>

            <div className="page-heading">
                <h1>Active Price Feeds</h1>
                <div className="summary">
                    <div className="summary__chip summary__chip--monitored">
                        <ArchiveIcon size={18} weight="duotone" />
                        <div>
                            <span className="summary__label">Monitored</span>
                            <span className="summary__value">
                                <Count value={monitoredCount} singular="Item" plural="Items" loading={loading} />
                            </span>
                        </div>
                    </div>
                    <div className="summary__chip summary__chip--triggered">
                        <TrendDownIcon size={18} weight="duotone" />
                        <div>
                            <span className="summary__label">Triggered</span>
                            <span className="summary__value">
                                <Count value={triggeredCount} singular="Price Drop" plural="Price Drops" loading={loading} />
                            </span>
                        </div>
                    </div>
                </div>
            </div>
        </header>
    )
}

export default Header