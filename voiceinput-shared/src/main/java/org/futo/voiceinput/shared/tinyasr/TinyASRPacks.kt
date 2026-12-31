package org.futo.voiceinput.shared.tinyasr

import android.content.Context
import android.net.Uri
import org.futo.voiceinput.shared.R
import org.futo.voiceinput.shared.ggml.InvalidModelException
import org.futo.voiceinput.shared.ggml.ModelInference
import org.futo.voiceinput.shared.types.ModelLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale
import java.util.zip.GZIPInputStream

private const val TINYASR_MODELS_URL =
    "https://raw.githubusercontent.com/danielb2/tinyasr/main/models/"

data class TinyASRPack(
    val fileName: String,
    val languages: Set<String>,
    val checksum: String
) {
    val remoteFileName: String get() = "$fileName.tzf.gz"
}

data class TinyASRPackSelection(
    val pack: TinyASRPack,
    val language: String
)

data class TinyASRRemoteFile(
    val fileName: String,
    val checksum: String
) {
    val outputName: String get() = fileName.removeSuffix(".gz")
    val url: String get() = TINYASR_MODELS_URL + fileName
}

val TINYASR_VAD = TinyASRRemoteFile(
    "silero_vad.onnx.gz",
    "4f4fd094f7d05a852d037c5c190c91fd2c0b87047f4f788da63ad7322e7fbc13"
)

