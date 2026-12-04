import { verifyFounderFirebaseToken } from "../../lib/auth.js";
import { runMyThikanaAgentTeam } from "../../lib/orchestrator.js";

export const config = { maxDuration: 60 };

const recentRequests = new Map();

export default async function handler(req, res) {
  res.setHeader("Cache-Control", "no-store");
  res.setHeader("Access-Control-Allow-Origin", "*");
  res.setHeader("Access-Control-Allow-Headers", "Authorization, Content-Type, X-Gemini-Api-Key");
  res.setHeader("Access-Control-Allow-Methods", "POST, OPTIONS");
  if (req.method === "OPTIONS") return res.status(204).end();
  if (req.method !== "POST") return res.status(405).json({ error: "Method not allowed" });

  try {
    const identity = await verifyFounderFirebaseToken(req.headers.authorization);
    const now = Date.now();
    const last = recentRequests.get(identity.uid) || 0;
    if (now - last < 45_000) {
      return res.status(429).json({ error: "Please wait before starting another agent run." });
    }
    recentRequests.set(identity.uid, now);

    const body = typeof req.body === "string" ? JSON.parse(req.body) : (req.body || {});
    const headerKey = req.headers["x-gemini-api-key"];
    const rawGeminiKey = Array.isArray(headerKey) ? headerKey[0] : headerKey;
    const requestGeminiKey = typeof rawGeminiKey === "string" && rawGeminiKey.length >= 20 && rawGeminiKey.length <= 256
      ? rawGeminiKey : "";
    if (!process.env.GEMINI_API_KEY && !requestGeminiKey) {
      return res.status(503).json({ error: "Add a valid Gemini API key in the Android app Settings before running agents." });
    }
    if (JSON.stringify(body).length > 24_000) {
      return res.status(413).json({ error: "Agent request is too large." });
    }
    const result = await runMyThikanaAgentTeam({
      language: body.language,
      locationFocus: body.locationFocus,
      previousCampaigns: body.previousCampaigns,
      performanceMetrics: body.performanceMetrics,
      socialAccountStatus: body.socialAccountStatus,
      geminiApiKey: requestGeminiKey
    });
    return res.status(result.workflowStatus === "COMPLETED" ? 200 : 207).json(result);
  } catch (error) {
    const message = String(error?.message || "Agent workflow failed");
    const status = /sign in|token|account|verified|issuer|signature/i.test(message) ? 401
      : /configured/i.test(message) ? 503
      : /too large/i.test(message) ? 413 : 500;
    return res.status(status).json({ error: message.slice(0, 240) });
  }
}
