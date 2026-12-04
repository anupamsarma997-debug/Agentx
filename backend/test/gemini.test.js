import test from "node:test";
import assert from "node:assert/strict";
import { parseJsonOutput } from "../lib/gemini.js";

test("parses plain JSON object returned by a specialist", () => {
  const value = parseJsonOutput('{"status":"PASS","items":[1,2]}');
  assert.equal(value.status, "PASS");
  assert.deepEqual(value.items, [1, 2]);
});

test("parses fenced JSON output", () => {
  const value = parseJsonOutput('```json\n{"memes":[{"title":"Room search"}]}\n```');
  assert.equal(value.memes[0].title, "Room search");
});

test("keeps malformed model output visible without pretending it is structured", () => {
  const value = parseJsonOutput("Could not produce valid JSON.");
  assert.equal(value.text, "Could not produce valid JSON.");
});
