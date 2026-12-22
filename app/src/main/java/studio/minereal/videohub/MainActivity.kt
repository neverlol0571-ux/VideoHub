package studio.minereal.videohub

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState); setContent { Dashboard() } }
}
@Composable private fun Dashboard() {
 val context = LocalContext.current
 val clipboard = LocalClipboardManager.current
 var running by remember { mutableStateOf(ServerRuntime.running) }
 var lan by remember { mutableStateOf(ServerRuntime.lanUrl()) }
 var logs by remember { mutableStateOf(ServerLog.snapshot()) }
 LaunchedEffect(Unit) { while (true) { running = ServerRuntime.running; lan = ServerRuntime.lanUrl(); logs = ServerLog.snapshot(); delay(1000) } }
 MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFB78CFF), secondary = Color(0xFFFF8B45), background = Color(0xFF09070F), surface = Color(0xFF171321))) {
  Surface(Modifier.fillMaxSize(), color = Color(0xFF09070F)) {
   Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Text("VIDEOHUB", color = Color(0xFFD8C2FF), fontWeight = FontWeight.Bold, fontSize = 13.sp)
    Text("Локальный сервер", fontSize = 29.sp, fontWeight = FontWeight.Bold)
    Text("POCO X8 · панель управления", color = Color(0xFFAAA3B5))
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF211A30))) {
     Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
       Icon(Icons.Default.Dns, null, tint = Color(0xFFB78CFF))
       Text(if (running) "Сервер работает" else "Сервер остановлен", fontWeight = FontWeight.SemiBold)
      }
      Text(if (running) "Локальный сайт запущен на телефоне." else "Запусти сервер, чтобы открыть сайт.", color = Color(0xFFBEB7C9))
      Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
       Button(enabled = !running, onClick = { ContextCompat.startForegroundService(context, Intent(context, ServerService::class.java).setAction(ServerService.START)) }) {
        Icon(Icons.Default.PlayArrow, null); Text(" Запустить")
       }
       OutlinedButton(enabled = running, onClick = { context.startService(Intent(context, ServerService::class.java).setAction(ServerService.STOP)) }) {
        Icon(Icons.Default.Stop, null); Text(" Остановить")
       }
      }
     }
    }
    AddressCard("Локальный адрес", ServerRuntime.localUrl(), "На этом телефоне") { clipboard.setText(AnnotatedString(ServerRuntime.localUrl())) }
    AddressCard("Адрес Wi-Fi", lan ?: "Не найден", "Для устройств в одной сети") { lan?.let { clipboard.setText(AnnotatedString(it)) } }
    AddressCard("Публичный адрес", "Не подключён", "Туннель пока не настроен") { }
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171321))) {
     Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
      Text("Журнал событий", fontWeight = FontWeight.Bold)
      if (logs.isEmpty()) Text("Пока нет событий", color = Color(0xFFAAA3B5))
      logs.take(10).forEach { Text(it, color = Color(0xFFBEB7C9), fontSize = 12.sp) }
     }
    }
    Text("Публичная ссылка появится после реального подключения и проверки туннеля.", color = Color(0xFF93899F), fontSize = 12.sp)
   }
  }
 }
}
@Composable private fun AddressCard(title: String, value: String, hint: String, copy: () -> Unit) {
 Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF171321))) {
  Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
   Text(title, fontWeight = FontWeight.SemiBold)
   Text(value, color = Color(0xFFE9DDFB), fontSize = 16.sp)
   Text(hint, color = Color(0xFFAAA3B5), fontSize = 12.sp)
   OutlinedButton(enabled = value.startsWith("http"), onClick = copy) { Icon(Icons.Default.ContentCopy, null); Text(" Копировать") }
  }
 }
}
