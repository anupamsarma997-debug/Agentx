import { createVerify } from "node:crypto";

let cachedCerts = null;
let certsExpiresAt = 0;

function decodePart(part) {
  return JSON.parse(Buffer.from(part, "base64url").toString("utf8"));
}

async function getFirebaseCerts() {
  if (cachedCerts && Date.now() < certsExpiresAt) return cachedCerts;
  const response = await fetch("https://www.googleapis.com/robot/v1/metadata/x509/securetoken@system.gserviceaccount.com", {
    headers: { "Accept": "application/json" }
  });
  if (!response.ok) throw new Error("Firebase signing certificates unavailable");
  cachedCerts = await response.json();
  const cacheControl = response.headers.get("cache-control") || "";
  const maxAge = Number(cacheControl.match(/max-age=(\d+)/)?.[1] || 300);
  certsExpiresAt = Date.now() + Math.max(60, maxAge) * 1000;
  return cachedCerts;
}

export async function verifyFounderFirebaseToken(authorization) {
  const match = /^Bearer\s+(.+)$/i.exec(authorization || "");
  if (!match) throw new Error("Sign in to your account first");
  const token = match[1];
  if (token.length > 8192) throw new Error("Sign-in token is too large");
  const parts = token.split(".");
  if (parts.length !== 3) throw new Error("Invalid sign-in token");

  const header = decodePart(parts[0]);
  const claims = decodePart(parts[1]);
  if (header.alg !== "RS256" || !header.kid) throw new Error("Unsupported sign-in token");

  const projectId = claims.aud;
  const expectedProjectId = (process.env.FIREBASE_PROJECT_ID || "yourthikana-e53a5").trim();
  if (typeof projectId !== "string" || projectId !== expectedProjectId ||
      claims.iss !== `https://securetoken.google.com/${expectedProjectId}`) {
    throw new Error("Firebase token belongs to an untrusted project");
  }
  const now = Math.floor(Date.now() / 1000);
  if (typeof claims.sub !== "string" || !claims.sub || claims.sub.length > 128 ||
      !Number.isFinite(claims.exp) || claims.exp <= now ||
      !Number.isFinite(claims.iat) || claims.iat > now + 60 ||
      !Number.isFinite(claims.auth_time) || claims.auth_time > now + 60) {
    throw new Error("Sign-in token expired or invalid");
  }
  if (claims.email_verified !== true) throw new Error("Verified Google account required");

  const allowedEmail = (process.env.AGENT_ALLOWED_EMAIL || "").trim().toLowerCase();
  const email = String(claims.email || "").trim().toLowerCase();
  if (!allowedEmail || email !== allowedEmail) throw new Error("This agent workspace is restricted to its owner account");

  const certs = await getFirebaseCerts();
  const cert = certs[header.kid];
  if (!cert) {
    cachedCerts = null;
    throw new Error("Firebase signing key not recognised; please retry sign-in");
  }
  const verifier = createVerify("RSA-SHA256");
  verifier.update(`${parts[0]}.${parts[1]}`);
  verifier.end();
  const valid = verifier.verify(cert, Buffer.from(parts[2], "base64url"));
  if (!valid) throw new Error("Invalid sign-in token signature");
  return { uid: claims.sub, email, projectId };
}
