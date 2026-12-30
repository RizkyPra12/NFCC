# NFCC (NF Community Center)

Open-source Android community & messaging app by **Heimdall Technologies**, licensed under [GNU AGPL-3.0](LICENSE).

## Architecture

- **Android Client (`app/`)**: Kotlin + Jetpack Compose (Material 3 Expressive), minSdk 24, targetSdk 35.
- **Rust Native Core (`libnfcc_rust.so`)**: Cryptographic primitives (SHA-256, HMAC-SHA256, PBKDF2-HMAC-SHA256, constant-time PIN verification), non-regex OpenGraph HTML parser, strict SSRF IP validator, filename sanitizer, and bounded GZIP.
- **C++ Media Helper (`libnfcc_media.so`)**: Fast RGBA image crop/resize. Video transcoding is handled by Jetpack Media3 Transformer.
- **Backend Proxy (`ai-proxy/`)**: Zero-dependency Cloudflare Worker verifying Firebase RS256 ID tokens, enforcing AI tier quotas, redeem code MAC verification, S3 presigned uploads, and GIPHY proxying.
- **Realtime Database (`database.rules.json`)**: Firebase RTDB security rules enforcing auth, ownership, sanctions, and field validation.

## Local Build Setup

### Prerequisites
- **JDK 25** (with Gradle 9.6 wrapper included)
- **Android SDK** (`compileSdk 37`, NDK `26.3.11579264`, CMake `3.22.1`)
- **Node.js 20+** & Wrangler (optional, for `ai-proxy/`)

### Configuration
1. Copy the Firebase config template and fill in your Firebase project values:
   ```bash
   cp app/google-services.example.json app/google-services.json
   ```
   Never commit `app/google-services.json`.
2. *(Optional)* Point the client to your own Cloudflare Worker by adding to `local.properties`:
   ```properties
   nfcc.proxyOrigin=https://your-worker.workers.dev
   ```

### Building
Pass `-PbuildChannel` to select the release channel (`DEV`, `BETA`, `GA`):

```bash
# Development build (enables Dev-only URL-sanitized AppLogger)
./gradlew assembleDebug -PbuildChannel=DEV

# Beta release build
./gradlew assembleRelease -PbuildChannel=BETA

# General Availability release build
./gradlew assembleRelease -PbuildChannel=GA
```

### Cloudflare Worker (`ai-proxy/`)
Configure required secrets with Wrangler before deploying (see `ai-proxy/wrangler.toml`):
```bash
cd ai-proxy
npx wrangler secret put DATABYTE_API_KEY
npx wrangler secret put GIPHY_API_KEY
npx wrangler secret put REDEEM_SECRET
npx wrangler secret put S3_ACCESS_KEY_ID
npx wrangler secret put S3_SECRET_ACCESS_KEY
npx wrangler deploy
```

## Security & Licensing

- Security architecture and vulnerability reporting: [SECURITY.md](SECURITY.md)
- License: [GNU AGPL-3.0](LICENSE)
