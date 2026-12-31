import { Skeleton } from '../ui/Skeleton'
import './LeadStory.css'
import './AlsoWatching.css'

const ROW_WIDTHS = ['60%', '45%', '52%']

function FrontPageSkeleton() {
    return (
        <>
            <div className="lead" aria-busy="true">
                <span className="visually-hidden" role="status">Loading your watchlist…</span>
                <Skeleton shape="line" width={160} height={22} />
                <Skeleton shape="line" width="70%" height={41} />
                <Skeleton shape="line" width={180} height={22} />
                <Skeleton width="55%" height="clamp(64px, 8vw, 124px)" />
                <Skeleton shape="line" width={240} height={22} />
                <Skeleton height={36} />
            </div>
            <div className="also">
                <Skeleton shape="line" width={110} height={22} />
                {ROW_WIDTHS.map((width) => (
                    <div key={width} className="also__row">
                        <Skeleton shape="line" width={width} height={22} />
                        <Skeleton width={72} height={34} />
                    </div>
                ))}
            </div>
        </>
    )
}

export default FrontPageSkeleton