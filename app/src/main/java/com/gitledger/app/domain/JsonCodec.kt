package com.gitledger.app.domain

object JsonCodec {

    private const val MAX_DEPTH = 64

    fun encode(snapshot: LedgerSnapshot): String {
        val sb = StringBuilder()
        sb.append("{\"version\":1,")
        sb.append("\"vaults\":[")
        snapshot.vaults.forEachIndexed { i, v ->
            if (i > 0) sb.append(',')
            sb.append("{\"id\":").append(q(v.id))
            sb.append(",\"name\":").append(q(v.name))
            sb.append(",\"kind\":").append(q(v.kind.name))
            sb.append(",\"openingBalance\":").append(v.openingBalance)
            sb.append(",\"archived\":").append(v.archived).append('}')
        }
        sb.append("],\"transactions\":[")
        snapshot.transactions.forEachIndexed { i, t ->
            if (i > 0) sb.append(',')
            sb.append("{\"id\":").append(q(t.id))
            sb.append(",\"kind\":").append(q(t.kind.name))
            sb.append(",\"amount\":").append(t.amount)
            sb.append(",\"dateEpochDay\":").append(t.dateEpochDay)
            sb.append(",\"vaultId\":").append(q(t.vaultId))
            sb.append(",\"targetVaultId\":").append(qn(t.targetVaultId))
            sb.append(",\"category\":").append(q(t.category))
            sb.append(",\"note\":").append(q(t.note))
            sb.append(",\"linkedDebtId\":").append(qn(t.linkedDebtId))
            sb.append(",\"linkedPaymentId\":").append(qn(t.linkedPaymentId)).append('}')
        }
        sb.append("],\"notes\":[")
        snapshot.notes.forEachIndexed { i, n ->
            if (i > 0) sb.append(',')
            sb.append("{\"dateEpochDay\":").append(n.dateEpochDay)
            sb.append(",\"content\":").append(q(n.content)).append('}')
        }
        sb.append("],\"debts\":[")
        snapshot.debts.forEachIndexed { i, d ->
            if (i > 0) sb.append(',')
            sb.append("{\"id\":").append(q(d.id))
            sb.append(",\"direction\":").append(q(d.direction.name))
            sb.append(",\"counterparty\":").append(q(d.counterparty))
            sb.append(",\"principalAmount\":").append(d.principalAmount)
            sb.append(",\"createdEpochDay\":").append(d.createdEpochDay)
            sb.append(",\"dueEpochDay\":").append(d.dueEpochDay ?: "null")
            sb.append(",\"note\":").append(q(d.note))
            sb.append(",\"linkedVaultId\":").append(qn(d.linkedVaultId)).append('}')
        }
        sb.append("],\"payments\":[")
        snapshot.payments.forEachIndexed { i, p ->
            if (i > 0) sb.append(',')
            sb.append("{\"id\":").append(q(p.id))
            sb.append(",\"debtId\":").append(q(p.debtId))
            sb.append(",\"amount\":").append(p.amount)
            sb.append(",\"dateEpochDay\":").append(p.dateEpochDay)
            sb.append(",\"vaultId\":").append(qn(p.vaultId))
            sb.append(",\"note\":").append(q(p.note)).append('}')
        }
        sb.append("]}")
        return sb.toString()
    }

