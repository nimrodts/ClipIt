package com.nimroddayan.clipit.data.model

/** When an archived coupon was last used and last archived; null if it never was. */
data class ArchiveDates(val couponId: Long, val lastUsed: Long?, val lastArchived: Long?)
