package com.parlo.core

import java.io.File
import java.net.URI
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest
import java.util.Locale

/** Version 1 content protocol. Only phrase packs are supported at this stage. */
object ContentProtocol {
    const val MAX_CATALOG_BYTES = 64 * 1024
    const val MAX_PACK_BYTES = 2 * 1024 * 1024
    private val idPattern = Regex("[a-z][a-z0-9-]{0,63}")
    private val pathPattern = Regex("packs/[a-zA-Z0-9][a-zA-Z0-9._/-]{0,180}\\.tsv")
    private val digestPattern = Regex("[0-9a-f]{64}")
    private val phraseIdPattern = Regex("[a-z0-9][a-z0-9-]{0,63}")

    fun decode(bytes: ByteArray): String = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes)).toString()

    fun sha256(bytes: ByteArray): String = MessageDigest.getInstance("SHA-256")
        .digest(bytes).joinToString("") { "%02x".format(it.toInt() and 0xff) }

    fun catalogUrl(value: String): URI {
        val uri = URI(value.trim())
        requireAllowedUrl(uri)
        require(uri.path.endsWith("/catalog.tsv")) { "Нужна прямая ссылка на catalog.tsv" }
        return uri
    }

    fun requireAllowedUrl(uri: URI) {
        val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
        require(uri.scheme.equals("https", true) && uri.userInfo == null && uri.fragment == null &&
            uri.query == null && (uri.port == -1 || uri.port == 443) &&
            (host == "raw.githubusercontent.com" || host.endsWith(".github.io"))) {
            "Разрешены только HTTPS-ссылки на raw.githubusercontent.com и GitHub Pages без параметров"
        }
        require(uri.normalize() == uri && !uri.rawPath.contains('%') && !uri.path.contains('\\')) { "Недопустимый путь" }
    }

    fun packUrl(catalog: URI, entry: PackEntry): URI {
        requireAllowedUrl(catalog)
        validate(entry)
        return catalog.resolve(entry.path).also { requireAllowedUrl(it); require(it.host == catalog.host) }
    }

    fun validate(entry: PackEntry) {
        require(idPattern.matches(entry.id)) { "Некорректный ID пакета" }
        require(entry.version > 0) { "Некорректная версия" }
        require(entry.kind == "phrases") { "Этот формат пакета пока не поддерживается" }
        require(pathPattern.matches(entry.path) && entry.path.split('/').none { it == "." || it == ".." || it.isEmpty() }) { "Некорректный путь пакета" }
        require(digestPattern.matches(entry.sha256)) { "Некорректный SHA-256" }
        require(entry.bytes in 1..MAX_PACK_BYTES) { "Недопустимый размер пакета" }
        require(entry.title.isNotBlank() && entry.title.length <= 120 && entry.title.none { it.isISOControl() }) { "Некорректное название" }
    }

    fun entryLine(entry: PackEntry): String {
        validate(entry)
        return listOf(entry.id, entry.version, entry.kind, entry.path, entry.sha256, entry.bytes, entry.title).joinToString("\t")
    }

    fun parseEntry(line: String): PackEntry {
        val f = line.split('\t')
        require(f.size == 7) { "Неверная запись каталога" }
        return PackEntry(f[0], f[1].toInt(), f[2], f[3], f[4], f[5].toInt(), f[6]).also(::validate)
    }

    fun parseCatalog(bytes: ByteArray): List<PackEntry> {
        require(bytes.size in 1..MAX_CATALOG_BYTES) { "Каталог слишком большой или пустой" }
        val lines = decode(bytes).lineSequence().filter { it.isNotBlank() }.toList()
        require(lines.firstOrNull() == "PARLO-CATALOG\t1") { "Неподдерживаемый каталог" }
        val entries = lines.drop(1).map(::parseEntry)
        require(entries.isNotEmpty() && entries.size <= 200 && entries.map { it.id }.distinct().size == entries.size) { "Пустой каталог, дубликаты или слишком много пакетов" }
        return entries
    }

    fun parsePhrases(entry: PackEntry, bytes: ByteArray): List<Phrase> {
        validate(entry)
        require(bytes.size == entry.bytes && sha256(bytes) == entry.sha256) { "Пакет повреждён или не соответствует каталогу" }
        val lines = decode(bytes).lineSequence().filter { it.isNotBlank() }.toList()
        require(lines.firstOrNull() == "PARLO-PHRASES\t1") { "Неподдерживаемый формат фраз" }
        val phrases = lines.drop(1).map { line ->
            val f = line.split('\t')
            require(f.size == 4 && phraseIdPattern.matches(f[0]) && f.drop(1).all { it.isNotBlank() && it.length <= 600 && it.none(Char::isISOControl) }) { "Некорректная фраза" }
            Phrase("${entry.id}:${f[0]}", f[1], f[2], f[3])
        }
        require(phrases.isNotEmpty() && phrases.size <= 5000 && phrases.map { it.id }.distinct().size == phrases.size) { "Пустой пакет, дубликаты или слишком много фраз" }
        return phrases
    }
}

