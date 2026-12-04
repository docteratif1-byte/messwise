package com.kodawick.messwise.core

/**
 * Raast person-to-person QR for a Pakistani IBAN (State Bank of Pakistan P2P QR standard, 2 March 2022), laid out the
 * way Pakistani bank apps make it (Faysal Bank and Easypaisa):
 *   00 "02" (format) · 01 "11" (static) · 02 "00" (scheme) · 04 IBAN · 10 CRC.
 * Bank apps write scheme "00"; Easypaisa and JazzCash fail to read the "30" given in the standard. As in the banks'
 * own QR codes there is no amount in it: the payer types the amount, which MessWise shows next to the code.
 */
object RaastQr {
    private val PK_IBAN = Regex("PK[0-9]{2}[A-Z]{4}[0-9]{16}")

    fun cleanIban(s: String): String = s.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }

    /** Shape and ISO 13616 check digits (mod 97 = 1), so a mistyped IBAN is caught. */
    fun ibanOk(raw: String): Boolean {
        val s = cleanIban(raw)
        if (!PK_IBAN.matches(s)) return false
        var r = 0
        for (c in s.drop(4) + s.take(4)) {
            r = if (c in 'A'..'Z') (r * 100 + (c - 'A' + 10)) % 97 else (r * 10 + (c - '0')) % 97
        }
        return r == 1
    }

    fun p2p(iban: String): String {
        val i = cleanIban(iban)
        require(ibanOk(i)) { "not a valid Pakistani IBAN" }
        val body = tlv("00", "02") + tlv("01", "11") + tlv("02", "00") + tlv("04", i) + "1004"
        return body + crc16(body)
    }

    private fun tlv(id: String, value: String) = id + value.length.toString().padStart(2, '0') + value

    /** CRC-16/CCITT-FALSE (polynomial 0x1021, start 0xFFFF), as EMVCo QR codes use; four upper-case hex digits. */
    fun crc16(s: String): String {
        var crc = 0xFFFF
        for (b in s.toByteArray(Charsets.UTF_8)) {
            crc = crc xor ((b.toInt() and 0xFF) shl 8)
            repeat(8) { crc = if (crc and 0x8000 != 0) (crc shl 1) xor 0x1021 else crc shl 1 }
            crc = crc and 0xFFFF
        }
        return crc.toString(16).uppercase().padStart(4, '0')
    }

    /** "PK36 SCBL 0000 0011 2345 6702", easier to read and check. */
    fun groupIban(iban: String): String = cleanIban(iban).chunked(4).joinToString(" ")

    /** 03001234567 from "+92 300 1234567", "923001234567" or "0300-1234567"; null if it is not a Pakistani mobile number. */
    fun mobile(raw: String): String? {
        var d = raw.filter { it in '0'..'9' }
        if (d.length == 12 && d.startsWith("923")) d = "0" + d.drop(2)
        return d.takeIf { Regex("03[0-9]{9}").matches(it) }
    }
}
