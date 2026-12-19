import { Card } from '../ui/Card'
import { Skeleton } from '../ui/Skeleton'
import './ItemCard.css'

/**
 * Placeholder in the shape of an ItemCard, shown while the list loads. It reuses ItemCard's layout
 * classes, and each block matches the real element's height (line heights included), so the page
 * doesn't jump when the real cards replace it.
 */
function ItemCardSkeleton() {
    return (
        <Card className="item-card">
            <div className="item-card__top">
                <Skeleton shape="pill" width={150} height={24} />
                <Skeleton width={24} height={24} />
            </div>
            <Skeleton shape="line" width="45%" height={30} />
            <div className="item-card__meta">
                <Skeleton width={200} height={24} />
                <Skeleton shape="line" width={72} height={20} />
            </div>
            <Card variant="inset" className="item-card__prices">
                <div className="item-card__price">
                    <Skeleton shape="line" width={84} height={20} />
                    <Skeleton shape="line" width={96} height={42} />
                </div>
                <div className="item-card__price">
                    <Skeleton shape="line" width={72} height={20} />
                    <Skeleton shape="line" width={72} height={30} />
                </div>
            </Card>
            <Skeleton shape="line" className="item-card__details" width={92} height={28} />
        </Card>
    )
}

export default ItemCardSkeleton
