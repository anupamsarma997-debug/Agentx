import test from "node:test";
import assert from "node:assert/strict";
import { runMyThikanaAgentTeam } from "../lib/orchestrator.js";

test("runs ten specialist calls and returns approval-gated draft content", async () => {
  const originalFetch = globalThis.fetch;
  const calls = [];
  const memeItems = [1, 2, 3].map((n) => ({
    title: `Meme ${n}`,
    setup: `Setup ${n}`,
    punchline: `Punchline ${n}`,
    caption: `Caption ${n}`,
    hashtags: ["#MyThikana"],
    visualPrompt: `Visual ${n}`
  }));

  globalThis.fetch = async (url, options = {}) => {
    const payload = JSON.parse(options.body);
    const system = payload.systemInstruction.parts[0].text;
    calls.push({ url, payload, key: options.headers["x-goog-api-key"] });
    let output;
    if (system.includes("Trend Scout")) output = { trends: [], limitations: ["Mocked test source"] };
    else if (system.includes("Research Agent")) output = { insights: [], contentAngles: [], caveats: [] };
    else if (system.includes("Fact Checker")) output = { checks: [], blockedClaims: [], safeFacts: [] };
    else if (system.includes("Meme Creator")) output = { memes: memeItems };
    else if (system.includes("Reel Director")) output = {
      title: "Test Reel", hook: "A test hook", voiceover: "Test voiceover",
      caption: "Test caption", hashtags: ["#MyThikana"],
      scenes: [{ durationSeconds: 30, visual: "Test footage", onScreenText: "Discover stays" }]
    };
    else if (system.includes("Brand Guardian")) output = { status: "PASS", approvedClaims: [], corrections: [], prohibitedClaims: [], brandNotes: [] };
    else if (system.includes("Audience Analyst")) output = { dataStatus: "NO_DATA", observations: [], audienceHypotheses: [], nextTests: [], metricsUsed: [] };
    else if (system.includes("Quality Checker")) output = { status: "PASS", issues: [], memesApproved: true, reelApproved: true, requiredChanges: [] };
    else if (system.includes("Publisher Agent")) output = { status: "WAITING_FOR_USER_APPROVAL", platforms: [], readinessChecks: [], blockedReasons: [] };
    else if (system.includes("Growth Analyst")) output = { dataStatus: "NO_DATA", summary: "No metrics", experiments: [], nextCyclePlan: [], metricsUsed: [] };
    else throw new Error("Unknown specialist prompt");

    return new Response(JSON.stringify({
      candidates: [{
        content: { parts: [{ text: JSON.stringify(output) }] },
        groundingMetadata: { groundingChunks: [] }
      }]
    }), { status: 200, headers: { "Content-Type": "application/json" } });
  };

  try {
    const result = await runMyThikanaAgentTeam({
      geminiApiKey: "test-gemini-api-key-123456789012345",
      language: "HINGLISH",
      performanceMetrics: { status: "NO_DATA" },
      socialAccountStatus: "NOT_CONNECTED"
    });

    assert.equal(calls.length, 10);
    assert.ok(calls.every((call) => call.key === "test-gemini-api-key-123456789012345"));
    assert.equal(result.agentCount, 10);
    assert.equal(result.completedAgentCount, 10);
    assert.equal(result.workflowStatus, "COMPLETED");
    assert.equal(result.content.memes.length, 3);
    assert.equal(result.content.reel.title, "Test Reel");
    assert.equal(result.qualityStatus, "PASS");
    assert.equal(result.publication.published, false);
    assert.equal(result.publication.status, "WAITING_FOR_USER_APPROVAL");
    const audienceCall = calls.find((call) => call.payload.systemInstruction.parts[0].text.includes("Audience Analyst"));
    assert.equal(JSON.parse(audienceCall.payload.contents[0].parts[0].text).metrics.status, "NO_DATA");
  } finally {
    globalThis.fetch = originalFetch;
  }
});
