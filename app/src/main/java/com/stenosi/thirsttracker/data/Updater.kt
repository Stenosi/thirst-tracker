package com.stenosi.thirsttracker.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** Una release su GitHub più nuova della versione installata. */
data class Release(val version: String, val build: Int, val apkUrl: String)

/**
 * Aggiornamenti dalle GitHub Release del repository. Usa la rete solo quando l'utente lo chiede.
 * Android accetta l'APK solo se è firmato con la stessa chiave dell'app installata.
 */
class Updater(private val context: Context) {
    /** L'ultima release, oppure null se è già installata. */
    suspend fun check(): Release? = withContext(Dispatchers.IO) {
        val json = JSONObject(open(LATEST).use { it.reader().readText() })
        val version = json.getString("tag_name").removePrefix("v")
        val build = buildOf(version) ?: return@withContext null
        if (build <= installedBuild()) return@withContext null
        val assets = json.getJSONArray("assets")
        val apk = (0 until assets.length())
            .map { assets.getJSONObject(it) }
            .firstOrNull { it.getString("name").endsWith(".apk") }
            ?: throw IOException("La release non contiene l'APK")
        Release(version, build, apk.getString("browser_download_url"))
    }

    suspend fun download(release: Release, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
        val folder = File(context.cacheDir, "updates").apply {
            deleteRecursively()
            mkdirs()
        }
        val partial = File(folder, "download.part")
        val connection = connect(release.apkUrl)
        val total = connection.contentLength
        connection.inputStream.use { input ->
            partial.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                var done = 0L
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    done += read
                    if (total > 0) progress(done.toFloat() / total)
                }
                if (total > 0 && done != total.toLong()) throw IOException("Download interrotto")
            }
        }
        File(folder, "thirst-tracker-${release.version}.apk").also { partial.renameTo(it) }
    }

    /**
     * Apre l'installazione di sistema. Se l'app non ha ancora il permesso di installare,
     * apre la schermata per concederlo e restituisce false.
     */
    fun install(apk: File): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            val settings = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}"),
            )
            context.startActivity(settings.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return false
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
        context.startActivity(
            Intent(Intent.ACTION_VIEW)
                .setDataAndType(uri, "application/vnd.android.package-archive")
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }

    fun installedVersion(): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()

    private fun installedBuild(): Int = buildOf(installedVersion()) ?: 0

    private fun open(url: String) = connect(url).inputStream

    private fun connect(url: String): HttpURLConnection {
        val address = URL(url)
        if (address.protocol != "https") throw IOException("Indirizzo non sicuro")
        val connection = address.openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 30_000
        connection.setRequestProperty("User-Agent", "ThirstTracker")
        if (connection.responseCode != HttpURLConnection.HTTP_OK) {
            throw IOException("GitHub ha risposto ${connection.responseCode}")
        }
        return connection
    }

    private companion object {
        const val LATEST = "https://api.github.com/repos/Stenosi/thirst-tracker/releases/latest"

        /** Le versioni sono `0.1.<build>`. */
        fun buildOf(version: String): Int? = version.substringAfterLast('.').toIntOrNull()
    }
}
