package dev.clean.play.ui

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class QrCodeTest {
    @Test
    fun reedSolomonMatchesTheWorkedExampleFromTheStandard() {
        // "HELLO WORLD", version 1-M: the data codewords and error correction published
        // in the usual worked example of the QR standard.
        val data = intArrayOf(32, 91, 11, 120, 209, 114, 220, 77, 67, 64, 236, 17, 236, 17, 236, 17).map { it.toByte() }.toByteArray()
        val ecc = QrCode.ReedSolomon.remainder(data, QrCode.ReedSolomon.divisor(10))
        assertArrayEquals(intArrayOf(196, 35, 39, 119, 235, 215, 231, 226, 93, 23), ecc.map { it.toInt() and 0xFF }.toIntArray())
    }

    @Test
    fun formatAndVersionBitsMatchTheStandardsTables() {
        assertEquals(0b101010000010010, QrCode.formatBits(0)) // level M, mask 0
        assertEquals(0b100000011001110, QrCode.formatBits(5)) // level M, mask 5
        assertEquals(0x07C94, QrCode.versionBits(7))
        assertEquals(0x0A4D3, QrCode.versionBits(10))
    }

    @Test
    fun sizesMatchTheStandard() {
        val byteCapacityAtM = listOf(14, 26, 42, 62, 84, 106, 122, 152, 180, 213)
        assertEquals(byteCapacityAtM, (1..10).map { QrCode.capacity(it) })
        assertArrayEquals(intArrayOf(6, 22, 38), QrCode.alignmentPositions(7))
        assertArrayEquals(intArrayOf(6, 28, 50), QrCode.alignmentPositions(10))
        assertEquals(21, QrCode.encode("hi").size)
        assertEquals(57, QrCode.encode("x".repeat(213)).size)
    }

    @Test
    fun theDataReadsBackOutOfTheDrawnSymbol() {
        for (text in SAMPLES) assertEquals(text, readBack(QrCode.encode(text)))
    }

    @Test
    fun wifiCodesEscapeTheirSpecialCharacters() {
        assertEquals("WIFI:T:WPA;S:Play\\;Room;P:a\\:b\\\\c;;", wifiCode("Play;Room", "a:b\\c"))
        assertEquals("WIFI:T:nopass;S:Open;;", wifiCode("Open", null))
    }

    /** Writes the samples where a separate decoder (OpenCV) can be pointed at them by hand. */
    @Test
    fun writeSamplesForAnOutsideDecoder() {
        val dir = File("build/qr-samples").apply { mkdirs() }
        SAMPLES.forEachIndexed { i, text ->
            val rows = QrCode.encode(text).joinToString("\n") { row -> row.joinToString("") { if (it) "1" else "0" } }
            File(dir, "$i.txt").writeText(rows)
            File(dir, "$i.expected").writeText(text)
        }
        assertTrue(File(dir, "0.txt").exists())
    }

    // ---- A small, separate reader: undoes the mask, walks the zigzag, joins the blocks ----

    private fun readBack(m: Array<BooleanArray>): String {
        val size = m.size
        val version = (size - 17) / 4
        val format = (0..5).map { m[it][8] } + listOf(m[7][8], m[8][8], m[8][7]) + (9 until 15).map { m[8][14 - it] }
        val formatValue = format.foldIndexed(0) { i, acc, b -> acc or ((if (b) 1 else 0) shl i) }
        val mask = (0 until 8).single { QrCode.formatBits(it) == formatValue }
        val function = functionMap(size, version)
        val bits = ArrayList<Boolean>()
        var right = size - 1
        while (right >= 1) {
            if (right == 6) right = 5
            for (vert in 0 until size) for (j in 0..1) {
                val x = right - j
                val y = if ((right + 1) and 2 == 0) size - 1 - vert else vert
                if (!function[y][x]) bits += m[y][x] xor QrCode.masked(mask, x, y)
            }
            right -= 2
        }
        val raw = QrCode.rawModules(version) / 8
        val codewords = IntArray(raw) { i -> (0 until 8).fold(0) { acc, j -> (acc shl 1) or (if (bits[i * 8 + j]) 1 else 0) } }
        val blocks = intArrayOf(0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5)[version]
        val ecc = intArrayOf(0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26)[version]
        val shortBlocks = blocks - raw % blocks
        val shortData = raw / blocks - ecc
        val dataLengths = IntArray(blocks) { if (it < shortBlocks) shortData else shortData + 1 }
        val split = Array(blocks) { ArrayList<Int>() }
        var k = 0
        for (i in 0 until shortData + 1) for (b in 0 until blocks) if (i < dataLengths[b]) split[b] += codewords[k++]
        // The error correction must agree with the data in every block.
        for (b in 0 until blocks) {
            val expected = QrCode.ReedSolomon.remainder(split[b].map { it.toByte() }.toByteArray(), QrCode.ReedSolomon.divisor(ecc)).map { it.toInt() and 0xFF }
            val actual = (0 until ecc).map { i -> codewords[k + i * blocks + b] }
            assertEquals("error correction of block $b", expected, actual)
        }
        val data = split.flatMap { it }
        val stream = data.flatMap { byte -> (7 downTo 0).map { (byte ushr it) and 1 == 1 } }
        fun read(from: Int, length: Int) = (from until from + length).fold(0) { acc, i -> (acc shl 1) or (if (stream[i]) 1 else 0) }
        assertEquals(0b0100, read(0, 4))
        val countBits = if (version < 10) 8 else 16
        val length = read(4, countBits)
        val bytes = ByteArray(length) { read(4 + countBits + it * 8, 8).toByte() }
        return String(bytes, Charsets.UTF_8)
    }

    private fun functionMap(size: Int, version: Int): Array<BooleanArray> {
        val f = Array(size) { BooleanArray(size) }
        fun mark(x0: Int, y0: Int, w: Int, h: Int) { for (y in y0 until y0 + h) for (x in x0 until x0 + w) if (x in 0 until size && y in 0 until size) f[y][x] = true }
        mark(0, 0, 9, 9); mark(size - 8, 0, 8, 9); mark(0, size - 8, 9, 8) // finders, separators, format
        mark(6, 0, 1, size); mark(0, 6, size, 1) // timing
        val align = QrCode.alignmentPositions(version)
        for (i in align.indices) for (j in align.indices) {
            val last = align.size - 1
            if ((i == 0 && j == 0) || (i == 0 && j == last) || (i == last && j == 0)) continue
            mark(align[i] - 2, align[j] - 2, 5, 5)
        }
        if (version >= 7) { mark(size - 11, 0, 3, 6); mark(0, size - 11, 6, 3) }
        return f
    }

    private companion object {
        val SAMPLES = listOf(
            "http://192.168.1.23:8080/#4821",
            "http://10.0.2.16:8080/#0007",
            "WIFI:T:WPA;S:AndroidShare_4821;P:k3j2h4g5f6d7s8a9;;",
            "WIFI:T:WPA;S:DIRECT-xy-Pixel 8 \\; play;P:a long passphrase of sixty three characters, made to fill it up;;",
            "x".repeat(150),
            "Ünïcödé name: 🎲",
        )
    }
}
