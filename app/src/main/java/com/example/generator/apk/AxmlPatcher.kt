package com.example.generator.apk

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Dependency-free rewriter for the compiled binary `AndroidManifest.xml` (AXML).
 *
 * AXML is a chunked format whose first chunk is a string pool and whose XML
 * chunks reference strings by *index*. We rebuild the string pool applying
 * substring replacements (package prefix and label, so derived strings like
 * the activity class name are rewritten too), then re-emit the document.
 * Every element/attribute still points at the same index, so the rest of the
 * manifest stays valid. Only the file size and the string-pool chunk change.
 *
 * All ResChunk sizes must stay 4-byte aligned, so the rebuilt pool data is
 * zero-padded up to a multiple of 4 (aapt/aapt2 reject unaligned chunks).
 */
object AxmlPatcher {

    private const val RES_XML_TYPE = 0x0003
    private const val RES_STRING_POOL_TYPE = 0x0001
    private const val UTF8_FLAG = 0x00000100
    private const val FILE_HEADER_SIZE = 8
    private const val STRING_POOL_HEADER_SIZE = 0x1C

    fun patchStrings(
        axml: ByteArray,
        replacements: Map<String, String>,
        keepExact: Set<String> = emptySet()
    ): ByteArray {
        require(axml.size >= FILE_HEADER_SIZE + STRING_POOL_HEADER_SIZE) { "AXML too small" }
        val buf = ByteBuffer.wrap(axml).order(ByteOrder.LITTLE_ENDIAN)

        val type = buf.getShort(0).toInt() and 0xFFFF
        require(type == RES_XML_TYPE) { "Not an AXML document (type=0x${type.toString(16)})" }

        val poolOffset = FILE_HEADER_SIZE
        val poolType = buf.getShort(poolOffset).toInt() and 0xFFFF
        val poolSize = buf.getInt(poolOffset + 4)
        require(poolType == RES_STRING_POOL_TYPE) { "AXML first chunk is not a string pool" }
        require(poolSize > 0 && poolOffset + poolSize <= axml.size) { "Invalid string pool size" }

        val newPool = rebuildStringPool(axml, poolOffset, replacements, keepExact)
        val rest = axml.copyOfRange(poolOffset + poolSize, axml.size)

        val out = ByteArrayOutputStream(axml.size + 64)
        val header = ByteBuffer.allocate(FILE_HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        header.putShort(0, RES_XML_TYPE.toShort())
        header.putShort(2, FILE_HEADER_SIZE.toShort())
        header.putInt(4, 0)
        out.write(header.array())
        out.write(newPool)
        out.write(rest)

        val result = out.toByteArray()
        ByteBuffer.wrap(result).order(ByteOrder.LITTLE_ENDIAN).putInt(4, result.size)
        return result
    }

    private fun rebuildStringPool(
        axml: ByteArray,
        off: Int,
        replacements: Map<String, String>,
        keepExact: Set<String>
    ): ByteArray {
        val buf = ByteBuffer.wrap(axml).order(ByteOrder.LITTLE_ENDIAN)
        val headerSize = buf.getShort(off + 2).toInt() and 0xFFFF
        val stringCount = buf.getInt(off + 8)
        val styleCount = buf.getInt(off + 12)
        val flags = buf.getInt(off + 16)
        val stringsStart = buf.getInt(off + 20)
        val isUtf8 = (flags and UTF8_FLAG) != 0
        require(styleCount == 0) { "Styled string pools are not supported" }
        require(stringCount >= 0 && stringsStart > 0) { "Corrupt string pool" }

        val offsetsBase = off + headerSize
        val strings = ArrayList<String>(stringCount)
        for (i in 0 until stringCount) {
            val strOffset = buf.getInt(offsetsBase + i * 4)
            strings.add(decodeString(axml, off + stringsStart + strOffset, isUtf8))
        }

        val encoded = ArrayList<ByteArray>(stringCount)
        var dataSize = 0
        for (s in strings) {
            // Substring (not exact-match) replacement so that derived strings
            // are rewritten too — EXCEPT explicitly protected ones.
            //
            // The launcher activity's android:name MUST keep pointing at the
            // original class (com.netmagnet.template.TemplateActivity):
            // renaming the manifest package does not rename classes inside
            // classes.dex, and a fully-qualified activity name in a different
            // package than the manifest resolves fine. Rewriting it makes the
            // generated app crash on launch with ClassNotFoundException.
            var updated = s
            if (s !in keepExact) {
                for ((old, new) in replacements) {
                    if (old.isNotEmpty()) {
                        updated = updated.replace(old, new)
                    }
                }
            }
            val bytes = encodeString(updated, isUtf8)
            encoded.add(bytes)
            dataSize += bytes.size
        }

        val newStringsStart = STRING_POOL_HEADER_SIZE + stringCount * 4
        val unalignedSize = newStringsStart + dataSize
        // ResChunk sizes must be multiples of 4; pad the string data with zeros.
        val pad = ((4 - (unalignedSize % 4)) % 4)
        val poolSize = unalignedSize + pad

        val out = ByteArrayOutputStream(poolSize)
        val h = ByteBuffer.allocate(STRING_POOL_HEADER_SIZE).order(ByteOrder.LITTLE_ENDIAN)
        h.putShort(0, RES_STRING_POOL_TYPE.toShort())
        h.putShort(2, STRING_POOL_HEADER_SIZE.toShort())
        h.putInt(4, poolSize)
        h.putInt(8, stringCount)
        h.putInt(12, 0)                            // styleCount
        h.putInt(16, if (isUtf8) UTF8_FLAG else 0) // clear SORTED flag (order may change)
        h.putInt(20, newStringsStart)
        h.putInt(24, 0)                            // stylesStart
        out.write(h.array())

        var cursor = 0
        val offsetBytes = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN)
        for (e in encoded) {
            offsetBytes.putInt(0, cursor)
            out.write(offsetBytes.array())
            cursor += e.size
        }
        for (e in encoded) {
            out.write(e)
        }
        repeat(pad) { out.write(0) }
        return out.toByteArray()
    }

