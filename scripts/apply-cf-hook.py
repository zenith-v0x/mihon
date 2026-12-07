#!/usr/bin/env python3
"""Wires the cfsolve bridge into Mihon at build time. Idempotent. Fails loudly if upstream moved an anchor."""
import pathlib, sys

CF = "core/common/src/main/kotlin/eu/kanade/tachiyomi/network/interceptor/CloudflareInterceptor.kt"
NH = "core/common/src/main/kotlin/eu/kanade/tachiyomi/network/NetworkHelper.kt"

EDITS = [
    # (file, old, new, expected occurrences of old)
    (CF,
     "            resolveWithWebView(request, clearance)\n",
     "            if (!CfSolveBridge.tryClear(context, request, cookieManager)) resolveWithWebView(request, clearance)\n",
     1),
    (CF,
     "        return chain.proceed(request)\n",
     "        return chain.proceed(CfSolveBridge.withUa(request))\n",
     2),
    (NH,
     "            .addInterceptor(UserAgentInterceptor(::defaultUserAgentProvider))\n",
     "            .addInterceptor(UserAgentInterceptor(::defaultUserAgentProvider))\n"
     "            .addInterceptor(eu.kanade.tachiyomi.network.interceptor.CfSolveBridge.uaInterceptor)\n",
     1),
]

ok = True
for path, old, new, n in EDITS:
    p = pathlib.Path(path)
    text = p.read_text(encoding="utf-8")
    if new in text:
        continue
    if text.count(old) != n:
        print(f"ERROR: anchor {old.strip()!r} found {text.count(old)}x (expected {n}) in {path}; update scripts/apply-cf-hook.py", file=sys.stderr)
        ok = False
        continue
    p.write_text(text.replace(old, new), encoding="utf-8")
sys.exit(0 if ok else 1)
