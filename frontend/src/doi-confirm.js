// Public DOI confirmation page (customer-double-opt-in spec "Public confirmation page"). The token
// comes from the URL fragment, which never reaches a server or a Referer. Opening the page only
// loads the preview; only the button confirms (design D3). All texts are set as plain text.
import { API_BASE } from "./lib/config.js";

const INVALID = "Dieser Link ist ungültig oder abgelaufen.";
const UNAVAILABLE = "Die Bestätigung ist gerade nicht möglich. Bitte versuchen Sie es später erneut.";

const token = decodeURIComponent(location.hash.slice(1)).trim();
const $ = (selector) => document.querySelector(selector);

async function post(action) {
  const response = await fetch(`${API_BASE}/public/doi/${action}`, {
    method: "POST",
    headers: { "Content-Type": "application/json" },
    body: JSON.stringify({ token }),
  });
  if (!response.ok) {
    throw new Error(response.status === 404 ? INVALID : UNAVAILABLE);
  }
  return response.json();
}

function showMessage(text, success = false) {
  $("[data-doi-loading]").hidden = true;
  $("[data-doi-preview]").hidden = true;
  const message = $("[data-doi-message]");
  message.textContent = text;
  message.classList.toggle("doi-confirm__message--success", success);
  message.hidden = false;
  message.focus?.();
}

async function start() {
  if (!token) {
    showMessage(INVALID);
    return;
  }
  try {
    const preview = await post("preview");
    $("[data-doi-partner]").textContent = preview.partnerName;
    document.querySelectorAll("[data-doi-company]").forEach((el) => {
      el.textContent = preview.companyName;
    });
    $("[data-doi-privacy]").textContent = preview.privacyText
      ?? "Platzhalter – die Firma hat ihre Datenschutzerklärung noch nicht hinterlegt.";
    $("[data-doi-loading]").hidden = true;
    $("[data-doi-preview]").hidden = false;
  } catch (error) {
    showMessage(error.message);
  }
}

$("[data-doi-confirm]").addEventListener("click", async (event) => {
  const button = event.currentTarget;
  button.disabled = true;
  try {
    await post("confirm");
    showMessage("Vielen Dank, Ihre Registrierung ist bestätigt. Sie können diese Seite jetzt schließen.", true);
  } catch (error) {
    if (error.message === INVALID) {
      showMessage(error.message);
    } else {
      button.disabled = false;
      $("[data-doi-message]").textContent = error.message;
      $("[data-doi-message]").hidden = false;
    }
  }
});

start();
