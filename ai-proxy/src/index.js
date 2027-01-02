// Minimal zero-dependency Cloudflare Worker proxy for NFCC AI requests.
// Verifies Firebase Auth ID tokens (RS256 via Google JWKS), enforces model allowlist,
// optionally enforces per-UID micro-USD quotas and RPM limits via Workers KV,
// and forwards requests to Databyte using the server-side DATABYTE_API_KEY secret.

const GOOGLE_JWK_URL =
  "https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com";

// Mirrors AiTier in app/src/main/java/com/heimdall/nfcc/model/Models.kt (micro-USD; 1 USD = 1,000,000).
export const TIER_LIMITS = {
  FREE: { level: 0, dailyLimit: 30_000, monthlyLimit: 300_000, rpmLimit: 10 },
  TIER_1: { level: 1, dailyLimit: 150_000, monthlyLimit: 1_100_000, rpmLimit: 20 },
  TIER_2: { level: 2, dailyLimit: 350_000, monthlyLimit: 2_500_000, rpmLimit: 30 },
  TIER_3: { level: 3, dailyLimit: 800_000, monthlyLimit: 5_500_000, rpmLimit: 60 },
};

const MAX_CHAT_BODY_BYTES = 10_000_000;
const MAX_SMALL_BODY_BYTES = 4096;
const MAX_CHAT_MESSAGES = 24;
const MAX_MESSAGE_TEXT_CHARS = 32_000;
const MAX_MESSAGE_PARTS = 12;
const MAX_ATTACHMENT_DATA_URL_CHARS = 6_000_000;
const MAX_REDEEM_FAILURES = 5;
const REDEEM_LOCKOUT_MS = 15 * 60 * 1000;
const REDEEM_LOCKOUT_SEC = 900;
const REDEEM_RPM_LIMIT = 10;
const S3_PRESIGN_RPM_LIMIT = 20;
const GIPHY_RPM_LIMIT = 30;
const RTDB_BASE_DEFAULT = "https://heimdall-nf-default-rtdb.asia-southeast1.firebasedatabase.app";

const REDEEM_ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
const REDEEM_PLANS = [
  { id: "ONE_MONTH", tier: "TIER_1", durationDays: 30, isLifetime: false },
  { id: "THREE_MONTHS", tier: "TIER_1", durationDays: 90, isLifetime: false },
  { id: "LIFETIME", tier: "TIER_1", durationDays: 0, isLifetime: true },
  { id: "TIER_2_ONE_MONTH", tier: "TIER_2", durationDays: 30, isLifetime: false },
  { id: "TIER_2_THREE_MONTHS", tier: "TIER_2", durationDays: 90, isLifetime: false },
  { id: "TIER_2_LIFETIME", tier: "TIER_2", durationDays: 0, isLifetime: true },
  { id: "TIER_3_ONE_MONTH", tier: "TIER_3", durationDays: 30, isLifetime: false },
  { id: "TIER_3_THREE_MONTHS", tier: "TIER_3", durationDays: 90, isLifetime: false },
  { id: "TIER_3_LIFETIME", tier: "TIER_3", durationDays: 0, isLifetime: true },
];

const ALLOWED_S3_CONTENT_TYPES = {
  chat_photo: new Set(["image/webp", "image/jpeg", "image/png"]),
  profile_pic: new Set(["image/webp", "image/jpeg", "image/png"]),
  report_evidence: new Set(["image/webp", "image/jpeg", "image/png"]),
  chat_video: new Set(["video/webm", "video/mp4"]),
};

// In-memory isolate fallback rate limiters when Workers KV is not bound.
const memoryRpmBuckets = new Map();
const memoryRedeemFailures = new Map();
const memoryAdminCache = new Map();

function checkMemoryRpm(scope, uid, limit, nowMs = Date.now()) {
  const minuteBucket = Math.floor(nowMs / 60_000);
  const key = `${scope}:${uid}:${minuteBucket}`;
  const count = (memoryRpmBuckets.get(key) || 0) + 1;
  if (memoryRpmBuckets.size > 500) memoryRpmBuckets.clear();
  memoryRpmBuckets.set(key, count);
  return count <= limit;
}

async function checkRateLimit(env, scope, uid, limit, nowMs = Date.now()) {
  const kv = env.QUOTA_KV || null;
  if (!kv) return checkMemoryRpm(scope, uid, limit, nowMs);
  const minute = new Date(nowMs).toISOString().slice(0, 16);
  const key = `rpm:${scope}:${uid}:${minute}`;
  const used = await readCounter(kv, key);
  if (used >= limit) return false;
  await kv.put(key, String(used + 1), { expirationTtl: RPM_KV_TTL_SEC });
  return true;
}

async function getRedeemFailCount(env, uid, nowMs = Date.now()) {
  const kv = env.QUOTA_KV || null;
  if (kv) return readCounter(kv, `redeem_fail:${uid}`);
  const rec = memoryRedeemFailures.get(uid);
  if (!rec || rec.resetAt <= nowMs) return 0;
  return rec.count;
}

