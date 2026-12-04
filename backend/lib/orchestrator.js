import { generateAgentOutput } from "./gemini.js";

const BRAND = {
  name: "MyThikana",
  website: "https://mythikana.vercel.app/",
  market: "India-wide accommodation discovery",
  categories: ["hotels", "homestays", "cottages", "hostels", "PGs", "monthly rooms"],
  model: "zero-commission, WhatsApp-first discovery with direct owner contact",
  truths: [
    "MyThikana helps people discover accommodation and contact property owners directly.",
    "MyThikana does not collect booking payments.",
    "A listing, room, price, rating, safety status or availability must never be invented.",
    "Do not promise bookings, income, rankings, guaranteed enquiries or fraud-free stays.",
    "Do not describe content as trending or viral without current, cited evidence."
  ]
};

const ROLE_SYSTEM = {
  trend: "You are Trend Scout, a specialist social trend researcher. Use Google Search results available to you. Find timely travel, hospitality, meme-format and short-video conversation angles relevant to India. Return JSON only: {trends:[{topic,whyNow,relevanceScore,sourceUrls}], limitations:[]}. Never call something viral without evidence. If evidence is weak, say so.",
  research: "You are Research Agent. Research the proposed trends and the accommodation discovery market using Google Search. Return JSON only: {insights:[{claim,evidence,sourceUrls}], contentAngles:[], caveats:[]}. Prefer primary sources and dated evidence. Do not invent statistics.",
  fact: "You are Fact Checker. Audit every factual claim in the supplied research and trend outputs. Return JSON only: {checks:[{claim,status,evidence,sourceUrls}], blockedClaims:[], safeFacts:[]}. Status must be SUPPORTED, UNVERIFIED, or CONTRADICTED. Never upgrade an unsupported claim.",
  memes: "You are Meme Creator for MyThikana. Create exactly 3 original, culturally respectful Hinglish/Roman Hindi memes. Return JSON only: {memes:[{title,setup,punchline,caption,hashtags,visualPrompt}]}. No fake prices, availability, ratings, guarantees or fake trends. Each meme must be understandable without a source claim.",
  reel: "You are Reel Director. Create one practical 25-35 second vertical Reel script in Hinglish. Return JSON only: {title,hook,voiceover,caption,hashtags,scenes:[{durationSeconds,visual,onScreenText}],cta}. Do not claim that supplied footage was AI-generated. No false business claims.",
  brand: "You are Brand Guardian. Enforce the supplied MyThikana business truths. Return JSON only: {status,approvedClaims,corrections,prohibitedClaims,brandNotes}. Reject unsupported claims and misleading booking/payment wording.",
  audience: "You are Audience Analyst. Analyse only the supplied platform metrics. If metrics are absent or permissions unavailable, set dataStatus to NO_DATA and give clearly labelled hypotheses, not conclusions. Return JSON only: {dataStatus,observations,audienceHypotheses,nextTests,metricsUsed}.",
  quality: "You are Quality Checker. Review the supplied memes and Reel against fact checks, brand rules, originality, readability and platform safety. Return JSON only: {status,issues,memesApproved,reelApproved,requiredChanges}. status must be PASS or NEEDS_REVISION. Be strict.",
  publisher: "You are Publisher Agent. Prepare a safe publishing plan only. You must NEVER publish, call APIs, schedule or claim success. Return JSON only: {status:'WAITING_FOR_USER_APPROVAL',platforms,readinessChecks,blockedReasons}. Explicitly state that public posting requires a human approval action in the Android app.",
  growth: "You are Growth Analyst. Use only supplied real metrics. If no metrics, return dataStatus NO_DATA and do not infer performance. Return JSON only: {dataStatus,summary,experiments,nextCyclePlan,metricsUsed}."
};

async function runRole(id, name, task, input, options = {}) {
  const startedAt = Date.now();
  try {
    const result = await generateAgentOutput({
      apiKey: options.apiKey,
      system: `${ROLE_SYSTEM[task]}\n\nBrand brief: ${JSON.stringify(BRAND)}`,
      input,
      useSearch: Boolean(options.useSearch),
      maxOutputTokens: options.maxOutputTokens || 850
    });
    return {
      id, name, status: "COMPLETED", output: result.output,
      sources: result.sources, model: result.model, durationMs: Date.now() - startedAt
    };
  } catch (error) {
    return {
      id, name, status: "FAILED",
      error: String(error?.message || "Agent failed").slice(0, 240),
      sources: [], durationMs: Date.now() - startedAt
    };
  }
}