    fun decode(raw: String): LedgerResult<LedgerSnapshot> {
        return try {
            val parser = Parser(raw)
            val root = parser.parseObject()
            parser.ensureEof()
            val version = optLong(root, "version")
            if (version != null && version != 1L) {
                return LedgerResult.Err(ValidationError("Unsupported backup version: $version"))
            }
            val vaults = root.optList("vaults").map {
                val o = it as? Map<*, *> ?: throw IllegalArgumentException("Invalid vault object")
                Vault(
                    id = reqStr(o, "id"),
                    name = reqStr(o, "name"),
                    kind = VaultKind.valueOf(reqStr(o, "kind")),
                    openingBalance = reqLong(o, "openingBalance"),
                    archived = optBool(o, "archived", false)
                )
            }
            val transactions = root.optList("transactions").map {
                val o = it as? Map<*, *> ?: throw IllegalArgumentException("Invalid transaction object")
                Transaction(
                    id = reqStr(o, "id"),
                    kind = TransactionKind.valueOf(reqStr(o, "kind")),
                    amount = reqLong(o, "amount"),
                    dateEpochDay = reqLong(o, "dateEpochDay"),
                    vaultId = reqStr(o, "vaultId"),
                    targetVaultId = optStr(o, "targetVaultId"),
                    category = reqStr(o, "category"),
                    note = optStr(o, "note") ?: "",
                    linkedDebtId = optStr(o, "linkedDebtId"),
                    linkedPaymentId = optStr(o, "linkedPaymentId")
                )
            }
            val notes = root.optList("notes").map {
                val o = it as? Map<*, *> ?: throw IllegalArgumentException("Invalid note object")
                DailyNote(
                    dateEpochDay = reqLong(o, "dateEpochDay"),
                    content = reqStr(o, "content")
                )
            }
            val debts = root.optList("debts").map {
                val o = it as? Map<*, *> ?: throw IllegalArgumentException("Invalid debt object")
                Debt(
                    id = reqStr(o, "id"),
                    direction = DebtDirection.valueOf(reqStr(o, "direction")),
                    counterparty = reqStr(o, "counterparty"),
                    principalAmount = reqLong(o, "principalAmount"),
                    createdEpochDay = reqLong(o, "createdEpochDay"),
                    dueEpochDay = optLong(o, "dueEpochDay"),
                    note = optStr(o, "note") ?: "",
                    linkedVaultId = optStr(o, "linkedVaultId")
                )
            }
            val payments = root.optList("payments").map {
                val o = it as? Map<*, *> ?: throw IllegalArgumentException("Invalid payment object")
                DebtPayment(
                    id = reqStr(o, "id"),
                    debtId = reqStr(o, "debtId"),
                    amount = reqLong(o, "amount"),
                    dateEpochDay = reqLong(o, "dateEpochDay"),
                    vaultId = optStr(o, "vaultId"),
                    note = optStr(o, "note") ?: ""
                )
            }
            val vaultIds = vaults.map { it.id }.toSet()
            val debtIds = debts.map { it.id }.toSet()
            val paymentIds = payments.map { it.id }.toSet()
            if (vaultIds.size != vaults.size) {
                return LedgerResult.Err(ValidationError("Duplicate vault ID in backup"))
            }
            if (transactions.map { it.id }.toSet().size != transactions.size) {
                return LedgerResult.Err(ValidationError("Duplicate transaction ID in backup"))
            }
            if (debtIds.size != debts.size) {
                return LedgerResult.Err(ValidationError("Duplicate debt ID in backup"))
            }
            if (paymentIds.size != payments.size) {
                return LedgerResult.Err(ValidationError("Duplicate payment ID in backup"))
            }
            if (notes.map { it.dateEpochDay }.toSet().size != notes.size) {
                return LedgerResult.Err(ValidationError("Duplicate daily note date in backup"))
            }
            if (vaults.any { it.openingBalance < 0L || it.id.isBlank() || it.name.isBlank() }) {
                return LedgerResult.Err(ValidationError("Invalid vault entry in backup"))
            }
            if (transactions.any { it.id.isBlank() || it.category.isBlank() || it.amount <= 0L || it.vaultId !in vaultIds }) {
                return LedgerResult.Err(ValidationError("Invalid transaction entry in backup"))
            }
            if (transactions.any { it.kind == TransactionKind.TRANSFER && (it.targetVaultId == null || it.targetVaultId !in vaultIds || it.targetVaultId == it.vaultId) }) {
                return LedgerResult.Err(ValidationError("Invalid transfer target in backup"))
            }
            if (transactions.any { it.kind != TransactionKind.TRANSFER && it.targetVaultId != null }) {
                return LedgerResult.Err(ValidationError("Non-transfer transaction cannot have target vault"))
            }
            if (transactions.any { it.linkedDebtId != null && it.linkedDebtId !in debtIds }) {
                return LedgerResult.Err(ValidationError("Invalid transaction debt reference in backup"))
            }
            if (transactions.any { it.linkedPaymentId != null && it.linkedPaymentId !in paymentIds }) {
                return LedgerResult.Err(ValidationError("Invalid transaction payment reference in backup"))
            }
            if (debts.any { it.id.isBlank() || it.principalAmount <= 0L || it.counterparty.isBlank() }) {
                return LedgerResult.Err(ValidationError("Invalid debt entry in backup"))
            }
            if (debts.any { it.linkedVaultId != null && it.linkedVaultId !in vaultIds }) {
                return LedgerResult.Err(ValidationError("Invalid debt vault reference in backup"))
            }
            if (payments.any { it.id.isBlank() || it.amount <= 0L || it.debtId !in debtIds || (it.vaultId != null && it.vaultId !in vaultIds) }) {
                return LedgerResult.Err(ValidationError("Invalid payment entry in backup"))
            }
            val paidByDebt = HashMap<String, Long>()
            for (pay in payments) {
                paidByDebt[pay.debtId] = LedgerEngine.safeAdd(paidByDebt[pay.debtId] ?: 0L, pay.amount)
            }
            if (debts.any { (paidByDebt[it.id] ?: 0L) > it.principalAmount }) {
                return LedgerResult.Err(ValidationError("Payment total exceeds debt principal in backup"))
            }
            LedgerResult.Ok(LedgerSnapshot(vaults, transactions, notes, debts, payments))
        } catch (e: Exception) {
            LedgerResult.Err(ValidationError(e.message ?: "Malformed JSON backup"))
        }
    }

