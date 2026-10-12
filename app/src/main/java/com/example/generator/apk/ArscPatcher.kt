package com.example.generator.apk

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.charset.StandardCharsets

/**
 * Patches the package name stored inside the compiled `resources.arsc`.
 *
 * The `ResTable_package` chunk keeps the package name in a fixed 128 x char16
 * field right after the chunk id, so it can be replaced in place (as long as
 * the new name is at most 127 characters). No other structure references this
 * string, so nothing else needs to be rewritten.
 */
object ArscPatcher {

    private const val RES_TABLE_PACKAGE_TYPE = 0x0200
    private const val PACKAGE_NAME_CHARS = 128
    private const val PACKAGE_NAME_OFFSET = 12 // ResChunk_header (8) + id (4)
    private const val CHUNK_HEADER_SIZE = 8

    fun patchPackageName(arsc: ByteArray, newPackageName: String): ByteArray {
        require(newPackageName.length < PACKAGE_NAME_CHARS) { "Package name too long" }
        val out = arsc.copyOf()
        val buf = ByteBuffer.wrap(out).order(ByteOrder.LITTLE_ENDIAN)

        val tableHeaderSize = buf.getShort(2).toInt() and 0xFFFF
        var pos = tableHeaderSize
        while (pos + CHUNK_HEADER_SIZE <= out.size) {
            val type = buf.getShort(pos).toInt() and 0xFFFF
            val size = buf.getInt(pos + 4)
            if (size <= 0 || pos + size > out.size) {
                break
            }
            if (type == RES_TABLE_PACKAGE_TYPE) {
                patchPackageChunk(out, pos, newPackageName)
                return out
            }
            pos += size
        }
        error("resources.arsc: package chunk not found")
    }

    private fun patchPackageChunk(out: ByteArray, chunkOffset: Int, name: String) {
        val nameOffset = chunkOffset + PACKAGE_NAME_OFFSET
        val maxBytes = PACKAGE_NAME_CHARS * 2
        for (i in 0 until maxBytes) {
            out[nameOffset + i] = 0
        }
        val encoded = name.toByteArray(StandardCharsets.UTF_16LE)
        val length = minOf(encoded.size, maxBytes - 2)
        System.arraycopy(encoded, 0, out, nameOffset, length)
    }
}
