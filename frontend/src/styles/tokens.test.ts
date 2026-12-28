import { readFileSync, readdirSync, statSync } from "node:fs";
import { join } from "node:path";
import { describe, expect, it } from "vitest";

const root = join(__dirname, "..", "..");
const src = join(root, "src");

const names = [
  "ink", "ink-2", "ink-3", "icon", "line", "line-input", "bg", "hover", "seg",
  "done", "done-ink", "danger", "danger-ink", "info", "warn", "scrim",
  "shadow-float", "shadow-popup",
];

function walk(dir: string): string[] {
  return readdirSync(dir).flatMap((f) => {
    const p = join(dir, f);
    return statSync(p).isDirectory() ? walk(p) : [p];
  });
}

describe("design tokens", () => {
  it("declares every token in tokens.css", () => {
    const css = readFileSync(join(src, "styles", "tokens.css"), "utf8");
    for (const n of names) expect(css).toMatch(new RegExp(`--${n}\\s*:`));
  });

  it("has no color literals outside tokens.css", () => {
    const files = walk(src).filter(
      (f) => /\.(ts|tsx|css)$/.test(f) && !f.endsWith("tokens.css") && !/\.test\.tsx?$/.test(f),
    );
    const bad = files.filter((f) => /#[0-9a-fA-F]{3,8}\b|rgba?\(/.test(readFileSync(f, "utf8")));
    expect(bad).toEqual([]);
  });

  it("exports statically", () => {
    expect(readFileSync(join(root, "next.config.ts"), "utf8")).toMatch(/output:\s*["']export["']/);
  });
});
