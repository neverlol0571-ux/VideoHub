package studio.minereal.videohub

import android.content.Context
import java.security.SecureRandom

object UploadSecurity {
    private const val PREFS = "videohub_private"
    private const val KEY = "admin_upload_key"
    fun adminKey(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs.getString(KEY, null)?.let { return it }
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val generated = bytes.joinToString("") { "%02x".format(it) }
        prefs.edit().putString(KEY, generated).apply()
        return generated
    }
    fun matches(context: Context, supplied: String?): Boolean {
        if (supplied.isNullOrBlank()) return false
        return java.security.MessageDigest.isEqual(
            adminKey(context).toByteArray(Charsets.UTF_8),
            supplied.toByteArray(Charsets.UTF_8)
        )
    }
}
