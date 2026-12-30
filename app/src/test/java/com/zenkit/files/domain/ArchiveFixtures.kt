package com.zenkit.files.domain

import net.lingala.zip4j.model.ZipParameters
import net.lingala.zip4j.model.enums.AesKeyStrength
import net.lingala.zip4j.model.enums.CompressionMethod
import net.lingala.zip4j.model.enums.EncryptionMethod
import org.apache.commons.compress.archivers.sevenz.SevenZArchiveEntry
import org.apache.commons.compress.archivers.sevenz.SevenZOutputFile
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.file.attribute.FileTime
import java.util.zip.CRC32
import net.lingala.zip4j.ZipFile as Zip4jFile

/** 单测用压缩包夹具：生成 AES / ZipCrypto ZIP、7z 与手写 ZIP64 结构。 */
object ArchiveFixtures {
    fun encryptedZip(
        file: File,
        entryName: String,
        content: String,
        password: String,
        method: EncryptionMethod,
    ) {
        val bytes = content.toByteArray()
        Zip4jFile(file).use { zip ->
            zip.setPassword(password.toCharArray())
            val params = ZipParameters().apply {
                setFileNameInZip(entryName)
                setCompressionMethod(CompressionMethod.DEFLATE)
                setEncryptFiles(true)
                setEncryptionMethod(method)
                setEntrySize(bytes.size.toLong())
                if (method == EncryptionMethod.AES) {
                    setAesKeyStrength(AesKeyStrength.KEY_STRENGTH_256)
                }
            }
            zip.addStream(ByteArrayInputStream(bytes), params)
        }
    }

    fun sevenZ(
        file: File,
        entries: List<Pair<String, String?>>,
        password: String? = null,
    ) {
        val output = if (password != null) {
            SevenZOutputFile(file, password.toCharArray())
        } else {
            SevenZOutputFile(file)
        }
        output.use { out ->
            entries.forEach { (name, content) ->
                val entry = SevenZArchiveEntry()
                entry.setName(name)
                if (content == null) {
                    entry.setDirectory(true)
                    entry.setHasStream(false)
                } else {
                    val bytes = content.toByteArray()
                    entry.setDirectory(false)
                    entry.setHasStream(true)
                    entry.setSize(bytes.size.toLong())
                    entry.setLastModifiedTime(FileTime.fromMillis(1_700_000_000_000L))
                    out.putArchiveEntry(entry)
                    out.write(bytes)
                    out.closeArchiveEntry()
                    return@forEach
                }
                out.putArchiveEntry(entry)
                out.closeArchiveEntry()
            }
            out.finish()
        }
    }

    /** 手写只含一个文件的 ZIP64 包：本地头 / 中央目录使用 ZIP64 扩展字段，并带 ZIP64 EOCD 与定位器。 */
    fun zip64SingleFile(file: File, name: String, content: String) {
        val data = content.toByteArray()
        val crc = CRC32().apply { update(data) }.value
        val nameBytes = name.toByteArray(Charsets.UTF_8)
        val out = ByteArrayOutputStream()
        fun u16(v: Int) {
            out.write(v and 0xFF)
            out.write((v ushr 8) and 0xFF)
        }

        fun u32(v: Long) {
            for (i in 0 until 4) out.write(((v ushr (8 * i)) and 0xFF).toInt())
        }

        fun u64(v: Long) {
            for (i in 0 until 8) out.write(((v ushr (8 * i)) and 0xFF).toInt())
        }

        val extra = ByteArrayOutputStream().apply {
            write(0x01)
            write(0x00)
            write(0x10)
            write(0x00)
            for (i in 0 until 8) write(((data.size.toLong() ushr (8 * i)) and 0xFF).toInt())
            for (i in 0 until 8) write(((data.size.toLong() ushr (8 * i)) and 0xFF).toInt())
        }.toByteArray()

        u32(0x04034b50L)
        u16(45)
        u16(0)
        u16(0)
        u16(0)
        u16(0)
        u32(crc)
        u32(0xFFFFFFFFL)
        u32(0xFFFFFFFFL)
        u16(nameBytes.size)
        u16(extra.size)
        out.write(nameBytes)
        out.write(extra)
        out.write(data)

        val cdOffset = out.size().toLong()
        u32(0x02014b50L)
        u16(45)
        u16(45)
        u16(0)
        u16(0)
        u16(0)
        u16(0)
        u32(crc)
        u32(0xFFFFFFFFL)
        u32(0xFFFFFFFFL)
        u16(nameBytes.size)
        u16(extra.size)
        u16(0)
        u16(0)
        u16(0)
        u32(0)
        u32(0)
        out.write(nameBytes)
        out.write(extra)
        val cdSize = out.size().toLong() - cdOffset

        val eocd64Offset = out.size().toLong()
        u32(0x06064b50L)
        u64(44)
        u16(45)
        u16(45)
        u32(0)
        u32(0)
        u64(1)
        u64(1)
        u64(cdSize)
        u64(cdOffset)

        u32(0x07064b50L)
        u32(0)
        u64(eocd64Offset)
        u32(1)

        u32(0x06054b50L)
        u16(0)
        u16(0)
        u16(0xFFFF)
        u16(0xFFFF)
        u32(0xFFFFFFFFL)
        u32(0xFFFFFFFFL)
        u16(0)

        file.writeBytes(out.toByteArray())
    }
}