    private fun decodeString(data: ByteArray, pos: Int, utf8: Boolean): String {
        val buf = ByteBuffer.wrap(data).order(ByteOrder.LITTLE_ENDIAN)
        if (utf8) {
            var u16Length = data[pos].toInt() and 0xFF
            var p = pos + 1
            if ((u16Length and 0x80) != 0) {
                u16Length = ((u16Length and 0x7F) shl 8) or
                    (data[p].toInt() and 0xFF)
                p++
            }
            var u8Length = data[p].toInt() and 0xFF
            p++
            if ((u8Length and 0x80) != 0) {
                u8Length = ((u8Length and 0x7F) shl 8) or
                    (data[p].toInt() and 0xFF)
                p++
            }
            return String(data, p, u8Length, StandardCharsets.UTF_8)
        }

        var length = buf.getShort(pos).toInt() and 0xFFFF
        var p = pos + 2
        if ((length and 0x8000) != 0) {
            length = ((length and 0x7FFF) shl 16) or
                (buf.getShort(p).toInt() and 0xFFFF)
            p += 2
        }
        val chars = CharArray(length)
        for (i in 0 until length) {
            chars[i] = buf.getShort(p + i * 2).toInt().toChar()
        }
        return String(chars)
    }

    private fun encodeString(value: String, utf8: Boolean): ByteArray {
        val out = ByteArrayOutputStream()
        if (utf8) {
            val bytes = value.toByteArray(StandardCharsets.UTF_8)
            writeUtf8Length(out, value.length)
            writeUtf8Length(out, bytes.size)
            out.write(bytes)
            out.write(0)
        } else {
            val length = value.length
            if (length > 0x7FFF) {
                writeShort(out, ((length ushr 16) and 0x7FFF) or 0x8000)
                writeShort(out, length and 0xFFFF)
            } else {
                writeShort(out, length)
            }
            for (c in value) {
                writeShort(out, c.code)
            }
            writeShort(out, 0)
        }
        return out.toByteArray()
    }

    private fun writeUtf8Length(out: ByteArrayOutputStream, length: Int) {
        if (length > 0x7F) {
            out.write(((length ushr 8) and 0x7F) or 0x80)
            out.write(length and 0xFF)
        } else {
            out.write(length)
        }
    }

    private fun writeShort(out: ByteArrayOutputStream, value: Int) {
        out.write(value and 0xFF)
        out.write((value ushr 8) and 0xFF)
    }
}
