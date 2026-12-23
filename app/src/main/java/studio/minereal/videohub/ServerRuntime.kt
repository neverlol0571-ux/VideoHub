package studio.minereal.videohub

import android.content.Context
import io.ktor.http.ContentType
import io.ktor.server.cio.CIO
import io.ktor.server.application.install
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.response.respondFile
import io.ktor.http.HttpHeaders
import io.ktor.server.response.respond
import io.ktor.server.plugins.partialcontent.PartialContent
import io.ktor.server.routing.get
import io.ktor.server.routing.delete
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import io.ktor.server.request.receiveChannel
import io.ktor.utils.io.readAvailable
import java.io.File
import java.util.UUID
import io.ktor.http.HttpStatusCode
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

object ServerRuntime {
 private const val PORT = 8787
 @Volatile private var engine: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
 @Volatile var running = false
  private set

 @Synchronized fun start(context: Context): Result<Unit> = runCatching {
  if (engine != null) return@runCatching
  val app = context.applicationContext
  engine = embeddedServer(CIO, host = "0.0.0.0", port = PORT) {
   install(PartialContent)
   routing {
    get("/") {
     val html = app.assets.open("web/index.html").bufferedReader(Charsets.UTF_8).use { it.readText() }
     call.respondText(html, ContentType.Text.Html)
    }
    get("/health") {
     call.respondText("""{"status":"ok","service":"videohub-local","version":"0.2.0"}""", ContentType.Application.Json)
    }
    get("/api/v1/videos") {
     call.respondText(VideoCatalog(app).listJson(), ContentType.Application.Json)
    }
    get("/api/v1/videos/{id}/thumbnail") {
     val id = call.parameters["id"]?.toLongOrNull()
     if (id == null || id <= 0L) { call.respond(HttpStatusCode.BadRequest, "Invalid video ID"); return@get }
     val name = VideoCatalog(app).thumbnailFile(id)
     if (name == null) { call.respond(HttpStatusCode.NotFound, "Thumbnail not found"); return@get }
     val folder = File(app.filesDir, "thumbnails").canonicalFile
     val file = File(folder, name).canonicalFile
     if (!file.path.startsWith(folder.path + File.separator) || !file.isFile) {
      call.respond(HttpStatusCode.NotFound, "Thumbnail unavailable"); return@get
     }
     call.respondFile(file)
    }
    get("/api/v1/videos/{id}/file") {
     val id = call.parameters["id"]?.toLongOrNull()
     if (id == null || id <= 0L) {
      call.respond(HttpStatusCode.BadRequest, "Invalid video ID")
      return@get
     }
     val media = VideoCatalog(app).mediaFile(id)
     if (media == null) {
      call.respond(HttpStatusCode.NotFound, "Video file not found")
      return@get
     }
     val file = File(File(app.filesDir, "videos"), media.fileName).canonicalFile
     val root = File(app.filesDir, "videos").canonicalFile
     if (!file.path.startsWith(root.path + File.separator) || !file.isFile) {
      call.respond(HttpStatusCode.NotFound, "Video file unavailable")
      return@get
     }
     call.response.headers.append(HttpHeaders.ContentType, media.mimeType)
     call.respondFile(file)
    }
    post("/api/v1/uploads/resumable") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required"); return@post
     }
     try {
      val title = call.request.queryParameters["title"]?.trim().orEmpty()
      val description = call.request.queryParameters["description"]?.trim().orEmpty()
      val mime = call.request.queryParameters["mime"]?.lowercase().orEmpty()
      val total = call.request.queryParameters["size"]?.toLongOrNull() ?: -1L
      val id = ResumableUploads.create(app, title, description, mime, total)
      call.respondText(JSONObject().put("upload_id", id).put("offset", 0).toString(), ContentType.Application.Json, HttpStatusCode.Created)
     } catch (error: Throwable) {
      call.respond(HttpStatusCode.BadRequest, error.message ?: "Invalid upload")
     }
    }
    get("/api/v1/uploads/resumable/{id}") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required"); return@get
     }
     try {
      val id = call.parameters["id"] ?: error("Missing upload ID")
      call.respondText(JSONObject().put("offset", ResumableUploads.offset(app, id)).toString(), ContentType.Application.Json)
     } catch (error: Throwable) { call.respond(HttpStatusCode.NotFound, error.message ?: "Session not found") }
    }
    put("/api/v1/uploads/resumable/{id}") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required"); return@put
     }
     try {
      val id = call.parameters["id"] ?: error("Missing upload ID")
      val offset = call.request.headers["Upload-Offset"]?.toLongOrNull() ?: -1L
      val length = call.request.headers["Content-Length"]?.toIntOrNull() ?: -1
      if (offset < 0 || length !in 1..(8 * 1024 * 1024)) error("Invalid chunk size or offset")
      val bytes = ByteArray(length)
      val channel = call.receiveChannel()
      var read = 0
      while (read < length) {
       val count = channel.readAvailable(bytes, read, length - read)
       if (count < 0) break
       if (count == 0) continue
       read += count
      }
      if (read != length) error("Incomplete chunk")
      val next = ResumableUploads.append(app, id, offset, bytes, read)
      call.respondText(JSONObject().put("offset", next).toString(), ContentType.Application.Json)
     } catch (error: Throwable) {
      call.respond(HttpStatusCode.Conflict, error.message ?: "Chunk rejected")
     }
    }
    post("/api/v1/uploads/resumable/{id}/complete") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required"); return@post
     }
     try {
      val id = call.parameters["id"] ?: error("Missing upload ID")
      val videoId = ResumableUploads.finish(app, id)
      ServerLog.add("Возобновляемая загрузка завершена: видео $videoId")
      call.respondText(JSONObject().put("id", videoId).put("status", "stored").toString(), ContentType.Application.Json, HttpStatusCode.Created)
     } catch (error: Throwable) { call.respond(HttpStatusCode.BadRequest, error.message ?: "Upload incomplete") }
    }
    post("/api/v1/uploads") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required")
      return@post
     }
     val title = call.request.queryParameters["title"]?.trim().orEmpty()
     val description = call.request.queryParameters["description"]?.trim().orEmpty()
     val mime = call.request.headers["Content-Type"]?.substringBefore(";")?.lowercase().orEmpty()
     val allowed = setOf("video/mp4", "video/webm", "video/quicktime", "video/x-matroska")
     val length = call.request.headers["Content-Length"]?.toLongOrNull() ?: -1L
     val maxBytes = 1024L * 1024L * 1024L
     if (title.isBlank() || title.length > 100 || description.length > 10000 || mime !in allowed || length !in 1..maxBytes) {
      call.respond(HttpStatusCode.BadRequest, "Invalid metadata, media type, or file size (max 1 GiB)")
      return@post
     }
     val folder = File(app.filesDir, "videos").apply { mkdirs() }
     if (folder.usableSpace < length + 16L * 1024L * 1024L) {
      call.respond(HttpStatusCode.InsufficientStorage, "Not enough free storage")
      return@post
     }
     val id = UUID.randomUUID().toString()
     val temp = File(folder, "$id.part")
     val target = File(folder, "$id.media")
     try {
      val channel = call.receiveChannel()
      var written = 0L
      temp.outputStream().buffered().use { output ->
       val buffer = ByteArray(64 * 1024)
       while (true) {
        val count = channel.readAvailable(buffer, 0, buffer.size)
        if (count == -1) break
        if (count == 0) continue
        written += count
        if (written > maxBytes || written > length) throw IllegalArgumentException("Upload exceeds declared size")
        output.write(buffer, 0, count)
       }
      }
      if (written != length) throw IllegalArgumentException("Incomplete upload")
      if (!temp.renameTo(target)) throw IllegalStateException("Could not finalize uploaded file")
      val catalog = VideoCatalog(app)
      val videoId = catalog.insert(title, description, target.name, mime, written, VideoMetadata.inspect(target))
      VideoThumbnails.create(app, target, videoId)?.let { catalog.setThumbnail(videoId, it) }
      call.respondText(JSONObject().put("id", videoId).put("size_bytes", written).put("status", "stored").toString(), ContentType.Application.Json, HttpStatusCode.Created)
      ServerLog.add("Видео загружено: $title ($written bytes)")
     } catch (error: Throwable) {
      temp.delete(); target.delete()
      ServerLog.add("Ошибка загрузки: " + (error.message ?: "unknown"))
      if (!call.response.isCommitted) call.respond(HttpStatusCode.BadRequest, "Upload failed")
     }
    }
    delete("/api/v1/videos/{id}") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required")
      return@delete
     }
     val id = call.parameters["id"]?.toLongOrNull()
     if (id == null || id <= 0L) {
      call.respond(HttpStatusCode.BadRequest, "Invalid video ID")
      return@delete
     }
     val catalog = VideoCatalog(app)
     val media = catalog.mediaFile(id)
     if (media == null) {
      call.respond(HttpStatusCode.NotFound, "Video not found")
      return@delete
     }
     val folder = File(app.filesDir, "videos").canonicalFile
     val file = File(folder, media.fileName).canonicalFile
     if (file.path.startsWith(folder.path + File.separator)) file.delete()
     catalog.thumbnailFile(id)?.let { name ->
      val thumbRoot = File(app.filesDir, "thumbnails").canonicalFile
      val thumb = File(thumbRoot, name).canonicalFile
      if (thumb.path.startsWith(thumbRoot.path + File.separator)) thumb.delete()
     }
     catalog.delete(id)
     ServerLog.add("Видео удалено: $id")
     call.respond(HttpStatusCode.OK, """{"status":"deleted","id":$id}""")
    }
    post("/api/v1/videos") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required")
      return@post
     }
     val title = call.request.queryParameters["title"]?.trim().orEmpty()
     val description = call.request.queryParameters["description"]?.trim().orEmpty()
     if (title.isBlank() || title.length > 100 || description.length > 10000) {
      call.respond(HttpStatusCode.BadRequest, "Invalid title or description")
     } else {
      val id = VideoCatalog(app).add(title, description)
      call.respondText(JSONObject().put("id", id).put("title", title).toString(), ContentType.Application.Json, HttpStatusCode.Created)
     }
    }
   }
  }.start(wait = false)
  running = true
  ServerLog.add("Сервер запущен на порту $PORT")
 }.onFailure {
  engine = null; running = false
  ServerLog.add("Ошибка запуска: ${it.message ?: it.javaClass.simpleName}")
 }

 @Synchronized fun stop() {
  runCatching { engine?.stop(500, 1500) }
  engine = null; running = false
  ServerLog.add("Сервер остановлен")
 }
 fun localUrl() = "http://127.0.0.1:$PORT"
 fun lanUrl(): String? = runCatching {
  Collections.list(NetworkInterface.getNetworkInterfaces()).asSequence()
   .filter { it.isUp && !it.isLoopback }
   .flatMap { Collections.list(it.inetAddresses).asSequence() }
   .filterIsInstance<Inet4Address>()
   .firstOrNull { !it.isLoopbackAddress && !it.isLinkLocalAddress }
   ?.hostAddress?.let { "http://$it:$PORT" }
 }.getOrNull()
}
object ServerLog {
 private val lines = java.util.concurrent.CopyOnWriteArrayList<String>()
 fun add(message: String) {
  val time = java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date())
  lines.add(0, "[$time] $message")
  while (lines.size > 100) lines.removeAt(lines.lastIndex)
 }
 fun snapshot(): List<String> = lines.toList()
}
