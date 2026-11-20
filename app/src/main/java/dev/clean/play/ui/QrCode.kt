package dev.clean.play.ui

/**
 * Makes QR codes for the lobby (D-041): the page address, and a Wi-Fi network to join.
 * Written here rather than added as a library. Byte mode, error correction level M
 * (about 15% of the code can be damaged or glared), versions 1–10, which holds up to
 * 213 bytes — far more than an address or a Wi-Fi name and password need. Follows the
 * QR code standard (ISO/IEC 18004); no Android code, so it is tested on its own.
 */
object QrCode {
    /** Rows of modules, true = dark. No quiet zone; the drawing adds that. */
    fun encode(text: String): Array<BooleanArray> {
        val data = text.toByteArray(Charsets.UTF_8)
        val version = (1..MAX_VERSION).firstOrNull { data.size <= capacity(it) }
            ?: throw IllegalArgumentException("Too long for a QR code: ${data.size} bytes")
        return Symbol(version, codewords(data, version)).draw()
    }

    const val MAX_VERSION = 10

    // Level M, versions 1–10 (index = version): error-correction codewords per block, and blocks.
    private val ECC_PER_BLOCK = intArrayOf(0, 10, 16, 26, 18, 24, 16, 18, 22, 22, 26)
    private val BLOCKS = intArrayOf(0, 1, 1, 1, 2, 2, 4, 4, 4, 5, 5)

    fun rawModules(version: Int): Int {
        var result = (16 * version + 128) * version + 64
        if (version >= 2) {
            val align = version / 7 + 2
            result -= (25 * align - 10) * align - 55
            if (version >= 7) result -= 36
        }
        return result
    }

    private fun dataCodewords(version: Int) = rawModules(version) / 8 - ECC_PER_BLOCK[version] * BLOCKS[version]
    private fun countBits(version: Int) = if (version < 10) 8 else 16
    fun capacity(version: Int) = (dataCodewords(version) * 8 - 4 - countBits(version)) / 8

    /** Data bits (mode, length, bytes, padding), then error correction, interleaved by block. */
    internal fun codewords(data: ByteArray, version: Int): ByteArray {
        val bits = ArrayList<Boolean>()
        fun put(value: Int, length: Int) { for (i in length - 1 downTo 0) bits += (value ushr i) and 1 == 1 }
        put(0b0100, 4)
        put(data.size, countBits(version))
        data.forEach { put(it.toInt() and 0xFF, 8) }
        val capacityBits = dataCodewords(version) * 8
        put(0, minOf(4, capacityBits - bits.size))
        put(0, (8 - bits.size % 8) % 8)
        var pad = 0xEC
        while (bits.size < capacityBits) { put(pad, 8); pad = pad xor 0xEC xor 0x11 }
        val bytes = ByteArray(bits.size / 8) { i -> (0 until 8).fold(0) { acc, j -> (acc shl 1) or (if (bits[i * 8 + j]) 1 else 0) }.toByte() }
        return interleave(bytes, version)
    }

    private fun interleave(data: ByteArray, version: Int): ByteArray {
        val blocks = BLOCKS[version]
        val eccLength = ECC_PER_BLOCK[version]
        val raw = rawModules(version) / 8
        val shortBlocks = blocks - raw % blocks
        val shortLength = raw / blocks
        val divisor = ReedSolomon.divisor(eccLength)
        val all = ArrayList<ByteArray>()
        var k = 0
        for (i in 0 until blocks) {
            val length = shortLength - eccLength + if (i < shortBlocks) 0 else 1
            val part = data.copyOfRange(k, k + length)
            k += length
            val ecc = ReedSolomon.remainder(part, divisor)
            // Short blocks get a placeholder so every block has the same length.
            all += if (i < shortBlocks) part + byteArrayOf(0) + ecc else part + ecc
        }
        val out = ArrayList<Byte>(raw)
        for (i in all[0].indices) {
            for (j in all.indices) {
                if (i != shortLength - eccLength || j >= shortBlocks) out += all[j][i]
            }
        }
        return out.toByteArray()
    }

    internal object ReedSolomon {
        fun multiply(x: Int, y: Int): Int {
            var z = 0
            for (i in 7 downTo 0) {
                z = (z shl 1) xor ((z ushr 7) * 0x11D)
                z = z xor (((y ushr i) and 1) * x)
            }
            return z
        }

        fun divisor(degree: Int): IntArray {
            val result = IntArray(degree).also { it[degree - 1] = 1 }
            var root = 1
            repeat(degree) {
                for (j in 0 until degree) {
                    result[j] = multiply(result[j], root)
                    if (j + 1 < degree) result[j] = result[j] xor result[j + 1]
                }
                root = multiply(root, 0x02)
            }
            return result
        }

        fun remainder(data: ByteArray, divisor: IntArray): ByteArray {
            val result = IntArray(divisor.size)
            for (b in data) {
                val factor = (b.toInt() and 0xFF) xor result[0]
                System.arraycopy(result, 1, result, 0, result.size - 1)
                result[result.size - 1] = 0
                for (i in result.indices) result[i] = result[i] xor multiply(divisor[i], factor)
            }
            return ByteArray(result.size) { result[it].toByte() }
        }
    }

    /** Format bits for level M and a mask: 15 bits, BCH-protected. */
    internal fun formatBits(mask: Int): Int {
        val data = (0b00 shl 3) or mask // level M is 00
        var rem = data
        repeat(10) { rem = (rem shl 1) xor ((rem ushr 9) * 0x537) }
        return ((data shl 10) or rem) xor 0x5412
    }

    internal fun versionBits(version: Int): Int {
        var rem = version
        repeat(12) { rem = (rem shl 1) xor ((rem ushr 11) * 0x1F25) }
        return (version shl 12) or rem
    }

