package com.example.generator.apk

import java.io.ByteArrayOutputStream
import java.io.OutputStream
import java.util.Calendar
import java.util.zip.CRC32
import java.util.zip.Deflater

/**
 * Minimal, deterministic ZIP writer used to rebuild the template APK.
 *
 * We write the local file headers ourselves (instead of using
 * [java.util.zip.ZipOutputStream]) so we know the exact byte offset of every
 * entry. That lets us 4-byte align uncompressed entries — required for
 * `resources.arsc` on apps targeting Android 11 (API 30) and above.
 */
class SimpleZipWriter(private val out: OutputStream) {

    private companion object {
        const val ALIGNMENT_EXTRA_ID = 0xD935
        const val LOCAL_HEADER_SIZE = 30
    }

    private data class CentralEntry(
        val name: ByteArray,
        val method: Int,
        val crc: Long,
        val compressedSize: Long,
        val size: Long,
        val localHeaderOffset: Long,
        val modTime: Int,
        val modDate: Int,
        val extraLen: Int
    )

    private val central = ArrayList<CentralEntry>()
    private var offset = 0L

    private val now = System.currentTimeMillis()
    private val modTime = dosTime(now)
    private val modDate = dosDate(now)

    /**
     * Adds an entry. When [align] is true the payload is stored uncompressed
     * and padded so its data starts on a 4-byte boundary.
     */
    fun addEntry(name: String, data: ByteArray, align: Boolean = false) {
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        val crc = CRC32().apply { update(data) }.value

        val method: Int
        val payload: ByteArray
        if (align || data.isEmpty()) {
            method = 0 // stored
            payload = data
        } else {
            method = 8 // deflated
            payload = deflate(data)
        }

        var extraLen = 0
        if (method == 0) {
            val base = offset + LOCAL_HEADER_SIZE + nameBytes.size
            val pad = ((4 - (base % 4)) % 4).toInt()
            if (pad > 0) {
                extraLen = if (pad < 4) pad + 4 else pad
            }
        }

        val local = ByteArrayOutputStream(LOCAL_HEADER_SIZE + nameBytes.size + extraLen)
        writeInt(local, 0x04034B50)      // local file header signature
        writeShort(local, 20)            // version needed
        writeShort(local, 0x0800)        // general purpose flag: UTF-8 names
        writeShort(local, method)
        writeShort(local, modTime)
        writeShort(local, modDate)
        writeInt(local, crc.toInt())
        writeInt(local, payload.size)
        writeInt(local, data.size)
        writeShort(local, nameBytes.size)
        writeShort(local, extraLen)
        local.write(nameBytes)
        writeAlignmentExtra(local, extraLen)

        val header = local.toByteArray()
        out.write(header)
        if (payload.isNotEmpty()) {
            out.write(payload)
        }

        central.add(
            CentralEntry(
                name = nameBytes,
                method = method,
                crc = crc,
                compressedSize = payload.size.toLong(),
                size = data.size.toLong(),
                localHeaderOffset = offset,
                modTime = modTime,
                modDate = modDate,
                extraLen = extraLen
            )
        )
        offset += header.size + payload.size
    }

    fun finish() {
        val centralDirectoryOffset = offset
        val cd = ByteArrayOutputStream()
        for (e in central) {
            writeInt(cd, 0x02014B50)     // central directory header signature
            writeShort(cd, 20)           // version made by
            writeShort(cd, 20)           // version needed
            writeShort(cd, 0x0800)
            writeShort(cd, e.method)
            writeShort(cd, e.modTime)
            writeShort(cd, e.modDate)
            writeInt(cd, e.crc.toInt())
            writeInt(cd, e.compressedSize.toInt())
            writeInt(cd, e.size.toInt())
            writeShort(cd, e.name.size)
            writeShort(cd, e.extraLen)
            writeShort(cd, 0)            // comment length
            writeShort(cd, 0)            // disk number start
            writeShort(cd, 0)            // internal attributes
            writeInt(cd, 0)              // external attributes
            writeInt(cd, e.localHeaderOffset.toInt())
            cd.write(e.name)
            writeAlignmentExtra(cd, e.extraLen)
        }
        val cdBytes = cd.toByteArray()
        out.write(cdBytes)

        val eocd = ByteArrayOutputStream(22)
        writeInt(eocd, 0x06054B50)       // end of central directory signature
        writeShort(eocd, 0)              // disk number
        writeShort(eocd, 0)              // disk with central directory
        writeShort(eocd, central.size)   // entries on this disk
        writeShort(eocd, central.size)   // total entries
        writeInt(eocd, cdBytes.size)
        writeInt(eocd, centralDirectoryOffset.toInt())
        writeShort(eocd, 0)              // comment length
        out.write(eocd.toByteArray())
        out.flush()
    }

    private fun writeAlignmentExtra(target: ByteArrayOutputStream, extraLen: Int) {
        if (extraLen < 4) {
            return
        }
        writeShort(target, ALIGNMENT_EXTRA_ID)
        writeShort(target, extraLen - 4)
        repeat(extraLen - 4) { target.write(0) }
    }

    private fun deflate(data: ByteArray): ByteArray {
        val deflater = Deflater(Deflater.DEFAULT_COMPRESSION, true)
        deflater.setInput(data)
        deflater.finish()
        val bos = ByteArrayOutputStream(if (data.isEmpty()) 16 else data.size)
        val buf = ByteArray(16384)
        while (!deflater.finished()) {
            val n = deflater.deflate(buf)
            if (n > 0) {
                bos.write(buf, 0, n)
            }
        }
        deflater.end()
        return bos.toByteArray()
    }

    private fun writeShort(target: ByteArrayOutputStream, value: Int) {
        target.write(value and 0xFF)
        target.write((value ushr 8) and 0xFF)
    }

    private fun writeInt(target: ByteArrayOutputStream, value: Int) {
        target.write(value and 0xFF)
        target.write((value ushr 8) and 0xFF)
        target.write((value ushr 16) and 0xFF)
        target.write((value ushr 24) and 0xFF)
    }

    private fun dosTime(ms: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return (c.get(Calendar.HOUR_OF_DAY) shl 11) or
            (c.get(Calendar.MINUTE) shl 5) or
            (c.get(Calendar.SECOND) / 2)
    }

    private fun dosDate(ms: Long): Int {
        val c = Calendar.getInstance().apply { timeInMillis = ms }
        return ((c.get(Calendar.YEAR) - 1980) shl 9) or
            ((c.get(Calendar.MONTH) + 1) shl 5) or
            c.get(Calendar.DAY_OF_MONTH)
    }
}
