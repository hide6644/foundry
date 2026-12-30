import { execFileSync } from "node:child_process";
import { existsSync } from "node:fs";
import { resolve } from "node:path";

const liveUrl = process.env.OPENAPI_URL || "http://localhost:8080/v3/api-docs";
const fallbackFile = resolve(process.cwd(), "../backend/target/openapi.json");
const outputFile = "src/api/generated/schema.d.ts";

async function isReachable(url) {
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 2000);
  try {
    const response = await fetch(url, { signal: controller.signal });
    return response.ok;
  } catch {
    return false;
  } finally {
    clearTimeout(timeout);
  }
}

async function main() {
  let source;
  if (await isReachable(liveUrl)) {
    source = liveUrl;
  } else if (existsSync(fallbackFile)) {
    source = fallbackFile;
  } else {
    console.error(
      `OpenAPI schema not found. Start the backend (cd backend && mvn spring-boot:run -Dspring-boot.run.profiles=local) or generate the spec file (cd backend && mvn test).`,
    );
    process.exit(1);
  }

  console.log(`Generating API types from ${source} -> ${outputFile}`);
  execFileSync("pnpm", ["exec", "openapi-typescript", source, "-o", outputFile], {
    stdio: "inherit",
  });
}

await main();
