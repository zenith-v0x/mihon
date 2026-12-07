package app.cfsolve

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import org.json.JSONObject
import java.io.File

class SolveProvider : ContentProvider() {

    // Only the Mihon fork may use the solver
    private val allowed = setOf("app.mihon", "app.mihon.debug", "app.mihon.dev")

    override fun onCreate() = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val out = Bundle()
        if (callingPackage !in allowed) return out.apply { putString("error", "caller not allowed") }
        if (method != "clear" || arg == null) return out.apply { putString("error", "bad call") }
        return try {
            val ctx = context!!
            val profile = installProfiles(ctx)
            val result = JSONObject(Native.clear(profile.absolutePath, arg))
            if (!result.optBoolean("ok")) {
                out.putString("error", result.optString("error", "unknown"))
            } else {
                val cookies = ArrayList<String>()
                val arr = result.getJSONArray("cookies")
                for (i in 0 until arr.length()) cookies += arr.getString(i)
                out.putStringArrayList("cookies", cookies)
                out.putString("ua", userAgent(profile))
            }
            out
        } catch (e: Throwable) {
            out.apply { putString("error", e.toString()) }
        }
    }

    private fun userAgent(profile: File): String =
        JSONObject(profile.readText()).getJSONObject("transport").getJSONObject("headers").getString("User-Agent")

    /** Copies the bundled profile into app storage (once per app update) and returns the profile json. */
    private fun installProfiles(ctx: Context): File {
        val dir = File(ctx.filesDir, "profiles")
        val marker = File(ctx.filesDir, "profiles.installed")
        val stamp = ctx.packageManager.getPackageInfo(ctx.packageName, 0).lastUpdateTime.toString()
        if (!marker.exists() || marker.readText() != stamp) {
            dir.deleteRecursively()
            copyAsset(ctx, "profiles", dir)
            marker.writeText(stamp)
        }
        return File(dir, "safari-26-ios.json")
    }

    private fun copyAsset(ctx: Context, asset: String, target: File) {
        val children = ctx.assets.list(asset).orEmpty()
        if (children.isEmpty()) {
            target.parentFile?.mkdirs()
            ctx.assets.open(asset).use { i -> target.outputStream().use { i.copyTo(it) } }
        } else {
            target.mkdirs()
            children.forEach { copyAsset(ctx, "$asset/$it", File(target, it)) }
        }
    }

    override fun query(u: Uri, p: Array<String>?, s: String?, a: Array<String>?, o: String?): Cursor? = null
    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
    override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
}
