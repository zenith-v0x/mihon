package eu.kanade.tachiyomi.network.interceptor

import eu.kanade.tachiyomi.network.AndroidCookieJar
import okhttp3.Cookie
import okhttp3.HttpUrl
import okhttp3.Request

/**
 * Fork-only. Lives in its own file so upstream merges never conflict with it.
 * Called from CloudflareInterceptor.solve() through the one-line hook added by scripts/apply-cf-hook.py.
 */
fun interface CfSolver {
    /** Return the cookies (incl. cf_clearance) for [url], or null if the solver can't help. */
    fun clear(url: HttpUrl): List<Cookie>?
}

object CfSolveBridge {

    /** Set this at app start to the client that talks to the separate solver app. Null = feature off. */
    @Volatile
    var solver: CfSolver? = null

    /** @return true if the solver cleared the challenge and the cookies are saved, false to fall back to the WebView. */
    fun tryClear(request: Request, cookieJar: AndroidCookieJar): Boolean {
        val active = solver ?: return false
        return try {
            val cookies = active.clear(request.url)
            if (cookies.isNullOrEmpty() || cookies.none { it.name == "cf_clearance" }) return false
            cookieJar.saveFromResponse(request.url, cookies)
            true
        } catch (_: Exception) {
            false
        }
    }
}
