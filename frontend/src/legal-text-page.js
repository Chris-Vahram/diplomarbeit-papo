// Public page of one legal text version, /rechtstexte/<kind>/<version> (legal-text-versions spec).
// Shows exactly the requested version; the text is restricted Markdown, rendered escaped as in the shop.
import { API_BASE } from "./lib/config.js";
import { renderLegalText } from "./shop/legal-text.js";

const NOT_FOUND = "Diese Fassung wurde nicht gefunden.";
const UNAVAILABLE = "Der Rechtstext kann gerade nicht geladen werden. Bitte versuchen Sie es später erneut.";
const PLACEHOLDER = "Platzhalter – kein gültiger Rechtstext. Testbetrieb: Es wird keine echte Bestellung ausgelöst.";

const $ = (selector) => document.querySelector(selector);
const [, kind = "", version = ""] = location.pathname.match(/^\/rechtstexte\/([^/]+)\/([^/]+)\/?$/) ?? [];

function showMessage(text) {
  $("[data-legal-loading]").hidden = true;
  const message = $("[data-legal-message]");
  message.textContent = text;
  message.hidden = false;
}

function download(legal) {
  const content = `${legal.title}\nFassung ${legal.version}\n\n${legal.text ?? PLACEHOLDER}\n`;
  const url = URL.createObjectURL(new Blob([content], { type: "text/plain;charset=utf-8" }));
  const anchor = document.createElement("a");
  anchor.href = url;
  anchor.download = `${legal.kind}-${legal.version}.txt`;
  anchor.click();
  URL.revokeObjectURL(url);
}

async function start() {
  if (!kind || !version) {
    showMessage(NOT_FOUND);
    return;
  }
  let legal;
  try {
    const response = await fetch(`${API_BASE}/public/legal-texts/${encodeURIComponent(kind)}/${encodeURIComponent(version)}`);
    if (!response.ok) {
      showMessage(response.status === 404 ? NOT_FOUND : UNAVAILABLE);
      return;
    }
    legal = await response.json();
  } catch {
    showMessage(UNAVAILABLE);
    return;
  }
  document.title = `PAPO – ${legal.title}`;
  $("[data-legal-title]").textContent = legal.title;
  $("[data-legal-date]").textContent = legal.placeholder
    ? `Fassung ${legal.version}`
    : `Fassung vom ${new Date(legal.firstSeenAt).toLocaleDateString("de-AT")} (${legal.version})`;
  $("[data-legal-placeholder]").hidden = !legal.placeholder;
  $("[data-legal-text]").innerHTML = legal.placeholder ? "" : renderLegalText(legal.text, { skipTitle: legal.title });
  $("[data-legal-print]").addEventListener("click", () => window.print());
  $("[data-legal-download]").addEventListener("click", () => download(legal));
  $("[data-legal-loading]").hidden = true;
  $("[data-legal-content]").hidden = false;
}

start();
