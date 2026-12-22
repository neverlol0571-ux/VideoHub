package studio.minereal.videohub

import android.content.Context
import io.ktor.http.ContentType
import io.ktor.server.cio.CIO
import io.ktor.server.engine.ApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.respondText
import io.ktor.server.response.respond
import io.ktor.server.request.queryParameters
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.routing
import io.ktor.http.HttpStatusCode
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Collections

object ServerRuntime {
 private const val PORT = 8787
 @Volatile private var engine: ApplicationEngine? = null
 @Volatile var running = false
  private set

 @Synchronized fun start(context: Context): Result<Unit> = runCatching {
  if (engine != null) return@runCatching
  val app = context.applicationContext
  engine = embeddedServer(CIO, host = "0.0.0.0", port = PORT) {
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
    post("/api/v1/videos") {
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
