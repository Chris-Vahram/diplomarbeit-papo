// Browser check of the permission matrix (endkundenshop-basic-mode task 5.2) against the running
// local dev environment with its demo data (docs/SETUP.md: docker compose, backend in dev mode,
// `python3 tools/dev_frontend_server.py`):
//   1. company-zwei sees "Anpassungen durch Partner" with Basic chosen;
//   2. partner-zwei (Basic) gets a builder with only texts, article selection and contact person:
//      no Seiten/Design/Bilder tabs, no palette, no block actions, the company hint, in-place
//      editing only for permitted texts;
//   3. a company without settings (company-demo) shows "Angepasst" with review everywhere, and
//      partner-demo keeps the full builder as before.
// Needs a local Playwright, not a project dependency:
//   npm i --prefix /tmp/pw playwright-core
//   PLAYWRIGHT_MODULE=/tmp/pw/node_modules/playwright-core/index.mjs \
//     CHROMIUM=<path to a Chromium binary> node tools/check_shop_permissions.mjs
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

async function shot(page, name) {
  if (SHOTS) await page.screenshot({ path: `${SHOTS}/${String(++step).padStart(2, "0")}-${name}.png`, fullPage: true });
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

async function openSettings(page) {
  await page.goto(`${BASE}/portal/#/company/shop-settings`);
  await page.locator("shop-permissions-settings:not([hidden]) .permissions-table").waitFor();
}

async function openBuilder(page) {
  await page.goto(`${BASE}/portal/#/partner/shop/editor`);
  await page.locator("#builder-publish").waitFor();
  // Rights and the first page are loaded once the block list has rows.
  await page.locator("#builder-blocks .block-row, #builder-blocks .builder-empty").first().waitFor({ state: "attached" });
}

const visible = (page, selector) => page.locator(selector).first().isVisible();

const companyZwei = await login("company-zwei");
const partnerZwei = await login("partner-zwei");
const companyDemo = await login("company-demo");
const partnerDemo = await login("partner-demo");
try {
  // 1. Basic in the company's settings.
  await openSettings(companyZwei);
  assert.equal(await companyZwei.locator('input[name="preset"][value="BASIC"]').isChecked(), true);
  const texts = companyZwei.locator('[data-point="TEXTS"]');
  assert.equal(await texts.locator("[data-may]").isChecked(), true);
  assert.equal(await texts.locator("[data-review]").isChecked(), true);
  assert.equal(await companyZwei.locator('[data-point="COLORS"] [data-may]').isChecked(), false);
  assert.equal(await companyZwei.locator('[data-point="COLORS"] [data-review]').count(), 0);
  await shot(companyZwei, "firma-basic");
  // A single change shows "Angepasst" (not saved).
  await companyZwei.locator('[data-point="IMAGES"] [data-may]').check();
  await companyZwei.locator(".permissions-presets__state", { hasText: "Angepasst" }).waitFor();

  // 2. Basic builder: only texts, articles and contact person.
  await openBuilder(partnerZwei);
  for (const tab of ["pages", "design", "images"]) {
    assert.equal(await visible(partnerZwei, `.builder-tabs [data-tab="${tab}"]`), false, `Tab ${tab} sichtbar`);
  }
  assert.equal(await visible(partnerZwei, '.side-tabs [data-side="add"]'), false);
  assert.equal(await visible(partnerZwei, "#builder-template"), false);
  assert.equal(await visible(partnerZwei, "#builder-company-hint"), true);
  assert.equal(await partnerZwei.locator('#builder-blocks [data-action="delete"], #builder-blocks [data-action="up"]').count(), 0);
  // The contact person block offers texts and contact data, no layout or colours.
  await partnerZwei.locator("#builder-blocks .block-row", { hasText: "Ansprechpartner" }).first().locator('[data-action="select"]').click();
  const fields = await partnerZwei.locator("shop-block-properties [data-field]:is(input, textarea, select)").evaluateAll((inputs) => inputs.map((input) => input.dataset.field));
  for (const allowed of ["heading", "text", "name", "email", "phone"]) {
    assert.ok(fields.includes(allowed), `Feld ${allowed} fehlt: ${fields}`);
  }
  for (const forbidden of ["spacing", "background", "colors", "imageId"]) {
    assert.ok(!fields.includes(forbidden), `Feld ${forbidden} sichtbar: ${fields}`);
  }
  await shot(partnerZwei, "partner-basic-builder");
  // In the preview only permitted texts are editable; the toolbar has no move or delete.
  const frame = partnerZwei.frameLocator("#builder-frame");
  await frame.locator("[data-editable]").first().waitFor();
  assert.equal(await frame.locator('.papo-tools [data-action="delete"]').count(), 0);

  // 3. Without settings: review everywhere, full builder.
  await openSettings(companyDemo);
  await companyDemo.locator(".permissions-presets__state", { hasText: "Angepasst" }).waitFor();
  assert.equal(await companyDemo.locator("[data-column-review]").isChecked(), true);
  await shot(companyDemo, "firma-ohne-einstellung");
  await openBuilder(partnerDemo);
  for (const tab of ["pages", "design", "images"]) {
    assert.equal(await visible(partnerDemo, `.builder-tabs [data-tab="${tab}"]`), true, `Tab ${tab} fehlt`);
  }
  assert.equal(await visible(partnerDemo, "#builder-company-hint"), false);
  assert.equal(await visible(partnerDemo, '.side-tabs [data-side="add"]'), true);
  await shot(partnerDemo, "partner-voll");
  console.log("Rechte-Matrix im Browser geprüft: Basic reduziert, ohne Einstellung unverändert.");
} finally {
  await browser.close();
}