data class PackEntry(val id: String, val version: Int, val kind: String, val path: String, val sha256: String, val bytes: Int, val title: String)
data class InstalledPack(val entry: PackEntry, val phrases: List<Phrase>)

/** Each verified pack is committed as a single file; failed updates leave the old file intact. */
class PackStore(private val directory: File) {
    init { require(directory.isDirectory || directory.mkdirs()) { "Не удалось создать хранилище" } }

    private fun file(id: String): File {
        require(Regex("[a-z][a-z0-9-]{0,63}").matches(id))
        return File(directory, "$id.pack")
    }

    private fun load(file: File): InstalledPack {
        require(file.length() in 1..(ContentProtocol.MAX_PACK_BYTES + 1024).toLong()) { "Недопустимый локальный пакет" }
        val bytes = file.readBytes()
        val split = bytes.indexOf(10.toByte())
        require(split in 1..1024)
        val entry = ContentProtocol.parseEntry(ContentProtocol.decode(bytes.copyOfRange(0, split)))
        require(file.name == "${entry.id}.pack")
        return InstalledPack(entry, ContentProtocol.parsePhrases(entry, bytes.copyOfRange(split + 1, bytes.size)))
    }

    @Synchronized fun installed(): List<InstalledPack> = directory.listFiles { f -> f.isFile && f.name.endsWith(".pack") }
        .orEmpty().mapNotNull { runCatching { load(it) }.getOrNull() }.sortedBy { it.entry.id }

    @Synchronized fun install(entry: PackEntry, bytes: ByteArray): InstalledPack {
        val phrases = ContentProtocol.parsePhrases(entry, bytes)
        val destination = file(entry.id)
        if (destination.isFile) {
            val previous = runCatching { load(destination) }.getOrNull()
            if (previous != null) {
                require(entry.version >= previous.entry.version) { "Обновление на более старую версию запрещено" }
                require(entry.version != previous.entry.version || entry.sha256 == previous.entry.sha256) { "Содержимое изменено без изменения версии" }
            }
        }
        val record = (ContentProtocol.entryLine(entry) + "\n").toByteArray(Charsets.UTF_8) + bytes
        atomicWrite(destination, record)
        return InstalledPack(entry, phrases)
    }

    @Synchronized fun remove(id: String) {
        val target = file(id)
        require(!target.exists() || target.delete()) { "Не удалось удалить пакет" }
    }
}

fun atomicWrite(destination: File, bytes: ByteArray) {
    val parent = destination.parentFile ?: error("Нет родительской папки")
    require(parent.isDirectory || parent.mkdirs())
    val tmp = File.createTempFile("parlo-", ".tmp", parent)
    try {
        tmp.outputStream().use { out -> out.write(bytes); out.fd.sync() }
        try {
            Files.move(tmp.toPath(), destination.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (_: AtomicMoveNotSupportedException) {
            // No destructive fallback: keep the previous version if atomic replacement is unavailable.
            error("Хранилище не поддерживает атомарную запись")
        }
    } finally { tmp.delete() }
}
