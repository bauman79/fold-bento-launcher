/**
 * Minimal Ephemeral Token Issuer Example for Future Multi-User Distribution
 * (Spec Section 2 & 7 — zero external deployment required for personal single-user use).
 *
 * Security invariants demonstrated:
 * 1. Authenticates caller with a server-side session token (APP_CLIENT_SECRET).
 * 2. Strict provider & model allowlist (prevents arbitrary endpoint/model abuse).
 * 3. Per-client sliding-window rate limiter (prevents quota exhaustion).
 * 4. Issues short-TTL ephemeral tokens using server-only env secrets (OPENAI_API_KEY / GEMINI_API_KEY).
 * 5. Strictly masks secrets from all logs and error responses.
 *
 * Run locally (Node 22+, zero npm install required):
 *   APP_CLIENT_SECRET=dev-app-token OPENAI_API_KEY=... GEMINI_API_KEY=... node server.mjs
 */

import http from "node:http";

const PORT = Number(process.env.PORT || 8787);
const APP_CLIENT_SECRET = process.env.APP_CLIENT_SECRET || "";
const ALLOWED_PROVIDERS = {
  openai_realtime: {
    models: new Set(["gpt-realtime"]),
    voices: new Set(["marin", "cedar", "alloy", "ash", "ballad", "coral", "echo", "sage", "shimmer", "verse"]),
  },
  gemini_live: {
    models: new Set(["gemini-live-1"]),
    voices: new Set(["Kore", "Puck", "Aoede", "Charon", "Fenrir", "Leda", "Orus", "Zephyr"]),
  },
};

const RATE_WINDOW_MS = 60_000;
const RATE_MAX_REQ = 12;
const rateBuckets = new Map();

function isRateLimited(clientKey) {
  const now = Date.now();
  const hits = (rateBuckets.get(clientKey) || []).filter((ts) => now - ts < RATE_WINDOW_MS);
  if (hits.length >= RATE_MAX_REQ) {
    rateBuckets.set(clientKey, hits);
    return true;
  }
  hits.push(now);
  rateBuckets.set(clientKey, hits);
  return false;
}

function sendJson(res, status, body) {
  const payload = JSON.stringify(body);
  res.writeHead(status, {
    "Content-Type": "application/json; charset=utf-8",
    "Cache-Control": "no-store",
  });
  res.end(payload);
}

async function issueOpenAiEphemeralToken(model, voice) {
  const apiKey = process.env.OPENAI_API_KEY || "";
  if (!apiKey) throw new Error("server_missing_openai_key");

  const upstream = await fetch("https://api.openai.com/v1/realtime/client_secrets", {
    method: "POST",
    headers: {
      Authorization: `Bearer ${apiKey}`,
      "Content-Type": "application/json",
    },
    body: JSON.stringify({
      expires_after: { anchor: "created_at", seconds: 60 },
      session: {
        type: "realtime",
        model,
        audio: { output: { voice } },
      },
    }),
  });

  if (!upstream.ok) {
    throw new Error(`upstream_openai_${upstream.status}`);
  }
  const data = await upstream.json();
  return {
    provider: "openai_realtime",
    model,
    voice,
    token: data.value || data.client_secret?.value,
    expiresAt: data.expires_at || data.client_secret?.expires_at,
  };
}

async function issueGeminiEphemeralToken(model) {
  const apiKey = process.env.GEMINI_API_KEY || "";
  if (!apiKey) throw new Error("server_missing_gemini_key");

  const expireTime = new Date(Date.now() + 5 * 60_000).toISOString();
  const newSessionExpireTime = new Date(Date.now() + 60_000).toISOString();
  const upstream = await fetch(
    "https://generativelanguage.googleapis.com/v1alpha/auth_tokens",
    {
      method: "POST",
      headers: {
        "x-goog-api-key": apiKey,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        uses: 1,
        expireTime,
        newSessionExpireTime,
        bidiGenerateContentSetup: {
          model: `models/${model}`,
        },
      }),
    }
  );

  if (!upstream.ok) {
    throw new Error(`upstream_gemini_${upstream.status}`);
  }
  const data = await upstream.json();
  return {
    provider: "gemini_live",
    model,
    token: data.name,
    expiresAt: expireTime,
  };
}

const server = http.createServer(async (req, res) => {
  if (req.method === "GET" && req.url === "/health") {
    return sendJson(res, 200, { ok: true });
  }

  if (req.method !== "POST" || req.url !== "/v1/voice/token") {
    return sendJson(res, 404, { error: "not_found" });
  }

  // 1. Authenticate caller
  const auth = req.headers.authorization || "";
  if (!APP_CLIENT_SECRET || auth !== `Bearer ${APP_CLIENT_SECRET}`) {
    return sendJson(res, 401, { error: "unauthorized" });
  }

  // 2. Rate limit per client IP
  const clientIp = req.socket.remoteAddress || "unknown";
  if (isRateLimited(clientIp)) {
    return sendJson(res, 429, { error: "rate_limited" });
  }

  // 3. Parse & strictly validate allowlist
  let rawBody = "";
  for await (const chunk of req) {
    rawBody += chunk;
    if (rawBody.length > 4096) return sendJson(res, 413, { error: "payload_too_large" });
  }

  let body;
  try {
    body = JSON.parse(rawBody || "{}");
  } catch {
    return sendJson(res, 400, { error: "invalid_json" });
  }

  const provider = String(body.provider || "");
  const rule = ALLOWED_PROVIDERS[provider];
  if (!rule) return sendJson(res, 400, { error: "provider_not_allowed" });

  const model = String(body.model || "");
  const voice = String(body.voice || "");
  if (!rule.models.has(model)) return sendJson(res, 400, { error: "model_not_allowed" });
  if (voice && !rule.voices.has(voice)) return sendJson(res, 400, { error: "voice_not_allowed" });

  try {
    const result =
      provider === "openai_realtime"
        ? await issueOpenAiEphemeralToken(model, voice || "marin")
        : await issueGeminiEphemeralToken(model);

    // Log ONLY safe metadata (never log tokens or upstream API keys!)
    console.log(JSON.stringify({ event: "token_issued", provider, model, ts: new Date().toISOString() }));
    return sendJson(res, 200, result);
  } catch (err) {
    console.error(JSON.stringify({ event: "token_issue_failed", provider, code: err.message }));
    return sendJson(res, 502, { error: "upstream_unavailable" });
  }
});

server.listen(PORT, "127.0.0.1", () => {
  console.log(`FoldBento ephemeral token-issuer listening on http://127.0.0.1:${PORT}`);
});