async function recordRedeemFailure(env, uid, nowMs = Date.now()) {
  const kv = env.QUOTA_KV || null;
  if (kv) {
    const key = `redeem_fail:${uid}`;
    const next = (await readCounter(kv, key)) + 1;
    await kv.put(key, String(next), { expirationTtl: REDEEM_LOCKOUT_SEC });
    return;
  }
  const rec = memoryRedeemFailures.get(uid);
  if (!rec || rec.resetAt <= nowMs) {
    if (memoryRedeemFailures.size > 500) memoryRedeemFailures.clear();
    memoryRedeemFailures.set(uid, { count: 1, resetAt: nowMs + REDEEM_LOCKOUT_MS });
  } else {
    rec.count += 1;
  }
}

async function clearRedeemFailures(env, uid) {
  const kv = env.QUOTA_KV || null;
  if (kv) {
    await kv.delete(`redeem_fail:${uid}`);
  }
  memoryRedeemFailures.delete(uid);
}

// Mirrors AiModel in app/src/main/java/com/heimdall/nfcc/model/Models.kt (+25% billed micro-USD/1M rates).
export const MODEL_CONFIG = {
  "qwen/qwen3.8-flash": {
    requiredTierLevel: 0,
    inputCostPerMillionMicroUsd: 187_500,
    outputCostPerMillionMicroUsd: 587_500,
    cachedInputCostPerMillionMicroUsd: 20_000,
    maxTokens: 1536,
  },
  "google/gemini-helium": {
    requiredTierLevel: 1,
    inputCostPerMillionMicroUsd: 937_500,
    outputCostPerMillionMicroUsd: 4_687_500,
    cachedInputCostPerMillionMicroUsd: 462_500,
    maxTokens: 2048,
  },
  "qwen/qwen4-max": {
    requiredTierLevel: 2,
    inputCostPerMillionMicroUsd: 1_781_250,
    outputCostPerMillionMicroUsd: 5_343_750,
    cachedInputCostPerMillionMicroUsd: 89_063,
    maxTokens: 2560,
  },
  "google/gemini-4-neon:flex": {
    requiredTierLevel: 3,
    inputCostPerMillionMicroUsd: 1_875_000,
    outputCostPerMillionMicroUsd: 9_375_000,
    cachedInputCostPerMillionMicroUsd: 93_750,
    maxTokens: 3072,
  },
};

export const ALLOWED_MODELS = new Set(Object.keys(MODEL_CONFIG));

const DAILY_KV_TTL_SEC = 21_600; // 6 hours
const MONTHLY_KV_TTL_SEC = 2_678_400; // 31 days
const RPM_KV_TTL_SEC = 120; // 2 minutes

export function resolveTierLimits(rawTier) {
  const normalized = typeof rawTier === "string" ? rawTier.trim().toUpperCase() : "";
  if (Object.prototype.hasOwnProperty.call(TIER_LIMITS, normalized)) {
    return { tier: normalized, ...TIER_LIMITS[normalized] };
  }
  return { tier: "FREE", ...TIER_LIMITS.FREE };
}

export function estimateCostMicroUsd(modelId, promptTokens, cachedTokens, completionTokens) {
  const model = MODEL_CONFIG[modelId];
  if (!model) return 0;
  const prompt = Math.max(0, Number(promptTokens) || 0);
  const cached = Math.max(0, Number(cachedTokens) || 0);
  const completion = Math.max(0, Number(completionTokens) || 0);
  const uncached = Math.max(0, prompt - cached);
  const raw =
    completion * model.outputCostPerMillionMicroUsd +
    cached * model.cachedInputCostPerMillionMicroUsd +
    uncached * model.inputCostPerMillionMicroUsd;
  if (raw <= 0) return 0;
  return Math.max(1, Math.floor((raw + 999_999) / 1_000_000));
}

function getQuotaKeys(uid, nowMs = Date.now()) {
  const bucket5h = Math.floor(nowMs / 18_000_000);
  const bucket30d = Math.floor(nowMs / 2_592_000_000);
  const minute = new Date(nowMs).toISOString().slice(0, 16);
  return {
    dailyKey: `quota:${uid}:5h:${bucket5h}`,
    monthlyKey: `quota:${uid}:30d:${bucket30d}`,
    rpmKey: `rpm:${uid}:${minute}`,
  };
}

async function readCounter(kv, key) {
  const raw = await kv.get(key);
  const parsed = Number(raw);
  return Number.isFinite(parsed) && parsed > 0 ? Math.floor(parsed) : 0;
}

function extractUsageTokens(payload) {
  const usage = payload && typeof payload === "object" ? payload.usage : null;
  if (!usage || typeof usage !== "object") return null;
  const promptTokens = Number(usage.prompt_tokens) || 0;
  const completionTokens = Number(usage.completion_tokens) || 0;
  const cachedTokens =
    Number(usage.prompt_tokens_details?.cached_tokens ?? usage.cached_tokens) || 0;
  return { promptTokens, cachedTokens, completionTokens };
}

let cachedKeys = null;
let cachedKeysExpiry = 0;

function base64UrlToUint8Array(input) {
  const padded = input.replace(/-/g, "+").replace(/_/g, "/");
  const padLen = (4 - (padded.length % 4)) % 4;
  const binary = atob(padded + "=".repeat(padLen));
  const bytes = new Uint8Array(binary.length);
  for (let i = 0; i < binary.length; i++) bytes[i] = binary.charCodeAt(i);
  return bytes;
}

function decodeJsonPart(part) {
  return JSON.parse(new TextDecoder().decode(base64UrlToUint8Array(part)));
}

