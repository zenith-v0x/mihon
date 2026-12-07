#!/usr/bin/env python3
"""Adds the one-line cfsolve hook to Mihon's CloudflareInterceptor. Idempotent. Fails loudly if upstream moved the anchor."""
import pathlib, sys

FILE = pathlib.Path("core/common/src/main/kotlin/eu/kanade/tachiyomi/network/interceptor/CloudflareInterceptor.kt")
OLD = "            resolveWithWebView(request, clearance)\n"
NEW = "            if (!CfSolveBridge.tryClear(request, cookieManager)) resolveWithWebView(request, clearance)\n"

text = FILE.read_text(encoding="utf-8")
if NEW in text:
    print("hook already applied")
    sys.exit(0)
if text.count(OLD) != 1:
    print(f"ERROR: anchor found {text.count(OLD)} times in {FILE}; upstream changed it, update scripts/apply-cf-hook.py", file=sys.stderr)
    sys.exit(1)
FILE.write_text(text.replace(OLD, NEW), encoding="utf-8")
print("hook applied")
