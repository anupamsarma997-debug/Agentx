const MODEL = "gemini-2.5-flash";
const API = "https://generativelanguage.googleapis.com/v1beta/models";

export function parseJsonOutput(text) {
  const cleaned = String(text || "").trim()
    .replace(/^\u0060\u0060\u0060(?:json)?\s*/i, "")
    .replace(/\s*\u0060\u0060\u0060$/i, "");
  try { return JSON.parse(cleaned); } catch {}
  const firstObject = cleaned.indexOf("{");
  const lastObject = cleaned.lastIndexOf("}");
  if (firstObject >= 0 && lastObject > firstObject) {
    try { return JSON.parse(cleaned.slice(firstObject, lastObject + 1)); } catch {}
  }
  return { text: cleaned.slice(0, 12000) };
}

export async function generateAgentOutput({ apiKey: requestApiKey, system, input, useSearch = false, maxOutputTokens = 900 }) {
  const key = requestApiKey || process.env.GEMINI_API_KEY;
  if (!key) throw new Error("Backend Gemini key is not configured");
  const payload = {
    contents: [{ role: "user", parts: [{ text: JSON.stringify(input) }] }],
    systemInstruction: { parts: [{ text: system }] },
    generationConfig: { temperature: 0.25, maxOutputTokens }
  };
  if (useSearch) payload.tools = [{ google_search: {} }];

  const response = await fetch(`${API}/${MODEL}:generateContent`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": key
    },
    body: JSON.stringify(payload),
    signal: AbortSignal.timeout(45000)
  });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) {
    const status = response.status;
    if (status === 429) throw new Error("Gemini rate limit reached; retry later");
    throw new Error(`Gemini request failed (HTTP ${status})`);
  }
  const candidate = body.candidates?.[0];
  const text = candidate?.content?.parts?.map(p => p.text || "").join("\n").trim();
  if (!text) throw new Error("Gemini returned an empty agent response");
  const chunks = candidate?.groundingMetadata?.groundingChunks || [];
  const sources = chunks.map(chunk => ({
    title: chunk.web?.title || "Web source",
    url: chunk.web?.uri || ""
  })).filter(source => /^https?:\/\//i.test(source.url));
  return { output: parseJsonOutput(text), sources, model: MODEL };
}