    internal fun alignmentPositions(version: Int): IntArray {
        if (version == 1) return IntArray(0)
        val count = version / 7 + 2
        val size = version * 4 + 17
        val step = (version * 4 + count * 2 + 1) / (count * 2 - 2) * 2
        val result = IntArray(count)
        result[0] = 6
        var pos = size - 7
        for (i in count - 1 downTo 1) { result[i] = pos; pos -= step }
        return result
    }

    internal fun masked(mask: Int, x: Int, y: Int): Boolean = when (mask) {
        0 -> (x + y) % 2 == 0
        1 -> y % 2 == 0
        2 -> x % 3 == 0
        3 -> (x + y) % 3 == 0
        4 -> (x / 3 + y / 2) % 2 == 0
        5 -> x * y % 2 + x * y % 3 == 0
        6 -> (x * y % 2 + x * y % 3) % 2 == 0
        else -> ((x + y) % 2 + x * y % 3) % 2 == 0
    }

    private class Symbol(val version: Int, val data: ByteArray) {
        val size = version * 4 + 17
        val dark = Array(size) { BooleanArray(size) }
        val fixed = Array(size) { BooleanArray(size) }

        fun set(x: Int, y: Int, on: Boolean) { dark[y][x] = on; fixed[y][x] = true }

        fun draw(): Array<BooleanArray> {
            for (i in 0 until size) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0) }
            finder(3, 3); finder(size - 4, 3); finder(3, size - 4)
            val align = alignmentPositions(version)
            val last = align.size - 1
            for (i in align.indices) for (j in align.indices) {
                if ((i == 0 && j == 0) || (i == 0 && j == last) || (i == last && j == 0)) continue
                alignment(align[i], align[j])
            }
            format(0) // reserves the format area; drawn for real once the mask is chosen
            if (version >= 7) versionInfo()
            placeData()
            var best = 0
            var bestScore = Int.MAX_VALUE
            for (mask in 0 until 8) {
                applyMask(mask); format(mask)
                val score = penalty()
                if (score < bestScore) { best = mask; bestScore = score }
                applyMask(mask) // undo
            }
            applyMask(best); format(best)
            return dark
        }

        fun finder(cx: Int, cy: Int) {
            for (dy in -4..4) for (dx in -4..4) {
                val x = cx + dx
                val y = cy + dy
                if (x in 0 until size && y in 0 until size) {
                    val d = maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy))
                    set(x, y, d != 2 && d != 4)
                }
            }
        }

        fun alignment(cx: Int, cy: Int) {
            for (dy in -2..2) for (dx in -2..2) set(cx + dx, cy + dy, maxOf(kotlin.math.abs(dx), kotlin.math.abs(dy)) != 1)
        }

        fun format(mask: Int) {
            val bits = formatBits(mask)
            fun bit(i: Int) = (bits ushr i) and 1 == 1
            for (i in 0..5) set(8, i, bit(i))
            set(8, 7, bit(6)); set(8, 8, bit(7)); set(7, 8, bit(8))
            for (i in 9 until 15) set(14 - i, 8, bit(i))
            for (i in 0 until 8) set(size - 1 - i, 8, bit(i))
            for (i in 8 until 15) set(8, size - 15 + i, bit(i))
            set(8, size - 8, true) // the dark module
        }

        fun versionInfo() {
            val bits = versionBits(version)
            for (i in 0 until 18) {
                val on = (bits ushr i) and 1 == 1
                val a = size - 11 + i % 3
                val b = i / 3
                set(a, b, on); set(b, a, on)
            }
        }

        fun placeData() {
            var i = 0
            var right = size - 1
            while (right >= 1) {
                if (right == 6) right = 5
                for (vert in 0 until size) {
                    for (j in 0..1) {
                        val x = right - j
                        val upward = (right + 1) and 2 == 0
                        val y = if (upward) size - 1 - vert else vert
                        if (!fixed[y][x] && i < data.size * 8) {
                            dark[y][x] = (data[i ushr 3].toInt() ushr (7 - (i and 7))) and 1 == 1
                            i++
                        }
                    }
                }
                right -= 2
            }
        }

        fun applyMask(mask: Int) {
            for (y in 0 until size) for (x in 0 until size) {
                if (!fixed[y][x] && masked(mask, x, y)) dark[y][x] = !dark[y][x]
            }
        }

        /** The standard's rules for a mask that scans well (runs, blocks, finder look-alikes, balance). */
        fun penalty(): Int {
            var score = 0
            fun line(get: (Int) -> Boolean) {
                var run = 1
                for (i in 1 until size) {
                    if (get(i) == get(i - 1)) { run++; if (run == 5) score += 3 else if (run > 5) score++ } else run = 1
                }
                // Finder look-alike: 1:1:3:1:1 with four light modules on one side.
                for (i in 0..size - 11) {
                    val a = (0 until 11).map { get(i + it) }
                    val core = listOf(true, false, true, true, true, false, true)
                    if (a.subList(0, 7) == core && a.subList(7, 11).none { it }) score += 40
                    if (a.subList(4, 11) == core && a.subList(0, 4).none { it }) score += 40
                }
            }
            for (y in 0 until size) line { dark[y][it] }
            for (x in 0 until size) line { dark[it][x] }
            for (y in 0 until size - 1) for (x in 0 until size - 1) {
                val c = dark[y][x]
                if (c == dark[y][x + 1] && c == dark[y + 1][x] && c == dark[y + 1][x + 1]) score += 3
            }
            val total = size * size
            val black = dark.sumOf { row -> row.count { it } }
            val k = (kotlin.math.abs(black * 20 - total * 10) + total - 1) / total - 1
            score += maxOf(0, k) * 10
            return score
        }
    }
}