    private fun q(s: String): String {
        val sb = StringBuilder(s.length + 2)
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append("\\u%04x".format(ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
        return sb.toString()
    }

    private fun qn(s: String?): String = if (s == null) "null" else q(s)

    private fun reqStr(o: Map<*, *>, key: String): String {
        val v = o[key]
        return v as? String ?: throw IllegalArgumentException("Missing string field: $key")
    }

    private fun optStr(o: Map<*, *>, key: String): String? {
        val v = o[key] ?: return null
        return v as? String ?: throw IllegalArgumentException("Invalid string field: $key")
    }

    private fun optBool(o: Map<*, *>, key: String, default: Boolean): Boolean {
        val v = o[key] ?: return default
        return v as? Boolean ?: throw IllegalArgumentException("Invalid boolean field: $key")
    }

    private fun reqLong(o: Map<*, *>, key: String): Long {
        val v = o[key]
        return v as? Long ?: throw IllegalArgumentException("Missing integer field: $key")
    }

    private fun optLong(o: Map<*, *>, key: String): Long? {
        val v = o[key] ?: return null
        return v as? Long ?: throw IllegalArgumentException("Invalid integer field: $key")
    }

    private fun Map<String, Any?>.optList(key: String): List<*> {
        val v = this[key] ?: return emptyList<Any>()
        return v as? List<*> ?: throw IllegalArgumentException("Expected array for field: $key")
    }

    private class Parser(private val src: String) {
        private var pos = 0
        private var depth = 0

        fun ensureEof() {
            skipWs()
            if (pos != src.length) throw IllegalArgumentException("Trailing data at $pos")
        }

        fun parseObject(): Map<String, Any?> {
            enterDepth()
            try {
                skipWs()
                expect('{')
                val map = LinkedHashMap<String, Any?>()
                skipWs()
                if (peek() == '}') {
                    pos++
                    return map
                }
                while (true) {
                    skipWs()
                    val key = parseString()
                    if (map.containsKey(key)) throw IllegalArgumentException("Duplicate key: $key")
                    skipWs()
                    expect(':')
                    val value = parseValue()
                    map[key] = value
                    skipWs()
                    when (peek()) {
                        ',' -> pos++
                        '}' -> {
                            pos++
                            return map
                        }
                        else -> throw IllegalArgumentException("Expected ',' or '}' at $pos")
                    }
                }
            } finally {
                depth--
            }
        }

        private fun parseArray(): List<Any?> {
            enterDepth()
            try {
                expect('[')
                val list = ArrayList<Any?>()
                skipWs()
                if (peek() == ']') {
                    pos++
                    return list
                }
                while (true) {
                    list.add(parseValue())
                    skipWs()
                    when (peek()) {
                        ',' -> pos++
                        ']' -> {
                            pos++
                            return list
                        }
                        else -> throw IllegalArgumentException("Expected ',' or ']' at $pos")
                    }
                }
            } finally {
                depth--
            }
        }

        private fun enterDepth() {
            depth++
            if (depth > MAX_DEPTH) throw IllegalArgumentException("JSON nesting too deep")
        }

        private fun parseValue(): Any? {
            skipWs()
            return when (peek()) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> {
                    expectWord("true")
                    true
                }
                'f' -> {
                    expectWord("false")
                    false
                }
                'n' -> {
                    expectWord("null")
                    null
                }
                '-', in '0'..'9' -> parseLong()
                else -> throw IllegalArgumentException("Unexpected character at $pos")
            }
        }

        private fun parseString(): String {
            expect('"')
            val sb = StringBuilder()
            while (pos < src.length) {
                val ch = src[pos++]
                if (ch == '"') return sb.toString()
                if (ch.code < 0x20) throw IllegalArgumentException("Unescaped control character in string")
                if (ch == '\\') {
                    if (pos >= src.length) throw IllegalArgumentException("Unterminated escape")
                    when (val esc = src[pos++]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (pos + 4 > src.length) throw IllegalArgumentException("Invalid unicode escape")
                            val hex = src.substring(pos, pos + 4)
                            if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
                                throw IllegalArgumentException("Invalid unicode escape digits")
                            }
                            sb.append(hex.toInt(16).toChar())
                            pos += 4
                        }
                        else -> throw IllegalArgumentException("Invalid escape: $esc")
                    }
                } else {
                    sb.append(ch)
                }
            }
            throw IllegalArgumentException("Unterminated string")
        }

        private fun parseLong(): Long {
            val start = pos
            if (peek() == '-') pos++
            if (pos >= src.length || src[pos] !in '0'..'9') {
                throw IllegalArgumentException("Invalid integer at $start")
            }
            if (src[pos] == '0' && pos + 1 < src.length && src[pos + 1] in '0'..'9') {
                throw IllegalArgumentException("Leading zero in integer at $start")
            }
            while (pos < src.length && src[pos] in '0'..'9') pos++
            return src.substring(start, pos).toLong()
        }

        private fun skipWs() {
            while (pos < src.length && (src[pos] == ' ' || src[pos] == '\n' || src[pos] == '\r' || src[pos] == '\t')) {
                pos++
            }
        }

        private fun peek(): Char = if (pos < src.length) src[pos] else '\u0000'

        private fun expect(c: Char) {
            if (pos >= src.length || src[pos] != c) throw IllegalArgumentException("Expected '$c' at $pos")
            pos++
        }

        private fun expectWord(word: String) {
            if (!src.startsWith(word, pos)) throw IllegalArgumentException("Expected '$word' at $pos")
            pos += word.length
        }
    }
}