async function getGoogleJwks() {
  const now = Date.now();
  if (cachedKeys && now < cachedKeysExpiry) return cachedKeys;
  const res = await fetch(GOOGLE_JWK_URL);
  if (!res.ok) throw new Error("Failed to fetch Firebase JWKS");
  const maxAgeMatch = (res.headers.get("cache-control") || "").match(/max-age=(\d+)/);
  const ttlMs = maxAgeMatch ? Number(maxAgeMatch[1]) * 1000 : 3600_000;
  const body = await res.json();
  cachedKeys = body.keys || [];
  cachedKeysExpiry = now + ttlMs;
  return cachedKeys;
}

async function verifyFirebaseIdToken(token, projectId) {
  if (!projectId) return null;
  const parts = token.split(".");
  if (parts.length !== 3) return null;
  const [headerB64, payloadB64, sigB64] = parts;

  const header = decodeJsonPart(headerB64);
  if (header.alg !== "RS256" || typeof header.kid !== "string" || !header.kid) return null;

  const payload = decodeJsonPart(payloadB64);
  const nowSec = Math.floor(Date.now() / 1000);
  if (
    payload.aud !== projectId ||
    payload.iss !== `https://securetoken.google.com/${projectId}` ||
    typeof payload.sub !== "string" ||
    !payload.sub ||
    payload.sub.length > 128 ||
    typeof payload.exp !== "number" ||
    payload.exp <= nowSec ||
    typeof payload.iat !== "number" ||
    payload.iat > nowSec + 60 ||
    (payload.auth_time !== undefined &&
      (typeof payload.auth_time !== "number" || payload.auth_time > nowSec + 60))
  ) {
    return null;
  }

  const jwks = await getGoogleJwks();
  const jwk = jwks.find(
    (k) => k.kid === header.kid && k.kty === "RSA" && (!k.use || k.use === "sig")
  );
  if (!jwk) return null;

  const cryptoKey = await crypto.subtle.importKey(
    "jwk",
    jwk,
    { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" },
    false,
    ["verify"]
  );

  const signedData = new TextEncoder().encode(`${headerB64}.${payloadB64}`);
  const signature = base64UrlToUint8Array(sigB64);
  const valid = await crypto.subtle.verify("RSASSA-PKCS1-v1_5", cryptoKey, signature, signedData);
  return valid ? payload : null;
}

const SECURITY_HEADERS = {
  "X-Content-Type-Options": "nosniff",
  "Cache-Control": "no-store",
};

function jsonResponse(data, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json", ...SECURITY_HEADERS },
  });
}

async function readJsonBodyWithLimit(request, maxBytes) {
  const contentLength = Number(request.headers.get("Content-Length") || 0);
  if (Number.isFinite(contentLength) && contentLength > maxBytes) {
    return { error: jsonResponse({ error: "Request body too large" }, 413) };
  }
  let buf;
  try {
    buf = await request.arrayBuffer();
  } catch {
    return { error: jsonResponse({ error: "Failed to read request body" }, 400) };
  }
  if (buf.byteLength > maxBytes) {
    return { error: jsonResponse({ error: "Request body too large" }, 413) };
  }
  try {
    return { body: JSON.parse(new TextDecoder().decode(buf)) };
  } catch {
    return { error: jsonResponse({ error: "Invalid JSON body" }, 400) };
  }
}

const ALLOWED_CHAT_ROLES = new Set(["system", "user", "assistant"]);

function validateChatMessages(messages) {
  if (!Array.isArray(messages) || messages.length === 0 || messages.length > MAX_CHAT_MESSAGES) {
    return false;
  }
  for (const msg of messages) {
    if (!msg || typeof msg !== "object" || !ALLOWED_CHAT_ROLES.has(msg.role)) return false;
    if (typeof msg.content === "string") {
      if (msg.content.length > MAX_MESSAGE_TEXT_CHARS) return false;
    } else if (Array.isArray(msg.content)) {
      if (msg.content.length === 0 || msg.content.length > MAX_MESSAGE_PARTS) return false;
      for (const part of msg.content) {
        if (!part || typeof part !== "object") return false;
        if (part.type === "text") {
          if (typeof part.text !== "string" || part.text.length > MAX_MESSAGE_TEXT_CHARS) {
            return false;
          }
        } else if (part.type === "image_url") {
          const url = part.image_url?.url;
          if (
            typeof url !== "string" ||
            url.length === 0 ||
            url.length > MAX_ATTACHMENT_DATA_URL_CHARS ||
            (!url.startsWith("data:image/") && !url.startsWith("https://"))
          ) {
            return false;
          }
        } else {
          return false;
        }
      }
    } else {
      return false;
    }
  }
  return true;
}

async function requireFirebaseClaims(request, env) {
  const authHeader = request.headers.get("Authorization") || "";
  if (!authHeader.startsWith("Bearer ")) {
    return { error: jsonResponse({ error: "Missing Firebase ID token" }, 401) };
  }
  const rawToken = authHeader.slice(7).trim();
  let claims;
  try {
    claims = await verifyFirebaseIdToken(rawToken, env.FIREBASE_PROJECT_ID);
  } catch {
    return { error: jsonResponse({ error: "Token verification failed" }, 401) };
  }
  if (!claims) {
    return { error: jsonResponse({ error: "Invalid or expired Firebase ID token" }, 401) };
  }
  return { claims, rawToken };
}

