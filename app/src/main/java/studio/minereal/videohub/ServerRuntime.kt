package studio.minereal.videohub

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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

object VideoCategories {
 val ALLOWED = setOf("Игры", "Технологии", "Обучение", "Развлечения", "Музыка", "Спорт", "Новости", "Другое")
}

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
    post("/api/v1/creator-applications") {
     val name = call.request.queryParameters["display_name"]?.trim().orEmpty()
     val handle = call.request.queryParameters["handle"]?.trim()?.lowercase().orEmpty()
     val reason = call.request.queryParameters["reason"]?.trim().orEmpty()
     if (name.length !in 1..60 || !handle.matches(Regex("[a-z0-9_]{3,24}")) || reason.length > 1000) {
      call.respond(HttpStatusCode.BadRequest, "Проверь название, адрес (3–24 символа: a-z, 0-9, _) и описание (до 1000 символов)")
      return@post
     }
     try {
      val id = VideoCatalog(app).submitCreatorApplication(name, handle, reason)
      ServerLog.add("Получена заявка автора #$id")
      call.respondText(JSONObject().put("id", id).put("status", "pending").toString(), ContentType.Application.Json, HttpStatusCode.Created)
     } catch (error: Throwable) {
      call.respond(HttpStatusCode.Conflict, error.message ?: "Заявка не принята")
     }
    }
    get("/api/v1/admin/creator-applications") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required"); return@get
     }
     call.respondText(VideoCatalog(app).creatorApplicationsJson(), ContentType.Application.Json)
    }
    post("/api/v1/admin/creator-applications/{id}/review") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required"); return@post
     }
     val id = call.parameters["id"]?.toLongOrNull()
     val decision = call.request.queryParameters["decision"]
     if (id == null || id <= 0L || decision !in setOf("approve", "reject")) {
      call.respond(HttpStatusCode.BadRequest, "Invalid application ID or decision"); return@post
     }
     try {
      val updated = VideoCatalog(app).reviewCreatorApplication(id, decision == "approve")
      if (!updated) call.respond(HttpStatusCode.Conflict, "Заявка уже рассмотрена или не найдена")
      else {
       ServerLog.add("Заявка автора #$id: $decision")
       call.respondText(JSONObject().put("id", id).put("status", if (decision == "approve") "approved" else "rejected").toString(), ContentType.Application.Json)
      }
     } catch (error: Throwable) {
      call.respond(HttpStatusCode.Conflict, error.message ?: "Не удалось обработать заявку")
     }
    }
    get("/api/v1/channels") {
     call.respondText(VideoCatalog(app).channelsJson(), ContentType.Application.Json)
    }
    get("/api/v1/channels/{id}") {
     val id = call.parameters["id"]?.toLongOrNull()
     if (id == null || id <= 0L) { call.respond(HttpStatusCode.BadRequest, "Invalid channel ID"); return@get }
     val channel = VideoCatalog(app).channelJson(id)
     if (channel == null) call.respond(HttpStatusCode.NotFound, "Channel not found")
     else call.respondText(channel, ContentType.Application.Json)
    }
    put("/api/v1/channels/me") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required"); return@put
     }
     val name = call.request.queryParameters["display_name"]?.trim().orEmpty()
     val description = call.request.queryParameters["description"]?.trim().orEmpty()
     if (name.isBlank() || name.length > 60 || description.length > 2000) {
      call.respond(HttpStatusCode.BadRequest, "Channel name must be 1-60 characters; description max 2000"); return@put
     }
     VideoCatalog(app).updateDefaultChannel(name, description)
     ServerLog.add("Профиль канала обновлён")
     call.respondText(JSONObject().put("status", "updated").toString(), ContentType.Application.Json)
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
      val category = call.request.queryParameters["category"]?.trim().orEmpty().ifBlank { "Другое" }
      if (category !in VideoCategories.ALLOWED) error("Unsupported category")
      val id = ResumableUploads.create(app, title, description, mime, total, category)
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
     val category = call.request.queryParameters["category"]?.trim().orEmpty().ifBlank { "Другое" }
     val mime = call.request.headers["Content-Type"]?.substringBefore(";")?.lowercase().orEmpty()
     val allowed = setOf("video/mp4", "video/webm", "video/quicktime", "video/x-matroska")
     val length = call.request.headers["Content-Length"]?.toLongOrNull() ?: -1L
     val maxBytes = 1024L * 1024L * 1024L
     if (title.isBlank() || title.length > 100 || description.length > 10000 || category !in VideoCategories.ALLOWED || mime !in allowed || length !in 1..maxBytes) {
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
      val videoId = catalog.insert(title, description, target.name, mime, written, VideoMetadata.inspect(target), category)
      VideoThumbnails.create(app, target, videoId)?.let { catalog.setThumbnail(videoId, it) }
      call.respondText(JSONObject().put("id", videoId).put("size_bytes", written).put("status", "stored").toString(), ContentType.Application.Json, HttpStatusCode.Created)
      ServerLog.add("Видео загружено: $title ($written bytes)")
     } catch (error: Throwable) {
      temp.delete(); target.delete()
      ServerLog.add("Ошибка загрузки: " + (error.message ?: "unknown"))
      if (!call.response.isCommitted) call.respond(HttpStatusCode.BadRequest, "Upload failed")
     }
    }
    put("/api/v1/videos/{id}") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required"); return@put
     }
     val id = call.parameters["id"]?.toLongOrNull()
     if (id == null || id <= 0L) { call.respond(HttpStatusCode.BadRequest, "Invalid video ID"); return@put }
     val title = call.request.queryParameters["title"]?.trim().orEmpty()
     val description = call.request.queryParameters["description"]?.trim().orEmpty()
     val category = call.request.queryParameters["category"]?.trim().orEmpty().ifBlank { "Другое" }
     if (title.isBlank() || title.length > 100 || description.length > 10000 || category !in VideoCategories.ALLOWED) {
      call.respond(HttpStatusCode.BadRequest, "Title must be 1-100 characters; description max 10000"); return@put
     }
     val catalog = VideoCatalog(app)
     if (catalog.mediaFile(id) == null) { call.respond(HttpStatusCode.NotFound, "Video not found"); return@put }
     catalog.updateDetails(id, title, description, category)
     ServerLog.add("Данные видео обновлены: $id")
     call.respondText(JSONObject().put("status", "updated").put("id", id).toString(), ContentType.Application.Json)
    }
    post("/api/v1/videos/{id}/thumbnail") {
     if (!UploadSecurity.matches(app, call.request.headers["X-VideoHub-Key"])) {
      call.respond(HttpStatusCode.Unauthorized, "Admin key required"); return@post
     }
     val id = call.parameters["id"]?.toLongOrNull()
     if (id == null || id <= 0L) { call.respond(HttpStatusCode.BadRequest, "Invalid video ID"); return@post }
     val catalog = VideoCatalog(app)
     if (catalog.mediaFile(id) == null) { call.respond(HttpStatusCode.NotFound, "Video not found"); return@post }
     val mime = call.request.headers[HttpHeaders.ContentType]?.substringBefore(";")?.lowercase()
     if (mime !in setOf("image/jpeg", "image/png", "image/webp")) {
      call.respond(HttpStatusCode.UnsupportedMediaType, "Use JPEG, PNG, or WebP"); return@post
     }
     val length = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull() ?: -1L
     if (length !in 1..(5L * 1024L * 1024L)) {
      call.respond(HttpStatusCode.BadRequest, "Image must be between 1 byte and 5 MiB"); return@post
     }
     val folder = File(app.filesDir, "thumbnails").apply { mkdirs() }
     val temp = File(folder, "$id-custom.part")
     val target = File(folder, "$id-custom.jpg")
     try {
      val channel = call.receiveChannel()
      var written = 0L
      temp.outputStream().buffered().use { output ->
       val buffer = ByteArray(16 * 1024)
       while (true) {
        val count = channel.readAvailable(buffer, 0, buffer.size)
        if (count < 0) break
        if (count == 0) continue
        written += count
        if (written > 5L * 1024L * 1024L || written > length) error("Image exceeds declared size")
        output.write(buffer, 0, count)
       }
      }
      if (written != length) error("Incomplete image upload")
      val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
      BitmapFactory.decodeFile(temp.absolutePath, bounds)
      if (bounds.outWidth <= 0 || bounds.outHeight <= 0) error("Unsupported or damaged image")
      var sample = 1
      while (bounds.outWidth / sample > 1600 || bounds.outHeight / sample > 1600) sample *= 2
      val options = BitmapFactory.Options().apply { inSampleSize = sample }
      val decoded = BitmapFactory.decodeFile(temp.absolutePath, options) ?: error("Could not decode image")
      val scale = minOf(1f, 1280f / maxOf(decoded.width, decoded.height))
      val bitmap = if (scale < 1f) Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt().coerceAtLeast(1), (decoded.height * scale).toInt().coerceAtLeast(1), true) else decoded
      target.outputStream().buffered().use { output ->
       if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 86, output)) error("Could not encode thumbnail")
      }
      if (bitmap !== decoded) bitmap.recycle()
      decoded.recycle()
      temp.delete()
      val old = catalog.thumbnailFile(id)
      catalog.setThumbnail(id, target.name)
      if (old != null && old != target.name) {
       val oldFile = File(folder, old).canonicalFile
       if (oldFile.parentFile == folder.canonicalFile) oldFile.delete()
      }
      ServerLog.add("Обложка обновлена: видео $id")
      call.respondText(JSONObject().put("status", "thumbnail_updated").put("id", id).toString(), ContentType.Application.Json)
     } catch (error: Throwable) {
      temp.delete(); target.delete()
      ServerLog.add("Ошибка обложки $id: " + (error.message ?: "unknown"))
      call.respond(HttpStatusCode.BadRequest, error.message ?: "Thumbnail upload failed")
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
