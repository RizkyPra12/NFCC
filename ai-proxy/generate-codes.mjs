#!/usr/bin/env node
// Generates valid 12-character case-sensitive Heimdall AI redeem codes matching /v1/redeem.
// Format: <1-char plan index><3-char random base62><8-char HMAC-SHA256 tag> (62^8 ~= 2.18e14 space).
// Usage: REDEEM_SECRET=<hex> node generate-codes.mjs <PLAN_ID> [count]
import crypto from "node:crypto";

const ALPHABET = "0123456789ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz";
const PLANS = [
  "ONE_MONTH",
  "THREE_MONTHS",
  "LIFETIME",
  "TIER_2_ONE_MONTH",
  "TIER_2_THREE_MONTHS",
  "TIER_2_LIFETIME",
  "TIER_3_ONE_MONTH",
  "TIER_3_THREE_MONTHS",
  "TIER_3_LIFETIME",
];

const secret = (process.env.REDEEM_SECRET || "").trim();
if (!secret) {
  console.error("Error: REDEEM_SECRET env var is required.");
  process.exit(1);
}

const planArg = (process.argv[2] || "").trim().toUpperCase();
const count = Math.max(1, Math.min(10000, Number.parseInt(process.argv[3] || "1", 10) || 1));

const planIdx = PLANS.indexOf(planArg);
if (planIdx < 0) {
  console.error(`Unknown plan "${planArg}". Valid plans: ${PLANS.join(", ")}`);
  process.exit(1);
}

function randomChars(len) {
  const bytes = crypto.randomBytes(len);
  let out = "";
  for (let i = 0; i < len; i++) out += ALPHABET[bytes[i] % ALPHABET.length];
  return out;
}

function tagFor(prefix, tagLen = 8) {
  const mac = crypto.createHmac("sha256", secret).update(prefix).digest();
  let out = "";
  for (let i = 0; i < tagLen; i++) out += ALPHABET[mac[i] % ALPHABET.length];
  return out;
}

const seen = new Set();
while (seen.size < count) {
  const prefix = `${planIdx}${randomChars(3)}`;
  if (seen.has(prefix)) continue;
  seen.add(prefix);
  console.log(`${planArg}: ${prefix}${tagFor(prefix, 8)}`);
}