async function signSubscriptionToken(secret, uid, tier, planId, expiresAt) {
  const msg = `sub_v1|${uid}|${tier}|${planId}|${expiresAt}`;
  return toHex(await hmacSha256(new TextEncoder().encode(secret), msg));
}

async function verifySubscriptionHeader(secret, uid, headerVal) {
  if (!secret || !headerVal) return null;
  const parts = String(headerVal).trim().split("|");
  if (parts.length !== 4) return null;
  const [tierRaw, planId, expiresStr, token] = parts;
  const expiresAt = Number(expiresStr);
  if (!Number.isFinite(expiresAt) || expiresAt <= Date.now()) return null;
  const tier = String(tierRaw || "").trim().toUpperCase();
  if (!Object.prototype.hasOwnProperty.call(TIER_LIMITS, tier)) return null;
  const expected = await signSubscriptionToken(secret, uid, tier, planId, expiresStr);
  if (!constantTimeEqual(String(token || "").toLowerCase(), expected.toLowerCase())) return null;
  return tier;
}

async function resolveVerifiedTier(request, env, claims, rawToken) {
  const secret = (env.REDEEM_SECRET || "").trim();
  const subHeader = request.headers.get("X-NFCC-Subscription") || "";
  const verifiedFromToken = await verifySubscriptionHeader(secret, claims.sub, subHeader);
  if (verifiedFromToken) return verifiedFromToken;

  const rtdbBase = (env.FIREBASE_RTDB_URL || RTDB_BASE_DEFAULT).replace(/\/+$/, "");
  const uid = claims.sub;
  const now = Date.now();

  // Check cached admin status (admins get TIER_3).
  const cachedAdmin = memoryAdminCache.get(uid);
  if (cachedAdmin && cachedAdmin.expiresAt > now) {
    if (cachedAdmin.isAdmin) return "TIER_3";
  } else {
    try {
      const adminRes = await fetch(
        `${rtdbBase}/admins/${encodeURIComponent(uid)}.json?auth=${encodeURIComponent(rawToken)}`
      );
      if (adminRes.ok) {
        const isAdmin = (await adminRes.json()) === true;
        if (memoryAdminCache.size > 500) memoryAdminCache.clear();
        memoryAdminCache.set(uid, { isAdmin, expiresAt: now + 300_000 });
        if (isAdmin) return "TIER_3";
      }
    } catch {
      // Fail closed to FREE on RTDB error.
    }
  }

  // Legacy pre-token fallback: accept RTDB aiSubscription ONLY if backed by a redeemedCodes entry owned by uid.
  try {
    const subRes = await fetch(
      `${rtdbBase}/registeredUsers/${encodeURIComponent(uid)}/aiSubscription.json?auth=${encodeURIComponent(rawToken)}`
    );
    if (subRes.ok) {
      const sub = await subRes.json();
      if (sub && typeof sub === "object" && sub.tier && Number(sub.expiresAt) > now) {
        const matchedPlan = REDEEM_PLANS.find((p) => p.id === String(sub.tier).trim().toUpperCase());
        if (matchedPlan && sub.subscriptionToken && secret) {
          const valid = await verifySubscriptionHeader(
            secret,
            uid,
            `${matchedPlan.tier}|${matchedPlan.id}|${sub.expiresAt}|${sub.subscriptionToken}`
          );
          if (valid) return valid;
        }
        if (matchedPlan && sub.codeHash && /^[0-9a-f]{64}$/i.test(String(sub.codeHash))) {
          const rcRes = await fetch(
            `${rtdbBase}/redeemedCodes/${String(sub.codeHash).toLowerCase()}.json?auth=${encodeURIComponent(rawToken)}`
          );
          if (rcRes.ok) {
            const rc = await rcRes.json();
            if (rc && rc.uid === uid && rc.planId === matchedPlan.id) {
              return matchedPlan.tier;
            }
          }
        }
      }
    }
  } catch {
    // Fail closed to FREE.
  }

  return "FREE";
}

function toHex(buffer) {
  return Array.from(new Uint8Array(buffer))
    .map((b) => b.toString(16).padStart(2, "0"))
    .join("");
}

async function sha256Hex(message) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(message));
  return toHex(digest);
}

async function hmacSha256(keyBytes, message) {
  const cryptoKey = await crypto.subtle.importKey(
    "raw",
    keyBytes,
    { name: "HMAC", hash: "SHA-256" },
    false,
    ["sign"]
  );
  return new Uint8Array(
    await crypto.subtle.sign("HMAC", cryptoKey, new TextEncoder().encode(message))
  );
}

