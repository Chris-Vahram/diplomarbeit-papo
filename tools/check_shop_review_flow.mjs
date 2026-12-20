// Browser check of the shop change review (add-shop-change-review task 5.3) against the running
// local dev environment with its demo data (docs/SETUP.md: docker compose, backend in dev mode,
// `python3 tools/dev_frontend_server.py`):
//   1. partner-demo submits a change in the builder ("Zur Prüfung einreichen" with change list),
//      company-demo opens it in "Shop-Prüfungen", jumps to the change, switches Vorher/Nachher
//      and approves;
//   2. partner-demo submits again, company-demo rejects with a reason, the partner sees it.
// Needs a local Playwright, not a project dependency:
//   npm i --prefix /tmp/pw playwright-core
//   PLAYWRIGHT_MODULE=/tmp/pw/node_modules/playwright-core/index.mjs \
//     CHROMIUM=<path to a Chromium binary> node tools/check_shop_review_flow.mjs
// SCREENSHOTS=<folder> stores a screenshot of each step.
import assert from "node:assert/strict";

const BASE = process.env.FRONTEND_URL ?? "http://localhost:3000";
const SHOTS = process.env.SCREENSHOTS;
if (!/^http:\/\/(localhost|127\.0\.0\.1)(:\d+)?$/.test(BASE)) {
  console.error(`Abbruch: nur gegen eine lokale Umgebung mit Demo-Daten (FRONTEND_URL=${BASE}).`);
  process.exit(1);
}

const { chromium } = await import(process.env.PLAYWRIGHT_MODULE ?? "playwright-core");
const browser = await chromium.launch({ executablePath: process.env.CHROMIUM });
let step = 0;
// Dark colours that differ on every run, so each run has a real change to submit.
const colour = () => `#${[0, 1, 2].map(() => Math.floor(Math.random() * 96).toString(16).padStart(2, "0")).join("")}`.toUpperCase();

async function shot(page, name) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${String(++step).padStart(2, "0")}-${name}.png` });
}

async function login(user) {
  const context = await browser.newContext({ viewport: { width: 1360, height: 860 }, locale: "de-AT" });
  const page = await context.newPage();
  page.on("pageerror", (error) => { throw new Error(`Seitenfehler (${user}): ${error.message}`); });
  await page.goto(`${BASE}/portal/#/login`);
  await page.fill('input[name="username"]', user);
  await page.fill('input[name="password"]', user);
  await page.click('.login-form button[type="submit"]');
  await page.waitForFunction(() => /dashboard/.test(location.hash));
  return page;
}

// Changes the main colour of the partner's design draft through the portal API.
async function changePrimary(page, colour) {
  await page.evaluate(async (value) => {
    const { apiFetch } = await import("/src/lib/api.js");
    const theme = await apiFetch("/partner/shop/theme");
    const draft = structuredClone(theme.draft);
    draft.colors.primary = value;
    await apiFetch("/partner/shop/theme/draft", { method: "PUT", body: JSON.stringify({ theme: draft, version: theme.version }) });
  }, colour);
}

// In the builder: "Zur Prüfung einreichen" -> (warnings) -> change list -> "Einreichen".
async function submitInBuilder(page) {
  await page.goto(`${BASE}/portal/#/partner/shop/editor`);
  const publish = page.locator("#builder-publish");
  await publish.waitFor();
  await page.waitForFunction(() => document.querySelector("#builder-publish")?.textContent === "Zur Prüfung einreichen");
  await publish.click();
  const warnings = page.locator("#builder-publish-dialog [data-publish-confirm]");
  const confirm = page.locator("#builder-submit-dialog [data-submit-confirm]");
  await Promise.race([warnings.waitFor(), confirm.waitFor()]);
  if (await warnings.isVisible()) await warnings.click();
  await confirm.waitFor();
  const body = await page.locator("#builder-submit-dialog [data-submit-body]").innerText();
  assert.match(body, /Design: Hauptfarbe geändert/);
  assert.match(body, /erst online, wenn das Unternehmen sie freigibt/);
  await shot(page, "partner-aenderungsliste");
  await confirm.click();
  await page.locator("#builder-review").getByText("Änderung in Prüfung").waitFor();
  assert.equal(await page.locator("#builder-withdraw").isVisible(), true);
  await shot(page, "partner-in-pruefung");
}

