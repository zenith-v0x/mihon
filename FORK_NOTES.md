# Fork notes

This fork = upstream Mihon + fork-only additions. Nothing in upstream files is edited in git.

- `core/common/.../interceptor/CfSolveBridge.kt`: new file, the solver hook point (no-op until `CfSolveBridge.solver` is set).
- `scripts/apply-cf-hook.py`: adds one line to `CloudflareInterceptor.solve()` at build time.
- `.github/workflows/sync-upstream.yml`: merges upstream every 6h. Needs secret `SYNC_PAT` (repo + workflow scope).
- `.github/workflows/build.yml`: applies the hook, then builds.

If the build fails at "Apply cfsolve hook", upstream changed that line: update `OLD` in the script.
