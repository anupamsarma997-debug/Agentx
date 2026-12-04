export default function handler(_req, res) {
  res.setHeader("Cache-Control", "no-store");
  return res.status(200).json({
    service: "MyThikana Agent Orchestrator",
    status: "online",
    orchestration: "10 specialist stages",
    geminiServerKeyConfigured: Boolean(process.env.GEMINI_API_KEY),
    requestScopedGeminiKeySupported: true,
    firebaseAuthConfigured: Boolean(process.env.AGENT_ALLOWED_EMAIL),
    publishing: "approval-gated in Android app",
    persistence: "workflow results are returned to the authenticated app and saved locally"
  });
}