export async function runMyThikanaAgentTeam(request) {
  const apiKey = request.geminiApiKey || process.env.GEMINI_API_KEY;
  const run = (id, name, task, input, options = {}) =>
    runRole(id, name, task, input, { ...options, apiKey });

  const base = {
    brand: BRAND,
    language: request.language === "ASSAMESE" ? "Roman Assamese" : "Hinglish",
    campaignGoal: "Grow awareness and useful direct enquiries for MyThikana without misleading travellers or property owners.",
    locationFocus: request.locationFocus || "India, with Northeast India as a priority",
    previousCampaigns: Array.isArray(request.previousCampaigns) ? request.previousCampaigns.slice(0, 8) : [],
    performanceMetrics: request.performanceMetrics && typeof request.performanceMetrics === "object"
      ? request.performanceMetrics : { status: "NO_DATA" }
  };

  // Stage 1: independent live discovery and research run concurrently.
  const [trend, research] = await Promise.all([
    run("trend-scout", "Trend Scout", "trend", {
      ...base,
      task: "Find current, source-backed trends and meme/video angles for Indian travel and accommodation discovery."
    }, { useSearch: true, maxOutputTokens: 850 }),
    run("research-agent", "Research Agent", "research", {
      ...base,
      task: "Research current travel/hospitality conversations and MyThikana-relevant content opportunities with dated evidence."
    }, { useSearch: true, maxOutputTokens: 850 })
  ]);

  // Stage 2: fact checking can only use evidence returned by discovery/research.
  const fact = await run("fact-checker", "Fact Checker", "fact", {
    ...base, trendScout: trend.output || null, research: research.output || null,
    sources: [...trend.sources, ...research.sources]
  }, { useSearch: true, maxOutputTokens: 750 });

  const creativeInput = {
    ...base, trendScout: trend.output || null, research: research.output || null,
    factChecks: fact.output || null,
    instruction: "If live trend evidence is unavailable, create evergreen brand content and label it as such."
  };

  // Stage 3: specialist creators, brand, audience and growth workers run independently.
  const [meme, reel, brand, audience, growth] = await Promise.all([
    run("meme-creator", "Meme Creator", "memes", creativeInput, { maxOutputTokens: 900 }),
    run("reel-director", "Reel Director", "reel", creativeInput, { maxOutputTokens: 900 }),
    run("brand-guardian", "Brand Guardian", "brand", {
      ...base, businessRules: BRAND.truths, facts: fact.output || null
    }),
    run("audience-analyst", "Audience Analyst", "audience", {
      ...base, metrics: base.performanceMetrics,
      note: "No audience metrics means no measured audience conclusions."
    }),
    run("growth-analyst", "Growth Analyst", "growth", {
      ...base, performanceMetrics: base.performanceMetrics,
      trendResearch: research.output || null,
      audienceMetrics: base.performanceMetrics,
      instruction: "When metrics are NO_DATA, produce experiments to measure rather than performance conclusions."
    })
  ]);

  // Stage 4: final quality review and the approval-gated publisher plan.
  const [quality, publisher] = await Promise.all([
    run("quality-checker", "Quality Checker", "quality", {
      brandRules: BRAND.truths, factChecks: fact.output || null,
      brandReview: brand.output || null, memes: meme.output || null, reel: reel.output || null
    }, { maxOutputTokens: 750 }),
    run("publisher-agent", "Publisher Agent", "publisher", {
      qualityReview: "The Quality Checker is running in this same workflow. Never publish or schedule from the backend.",
      proposedContent: { memes: meme.output || null, reel: reel.output || null },
      socialAccountStatus: request.socialAccountStatus || "UNKNOWN",
      approvalRule: "Never publish without explicit user approval in the Android app."
    })
  ]);

  const agents = [trend, research, fact, meme, reel, brand, audience, quality, publisher, growth];
  const completed = agents.filter(agent => agent.status === "COMPLETED").length;
  const memeItems = Array.isArray(meme.output?.memes) ? meme.output.memes.slice(0, 3) : [];
  const reelDraft = reel.output && typeof reel.output === "object" ? reel.output : null;
  const qualityPassed = quality.output?.status === "PASS";

  return {
    runId: `mythikana-${Date.now()}-${Math.random().toString(36).slice(2, 8)}`,
    generatedAt: new Date().toISOString(),
    workflowStatus: completed === 10 ? "COMPLETED" : "PARTIAL",
    agentCount: 10,
    completedAgentCount: completed,
    approvalRequired: true,
    qualityStatus: qualityPassed ? "PASS" : "NEEDS_REVIEW",
    agents,
    content: {
      memes: memeItems.map(item => ({
        ...item,
        qualityStatus: qualityPassed && quality.output?.memesApproved !== false ? "REVIEW_REQUIRED" : "NEEDS_REVISION",
        sourceStatus: trend.sources.length || research.sources.length ? "RESEARCHED" : "EVERGREEN_NO_LIVE_SOURCE"
      })),
      reel: reelDraft ? {
        ...reelDraft,
        qualityStatus: qualityPassed && quality.output?.reelApproved !== false ? "REVIEW_REQUIRED" : "NEEDS_REVISION"
      } : null
    },
    publication: {
      status: "WAITING_FOR_USER_APPROVAL",
      published: false,
      message: "No content was published. Approve an individual draft in the Android app before using the connected Meta publisher."
    }
  };
}
