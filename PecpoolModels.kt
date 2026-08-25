package com.pecpool.api.example

import java.time.Instant

/** Standard PECPool response envelope. */
data class ApiResponse<T>(
    val success: Boolean? = null,
    val data: T? = null,
    val pagination: PaginationInfo? = null,
    val serverTimeUtc: Instant? = null,
)

/** A page of embedded API data. */
data class PagedData<T>(
    val items: List<T>? = null,
    val pagination: PaginationInfo? = null,
)

/** Pagination metadata returned by list endpoints. */
data class PaginationInfo(
    val page: Int? = null,
    val pageSize: Int? = null,
    val totalRows: Long? = null,
    val totalPages: Int? = null,
    val hasNextPage: Boolean? = null,
)

/** Service availability and version information. */
data class PingDto(
    val service: String? = null,
    val version: String? = null,
    val serverTimeUtc: Instant? = null,
)

/** Farm-level monitoring summary. */
data class FarmDto(
    val farmName: String? = null,
    val active: Boolean? = null,
    val coin: String? = null,
    val hashrateUnit: String? = null,
    val totalAccounts: Int? = null,
    val totalWorkers: Int? = null,
    val onlineWorkers: Int? = null,
    val offlineWorkers: Int? = null,
    val totalMiners: Int? = null,
    val onlineMiners: Int? = null,
    val offlineMiners: Int? = null,
    val hashrateTHs: Double? = null,
    val hashrate1hTHs: Double? = null,
    val hashrate24hTHs: Double? = null,
    val balanceBTC: String? = null,
    val balanceUSD: String? = null,
    val paidBTC: String? = null,
    val paidUSD: String? = null,
    val waitingBTC: String? = null,
    val waitingUSD: String? = null,
    val lastUpdateUtc: Instant? = null,
)

/** Farm summary together with its account summaries. */
data class MonitorDto(
    val farm: FarmDto? = null,
    val accounts: List<AccountSummaryDto>? = null,
)

/** Account-level balances, hashrates, and device counts. */
data class AccountSummaryDto(
    val account: String? = null,
    val active: Boolean? = null,
    val hashrateTHs: Double? = null,
    val hashrate1hTHs: Double? = null,
    val hashrate24hTHs: Double? = null,
    val balanceBTC: String? = null,
    val balanceUSD: String? = null,
    val paidBTC: String? = null,
    val paidUSD: String? = null,
    val waitingBTC: String? = null,
    val waitingUSD: String? = null,
    val workersTotal: Int? = null,
    val workersOnline: Int? = null,
    val workersOffline: Int? = null,
    val minersTotal: Int? = null,
    val minersOnline: Int? = null,
    val minersOffline: Int? = null,
    val lastShareUtc: Instant? = null,
    val lastUpdateUtc: Instant? = null,
)

/** Account summary with chart and paged device data. */
data class AccountMonitorDto(
    val summary: AccountSummaryDto? = null,
    val accountChart24h: List<ChartPointDto>? = null,
    val workers: PagedData<WorkerDto>? = null,
    val miners: PagedData<MinerDto>? = null,
)

/** Pool worker status, hashrates, and optional chart. */
data class WorkerDto(
    val workerName: String? = null,
    val status: String? = null,
    val hashrateTHs: Double? = null,
    val hashrate1hTHs: Double? = null,
    val hashrate24hTHs: Double? = null,
    val rejected1h: Double? = null,
    val rejected24h: Double? = null,
    val lastShareUtc: Instant? = null,
    val lastSeenUtc: Instant? = null,
    val chart24h: List<ChartPointDto>? = null,
)

/** Monitored miner telemetry and optional chart. */
data class MinerDto(
    val minerKey: String? = null,
    val minerName: String? = null,
    val account: String? = null,
    val status: String? = null,
    val model: String? = null,
    val hashrateTHs: Double? = null,
    val hashrate1mTHs: Double? = null,
    val hashrateAverageTHs: Double? = null,
    val temperature: Int? = null,
    val power: Int? = null,
    val fan0: Int? = null,
    val fan1: Int? = null,
    val poolWorker: String? = null,
    val poolStatus: String? = null,
    val accepted: Long? = null,
    val rejected: Long? = null,
    val uptimeSeconds: Long? = null,
    val lastSeenUtc: Instant? = null,
    val chart24h: List<ChartPointDto>? = null,
)

/** Daily account earnings. */
data class EarningDto(
    val dateUtc: Instant? = null,
    val earnBTC: String? = null,
    val earnUSD: String? = null,
    val hashrate24hTHs: Double? = null,
    val dayProfit: Double? = null,
    val coin: String? = null,
)

/** Account payout record. */
data class PayoutDto(
    val dateUtc: Instant? = null,
    val amountBTC: String? = null,
    val amountUSD: String? = null,
    val status: String? = null,
    val txId: String? = null,
    val walletMasked: String? = null,
    val description: String? = null,
)

/** A time-series monitoring point. */
data class ChartPointDto(
    val timeUtc: Instant? = null,
    val hashrateTHs: Double? = null,
    val rejectRate: Double? = null,
    val staleRate: Double? = null,
    val temperature: Int? = null,
    val power: Int? = null,
)

/** Complete snapshot for one account. */
data class AccountSnapshotDto(
    val account: String? = null,
    val active: Boolean? = null,
    val summary: AccountSummaryDto? = null,
    val accountChart24h: List<ChartPointDto>? = null,
    val workers: List<WorkerDto>? = null,
    val miners: List<MinerDto>? = null,
    val earnings: PagedData<EarningDto>? = null,
    val payouts: PagedData<PayoutDto>? = null,
)

/** Full farm monitoring snapshot. */
data class SnapshotDto(
    val farm: FarmDto? = null,
    val accounts: List<AccountSnapshotDto>? = null,
)
