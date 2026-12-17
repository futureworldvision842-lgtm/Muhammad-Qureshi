package com.example.data

import com.example.BuildConfig
import com.example.domain.model.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

sealed class ApiResult<out T> {
    data class Success<T>(val data: T) : ApiResult<T>()
    data class Error(val message: String, val code: Int = 0) : ApiResult<Nothing>()
}

data class AuthApiPayload(
    val user: UserProfile,
    val wallet: WalletAccount,
    val sessionToken: String,
    val transactions: List<LedgerTransaction> = emptyList()
)

data class RemotePostResult(
    val post: ActionPost,
    val wallet: WalletAccount?,
    val receiptHash: String?
)

data class RemoteVoteResult(
    val receipt: String,
    val yes: Int,
    val no: Int,
    val abstain: Int,
    val status: String,
    val projectWalletId: String?
)

data class RemoteTransferResult(
    val transferId: String,
    val wallet: WalletAccount?,
    val receipt: String,
    val notice: String
)

data class LedgerVerifyResult(
    val valid: Boolean,
    val checked: Int,
    val headHash: String,
    val notice: String
)

class GaigsNetworkClient {
    private val apiBase = BuildConfig.GAIGS_API_BASE.trimEnd('/')
    private val defaultHub = BuildConfig.JARVIS_HUB_URL.trimEnd('/')

