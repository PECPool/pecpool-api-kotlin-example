package com.pecpool.api.example

import java.math.BigDecimal
import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException
import java.util.LinkedHashMap

/** Explicitly maps bounded JSON values to the published PECPool response types. */
internal object PecpoolJson {
    /** Decodes one non-null `data` value from a PECPool response envelope. */
    internal fun interface Decoder<T> {
        @Throws(SimpleJson.JsonFormatException::class)
        fun decode(value: Any?): T
    }

    /** Public, non-sensitive fields that may be used to classify an API error. */
    internal data class PublicErrorEnvelope(
        val errorCode: String?,
        val retryAfterSeconds: Long?,
        val serverTimeUtc: Instant?,
    )

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun <T> decodeApiResponse(
        document: ByteArray,
        dataDecoder: Decoder<T>,
    ): ApiResponse<T> {
        val root = requiredObject(SimpleJson.parse(document))
        val dataValue = root["data"]
        return ApiResponse(
            success = optionalBoolean(root["success"]),
            data = if (dataValue == null) null else dataDecoder.decode(dataValue),
            pagination = decodeOptionalPagination(root["pagination"]),
            serverTimeUtc = optionalInstant(root["serverTimeUtc"]),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeErrorEnvelope(document: ByteArray): PublicErrorEnvelope {
        val root = requiredObject(SimpleJson.parse(document))
        return PublicErrorEnvelope(
            errorCode = optionalString(root["errorCode"]),
            retryAfterSeconds = optionalLong(root["retryAfterSeconds"]),
            serverTimeUtc = optionalInstant(root["serverTimeUtc"]),
        )
    }

    /** Encodes only known models and ordinary JSON-compatible values; reflection is not used. */
    internal fun toJson(value: Any?, pretty: Boolean): String =
        SimpleJson.stringify(encodeJsonValue(value, 0), pretty)

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodePing(value: Any?): PingDto {
        val objectValue = requiredObject(value)
        return PingDto(
            service = optionalString(objectValue["service"]),
            version = optionalString(objectValue["version"]),
            serverTimeUtc = optionalInstant(objectValue["serverTimeUtc"]),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeFarm(value: Any?): FarmDto {
        val objectValue = requiredObject(value)
        return FarmDto(
            farmName = optionalString(objectValue["farmName"]),
            active = optionalBoolean(objectValue["active"]),
            coin = optionalString(objectValue["coin"]),
            hashrateUnit = optionalString(objectValue["hashrateUnit"]),
            totalAccounts = optionalInteger(objectValue["totalAccounts"]),
            totalWorkers = optionalInteger(objectValue["totalWorkers"]),
            onlineWorkers = optionalInteger(objectValue["onlineWorkers"]),
            offlineWorkers = optionalInteger(objectValue["offlineWorkers"]),
            totalMiners = optionalInteger(objectValue["totalMiners"]),
            onlineMiners = optionalInteger(objectValue["onlineMiners"]),
            offlineMiners = optionalInteger(objectValue["offlineMiners"]),
            hashrateTHs = optionalDouble(objectValue["hashrateTHs"]),
            hashrate1hTHs = optionalDouble(objectValue["hashrate1hTHs"]),
            hashrate24hTHs = optionalDouble(objectValue["hashrate24hTHs"]),
            balanceBTC = optionalString(objectValue["balanceBTC"]),
            balanceUSD = optionalString(objectValue["balanceUSD"]),
            paidBTC = optionalString(objectValue["paidBTC"]),
            paidUSD = optionalString(objectValue["paidUSD"]),
            waitingBTC = optionalString(objectValue["waitingBTC"]),
            waitingUSD = optionalString(objectValue["waitingUSD"]),
            lastUpdateUtc = optionalInstant(objectValue["lastUpdateUtc"]),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeMonitor(value: Any?): MonitorDto {
        val objectValue = requiredObject(value)
        return MonitorDto(
            farm = decodeOptional(objectValue["farm"], ::decodeFarm),
            accounts = decodeOptionalList(objectValue["accounts"], ::decodeAccountSummary),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeAccountSummary(value: Any?): AccountSummaryDto {
        val objectValue = requiredObject(value)
        return AccountSummaryDto(
            account = optionalString(objectValue["account"]),
            active = optionalBoolean(objectValue["active"]),
            hashrateTHs = optionalDouble(objectValue["hashrateTHs"]),
            hashrate1hTHs = optionalDouble(objectValue["hashrate1hTHs"]),
            hashrate24hTHs = optionalDouble(objectValue["hashrate24hTHs"]),
            balanceBTC = optionalString(objectValue["balanceBTC"]),
            balanceUSD = optionalString(objectValue["balanceUSD"]),
            paidBTC = optionalString(objectValue["paidBTC"]),
            paidUSD = optionalString(objectValue["paidUSD"]),
            waitingBTC = optionalString(objectValue["waitingBTC"]),
            waitingUSD = optionalString(objectValue["waitingUSD"]),
            workersTotal = optionalInteger(objectValue["workersTotal"]),
            workersOnline = optionalInteger(objectValue["workersOnline"]),
            workersOffline = optionalInteger(objectValue["workersOffline"]),
            minersTotal = optionalInteger(objectValue["minersTotal"]),
            minersOnline = optionalInteger(objectValue["minersOnline"]),
            minersOffline = optionalInteger(objectValue["minersOffline"]),
            lastShareUtc = optionalInstant(objectValue["lastShareUtc"]),
            lastUpdateUtc = optionalInstant(objectValue["lastUpdateUtc"]),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeAccountMonitor(value: Any?): AccountMonitorDto {
        val objectValue = requiredObject(value)
        return AccountMonitorDto(
            summary = decodeOptional(objectValue["summary"], ::decodeAccountSummary),
            accountChart24h = decodeOptionalList(objectValue["accountChart24h"], ::decodeChartPoint),
            workers = decodeOptionalPagedData(objectValue["workers"], ::decodeWorker),
            miners = decodeOptionalPagedData(objectValue["miners"], ::decodeMiner),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeWorker(value: Any?): WorkerDto {
        val objectValue = requiredObject(value)
        return WorkerDto(
            workerName = optionalString(objectValue["workerName"]),
            status = optionalString(objectValue["status"]),
            hashrateTHs = optionalDouble(objectValue["hashrateTHs"]),
            hashrate1hTHs = optionalDouble(objectValue["hashrate1hTHs"]),
            hashrate24hTHs = optionalDouble(objectValue["hashrate24hTHs"]),
            rejected1h = optionalDouble(objectValue["rejected1h"]),
            rejected24h = optionalDouble(objectValue["rejected24h"]),
            lastShareUtc = optionalInstant(objectValue["lastShareUtc"]),
            lastSeenUtc = optionalInstant(objectValue["lastSeenUtc"]),
            chart24h = decodeOptionalList(objectValue["chart24h"], ::decodeChartPoint),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeMiner(value: Any?): MinerDto {
        val objectValue = requiredObject(value)
        return MinerDto(
            minerKey = optionalString(objectValue["minerKey"]),
            minerName = optionalString(objectValue["minerName"]),
            account = optionalString(objectValue["account"]),
            status = optionalString(objectValue["status"]),
            model = optionalString(objectValue["model"]),
            hashrateTHs = optionalDouble(objectValue["hashrateTHs"]),
            hashrate1mTHs = optionalDouble(objectValue["hashrate1mTHs"]),
            hashrateAverageTHs = optionalDouble(objectValue["hashrateAverageTHs"]),
            temperature = optionalInteger(objectValue["temperature"]),
            power = optionalInteger(objectValue["power"]),
            fan0 = optionalInteger(objectValue["fan0"]),
            fan1 = optionalInteger(objectValue["fan1"]),
            poolWorker = optionalString(objectValue["poolWorker"]),
            poolStatus = optionalString(objectValue["poolStatus"]),
            accepted = optionalLong(objectValue["accepted"]),
            rejected = optionalLong(objectValue["rejected"]),
            uptimeSeconds = optionalLong(objectValue["uptimeSeconds"]),
            lastSeenUtc = optionalInstant(objectValue["lastSeenUtc"]),
            chart24h = decodeOptionalList(objectValue["chart24h"], ::decodeChartPoint),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeEarning(value: Any?): EarningDto {
        val objectValue = requiredObject(value)
        return EarningDto(
            dateUtc = optionalInstant(objectValue["dateUtc"]),
            earnBTC = optionalString(objectValue["earnBTC"]),
            earnUSD = optionalString(objectValue["earnUSD"]),
            hashrate24hTHs = optionalDouble(objectValue["hashrate24hTHs"]),
            dayProfit = optionalDouble(objectValue["dayProfit"]),
            coin = optionalString(objectValue["coin"]),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodePayout(value: Any?): PayoutDto {
        val objectValue = requiredObject(value)
        return PayoutDto(
            dateUtc = optionalInstant(objectValue["dateUtc"]),
            amountBTC = optionalString(objectValue["amountBTC"]),
            amountUSD = optionalString(objectValue["amountUSD"]),
            status = optionalString(objectValue["status"]),
            txId = optionalString(objectValue["txId"]),
            walletMasked = optionalString(objectValue["walletMasked"]),
            description = optionalString(objectValue["description"]),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeChartPoint(value: Any?): ChartPointDto {
        val objectValue = requiredObject(value)
        return ChartPointDto(
            timeUtc = optionalInstant(objectValue["timeUtc"]),
            hashrateTHs = optionalDouble(objectValue["hashrateTHs"]),
            rejectRate = optionalDouble(objectValue["rejectRate"]),
            staleRate = optionalDouble(objectValue["staleRate"]),
            temperature = optionalInteger(objectValue["temperature"]),
            power = optionalInteger(objectValue["power"]),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeAccountSnapshot(value: Any?): AccountSnapshotDto {
        val objectValue = requiredObject(value)
        return AccountSnapshotDto(
            account = optionalString(objectValue["account"]),
            active = optionalBoolean(objectValue["active"]),
            summary = decodeOptional(objectValue["summary"], ::decodeAccountSummary),
            accountChart24h = decodeOptionalList(objectValue["accountChart24h"], ::decodeChartPoint),
            workers = decodeOptionalList(objectValue["workers"], ::decodeWorker),
            miners = decodeOptionalList(objectValue["miners"], ::decodeMiner),
            earnings = decodeOptionalPagedData(objectValue["earnings"], ::decodeEarning),
            payouts = decodeOptionalPagedData(objectValue["payouts"], ::decodePayout),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeSnapshot(value: Any?): SnapshotDto {
        val objectValue = requiredObject(value)
        return SnapshotDto(
            farm = decodeOptional(objectValue["farm"], ::decodeFarm),
            accounts = decodeOptionalList(objectValue["accounts"], ::decodeAccountSnapshot),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeAccountSummaryList(value: Any?): List<AccountSummaryDto> =
        decodeList(value, ::decodeAccountSummary)

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeWorkerList(value: Any?): List<WorkerDto> =
        decodeList(value, ::decodeWorker)

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeMinerList(value: Any?): List<MinerDto> =
        decodeList(value, ::decodeMiner)

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeEarningList(value: Any?): List<EarningDto> =
        decodeList(value, ::decodeEarning)

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodePayoutList(value: Any?): List<PayoutDto> =
        decodeList(value, ::decodePayout)

    @Throws(SimpleJson.JsonFormatException::class)
    internal fun decodeChartPointList(value: Any?): List<ChartPointDto> =
        decodeList(value, ::decodeChartPoint)

    @Throws(SimpleJson.JsonFormatException::class)
    private fun decodePagination(value: Any?): PaginationInfo {
        val objectValue = requiredObject(value)
        return PaginationInfo(
            page = optionalInteger(objectValue["page"]),
            pageSize = optionalInteger(objectValue["pageSize"]),
            totalRows = optionalLong(objectValue["totalRows"]),
            totalPages = optionalInteger(objectValue["totalPages"]),
            hasNextPage = optionalBoolean(objectValue["hasNextPage"]),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    private fun decodeOptionalPagination(value: Any?): PaginationInfo? =
        decodeOptional(value, ::decodePagination)

    @Throws(SimpleJson.JsonFormatException::class)
    private fun <T : Any> decodeOptionalPagedData(
        value: Any?,
        itemDecoder: (Any?) -> T,
    ): PagedData<T>? {
        if (value == null) {
            return null
        }
        val objectValue = requiredObject(value)
        return PagedData(
            items = decodeOptionalList(objectValue["items"], itemDecoder),
            pagination = decodeOptionalPagination(objectValue["pagination"]),
        )
    }

    @Throws(SimpleJson.JsonFormatException::class)
    private fun <T : Any> decodeOptional(
        value: Any?,
        decoder: (Any?) -> T,
    ): T? = if (value == null) null else decoder(value)

    @Throws(SimpleJson.JsonFormatException::class)
    private fun <T : Any> decodeOptionalList(
        value: Any?,
        itemDecoder: (Any?) -> T,
    ): List<T>? = if (value == null) null else decodeList(value, itemDecoder)

    @Throws(SimpleJson.JsonFormatException::class)
    private fun <T : Any> decodeList(
        value: Any?,
        itemDecoder: (Any?) -> T,
    ): List<T> {
        val source = value as? List<*> ?: throw typeError()
        return source.map { item ->
            if (item == null) {
                throw typeError()
            }
            itemDecoder(item)
        }
    }

    @Throws(SimpleJson.JsonFormatException::class)
    private fun requiredObject(value: Any?): Map<String, Any?> {
        val source = value as? Map<*, *> ?: throw typeError()
        val objectValue = LinkedHashMap<String, Any?>(source.size)
        source.forEach { (key, fieldValue) ->
            if (key !is String) {
                throw typeError()
            }
            objectValue[key] = fieldValue
        }
        return objectValue
    }

    @Throws(SimpleJson.JsonFormatException::class)
    private fun optionalString(value: Any?): String? = when (value) {
        null -> null
        is String -> value
        else -> throw typeError()
    }

    @Throws(SimpleJson.JsonFormatException::class)
    private fun optionalBoolean(value: Any?): Boolean? = when (value) {
        null -> null
        is Boolean -> value
        else -> throw typeError()
    }

    @Throws(SimpleJson.JsonFormatException::class)
    private fun optionalInteger(value: Any?): Int? {
        if (value == null) {
            return null
        }
        return try {
            requiredNumber(value).intValueExact()
        } catch (_: ArithmeticException) {
            throw typeError()
        }
    }

    @Throws(SimpleJson.JsonFormatException::class)
    private fun optionalLong(value: Any?): Long? {
        if (value == null) {
            return null
        }
        return try {
            requiredNumber(value).longValueExact()
        } catch (_: ArithmeticException) {
            throw typeError()
        }
    }

    @Throws(SimpleJson.JsonFormatException::class)
    private fun optionalDouble(value: Any?): Double? {
        if (value == null) {
            return null
        }
        val number = requiredNumber(value).toDouble()
        if (!number.isFinite()) {
            throw typeError()
        }
        return number
    }

    @Throws(SimpleJson.JsonFormatException::class)
    private fun requiredNumber(value: Any?): BigDecimal =
        value as? BigDecimal ?: throw typeError()

    @Throws(SimpleJson.JsonFormatException::class)
    private fun optionalInstant(value: Any?): Instant? {
        val text = optionalString(value) ?: return null
        return try {
            OffsetDateTime.parse(text).toInstant()
        } catch (_: DateTimeParseException) {
            throw typeError()
        }
    }

    private fun typeError(): SimpleJson.JsonFormatException =
        SimpleJson.JsonFormatException(
            "JSON value does not match the published response type",
        )

    private fun encodeJsonValue(value: Any?, depth: Int): Any? {
        require(depth <= SimpleJson.MAXIMUM_DEPTH) {
            "JSON output nesting exceeds the safety limit"
        }

        return when (value) {
            null,
            is String,
            is Instant,
            is Boolean,
            is Byte,
            is Short,
            is Int,
            is Long,
            is BigDecimal,
            is Double,
            is Float,
            -> value
            is ApiResponse<*> -> encodeMap(apiResponseFields(value), depth)
            is PagedData<*> -> encodeMap(pagedDataFields(value), depth)
            is PaginationInfo -> encodeMap(paginationFields(value), depth)
            is PingDto -> encodeMap(pingFields(value), depth)
            is FarmDto -> encodeMap(farmFields(value), depth)
            is MonitorDto -> encodeMap(monitorFields(value), depth)
            is AccountSummaryDto -> encodeMap(accountSummaryFields(value), depth)
            is AccountMonitorDto -> encodeMap(accountMonitorFields(value), depth)
            is WorkerDto -> encodeMap(workerFields(value), depth)
            is MinerDto -> encodeMap(minerFields(value), depth)
            is EarningDto -> encodeMap(earningFields(value), depth)
            is PayoutDto -> encodeMap(payoutFields(value), depth)
            is ChartPointDto -> encodeMap(chartPointFields(value), depth)
            is AccountSnapshotDto -> encodeMap(accountSnapshotFields(value), depth)
            is SnapshotDto -> encodeMap(snapshotFields(value), depth)
            is PublicErrorEnvelope -> encodeMap(errorEnvelopeFields(value), depth)
            is Map<*, *> -> encodeMap(value, depth)
            is Iterable<*> -> value.map { encodeJsonValue(it, depth + 1) }
            else -> throw IllegalArgumentException("unsupported JSON output type")
        }
    }

    private fun encodeMap(value: Map<*, *>, depth: Int): Map<String, Any?> {
        val encoded = LinkedHashMap<String, Any?>(value.size)
        value.forEach { (key, fieldValue) ->
            if (key !is String) {
                throw IllegalArgumentException("JSON object key must be a string")
            }
            encoded[key] = encodeJsonValue(fieldValue, depth + 1)
        }
        return encoded
    }

    private fun apiResponseFields(value: ApiResponse<*>): Map<String, Any?> = linkedMapOf(
        "success" to value.success,
        "data" to value.data,
        "pagination" to value.pagination,
        "serverTimeUtc" to value.serverTimeUtc,
    )

    private fun pagedDataFields(value: PagedData<*>): Map<String, Any?> = linkedMapOf(
        "items" to value.items,
        "pagination" to value.pagination,
    )

    private fun paginationFields(value: PaginationInfo): Map<String, Any?> = linkedMapOf(
        "page" to value.page,
        "pageSize" to value.pageSize,
        "totalRows" to value.totalRows,
        "totalPages" to value.totalPages,
        "hasNextPage" to value.hasNextPage,
    )

    private fun pingFields(value: PingDto): Map<String, Any?> = linkedMapOf(
        "service" to value.service,
        "version" to value.version,
        "serverTimeUtc" to value.serverTimeUtc,
    )

    private fun farmFields(value: FarmDto): Map<String, Any?> = linkedMapOf(
        "farmName" to value.farmName,
        "active" to value.active,
        "coin" to value.coin,
        "hashrateUnit" to value.hashrateUnit,
        "totalAccounts" to value.totalAccounts,
        "totalWorkers" to value.totalWorkers,
        "onlineWorkers" to value.onlineWorkers,
        "offlineWorkers" to value.offlineWorkers,
        "totalMiners" to value.totalMiners,
        "onlineMiners" to value.onlineMiners,
        "offlineMiners" to value.offlineMiners,
        "hashrateTHs" to value.hashrateTHs,
        "hashrate1hTHs" to value.hashrate1hTHs,
        "hashrate24hTHs" to value.hashrate24hTHs,
        "balanceBTC" to value.balanceBTC,
        "balanceUSD" to value.balanceUSD,
        "paidBTC" to value.paidBTC,
        "paidUSD" to value.paidUSD,
        "waitingBTC" to value.waitingBTC,
        "waitingUSD" to value.waitingUSD,
        "lastUpdateUtc" to value.lastUpdateUtc,
    )

    private fun monitorFields(value: MonitorDto): Map<String, Any?> = linkedMapOf(
        "farm" to value.farm,
        "accounts" to value.accounts,
    )

    private fun accountSummaryFields(value: AccountSummaryDto): Map<String, Any?> = linkedMapOf(
        "account" to value.account,
        "active" to value.active,
        "hashrateTHs" to value.hashrateTHs,
        "hashrate1hTHs" to value.hashrate1hTHs,
        "hashrate24hTHs" to value.hashrate24hTHs,
        "balanceBTC" to value.balanceBTC,
        "balanceUSD" to value.balanceUSD,
        "paidBTC" to value.paidBTC,
        "paidUSD" to value.paidUSD,
        "waitingBTC" to value.waitingBTC,
        "waitingUSD" to value.waitingUSD,
        "workersTotal" to value.workersTotal,
        "workersOnline" to value.workersOnline,
        "workersOffline" to value.workersOffline,
        "minersTotal" to value.minersTotal,
        "minersOnline" to value.minersOnline,
        "minersOffline" to value.minersOffline,
        "lastShareUtc" to value.lastShareUtc,
        "lastUpdateUtc" to value.lastUpdateUtc,
    )

    private fun accountMonitorFields(value: AccountMonitorDto): Map<String, Any?> = linkedMapOf(
        "summary" to value.summary,
        "accountChart24h" to value.accountChart24h,
        "workers" to value.workers,
        "miners" to value.miners,
    )

    private fun workerFields(value: WorkerDto): Map<String, Any?> = linkedMapOf(
        "workerName" to value.workerName,
        "status" to value.status,
        "hashrateTHs" to value.hashrateTHs,
        "hashrate1hTHs" to value.hashrate1hTHs,
        "hashrate24hTHs" to value.hashrate24hTHs,
        "rejected1h" to value.rejected1h,
        "rejected24h" to value.rejected24h,
        "lastShareUtc" to value.lastShareUtc,
        "lastSeenUtc" to value.lastSeenUtc,
        "chart24h" to value.chart24h,
    )

    private fun minerFields(value: MinerDto): Map<String, Any?> = linkedMapOf(
        "minerKey" to value.minerKey,
        "minerName" to value.minerName,
        "account" to value.account,
        "status" to value.status,
        "model" to value.model,
        "hashrateTHs" to value.hashrateTHs,
        "hashrate1mTHs" to value.hashrate1mTHs,
        "hashrateAverageTHs" to value.hashrateAverageTHs,
        "temperature" to value.temperature,
        "power" to value.power,
        "fan0" to value.fan0,
        "fan1" to value.fan1,
        "poolWorker" to value.poolWorker,
        "poolStatus" to value.poolStatus,
        "accepted" to value.accepted,
        "rejected" to value.rejected,
        "uptimeSeconds" to value.uptimeSeconds,
        "lastSeenUtc" to value.lastSeenUtc,
        "chart24h" to value.chart24h,
    )

    private fun earningFields(value: EarningDto): Map<String, Any?> = linkedMapOf(
        "dateUtc" to value.dateUtc,
        "earnBTC" to value.earnBTC,
        "earnUSD" to value.earnUSD,
        "hashrate24hTHs" to value.hashrate24hTHs,
        "dayProfit" to value.dayProfit,
        "coin" to value.coin,
    )

    private fun payoutFields(value: PayoutDto): Map<String, Any?> = linkedMapOf(
        "dateUtc" to value.dateUtc,
        "amountBTC" to value.amountBTC,
        "amountUSD" to value.amountUSD,
        "status" to value.status,
        "txId" to value.txId,
        "walletMasked" to value.walletMasked,
        "description" to value.description,
    )

    private fun chartPointFields(value: ChartPointDto): Map<String, Any?> = linkedMapOf(
        "timeUtc" to value.timeUtc,
        "hashrateTHs" to value.hashrateTHs,
        "rejectRate" to value.rejectRate,
        "staleRate" to value.staleRate,
        "temperature" to value.temperature,
        "power" to value.power,
    )

    private fun accountSnapshotFields(value: AccountSnapshotDto): Map<String, Any?> = linkedMapOf(
        "account" to value.account,
        "active" to value.active,
        "summary" to value.summary,
        "accountChart24h" to value.accountChart24h,
        "workers" to value.workers,
        "miners" to value.miners,
        "earnings" to value.earnings,
        "payouts" to value.payouts,
    )

    private fun snapshotFields(value: SnapshotDto): Map<String, Any?> = linkedMapOf(
        "farm" to value.farm,
        "accounts" to value.accounts,
    )

    private fun errorEnvelopeFields(value: PublicErrorEnvelope): Map<String, Any?> = linkedMapOf(
        "errorCode" to value.errorCode,
        "retryAfterSeconds" to value.retryAfterSeconds,
        "serverTimeUtc" to value.serverTimeUtc,
    )
}