/** All quantized packs published at https://huggingface.co/TelegramMessenger/TinyASR. */
val TINYASR_PACKS: List<TinyASRPack> = listOf(
    TinyASRPack("am", setOf("am"), "51a75b6df8bdc1b1d220015c5a9849499dfe63b8e1c59b7e9d4fa5777f6bb827"),
    TinyASRPack("ar", setOf("ar"), "ab77dcb6a17fd2b4b0d0ecf1534f6b1147ab28dbabcd6e5a4c4340bdd5eeb4e3"),
    TinyASRPack("be", setOf("be"), "550c75a2e67f7d9a8f9a294a30d174ea3d4e6823035ce7905581f034c406f744"),
    TinyASRPack("bg-sr-hr-bs-sl-mk", setOf("bg", "sr", "hr", "bs", "sl", "mk"), "5a0818f88129b4ca15a6e5684901329a056661d9b8b8025d69ac8bb242d9d189"),
    TinyASRPack("bn", setOf("bn"), "acf676cdf33b97072f83224a5af7af105f1a4d86d7e448b6a4afc5d387cba791"),
    TinyASRPack("el", setOf("el"), "d3f8672c1908d2bcc34c92ee33b32ea89deea0c0e94559b923d5b4a7f3cc2361"),
    TinyASRPack("en-es-it-pt", setOf("en", "es", "it", "pt"), "7f2dcfcf16abd076769291aff538afa48ae08697c1ec69b90c7b9896f28b2e20"),
    TinyASRPack("en-fa", setOf("en", "fa"), "026ec5da9f9eede7619f2c18e1fe2766a389dd6368f998572d2edc7cb9e36411"),
    TinyASRPack("en-km", setOf("en", "km"), "3c967ecf85208ef859f8610084df306b844f01a82f072aeda1413f960774d590"),
    TinyASRPack("en-ru-uk", setOf("en", "ru", "uk"), "5215d4e6c90b9c119f1267862d83833ba5b6ea9c28c5df4ebefe4265e26f2f53"),
    TinyASRPack("fa", setOf("fa"), "88dce8f9af55e337f325834222808017fe5764a35e5a8ac52375b4779808e71f"),
    TinyASRPack("fr-de", setOf("fr", "de"), "bad824503ae2250abab9004e36e863746e540209e01200a2294314e185a6b226"),
    TinyASRPack("gu-bn-pa-si-or-as", setOf("gu", "bn", "pa", "si", "or", "as"), "5199fb8981ed019731d7baa1b078043607814b9c10ee76f0ef741a4583d9c83d"),
    TinyASRPack("he", setOf("he"), "dcda824d137c690816796803af6dfccaab82beb3a1d9387e446803b12aa2d365"),
    TinyASRPack("hi-mr-ur", setOf("hi", "mr", "ur"), "e3e961db0dfb0fc7508b70015280a1e7aae97d5a458840ca08b7d475e59a94ed"),
    TinyASRPack("hu-fi-et", setOf("hu", "fi", "et"), "1a9748a89206e1dd0d34111d36e9c26e6ce81118da9258287601adcaaebca353"),
    TinyASRPack("id-ms", setOf("id", "ms"), "5f4dc3a9a59b4ffbac3dfcef3cbd487c1859cb3967f38c1400e7a85230ae7eac"),
    TinyASRPack("ja", setOf("ja"), "a45ae9ceefd835f445129186d305162ee40a2c7603b2c8bd762e4a51cbb303d7"),
    TinyASRPack("ka-hy", setOf("ka", "hy"), "28977ea8f4dae34968e1bc8f717dc8c34773fdbad97e5991c4fa369e22e5d73b"),
    TinyASRPack("kk-ky", setOf("kk", "ky"), "9af0bc3bb49824d7c5e02a9f81118b19d5d8984af75479a8ab18e8e0ccc7bd12"),
    TinyASRPack("ko", setOf("ko"), "90628502ceb88b0d06f7d47a0d01f2a2c5be7ff5df940050c8a58837396a24f0"),
    TinyASRPack("ku", setOf("ku", "ku-Kurmanji", "ku-Sorani"), "142e1985f19571e75761fecd7d40d27d67f6c21090e4245cdebbb28205b08ae8"),
    TinyASRPack("lt-lv", setOf("lt", "lv"), "908d833e27a77289c20ff114b9567e45836d33eb7b79af037df649906b7d6991"),
    TinyASRPack("mn", setOf("mn"), "4ad0c074a4996f2e7de27a96504b5967fb53dc218b1c701c7c7b34d87f50f295"),
    TinyASRPack("my", setOf("my"), "d0deec7b8c745e5f66424c3b98e745d300b0c5f881372a040216dfcbdffda7ce"),
    TinyASRPack("nl-sv-no-da-is-af", setOf("nl", "sv", "no-Bokmål", "no-Nynorsk", "da", "is", "af"), "f3953e13b986071c11fc333ae6d9ca973fc0a67e9364fb5203e4ac7082e8d234"),
    TinyASRPack("pl-cs-sk", setOf("pl", "cs", "sk"), "66ecf9a7b787e9dc77e8b1eb56357e38f309101ea8c531825b34961f8da891fd"),
    TinyASRPack("ro-sq", setOf("ro", "sq"), "3ded1e7a2330cf38ebabbf1521d90f91ab6f3c32fbf01be009910fc190546d91"),
    TinyASRPack("ta-te-kn-ml", setOf("ta", "te", "kn", "ml"), "650a602c38c3472f0edc7aed79419fa059dc1b8887dc2e49e2333503add04853"),
    TinyASRPack("tg", setOf("tg"), "362f72d70df36b7c7dfeb78b440165d2c3035468dcb39eed0997aa371ebe2f69"),
    TinyASRPack("th-lo", setOf("th", "lo"), "0293cfe94a3a344c308365e348570427d6436f7bcc737da961d69eedc4c2b7d8"),
    TinyASRPack("tk", setOf("tk"), "17c8a03f92f6a80f3d20536fea81b685b8fe801f7b2226c767cf0f27fb27c967"),
    TinyASRPack("tr-az", setOf("tr", "az"), "8c24de3262e4615cb0734a32be7ebf9e48eaddf60d9a9bfd4f95d16bb0691a78"),
    TinyASRPack("tt-ba", setOf("tt", "ba"), "3417ec872ce7cd9fff0935534a01d788d05b66d5c3e1b6c84f2b46d020442052"),
    TinyASRPack("uz", setOf("uz", "uz-Latn", "uz-Cyrl"), "28593eb4d94907077162a508c3953913e25ee1ae7e1c49888812e86e4a955546"),
    TinyASRPack("vi", setOf("vi"), "57435cb0ccc03aabd571b15fe550dcb5474f7abc75d4e7f541aaa7d5cf6d25fe"),
    TinyASRPack("yue", setOf("yue"), "8e7cce5aed5c546930259bb7f0eb5073b72194c2a403775b5b30e00c32fec29e"),
    TinyASRPack("zh", setOf("zh-Hans", "zh-Hant"), "533cd1ccf30fc6f4e0308dfa81f80f0323bacc51a927c1850a24e7a8e176bb59"),
)

