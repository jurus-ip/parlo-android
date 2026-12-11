package com.parlo.app

import com.parlo.core.*
import java.io.File
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI

internal data class CatalogSnapshot(val url: URI, val entries: List<PackEntry>)
internal class ContentRepository(root: File) {
    private val dir = File(root, "content-v1").apply { mkdirs() }
    private val store = PackStore(File(dir, "packs"))
    private val catalogFile = File(dir, "catalog.cache")
    fun installed() = store.installed()
    fun cachedCatalog(): CatalogSnapshot? = runCatching {
        require(catalogFile.length() in 1..(ContentProtocol.MAX_CATALOG_BYTES + 2048).toLong())
        val data = catalogFile.readBytes()
        val i = data.indexOf(10.toByte()); require(i in 1..2048)
        CatalogSnapshot(ContentProtocol.catalogUrl(ContentProtocol.decode(data.copyOfRange(0,i))), ContentProtocol.parseCatalog(data.copyOfRange(i+1,data.size)))
    }.getOrNull()
    fun refresh(url: String): CatalogSnapshot {
        val uri = ContentProtocol.catalogUrl(url)
        val bytes = fetch(uri, ContentProtocol.MAX_CATALOG_BYTES)
        val entries = ContentProtocol.parseCatalog(bytes)
        atomicWrite(catalogFile, (uri.toString()+"\n").toByteArray(Charsets.UTF_8)+bytes)
        return CatalogSnapshot(uri,entries)
    }
    fun download(snapshot: CatalogSnapshot, entry: PackEntry): InstalledPack {
        require(entry in snapshot.entries)
        return store.install(entry, fetch(ContentProtocol.packUrl(snapshot.url,entry),entry.bytes))
    }
    fun remove(id: String) = store.remove(id)
    private fun fetch(uri: URI, limit: Int): ByteArray {
        ContentProtocol.requireAllowedUrl(uri)
        val connection = uri.toURL().openConnection() as HttpURLConnection
        connection.connectTimeout=10000; connection.readTimeout=15000
        connection.instanceFollowRedirects=false
        connection.setRequestProperty("Accept","text/plain, application/octet-stream")
        connection.setRequestProperty("User-Agent","PARLO/0.2")
        try {
            require(connection.responseCode==200) { "HTTP ${connection.responseCode}" }
            require(connection.contentLengthLong <= limit) { "Файл превышает допустимый размер" }
            return connection.inputStream.use { input ->
                val out=ByteArrayOutputStream(); val buffer=ByteArray(8192)
                while(true){ val n=input.read(buffer); if(n<0)break; require(out.size()+n<=limit){"Файл превышает допустимый размер"}; out.write(buffer,0,n) }
                out.toByteArray()
            }
        } finally { connection.disconnect() }
    }
}
