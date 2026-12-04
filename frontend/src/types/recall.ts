export interface RecallSummary {
    recallId: number
    recallNumber: string | null
    recallDate: string | null
    title: string
}

export interface RecallProduct {
    recallProductId: number
    productName: string | null
    description: string | null
    productType: string | null
    categoryId: string | null
    numberOfUnits: string | null
}

export interface RecallDetails extends RecallSummary {
    description: string | null
    officialUrl: string | null
    consumerContact: string | null
    products: RecallProduct[]
    manufacturers: { manufacturerId: number; manufacturerName: string }[]
    hazards: { hazardId: number; hazardDescription: string }[]
    remedies: { remedyId: number; remedyDescription: string }[]
    upcs: string[]
}

export interface RecallFilters {
    q: string
    manufacturer: string
    productType: string
    startDate: string
    endDate: string
}