private val PACK_BY_LANGUAGE: Map<String, TinyASRPack> = buildMap {
    TINYASR_PACKS.sortedByDescending { it.languages.size }.forEach { pack ->
        pack.languages.forEach { language ->
            put(language, pack)
            put(language.substringBefore('-'), pack)
        }
    }
    put("en", TINYASR_PACKS.first { it.fileName == "en-es-it-pt" })
    put("zh", get("zh-Hans")!!)
    put("no", get("no-Bokmål")!!)
    put("nn", get("no-Nynorsk")!!)
    put("uz", get("uz-Latn")!!)
    put("ku", get("ku-Kurmanji")!!)
    put("iw", get("he")!!)
    put("in", get("id")!!)
}

fun tinyASRSelectionForLocale(locale: Locale): TinyASRPackSelection? {
    val language = locale.language.lowercase()
    val tag = locale.toLanguageTag()
    val exactLanguage = when {
        language == "zh" && tag.contains("Hant", ignoreCase = true) -> "zh-Hant"
        language == "zh" -> "zh-Hans"
        language == "no" -> "no-Bokmål"
        language == "nn" -> "no-Nynorsk"
        language == "uz" && tag.contains("Cyrl", ignoreCase = true) -> "uz-Cyrl"
        language == "uz" -> "uz-Latn"
        language == "ku" && tag.contains("Sorani", ignoreCase = true) -> "ku-Sorani"
        language == "ku" -> "ku-Kurmanji"
        else -> language
    }

    val pack = PACK_BY_LANGUAGE[exactLanguage] ?: PACK_BY_LANGUAGE[language] ?: return null
    return TinyASRPackSelection(pack, exactLanguage)
}

private data class TinyASRFiles(
    val pack: File,
    val vad: File
)

private val downloadLock = Any()

private fun checksumFile(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().buffered().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            if (count > 0) digest.update(buffer, 0, count)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it.toInt() and 0xff) }
}

private fun isCached(directory: File, remote: TinyASRRemoteFile): Boolean {
    val output = File(directory, remote.outputName)
    val marker = File(directory, remote.outputName + ".sha256")
    return output.isFile && marker.isFile && marker.readText().trim() == remote.checksum
}

private fun installFile(context: Context, remote: TinyASRRemoteFile, compressed: File): File = synchronized(downloadLock) {
    val directory = File(context.filesDir, "tinyasr")
    if (!directory.exists() && !directory.mkdirs()) {
        throw IOException("Could not create TinyASR model directory")
    }
    if (checksumFile(compressed) != remote.checksum) {
        throw IOException("Checksum mismatch for ${remote.fileName}")
    }
    if (isCached(directory, remote)) {
        return@synchronized File(directory, remote.outputName)
    }

    val decompressed = File(directory, remote.outputName + ".download")
    try {
        GZIPInputStream(compressed.inputStream().buffered()).use { input ->
            decompressed.outputStream().buffered().use { output ->
                input.copyTo(output)
            }
        }

        val output = File(directory, remote.outputName)
        if (output.exists() && !output.delete()) {
            throw IOException("Could not replace ${remote.outputName}")
        }
        if (!decompressed.renameTo(output)) {
            throw IOException("Could not move ${remote.outputName} into the cache")
        }
        File(directory, remote.outputName + ".sha256").writeText(remote.checksum)
        output
    } finally {
        compressed.delete()
        decompressed.delete()
    }
}

private fun ensureFile(context: Context, remote: TinyASRRemoteFile): File {
    val directory = File(context.filesDir, "tinyasr")
    if (isCached(directory, remote)) {
        return File(directory, remote.outputName)
    }
    throw IOException("TinyASR file ${remote.fileName} is not imported. Download it in your browser and import it.")
}

