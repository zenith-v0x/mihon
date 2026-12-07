package eu.kanade.tachiyomi.network.interceptor

import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.network.AndroidCookieJar
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Toast
import okhttp3.Cookie
import okhttp3.Interceptor
import okhttp3.Request
import java.util.concurrent.ConcurrentHashMap

/**
 * Fork-only. Lives in its own file so upstream merges never conflict with it.
 * Talks to the separate "cfsolve" solver app (content provider app.cfsolve.provider).
 * Wired in by scripts/apply-cf-hook.py.
 */
object CfSolveBridge {

    private val AUTHORITY: Uri = Uri.parse("content://app.cfsolve.provider")

    // cf_clearance only works with the user agent of the profile that earned it, so remember it per host
    private val uaByHost = ConcurrentHashMap<String, String>()

    /** Sets the solver's user agent on requests to hosts it cleared. */
    val uaInterceptor = Interceptor { chain -> chain.proceed(withUa(chain.request())) }

    fun withUa(request: Request): Request {
        val ua = uaByHost[request.url.host] ?: return request
        return request.newBuilder().header("User-Agent", ua).build()
    }

    private fun report(context: Context, message: String) {
        Log.i("CfSolve", message)
        Handler(Looper.getMainLooper()).post { Toast.makeText(context, message, Toast.LENGTH_SHORT).show() }
    }

    /** @return true if the solver app cleared the challenge and the cookies are saved; false means use the WebView. */
    fun tryClear(context: Context, request: Request, cookieJar: AndroidCookieJar): Boolean {
        val host = request.url.host
        uaByHost.remove(host)
        return try {
            val out = context.contentResolver.call(AUTHORITY, "clear", request.url.toString(), null)
            if (out == null) {
                report(context, "cfsolve: solver app not reachable, using WebView")
                return false
            }
            val error = out.getString("error")
            if (error != null) {
                report(context, "cfsolve failed: $error")
                return false
            }
            val ua = out.getString("ua") ?: return false
            val cookies = out.getStringArrayList("cookies").orEmpty().mapNotNull {
                val i = it.indexOf('=')
                if (i <= 0) {
                    null
                } else {
                    Cookie.Builder().name(it.substring(0, i)).value(it.substring(i + 1)).hostOnlyDomain(host).path("/").build()
                }
            }
            if (cookies.none { it.name == "cf_clearance" }) {
                report(context, "cfsolve: no cf_clearance returned, using WebView")
                return false
            }
            cookieJar.saveFromResponse(request.url, cookies)
            uaByHost[host] = ua
            report(context, "cfsolve: cleared $host")
            true
        } catch (e: Exception) {
            report(context, "cfsolve: solver app not reachable, using WebView")
            false
        }
    }
}
