export interface BrandCount {
    brand: string
    count: number
}

export interface Analytics {
    totalProducts: number
    matchedProducts: number
    totalMatches: number
    newAlerts: number
    productsByBrand: BrandCount[]
}