private fun ensureBundledFile(context: Context, remote: TinyASRRemoteFile): File {
    val directory = File(context.filesDir, "tinyasr")
    if (isCached(directory, remote)) {
        return File(directory, remote.outputName)
    }
    if (!directory.exists() && !directory.mkdirs()) {
        throw IOException("Could not create TinyASR model directory")
    }

    val compressed = File(directory, "${remote.fileName}.asset")
    try {
        context.assets.open("tinyasr/${remote.fileName}.asset").use { input ->
            compressed.outputStream().buffered().use { output -> input.copyTo(output) }
        }
        return installFile(context, remote, compressed)
    } catch (e: IOException) {
        throw IOException("Could not install bundled TinyASR file ${remote.fileName}: ${e.message}", e)
    } finally {
        compressed.delete()
    }
}

fun TinyASRPack.remote(): TinyASRRemoteFile = TinyASRRemoteFile(remoteFileName, checksum)

fun tinyASRFilesToImport(context: Context, selection: TinyASRPackSelection): List<TinyASRRemoteFile> {
    val directory = File(context.filesDir, "tinyasr")
    return listOf(selection.pack.remote()).filter { !isCached(directory, it) }
}

fun tinyASRRemoteFileForName(fileName: String): TinyASRRemoteFile? {
    val normalizedName = when {
        fileName.endsWith(".tar.gz", ignoreCase = true) ->
            fileName.substring(0, fileName.length - ".tar.gz".length) + ".tzf.gz"
        fileName.endsWith(".tgz", ignoreCase = true) ->
            fileName.substring(0, fileName.length - ".tgz".length) + ".tzf.gz"
        else -> fileName
    }
    TINYASR_PACKS.firstOrNull { it.remoteFileName.equals(normalizedName, ignoreCase = true) }?.remote()?.let { return it }
    return null
}

suspend fun importTinyASRFile(context: Context, uri: Uri, remote: TinyASRRemoteFile) {
    withContext(Dispatchers.IO) {
        synchronized(downloadLock) {
            val directory = File(context.filesDir, "tinyasr")
            if (!directory.exists() && !directory.mkdirs()) {
                throw IOException("Could not create TinyASR model directory")
            }
            val compressed = File(directory, remote.fileName + ".import")
            try {
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("Could not open imported file")
                input.use { source ->
                    compressed.outputStream().buffered().use { output ->
                        source.copyTo(output)
                    }
                }
                installFile(context, remote, compressed)
            } finally {
                compressed.delete()
            }
        }
    }
}

private fun ensureFiles(context: Context, pack: TinyASRPack): TinyASRFiles {
    return TinyASRFiles(
        ensureFile(context, pack.remote()),
        ensureBundledFile(context, TINYASR_VAD)
    )
}

fun tinyASRSelectionForLanguage(language: String): TinyASRPackSelection? {
    val normalized = language.replace('_', '-')
    val pack = PACK_BY_LANGUAGE[normalized]
        ?: PACK_BY_LANGUAGE[normalized.substringBefore('-')]
        ?: return null
    return TinyASRPackSelection(pack, normalized)
}

class TinyASRModelLoader(
    private val selection: TinyASRPackSelection
) : ModelLoader {
    override val name: Int = R.string.tinyasr_name

    override fun exists(context: Context): Boolean {
        return isCached(File(context.filesDir, "tinyasr"), selection.pack.remote())
    }

    override fun getRequiredDownloadList(context: Context): List<String> {
        return tinyASRFilesToImport(context, selection)
            .map { "tinyasr/${it.outputName}" }
    }

    override fun loadModel(context: Context): ModelInference {
        return try {
            val files = ensureFiles(context, selection.pack)
            TinyASR(
                files.pack.absolutePath,
                files.vad.absolutePath,
                selection.language
            )
        } catch (e: Exception) {
            throw InvalidModelException("Could not download or load TinyASR pack ${selection.pack.fileName}: ${e.message}", e)
        }
    }

    override fun key(context: Context): Any {
        val packFile = File(context.filesDir, "tinyasr/${selection.pack.remote().outputName}")
        return "TinyASR${selection.pack.fileName}${selection.pack.checksum}:${selection.language}:${packFile.lastModified()}:${packFile.length()}"
    }
}