async function openReview(page, partnerName) {
  // Same hash again would not reload the list: go through the dashboard.
  await page.goto(`${BASE}/portal/#/company/dashboard`);
  await page.goto(`${BASE}/portal/#/company/shop-reviews`);
  const row = page.locator("#review-table tr", { hasText: partnerName });
  await row.waitFor();
  await page.locator('#app-nav a[href="#/company/shop-reviews"] .nav-badge').waitFor();
  await shot(page, "firma-liste");
  await row.getByRole("link", { name: /prüfen/ }).click();
  await page.locator(".review-view__bar h1", { hasText: partnerName }).waitFor();
}

const partner = await login("partner-demo");
const company = await login("company-demo");
try {
  // Right after a dev restart the seeded rejection is visible; an open submission left by an
  // earlier run is withdrawn first.
  await partner.goto(`${BASE}/portal/#/partner/shop`);
  await partner.locator("#shop-review-state:not(:empty)").waitFor();
  if (await partner.locator("#shop-withdraw").isVisible()) {
    await partner.locator("#shop-withdraw").click();
    await partner.locator("#shop-withdraw-confirm-btn").click();
    await partner.locator("#shop-review-state", { hasText: "Keine offene Einreichung" }).waitFor();
  } else if (await partner.locator("#shop-rejection").isVisible()) {
    assert.match(await partner.locator("#shop-rejection-reason").innerText(), /\S{5}/);
  }

  // 1. Submit -> review -> approve.
  await changePrimary(partner, colour());
  await submitInBuilder(partner);
  await openReview(company, "Huemer GmbH");
  await company.getByRole("button", { name: "Design: Hauptfarbe geändert" }).click();
  await company.waitForFunction(() => /Nachher/.test(document.querySelector("#review-page-label")?.textContent));
  await company.locator('button[data-side="before"]').click();
  await company.waitForFunction(() => /Vorher/.test(document.querySelector("#review-page-label")?.textContent));
  await company.locator('button[data-device="mobile"]').click();
  await company.waitForTimeout(500);
  await shot(company, "firma-pruefansicht-vorher-handy");
  await company.locator('button[data-device="desktop"]').click();
  await company.locator('button[data-side="after"]').click();
  await company.locator("#review-approve").click();
  await company.locator("#approve-confirm").click();
  await company.waitForFunction(() => location.hash === "#/company/shop-reviews");
  await company.locator("#review-table").waitFor();
  await company.waitForTimeout(500);
  assert.equal(await company.locator("#review-table tr", { hasText: "Huemer GmbH" }).count(), 0);

  await partner.goto(`${BASE}/portal/#/partner/shop`);
  await partner.locator("#shop-review-state", { hasText: "Keine offene Einreichung" }).waitFor();

  // 2. Submit -> reject -> partner sees the reason.
  await changePrimary(partner, colour());
  await submitInBuilder(partner);
  await openReview(company, "Huemer GmbH");
  await company.locator("#review-reject").click();
  await company.fill("#reject-form textarea", "Zu kurz");
  await company.locator("#reject-form button[type=submit]").click();
  await company.locator("#reject-error", { hasText: "10 bis 500 Zeichen" }).waitFor();
  await company.fill("#reject-form textarea", "Bitte das Foto mit Personen entfernen.");
  await company.locator("#reject-form button[type=submit]").click();
  await company.waitForFunction(() => location.hash === "#/company/shop-reviews");

  await partner.goto(`${BASE}/portal/#/partner/shop`);
  await partner.locator("#shop-rejection-reason", { hasText: "Bitte das Foto mit Personen entfernen." }).waitFor();
  await partner.locator("#shop-rejection summary").click();
  assert.match(await partner.locator("#shop-rejection-changes").innerText(), /Design: Hauptfarbe geändert/);
  await shot(partner, "partner-abgelehnt");

  // History in the company's "Webshop" dialog.
  await company.goto(`${BASE}/portal/#/company/partners`);
  await company.locator("#partner-table tr", { hasText: "Huemer GmbH" }).locator("[data-shop-id]").click();
  await company.locator("#shop-history li", { hasText: "Abgelehnt" }).first().waitFor();
  assert.match(await company.locator("#shop-history").innerText(), /Freigegeben[\s\S]*company-demo/);
  await shot(company, "firma-webshop-verlauf");
  console.log("Shop-Prüfung: Einreichen, Freigeben, Ablehnen ok");
} finally {
  await browser.close();
}