    private suspend fun requestJson(
        fullUrl: String,
        method: String = "GET",
        body: JSONObject? = null,
        bearerToken: String? = null,
        timeoutMs: Int = 12000
    ): ApiResult<JSONObject> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val url = URL(fullUrl)
            if (url.protocol != "https" && url.protocol != "http") {
                return@withContext ApiResult.Error("Unsupported URL protocol.")
            }
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = method
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                setRequestProperty("Accept", "application/json")
                setRequestProperty("X-Gaigs-Client", "native")
                setRequestProperty("X-Gaigs-Request", "app")
                if (!bearerToken.isNullOrBlank()) {
                    setRequestProperty("Authorization", "Bearer $bearerToken")
                }
                if (body != null) {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    OutputStreamWriter(outputStream, Charsets.UTF_8).use { writer ->
                        writer.write(body.toString())
                    }
                }
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            val json = runCatching {
                if (raw.isBlank()) JSONObject() else JSONObject(raw)
            }.getOrElse {
                JSONObject().put("raw", raw)
            }
            if (code in 200..299) {
                ApiResult.Success(json)
            } else {
                val errMsg = json.optString("error").ifBlank { "Service returned HTTP $code." }
                ApiResult.Error(errMsg, code)
            }
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "Network request failed.")
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun fetchMissionBrief(hubUrl: String = defaultHub): ApiResult<MissionBrief> {
        val base = hubUrl.ifBlank { defaultHub }.trimEnd('/')
        return when (val res = requestJson("$base/api/mission-brief", timeoutMs = 12000)) {
            is ApiResult.Error -> ApiResult.Error(res.message, res.code)
            is ApiResult.Success -> {
                val root = res.data
                val signalsArr = root.optJSONArray("signals") ?: JSONArray()
                val signals = buildList {
                    for (i in 0 until signalsArr.length()) {
                        val obj = signalsArr.optJSONObject(i) ?: continue
                        val srcObj = obj.optJSONObject("source")
                        add(
                            MissionSignal(
                                id = obj.optString("id", "sig_$i"),
                                title = obj.optString("title", "Signal"),
                                summary = obj.optString("summary", ""),
                                problem = obj.optString("problem", obj.optString("summary", "")),
                                suggestedAction = obj.optString(
                                    "suggestedAction",
                                    "Verify locally, identify responsible people and open a source-linked discussion."
                                ),
                                priority = obj.optString("priority", "watch"),
                                location = obj.optString("location", obj.optString("category", "Global")),
                                category = obj.optString("category", ""),
                                url = obj.optString("url", ""),
                                sourceName = srcObj?.optString("name")?.ifBlank { null }
                                    ?: obj.optString("source", "Official source"),
                                publishedAt = obj.optString("publishedAt", "")
                            )
                        )
                    }
                }
                val statusArr = root.optJSONArray("sourceStatus") ?: JSONArray()
                val statuses = buildList {
                    for (i in 0 until statusArr.length()) {
                        val s = statusArr.optJSONObject(i) ?: continue
                        add(
                            MissionSourceStatus(
                                name = s.optString("name", "Source"),
                                ok = s.optBoolean("ok", false),
                                count = s.optInt("count", 0),
                                message = s.optString("message", "")
                            )
                        )
                    }
                }
                ApiResult.Success(
                    MissionBrief(
                        generatedAt = root.optString("generatedAt").ifBlank { null },
                        signals = signals,
                        sourceStatus = statuses,
                        error = root.optString("error").ifBlank { null }
                    )
                )
            }
        }
    }

    suspend fun askJarvisRemote(
        hubUrl: String = defaultHub,
        prompt: String,
        scope: String,
        contextJson: JSONObject
    ): ApiResult<Pair<String, String?>> {
        val base = hubUrl.ifBlank { defaultHub }.trimEnd('/')
        val payload = JSONObject()
            .put("prompt", prompt)
            .put("scope", scope)
            .put("context", contextJson)
        return when (val res = requestJson("$base/api/jarvis-assist", "POST", payload, timeoutMs = 15000)) {
            is ApiResult.Error -> ApiResult.Error(res.message, res.code)
            is ApiResult.Success -> {
                val ans = res.data.optString("answer").trim()
                val auditId = res.data.optString("auditId").ifBlank { null }
                if (ans.isBlank()) ApiResult.Error("JARVIS server returned an empty response.")
                else ApiResult.Success(ans to auditId)
            }
        }
    }

    suspend fun fetchAgentHub(bridgeUrl: String): ApiResult<Pair<String, List<JarvisAgentInfo>>> {
        val base = bridgeUrl.trimEnd('/')
        return when (val res = requestJson("$base/api/agent-hub", timeoutMs = 6000)) {
            is ApiResult.Error -> ApiResult.Error(res.message, res.code)
            is ApiResult.Success -> {
                val online = res.data.optBoolean("online", true)
                val name = res.data.optString("name", "JARVIS PC bridge")
                val msg = if (!online) {
                    res.data.optString("message", "JARVIS cloud heartbeat is waiting for the PC supervisor.")
                } else {
                    "Live heartbeat received from $name. Commands still require confirmation."
                }
                val arr = res.data.optJSONArray("agents") ?: JSONArray()
                val agents = buildList {
                    for (i in 0 until arr.length()) {
                        val a = arr.optJSONObject(i) ?: continue
                        add(
                            JarvisAgentInfo(
                                id = a.optString("id", a.optString("name", "agent_$i").lowercase()),
                                name = a.optString("name", "Agent"),
                                status = a.optString("status", "unknown"),
                                detail = a.optString("detail", "No telemetry received."),
                                lastSeen = a.optString("lastSeen").ifBlank { null }
                            )
                        )
                    }
                }
                ApiResult.Success(msg to agents)
            }
        }
    }

    suspend fun registerAccount(
        fullName: String,
        email: String,
        password: String,
        country: String,
        city: String
    ): ApiResult<AuthApiPayload> {
        val body = JSONObject()
            .put("fullName", fullName)
            .put("email", email)
            .put("password", password)
            .put("country", country)
            .put("city", city)
        return when (val res = requestJson("$apiBase/api/auth/register", "POST", body)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> parseAuthPayload(res.data)
        }
    }

    suspend fun loginAccount(email: String, password: String): ApiResult<AuthApiPayload> {
        val body = JSONObject()
            .put("email", email)
            .put("password", password)
        return when (val res = requestJson("$apiBase/api/auth/login", "POST", body)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> parseAuthPayload(res.data)
        }
    }

    suspend fun fetchAccountSnapshot(token: String): ApiResult<AuthApiPayload> {
        return when (val res = requestJson("$apiBase/api/auth/me", "GET", bearerToken = token)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> parseAuthPayload(res.data, fallbackToken = token)
        }
    }

    suspend fun fetchPosts(scope: String? = null): ApiResult<List<ActionPost>> {
        val suffix = if (scope.isNullOrBlank()) "" else "?scope=${URLEncoder.encode(scope, "UTF-8")}"
        return when (val res = requestJson("$apiBase/api/posts$suffix", "GET")) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val arr = res.data.optJSONArray("posts") ?: JSONArray()
                ApiResult.Success(buildList {
                    for (i in 0 until arr.length()) {
                        add(parsePost(arr.getJSONObject(i)))
                    }
                })
            }
        }
    }

    suspend fun createRemotePost(
        token: String,
        type: String,
        scope: String,
        text: String,
        location: String,
        lat: Double? = null,
        lng: Double? = null
    ): ApiResult<RemotePostResult> {
        val body = JSONObject()
            .put("type", type)
            .put("scope", scope)
            .put("text", text)
            .put("location", location)
        if (lat != null && lng != null) {
            body.put("lat", lat).put("lng", lng)
        }
        return when (val res = requestJson("$apiBase/api/posts", "POST", body, bearerToken = token)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val postObj = res.data.optJSONObject("post") ?: return ApiResult.Error("Invalid post response.")
                val walletObj = res.data.optJSONObject("wallet")
                val receipt = res.data.optString("ledgerReceipt").ifBlank { null }
                ApiResult.Success(
                    RemotePostResult(
                        post = parsePost(postObj),
                        wallet = walletObj?.let { parseWallet(it) },
                        receiptHash = receipt
                    )
                )
            }
        }
    }

    suspend fun fetchProposals(): ApiResult<List<Proposal>> {
        return when (val res = requestJson("$apiBase/api/governance/proposals", "GET")) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val arr = res.data.optJSONArray("proposals") ?: JSONArray()
                ApiResult.Success(buildList {
                    for (i in 0 until arr.length()) {
                        add(parseProposal(arr.getJSONObject(i)))
                    }
                })
            }
        }
    }

    suspend fun createRemoteProposal(
        token: String,
        title: String,
        scope: String,
        description: String,
        evidence: String,
        budget: Long
    ): ApiResult<Proposal> {
        val body = JSONObject()
            .put("title", title)
            .put("scope", scope)
            .put("description", description)
            .put("evidence", evidence)
            .put("budget", budget)
        return when (val res = requestJson("$apiBase/api/governance/proposals", "POST", body, bearerToken = token)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val obj = res.data.optJSONObject("proposal") ?: return ApiResult.Error("Invalid proposal response.")
                ApiResult.Success(parseProposal(obj))
            }
        }
    }

    suspend fun castRemoteVote(token: String, proposalId: String, choice: String): ApiResult<RemoteVoteResult> {
        val body = JSONObject().put("choice", choice)
        val encoded = URLEncoder.encode(proposalId, "UTF-8")
        return when (val res = requestJson("$apiBase/api/governance/proposals/$encoded/vote", "POST", body, bearerToken = token)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val tally = res.data.optJSONObject("tally") ?: JSONObject()
                ApiResult.Success(
                    RemoteVoteResult(
                        receipt = res.data.optString("receipt", ""),
                        yes = tally.optInt("yes", 0),
                        no = tally.optInt("no", 0),
                        abstain = tally.optInt("abstain", 0),
                        status = res.data.optString("status", "voting"),
                        projectWalletId = res.data.optString("projectWalletId").ifBlank { null }
                    )
                )
            }
        }
    }

    suspend fun transferRemoteCredits(
        token: String,
        recipientWalletId: String,
        amount: Long,
        purpose: String
    ): ApiResult<RemoteTransferResult> {
        val body = JSONObject()
            .put("recipientWalletId", recipientWalletId)
            .put("amount", amount)
            .put("purpose", purpose)
        return when (val res = requestJson("$apiBase/api/wallet/transfer", "POST", body, bearerToken = token)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                ApiResult.Success(
                    RemoteTransferResult(
                        transferId = res.data.optString("transferId", ""),
                        wallet = res.data.optJSONObject("wallet")?.let { parseWallet(it) },
                        receipt = res.data.optString("receipt", ""),
                        notice = res.data.optString("notice", "Closed-loop GAIGS Credits only.")
                    )
                )
            }
        }
    }

    suspend fun verifyRemoteLedger(token: String): ApiResult<LedgerVerifyResult> {
        return when (val res = requestJson("$apiBase/api/ledger/verify", "GET", bearerToken = token)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> ApiResult.Success(
                LedgerVerifyResult(
                    valid = res.data.optBoolean("valid", false),
                    checked = res.data.optInt("checked", 0),
                    headHash = res.data.optString("headHash", ""),
                    notice = res.data.optString("notice", "")
                )
            )
        }
    }

    suspend fun fetchRoomMessages(token: String, type: String): ApiResult<List<PublicRoomMessage>> {
        return when (val res = requestJson("$apiBase/api/messaging/rooms?type=${URLEncoder.encode(type, "UTF-8")}", "GET", bearerToken = token)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val room = res.data.optJSONObject("room")
                val roomKey = room?.optString("key", type) ?: type
                val arr = res.data.optJSONArray("messages") ?: JSONArray()
                ApiResult.Success(buildList {
                    for (i in 0 until arr.length()) {
                        val m = arr.optJSONObject(i) ?: continue
                        add(
                            PublicRoomMessage(
                                id = m.optString("id", "rm_$i"),
                                roomType = type,
                                roomKey = roomKey,
                                senderId = m.optString("senderId", ""),
                                senderName = m.optString("senderName", "Member"),
                                text = m.optString("text", ""),
                                previousHash = m.optString("previousHash", ""),
                                receipt = m.optString("receipt", ""),
                                createdAt = m.optString("createdAt", "")
                            )
                        )
                    }
                })
            }
        }
    }

    suspend fun postRoomMessage(token: String, type: String, text: String): ApiResult<PublicRoomMessage> {
        val body = JSONObject().put("type", type).put("text", text)
        return when (val res = requestJson("$apiBase/api/messaging/rooms", "POST", body, bearerToken = token)) {
            is ApiResult.Error -> res
            is ApiResult.Success -> {
                val m = res.data.optJSONObject("message") ?: return ApiResult.Error("Invalid message response.")
                ApiResult.Success(
                    PublicRoomMessage(
                        id = m.optString("id", "rm_${System.currentTimeMillis()}"),
                        roomType = type,
                        roomKey = type,
                        senderId = m.optString("senderId", ""),
                        senderName = m.optString("senderName", "Member"),
                        text = m.optString("text", text),
                        previousHash = m.optString("previousHash", ""),
                        receipt = m.optString("receipt", ""),
                        createdAt = m.optString("createdAt", "")
                    )
                )
            }
        }
    }

    private fun parseAuthPayload(root: JSONObject, fallbackToken: String = ""): ApiResult<AuthApiPayload> {
        val uObj = root.optJSONObject("user") ?: return ApiResult.Error("Invalid user payload.")
        val wObj = root.optJSONObject("wallet")
        val token = root.optString("sessionToken").ifBlank { fallbackToken }
        val user = UserProfile(
            uid = uObj.optString("uid"),
            name = uObj.optString("name"),
            email = uObj.optString("email"),
            country = uObj.optString("country"),
            city = uObj.optString("city"),
            skills = uObj.optString("skills", ""),
            bio = uObj.optString("bio", ""),
            locationPublic = uObj.optBoolean("locationPublic", false),
            lat = if (uObj.isNull("lat")) null else uObj.optDouble("lat"),
            lng = if (uObj.isNull("lng")) null else uObj.optDouble("lng"),
            emailVerified = uObj.optBoolean("emailVerified", false),
            kycStatus = uObj.optString("kycStatus", "not-collected"),
            accountMode = "sites"
        )
        val wallet = wObj?.let { parseWallet(it) } ?: WalletAccount()
        val txArr = root.optJSONArray("transactions") ?: JSONArray()
        val txs = buildList {
            for (i in 0 until txArr.length()) {
                val t = txArr.optJSONObject(i) ?: continue
                val amt = t.optLong("amount", 0L)
                add(
                    LedgerTransaction(
                        id = t.optString("id"),
                        date = t.optString("date"),
                        type = t.optString("type"),
                        desc = t.optString("desc"),
                        amount = amt,
                        direction = if (amt >= 0) "credit" else "debit",
                        proof = t.optString("proof"),
                        status = "recorded",
                        previousHash = t.optString("previousHash"),
                        entryHash = t.optString("entryHash"),
                        currency = t.optString("currency", "GCR")
                    )
                )
            }
        }
        return ApiResult.Success(AuthApiPayload(user, wallet, token, txs))
    }

    private fun parseWallet(w: JSONObject) = WalletAccount(
        id = w.optString("id", "GAIGS-MVP"),
        currency = w.optString("currency", "GCR"),
        available = w.optLong("available", 0L),
        reserved = w.optLong("reserved", 0L),
        status = w.optString("status", "mvp"),
        createdAt = w.optString("createdAt", "")
    )

    private fun parsePost(p: JSONObject): ActionPost {
        val name = p.optString("name", "Member")
        val initials = p.optString("initials").ifBlank {
            name.split(Regex("\\s+")).take(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("")
        }.ifBlank { "M" }
        return ActionPost(
            id = p.optString("id", "post_${System.currentTimeMillis()}"),
            authorId = p.optString("userId", name),
            name = name,
            initials = initials,
            scope = p.optString("scope", "Global"),
            time = p.optString("time", "Just now"),
            type = p.optString("type", "Discussion"),
            text = p.optString("text", ""),
            media = p.optString("media", "No media attached"),
            location = p.optString("location", ""),
            reward = p.optInt("reward", 0),
            createdAt = java.time.Instant.now().toString()
        )
    }

    private fun parseProposal(p: JSONObject): Proposal = Proposal(
        id = p.optString("id", "prop_${System.currentTimeMillis()}"),
        title = p.optString("title", "Untitled proposal"),
        scope = p.optString("scope", "Global"),
        summary = p.optString("summary", ""),
        budget = p.optLong("budget", 0L),
        rulesVersion = p.optString("rulesVersion", "GAIGS-GOV-2026-1"),
        status = p.optString("status", "Voting"),
        yes = p.optInt("yes", 0),
        no = p.optInt("no", 0),
        abstain = p.optInt("abstain", 0),
        eligibleCount = if (p.isNull("eligibleCount")) null else p.optInt("eligibleCount"),
        eligibilityNote = p.optString("eligibilityNote", "Eligibility is not tracked yet (no community membership in this demo)."),
        deadline = p.optString("deadline", ""),
        closesAt = p.optString("closesAt").ifBlank { null },
        evidenceCount = p.optInt("evidence", 1),
        risk = p.optString("risk", "Rules engine"),
        projectWalletId = p.optString("projectWalletId").ifBlank { null }
    )
}
