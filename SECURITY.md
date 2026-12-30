# Security Policy

## Reporting a Vulnerability
Do not open public GitHub issues for security vulnerabilities. Report privately to the Heimdall Technologies maintainers with steps to reproduce and impact details.

## Security Architecture
- **License**: Released under the GNU Affero General Public License v3.0 ([LICENSE](LICENSE)). Modified network deployments must provide Corresponding Source under AGPL-3.0 Section 13.
- **No Client Secrets**: No AI, GIPHY, S3, or redeem signing keys are shipped in the APK or repository. All privileged calls route through `ai-proxy/` (Cloudflare Worker) authenticated with Firebase ID tokens (RS256 verified against Google JWKS) with per-UID rate limits and strict body size caps.
- **Subscription Enforcement**: Redeem codes use 12-character base62 format with 8-character HMAC-SHA256 tags verified in constant time. The Worker issues `sub_v1` HMAC tokens bound to `(uid, tier, planId, expiresAt)` and rejects unauthorized model tiers server-side.
- **Native Boundaries (Kotlin + C++ + Rust)**:
  - `libnfcc_rust.so`: SHA-256, HMAC-SHA256, PBKDF2-HMAC-SHA256, constant-time PIN verification (`zeroize` + `subtle`), non-regex OpenGraph HTML parser, strict SSRF IP validator, filename sanitizer, and zip-bomb-bounded GZIP.
  - `libnfcc_media.so`: Fast RGBA crop/resize only. Video transcoding runs via Jetpack Media3 Transformer.
- **Network Security**: Cleartext HTTP disabled (`network_security_config.xml`). Strict TLS 1.2/1.3 socket factory. Web search and link previews resolve through Cloudflare DNS-over-HTTPS (`1.1.1.1` / `1.0.0.1`) with SNI, hostname verification, and SSRF filtering on every resolved IP and redirect hop.
- **OTA APK Signer Pinning**: In-app OTA updates verify the downloaded APK's signing certificate SHA-256 digest matches the currently installed app's signer before launching the installer.
- **Logging Hygiene**: `AppLogger` is gated to `DEV` builds only (`BuildConfig.ENABLE_APP_LOG`) and strips sensitive query parameters and tokens from logged URLs.
- **Data at Rest**: Local chat caches (`ChatDiskCache`) and chat drafts (`AppSettingsPrefs`) are encrypted with Android Keystore AES-256-GCM (`ENC1` / `enc:`). `android:allowBackup="false"`. `FLAG_SECURE` enabled when App Lock is active.
- **App Lock**: 120,000-iteration PBKDF2-HMAC-SHA256 PIN verification in Rust with exponential lockout backoff (1m, 5m, 30m, 2h) persisted across reboots.
- **Server-Side Storage**: S3 presigned PUT URLs bind both `Content-Type` (strictly allowlisted per category) and `x-amz-content-sha256` (strict 64-hex).
- **Database Rules**: `database.rules.json` enforces auth, immutable `creatorUid`/`ownerUid`, owner/admin-only group deletion, sender ownership on message edits/deletes, membership-checked per-UID reactions, active sanction write blocks, `memberCount` step bounds, and field length bounds.
