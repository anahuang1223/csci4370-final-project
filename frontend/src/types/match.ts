/**
 * Status of a potential recall match.
 * NEW → VIEWED or DISMISSED; VIEWED → DISMISSED.
 */
export type MatchStatus = 'NEW' | 'VIEWED' | 'DISMISSED'

/**
 * A potential recall match returned by the matches API.
 */
export interface RecallMatch {
    matchId: number
    userProductId: number
    productName: string
    brand: string | null
    modelNumber: string | null
    upc: string | null
    recallId: number
    recallTitle: string
    recallDate: string | null
    officialUrl: string | null
    hazards: string[]
    remedies: string[]
    matchReason: string
    status: MatchStatus
    matchedAt: string
}

/**
 * Summary returned after checking all products for recalls.
 */
export interface MatchCheckSummary {
    checkedProducts: number
    newMatches: number
    totalMatches: number
}

/**
 * An owned product that matches more than one recall.
 */
export interface MultipleNoticeProduct {
    userProductId: number
    productName: string
    brand: string | null
    noticeCount: number
    newCount: number
    latestRecallDate: string | null
}