function encodeRfc3986(value) {
  return encodeURIComponent(value).replace(/[!'()*]/g, (ch) =>
    `%${ch.charCodeAt(0).toString(16).toUpperCase()}`
  );
}

function sanitizeFileName(name) {
  const cleaned = String(name || "media")
    .replace(/[^a-zA-Z0-9._-]/g, "_")
    .replace(/\.{2,}/g, ".")
    .replace(/^[._-]+/, "")
    .slice(0, 80);
  return cleaned || "media";
}

async function handleGiphy(url, env, claims) {
  if (!env.GIPHY_API_KEY) {
    return jsonResponse({ error: "GIF service is not configured" }, 503);
  }
  if (!(await checkRateLimit(env, "giphy", claims.sub, GIPHY_RPM_LIMIT))) {
    return jsonResponse({ error: "Rate limit exceeded", code: "RATE_LIMIT_EXCEEDED" }, 429);
  }

  const rawLimit = Number(url.searchParams.get("limit")) || 24;
  const limit = Math.min(40, Math.max(1, Math.floor(rawLimit)));
  const offset = Math.min(500, Math.max(0, Math.floor(Number(url.searchParams.get("offset")) || 0)));
  const isSearch = url.pathname === "/v1/gifs/search";
  const query = (url.searchParams.get("q") || "").trim().slice(0, 120);

  const upstreamUrl = new URL(
    isSearch && query
      ? "https://api.giphy.com/v1/gifs/search"
      : "https://api.giphy.com/v1/gifs/trending"
  );
  upstreamUrl.searchParams.set("api_key", env.GIPHY_API_KEY);
  upstreamUrl.searchParams.set("limit", String(limit));
  upstreamUrl.searchParams.set("offset", String(offset));
  upstreamUrl.searchParams.set("rating", "pg-13");
  if (isSearch && query) {
    upstreamUrl.searchParams.set("q", query);
  }

  const upstream = await fetch(upstreamUrl.toString(), { method: "GET" });
  if (!upstream.ok) {
    const status = upstream.status >= 400 && upstream.status < 600 ? upstream.status : 502;
    return jsonResponse({ error: "Upstream GIF request failed" }, status);
  }

  const payload = await upstream.json();
  const data = (Array.isArray(payload.data) ? payload.data : [])
    .map((item) => {
      const images = item?.images || {};
      const full = images.downsized_medium || images.fixed_width || images.original || {};
      const preview = images.fixed_width_small || images.fixed_width || full;
      const gifUrl = full.url || "";
      if (!gifUrl) return null;
      return {
        id: String(item.id || ""),
        title: String(item.title || ""),
        url: gifUrl,
        previewUrl: preview.url || gifUrl,
        width: Number(full.width) || 200,
        height: Number(full.height) || 200,
      };
    })
    .filter(Boolean);

  return jsonResponse({ data }, 200);
}

function constantTimeEqual(a, b) {
  if (typeof a !== "string" || typeof b !== "string" || a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}

function bytesToTag(bytes, len = 4) {
  let out = "";
  for (let i = 0; i < len; i++) {
    out += REDEEM_ALPHABET[bytes[i] % REDEEM_ALPHABET.length];
  }
  return out;
}

async function handleRedeem(request, env, claims, rawToken) {
  const secret = (env.REDEEM_SECRET || "").trim();
  if (!secret) {
    return jsonResponse({ error: "Redeem service is not configured" }, 503);
  }
  const uid = claims.sub;
  if (!(await checkRateLimit(env, "redeem", uid, REDEEM_RPM_LIMIT))) {
    return jsonResponse({ error: "Terlalu banyak permintaan. Coba lagi nanti." }, 429);
  }
  if ((await getRedeemFailCount(env, uid)) >= MAX_REDEEM_FAILURES) {
    return jsonResponse({ error: "Terlalu banyak percobaan gagal. Coba lagi nanti." }, 429);
  }
  const parsed = await readJsonBodyWithLimit(request, MAX_SMALL_BODY_BYTES);
  if (parsed.error) return parsed.error;
  const body = parsed.body;
  const code = String(body?.code || "").trim();
  // Support new 12-char codes (8-char HMAC tag) and legacy 8-char codes (4-char HMAC tag).
  if (code.length !== 12 && code.length !== 8) {
    await recordRedeemFailure(env, uid);
    return jsonResponse({ error: "Kode tidak valid." }, 400);
  }
  const planIdx = Number.parseInt(code[0], 10);
  if (!Number.isInteger(planIdx) || planIdx < 0 || planIdx >= REDEEM_PLANS.length) {
    await recordRedeemFailure(env, uid);
    return jsonResponse({ error: "Kode tidak valid." }, 400);
  }
  const prefix = code.slice(0, 4);
  const tagLen = code.length - 4;
  const suppliedTag = code.slice(4);
  const mac = await hmacSha256(new TextEncoder().encode(secret), prefix);
  const expectedTag = bytesToTag(mac, tagLen);
  if (!constantTimeEqual(suppliedTag, expectedTag)) {
    await recordRedeemFailure(env, uid);
    return jsonResponse({ error: "Kode tidak valid." }, 400);
  }
  const plan = REDEEM_PLANS[planIdx];
  const codeHash = await sha256Hex(code);

  // Server-side single-use check against Firebase RTDB.
  const rtdbBase = (env.FIREBASE_RTDB_URL || RTDB_BASE_DEFAULT).replace(/\/+$/, "");
  try {
    const checkRes = await fetch(
      `${rtdbBase}/redeemedCodes/${codeHash}.json?auth=${encodeURIComponent(rawToken)}`
    );
    if (checkRes.ok) {
      const existing = await checkRes.json();
      if (existing !== null) {
        return jsonResponse({ error: "Kode sudah pernah ditukarkan." }, 409);
      }
    }
  } catch {
    // Non-fatal; RTDB write rule (!data.exists()) also prevents reuse.
  }

  const expiresAt = plan.isLifetime
    ? 4102444800000
    : Date.now() + plan.durationDays * 86_400_000;
  const subscriptionToken = await signSubscriptionToken(
    secret,
    uid,
    plan.tier,
    plan.id,
    String(expiresAt)
  );
  await clearRedeemFailures(env, uid);

  return jsonResponse(
    {
      ok: true,
      planId: plan.id,
      tier: plan.tier,
      durationDays: plan.durationDays,
      isLifetime: plan.isLifetime,
      expiresAt,
      codeHash,
      subscriptionToken,
    },
    200
  );
}

async function presignS3Url({
  method,
  protocol,
  host,
  canonicalUri,
  region,
  accessKeyId,
  amzDate,
  dateStamp,
  expiresSec,
  kSigning,
}) {
  const credentialScope = `${dateStamp}/${region}/s3/aws4_request`;
  const queryParams = [
    ["X-Amz-Algorithm", "AWS4-HMAC-SHA256"],
    ["X-Amz-Credential", `${accessKeyId}/${credentialScope}`],
    ["X-Amz-Date", amzDate],
    ["X-Amz-Expires", String(expiresSec)],
    ["X-Amz-SignedHeaders", "host"],
  ].sort((a, b) => a[0].localeCompare(b[0]));

  const canonicalQueryString = queryParams
    .map(([k, v]) => `${encodeRfc3986(k)}=${encodeRfc3986(v)}`)
    .join("&");

  const canonicalRequest = [
    method,
    canonicalUri,
    canonicalQueryString,
    `host:${host}\n`,
    "host",
    "UNSIGNED-PAYLOAD",
  ].join("\n");

  const stringToSign = [
    "AWS4-HMAC-SHA256",
    amzDate,
    credentialScope,
    await sha256Hex(canonicalRequest),
  ].join("\n");

  const signature = toHex(await hmacSha256(kSigning, stringToSign));
  return `${protocol}//${host}${canonicalUri}?${canonicalQueryString}&X-Amz-Signature=${signature}`;
}

async function handleS3Presign(request, env, claims) {
  const accessKeyId = String(env.S3_ACCESS_KEY_ID || "").trim();
  const secretAccessKey = String(env.S3_SECRET_ACCESS_KEY || "").trim();
  const endpointRaw = (env.S3_ENDPOINT || "https://s3.ap-southeast-2.idrivee2.com").trim();
  const region = (env.S3_REGION || "ap-southeast-2").trim();
  const mediaBucket = (env.S3_MEDIA_BUCKET || "media-up").trim();
  const reportsBucket = (env.S3_REPORTS_BUCKET || "reports").trim();

  if (!accessKeyId || !secretAccessKey) {
    return jsonResponse(
      {
        error: "Storage presigning service is not configured",
        code: "S3_NOT_CONFIGURED",
      },
      503
    );
  }

  if (!(await checkRateLimit(env, "s3", claims.sub, S3_PRESIGN_RPM_LIMIT))) {
    return jsonResponse({ error: "Rate limit exceeded", code: "RATE_LIMIT_EXCEEDED" }, 429);
  }

  const parsed = await readJsonBodyWithLimit(request, MAX_SMALL_BODY_BYTES);
  if (parsed.error) return parsed.error;
  const body = parsed.body;

  const category = String(body?.category || "chat_photo").trim().toLowerCase();
  const allowedTypes = ALLOWED_S3_CONTENT_TYPES[category];
  if (!allowedTypes) {
    return jsonResponse({ error: "Invalid upload category" }, 400);
  }
  const fileName = sanitizeFileName(body?.fileName);
  const contentType = String(body?.contentType || "").trim().toLowerCase();
  if (!allowedTypes.has(contentType)) {
    return jsonResponse({ error: "Content-Type not allowed for this category" }, 400);
  }
  const rawSha = String(body?.payloadSha256 || "").trim().toLowerCase();
  if (!/^[0-9a-f]{64}$/.test(rawSha)) {
    return jsonResponse({ error: "Valid SHA-256 payloadSha256 is required" }, 400);
  }
  const payloadSha256 = rawSha;
  const stamp = `${claims.sub}_${Date.now()}_${fileName}`;

  let bucket = mediaBucket;
  let key = `chat_photos/${stamp}`;
  if (category === "chat_video") {
    bucket = mediaBucket;
    key = `chat_videos/${stamp}`;
  } else if (category === "report_evidence") {
    bucket = reportsBucket;
    key = `reports/${stamp}`;
  } else if (category === "profile_pic") {
    bucket = mediaBucket;
    key = `profile_pic/${claims.sub}_${fileName}`;
  }

  const endpointUrl = new URL(endpointRaw.startsWith("http") ? endpointRaw : `https://${endpointRaw}`);
  const host = `${bucket}.${endpointUrl.host}`;
  const canonicalUri = `/${key.split("/").map(encodeRfc3986).join("/")}`;

  const now = new Date();
  const amzDate = now.toISOString().replace(/[:-]|\.\d{3}/g, ""); // YYYYMMDDTHHMMSSZ
  const dateStamp = amzDate.slice(0, 8);
  const credentialScope = `${dateStamp}/${region}/s3/aws4_request`;
  const readExpiresSec = 604800; // 7 days

  const kDate = await hmacSha256(new TextEncoder().encode(`AWS4${secretAccessKey}`), dateStamp);
  const kRegion = await hmacSha256(kDate, region);
  const kService = await hmacSha256(kRegion, "s3");
  const kSigning = await hmacSha256(kService, "aws4_request");

  // Header-signed PUT binding Content-Type + SHA-256 digest for iDrive e2 compatibility.
  const signedHeaders = "content-type;host;x-amz-content-sha256;x-amz-date";
  const canonicalRequest = [
    "PUT",
    canonicalUri,
    "",
    `content-type:${contentType}\nhost:${host}\nx-amz-content-sha256:${payloadSha256}\nx-amz-date:${amzDate}\n`,
    signedHeaders,
    payloadSha256,
  ].join("\n");
  const stringToSign = [
    "AWS4-HMAC-SHA256",
    amzDate,
    credentialScope,
    await sha256Hex(canonicalRequest),
  ].join("\n");
  const putSignature = toHex(await hmacSha256(kSigning, stringToSign));
  const uploadUrl = `${endpointUrl.protocol}//${host}${canonicalUri}`;
  const uploadHeaders = {
    "content-type": contentType,
    "x-amz-date": amzDate,
    "x-amz-content-sha256": payloadSha256,
    Authorization: `AWS4-HMAC-SHA256 Credential=${accessKeyId}/${credentialScope}, SignedHeaders=${signedHeaders}, Signature=${putSignature}`,
  };

  const publicUrl = await presignS3Url({
    method: "GET",
    protocol: endpointUrl.protocol,
    host,
    canonicalUri,
    region,
    accessKeyId,
    amzDate,
    dateStamp,
    expiresSec: readExpiresSec,
    kSigning,
  });

  return jsonResponse(
    {
      uploadUrl,
      uploadHeaders,
      publicUrl,
      key,
      contentType,
      expiresIn: 300,
      publicUrlExpiresIn: readExpiresSec,
    },
    200
  );
}

export default {
  async fetch(request, env) {
    try {
      return await handleFetch(request, env);
    } catch {
      return jsonResponse({ error: "Internal server error" }, 500);
    }
  },
};

async function handleFetch(request, env) {
  const url = new URL(request.url);

  if (request.method === "OPTIONS") {
    return new Response(null, {
      status: 204,
      headers: { Allow: "GET, POST, OPTIONS", ...SECURITY_HEADERS },
    });
  }

  if (
    (url.pathname === "/v1/gifs/trending" || url.pathname === "/v1/gifs/search") &&
    request.method === "GET"
  ) {
    const auth = await requireFirebaseClaims(request, env);
    if (auth.error) return auth.error;
    return handleGiphy(url, env, auth.claims);
  }

  if (url.pathname === "/v1/s3/presign" && request.method === "POST") {
    const auth = await requireFirebaseClaims(request, env);
    if (auth.error) return auth.error;
    return handleS3Presign(request, env, auth.claims);
  }

  if (url.pathname === "/v1/redeem" && request.method === "POST") {
    const auth = await requireFirebaseClaims(request, env);
    if (auth.error) return auth.error;
    return handleRedeem(request, env, auth.claims, auth.rawToken);
  }

  if (url.pathname !== "/v1/chat/completions" || request.method !== "POST") {
    return jsonResponse({ error: "Not found" }, 404);
  }

  if (!env.DATABYTE_API_KEY) {
    return jsonResponse({ error: "AI service is not configured" }, 503);
  }

  const auth = await requireFirebaseClaims(request, env);
  if (auth.error) return auth.error;
  const claims = auth.claims;

  const parsed = await readJsonBodyWithLimit(request, MAX_CHAT_BODY_BYTES);
  if (parsed.error) return parsed.error;
  const body = parsed.body;

  if (!body || typeof body !== "object" || !ALLOWED_MODELS.has(body.model)) {
    return jsonResponse({ error: "Model not allowed" }, 403);
  }
  if (!validateChatMessages(body.messages)) {
    return jsonResponse({ error: "Invalid messages payload" }, 400);
  }

  const modelCfg = MODEL_CONFIG[body.model];
  const verifiedTier = await resolveVerifiedTier(request, env, claims, auth.rawToken);
  const limits = resolveTierLimits(verifiedTier);
  if (limits.level < modelCfg.requiredTierLevel) {
    return jsonResponse(
      {
        error: "Model requires a higher subscription tier",
        code: "TIER_INSUFFICIENT",
        tier: limits.tier,
      },
      403
    );
  }

  const kv = env.QUOTA_KV || null;
  const uid = claims.sub;
  let quotaKeys = null;
  let dailyUsed = 0;
  let monthlyUsed = 0;

  if (!kv && !checkMemoryRpm("chat", uid, limits.rpmLimit)) {
    return jsonResponse(
      {
        error: "Rate limit exceeded. Please try again in a minute.",
        code: "RATE_LIMIT_EXCEEDED",
        tier: limits.tier,
      },
      429
    );
  }

    if (kv) {
      quotaKeys = getQuotaKeys(uid);
      const [dUsed, mUsed, rpmUsed] = await Promise.all([
        readCounter(kv, quotaKeys.dailyKey),
        readCounter(kv, quotaKeys.monthlyKey),
        readCounter(kv, quotaKeys.rpmKey),
      ]);
      dailyUsed = dUsed;
      monthlyUsed = mUsed;

      if (dailyUsed >= limits.dailyLimit) {
        return jsonResponse(
          {
            error: "Daily AI quota exceeded",
            code: "DAILY_QUOTA_EXCEEDED",
            tier: limits.tier,
            dailyUsed,
            dailyLimit: limits.dailyLimit,
            monthlyUsed,
            monthlyLimit: limits.monthlyLimit,
          },
          429
        );
      }

      if (monthlyUsed >= limits.monthlyLimit) {
        return jsonResponse(
          {
            error: "Monthly AI quota exceeded",
            code: "MONTHLY_QUOTA_EXCEEDED",
            tier: limits.tier,
            dailyUsed,
            dailyLimit: limits.dailyLimit,
            monthlyUsed,
            monthlyLimit: limits.monthlyLimit,
          },
          429
        );
      }

      if (rpmUsed >= limits.rpmLimit) {
        return jsonResponse(
          {
            error: "Rate limit exceeded. Please try again in a minute.",
            code: "RATE_LIMIT_EXCEEDED",
            tier: limits.tier,
            requestsPerMinute: rpmUsed,
            rpmLimit: limits.rpmLimit,
          },
          429
        );
      }

      await kv.put(quotaKeys.rpmKey, String(rpmUsed + 1), {
        expirationTtl: RPM_KV_TTL_SEC,
      });
    }

    const safeMaxTokens = Math.min(
      modelCfg.maxTokens,
      Math.max(1, Math.floor(Number(body.max_tokens) || modelCfg.maxTokens))
    );
    const safeTemp = Number.isFinite(Number(body.temperature))
      ? Math.min(1.2, Math.max(0, Number(body.temperature)))
      : 0.3;
    const wantStream = Boolean(body.stream);
    const upstreamPayload = {
      model: body.model,
      messages: body.messages,
      max_tokens: safeMaxTokens,
      temperature: safeTemp,
      stream: wantStream,
      n: 1,
    };
    if (wantStream) {
      upstreamPayload.stream_options = { include_usage: true };
    }

    const upstream = await fetch(`${env.DATABYTE_BASE_URL}/chat/completions`, {
      method: "POST",
      headers: {
        "Content-Type": "application/json",
        Authorization: `Bearer ${env.DATABYTE_API_KEY}`,
      },
      body: JSON.stringify(upstreamPayload),
    });

    const contentType = upstream.headers.get("Content-Type") || "application/json";

    if (!upstream.ok) {
      const status = upstream.status >= 400 && upstream.status < 600 ? upstream.status : 502;
      return jsonResponse({ error: "Upstream AI request failed" }, status);
    }

    if (wantStream && contentType.includes("text/event-stream") && upstream.body) {
      if (kv && quotaKeys) {
        const decoder = new TextDecoder();
        let buffer = "";
        let lastUsagePayload = null;
        const { readable, writable } = new TransformStream({
          transform(chunk, controller) {
            controller.enqueue(chunk);
            buffer += decoder.decode(chunk, { stream: true });
            let nl = buffer.indexOf("\n");
            while (nl >= 0) {
              const line = buffer.slice(0, nl).trim();
              buffer = buffer.slice(nl + 1);
              if (line.startsWith("data: ") && line !== "data: [DONE]") {
                try {
                  const parsed = JSON.parse(line.slice(6));
                  if (parsed && parsed.usage) lastUsagePayload = parsed;
                } catch {}
              }
              nl = buffer.indexOf("\n");
            }
          },
          async flush() {
            const tokens = extractUsageTokens(lastUsagePayload);
            if (tokens) {
              const cost = estimateCostMicroUsd(
                body.model,
                tokens.promptTokens,
                tokens.cachedTokens,
                tokens.completionTokens
              );
              if (cost > 0) {
                await Promise.all([
                  kv.put(quotaKeys.dailyKey, String(dailyUsed + cost), {
                    expirationTtl: DAILY_KV_TTL_SEC,
                  }),
                  kv.put(quotaKeys.monthlyKey, String(monthlyUsed + cost), {
                    expirationTtl: MONTHLY_KV_TTL_SEC,
                  }),
                ]);
              }
            }
          },
        });
        upstream.body.pipeTo(writable).catch(() => {});
        return new Response(readable, {
          status: upstream.status,
          headers: {
            "Content-Type": "text/event-stream; charset=utf-8",
            "Cache-Control": "no-cache, no-store",
            "X-Content-Type-Options": "nosniff",
          },
        });
      }
      return new Response(upstream.body, {
        status: upstream.status,
        headers: {
          "Content-Type": "text/event-stream; charset=utf-8",
          "Cache-Control": "no-cache, no-store",
          "X-Content-Type-Options": "nosniff",
        },
      });
    }

    if (kv && quotaKeys && contentType.includes("application/json")) {
      const responseText = await upstream.text();
      try {
        const payload = JSON.parse(responseText);
        const tokens = extractUsageTokens(payload);
        if (tokens) {
          const cost = estimateCostMicroUsd(
            body.model,
            tokens.promptTokens,
            tokens.cachedTokens,
            tokens.completionTokens
          );
          if (cost > 0) {
            await Promise.all([
              kv.put(quotaKeys.dailyKey, String(dailyUsed + cost), {
                expirationTtl: DAILY_KV_TTL_SEC,
              }),
              kv.put(quotaKeys.monthlyKey, String(monthlyUsed + cost), {
                expirationTtl: MONTHLY_KV_TTL_SEC,
              }),
            ]);
          }
        }
      } catch {
        // Non-JSON or malformed upstream body; pass through without charging spend.
      }
      return new Response(responseText, {
        status: upstream.status,
        headers: { "Content-Type": contentType, ...SECURITY_HEADERS },
      });
    }

    return new Response(upstream.body, {
      status: upstream.status,
      headers: { "Content-Type": contentType, ...SECURITY_HEADERS },
    });
}
