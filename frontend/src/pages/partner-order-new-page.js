import { apiFetch } from "../lib/api.js";
import { showToast } from "../components/toast-notice.js";
import { resolveImageUrls } from "../lib/product-images.js";
import { renderOrderConfirmationHtml, kundeDetailsHtml } from "../lib/order-form.js";
import { isOrderable, notOrderableReason } from "../lib/doi.js";
import {
  catalogStepHtml,
  wireCatalogStep,
  cartStepHtml,
  wireCartStep,
  cartSummaryHtml,
  wireCartSummaryThumbs,
} from "../lib/order-cart.js";
import { escapeHtml } from "../lib/html.js";
import { customerName, formatAddress } from "../lib/format.js";
import { customerZone, zoneProduct, ZONE_DE_NOTE } from "../lib/price-zone.js";
import { isOwnCustomer, ownProduct, OWN_DISCOUNT_NOTICE, OWN_DATA_LINK } from "../lib/own-order.js";
import {
  loadConfirmationTexts,
  confirmationBlockHtml,
  wireConfirmation,
  confirmationPayload,
  isLegalTextsChanged,
} from "../lib/order-confirmation.js";

const STEPS = ["kunde", "produkte", "uebersicht", "bestaetigung", "erfolg"];
// An own order needs no confirmation on behalf of a third party (partner-own-order).
const OWN_STEPS = STEPS.filter((step) => step !== "bestaetigung");
const STEP_LABELS = {
  kunde: "Endkunde wählen",
  produkte: "Artikel wählen",
  uebersicht: "Übersicht",
  bestaetigung: "Bestätigung",
  erfolg: "Erfolg",
};
const STEP_DESCRIPTIONS = {
  kunde: "Wählen Sie den Endkunden dieser Bestellung aus oder legen Sie einen neuen an.",
  produkte: "Wählen Sie die Artikel für diese Bestellung aus und legen Sie sie in den Warenkorb.",
  uebersicht:
    "Prüfen Sie Adresse und Warenkorb. Über die Schritte oben können Sie jederzeit zurückgehen, um etwas zu ändern.",
  bestaetigung:
    "Bestätigen Sie die drei Punkte und geben Sie die Bestellung kostenpflichtig auf.",
  erfolg: "Ihre Bestellung wurde erfolgreich aufgegeben.",
};

class PartnerOrderNewPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--partner");
    this.innerHTML = `
      <a href="#/partner/orders" class="back-link">&laquo; Zurück zu Meine Bestellungen</a>
      <h1 id="order-heading">Neue Bestellung</h1>
      <div id="order-content"></div>
      <customer-dialog id="customer-dialog"></customer-dialog>
    `;
    this.content = this.querySelector("#order-content");
    this.customerDialog = this.querySelector("#customer-dialog");
    // New Endkunden wait for their DOI: listed, not selectable; the cart stays as it is.
    this.addEventListener("customer-saved", ({ detail }) => {
      this.customers.push(detail.customer);
      this.createdNotice = true;
      if (this.state.step === "kunde") this.renderStep();
    });
    this.load();
  }

  resetState() {
    this.state = {
      step: "kunde",
      maxStepReached: 0,
      kundeId: null,
      cart: [],
      order: null,
    };
    this.justCompletedStep = null;
    this.submitting = false;
    this.createdNotice = false;
  }

  async load() {
    this.resetState();
    try {
      const [products, customers, confirmationTexts] = await Promise.all([
        apiFetch("/partner/products"),
        apiFetch("/partner/customers"),
        loadConfirmationTexts(),
      ]);
      this.confirmationTexts = confirmationTexts;
      this.customers = customers;
      // Partners always see their provisional points and commission preview.
      this.showCommission = true;
      if (products.length === 0) {
        this.content.innerHTML = `<p>Für Sie sind noch keine Artikel freigeschaltet. Eine Bestellung ist erst möglich, sobald die Firma Artikel für Sie freischaltet.</p>`;
        return;
      }
      this.products = await resolveImageUrls(products);
      // "Für mich bestellen" in "Meine Endkunden" opens the wizard with the own customer.
      const preselect = Number(new URLSearchParams(location.hash.split("?")[1] ?? "").get("kunde"));
      const preselected = this.customers.find((kunde) => kunde.id === preselect);
      if (preselected && isOrderable(preselected)) {
        this.state.kundeId = preselected.id;
        this.advanceTo("produkte");
        return;
      }
      this.renderStep();
    } catch (error) {
      showToast(error.message, "error");
    }
  }

  // Allowed only for already-visited steps (index <= maxStepReached); no back-nav
  // from "Erfolg" at all (partner-order-wizard spec).
  goToStep(step) {
    if (this.state.step === "erfolg") return;
    const targetIndex = this.steps().indexOf(step);
    if (targetIndex > this.state.maxStepReached) return;
    if (targetIndex >= this.steps().indexOf("produkte") && !this.hasConfirmedKunde()) return;
    if (targetIndex > this.steps().indexOf("produkte") && this.hasBlockedLines()) return;
    this.state.step = step;
    this.renderStep();
  }

  isOwnOrder() {
    return isOwnCustomer(this.selectedKunde());
  }

  steps() {
    return this.isOwnOrder() ? OWN_STEPS : STEPS;
  }

  stepDescription() {
    if (this.isOwnOrder() && this.state.step === "uebersicht") {
      return "Prüfen Sie Adresse und Warenkorb und geben Sie Ihre Eigenbestellung kostenpflichtig auf.";
    }
    return STEP_DESCRIPTIONS[this.state.step];
  }

  hasConfirmedKunde() {
    return this.customers.some((kunde) => kunde.id === this.state.kundeId && isOrderable(kunde));
  }

  // Advancing past the current step raises maxStepReached (unlocking that
  // checkpoint) and remembers which step just completed, for its checkmark animation.
  advanceTo(step) {
    const targetIndex = this.steps().indexOf(step);
    if (targetIndex > this.state.maxStepReached) {
      this.justCompletedStep = this.state.step;
      this.state.maxStepReached = targetIndex;
    }
    this.state.step = step;
    this.renderStep();
  }

  kundeDisplayName() {
    const kunde = this.selectedKunde();
    return kunde ? customerName(kunde) : "";
  }

  // The Endkunde this order is for; shown in full on "Übersicht" (kundeDetailsHtml).
  selectedKunde() {
    return this.customers.find((c) => c.id === this.state.kundeId) ?? null;
  }

  // Catalog of the selected customer's price zone (snapshot-order-addresses D4).
  // Own orders show the discounted price per line (partner-own-order D6).
  zoneProducts() {
    const zone = customerZone(this.selectedKunde());
    const own = this.isOwnOrder();
    return this.products.map((product) => {
      const priced = zoneProduct(product, zone);
      return own ? ownProduct(priced) : priced;
    });
  }

  // Cart lines keep their article and quantity but take the prices of the current zone; lines
  // without a price there are marked and block "Weiter" until removed.
  syncCartZone() {
    const byId = new Map(this.zoneProducts().map((product) => [product.id, product]));
    for (const line of this.state.cart) line.product = byId.get(line.product.id) ?? line.product;
  }

  // Re-prices first: the customer can change without a re-render (step "kunde"), and every guard
  // (checkpoints, goToStep, submit) must judge the lines in the current zone.
  hasBlockedLines() {
    this.syncCartZone();
    return this.state.cart.some((line) => line.product.noZonePrice);
  }

  zoneNoteHtml() {
    const own = this.isOwnOrder() ? `<p class="cart-zone-note" role="status">${OWN_DISCOUNT_NOTICE}</p>` : "";
    return own + (customerZone(this.selectedKunde()) === "DE" ? `<p class="cart-zone-note">${ZONE_DE_NOTE}</p>` : "");
  }

  // Whether `step`'s own data is still valid right now — not just "was this step
  // reached before". A step reached earlier can become invalid later (e.g. the
  // partner goes back to "Artikel wählen" and removes every item from the
  // cart) - its checkpoint must stop showing as completed once that happens.
  isStepDataValid(step) {
    switch (step) {
      case "kunde":
        return this.hasConfirmedKunde();
      case "produkte":
      case "uebersicht":
      case "bestaetigung":
        return this.state.cart.length > 0 && !this.hasBlockedLines();
      case "erfolg":
        return this.state.order != null;
      default:
        return false;
    }
  }

  checkpointBarHtml() {
    const currentIndex = this.steps().indexOf(this.state.step);
    const items = this.steps().map((step, i) => {
      let state;
      if (i === currentIndex) state = "current";
      else if (i <= this.state.maxStepReached && this.isStepDataValid(step)) state = "done";
      else state = "upcoming";

      const clickable =
        state === "done" &&
        this.state.step !== "erfolg" &&
        (i < this.steps().indexOf("produkte") || this.hasConfirmedKunde());
      const label = STEP_LABELS[step];
      const marker = state === "done" ? "✓" : String(i + 1);
      const justDone = this.justCompletedStep === step ? " wizard-checkpoint--just-done" : "";

      return `
        <li class="wizard-checkpoint wizard-checkpoint--${state}${justDone}">
          <button
            type="button"
            class="wizard-checkpoint__btn"
            data-step="${step}"
            title="${escapeHtml(STEP_LABELS[step])}"
            aria-current="${state === "current" ? "step" : "false"}"
            ${clickable ? "" : "disabled"}
          >
            <span class="wizard-checkpoint__marker" aria-hidden="true">${marker}</span>
            <span class="wizard-checkpoint__label">${label}</span>
          </button>
        </li>`;
    }).join("");
    // Text step indicator next to the markers (decision 4B) - progress never by colour alone.
    return `<div class="wizard-progress">
        <ol class="wizard-checkpoints">${items}</ol>
        <p class="wizard-progress__text">Schritt <strong>${currentIndex + 1} von ${this.steps().length}</strong> · ${escapeHtml(STEP_LABELS[this.state.step])}</p>
      </div>`;
  }

  wireCheckpointBar() {
    this.content.querySelectorAll(".wizard-checkpoint__btn").forEach((btn) => {
      btn.addEventListener("click", () => this.goToStep(btn.dataset.step));
    });
  }

  refreshCheckpointBar() {
    const bar = this.content.querySelector(".wizard-progress");
    if (!bar) return;
    bar.outerHTML = this.checkpointBarHtml();
    this.wireCheckpointBar();
  }

  prevStepFor(step) {
    return this.steps()[this.steps().indexOf(step) - 1] ?? null;
  }

  wirePrevButton() {
    const btn = this.content.querySelector("#wizard-prev-btn");
    if (!btn) return;
    const prevStep = this.prevStepFor(this.state.step);
    if (prevStep) btn.addEventListener("click", () => this.goToStep(prevStep));
  }

  renderStep() {
    this.syncCartZone();
    this.refreshOrderHeading();
    this.content.innerHTML = `
      ${this.checkpointBarHtml()}
      <div class="wizard-step" id="wizard-step">
        <p class="wizard-step__description">${this.stepDescription()}</p>
        ${this.stepBodyHtml()}
      </div>
    `;
    this.wireCheckpointBar();
    this.wireStepBody();
    this.wirePrevButton();
    this.justCompletedStep = null;
  }

  refreshOrderHeading() {
    const heading = this.querySelector("#order-heading");
    if (heading) heading.textContent = this.hasConfirmedKunde() ? `Neue Bestellung für ${this.kundeDisplayName()}` : "Neue Bestellung";
  }

  stepBodyHtml() {
    switch (this.state.step) {
      case "kunde":
        return this.kundeStepHtml();
      case "produkte":
        return this.produkteStepHtml();
      case "uebersicht":
        return this.uebersichtStepHtml();
      case "bestaetigung":
        return this.bestaetigungStepHtml();
      case "erfolg":
        return this.erfolgStepHtml();
      default:
        return "";
    }
  }

  wireStepBody() {
    switch (this.state.step) {
      case "kunde":
        return this.wireKundeStep();
      case "produkte":
        return this.wireProdukteStep();
      case "uebersicht":
        return this.wireUebersichtStep();
      case "bestaetigung":
        return this.wireBestaetigungStep();
      case "erfolg":
        return this.wireErfolgStep();
    }
  }

  // ---- Step: Endkunde wählen ----

  kundeStepHtml() {
    return `
      <form id="kunde-form">
        <div class="entity-form--grid">
          <form-field label="Endkunden suchen" name="kundeSearch">
            <input type="search" name="kundeSearch" autocomplete="off" placeholder="Name oder Adresse" />
          </form-field>
        </div>
        <div class="kunde-list-field">
          <span class="kunde-list-field__label" id="kunde-list-label">Endkunde</span>
          <ul class="kunde-list" role="listbox" aria-labelledby="kunde-list-label" id="kunde-list"></ul>
        </div>
        <p id="kunde-search-empty" hidden>Keine Endkunden gefunden.</p>
        ${this.ownBlockedHtml()}
        ${this.createdNotice ? `<p class="wizard-notice" role="status">Kunde angelegt. Bestellung erst nach Bestätigung der E-Mail möglich.</p>` : ""}
        <p class="form-error" id="kunde-select-error" role="alert" hidden>Bitte einen bestätigten Endkunden auswählen.</p>
        <div class="wizard-step__actions">
          <button type="button" class="button-secondary" id="new-kunde-btn">Neuen Kunden anlegen</button>
          <button type="submit" class="button-primary">Weiter</button>
        </div>
      </form>`;
  }

  // Own customer with incomplete master data: blocked with the server's message and a link.
  ownBlockedHtml() {
    const own = this.customers.find(isOwnCustomer);
    if (!own || isOrderable(own)) return "";
    return `<p class="wizard-notice" role="status">Bitte zuerst Ihre Stammdaten ergänzen
      (fehlt: ${escapeHtml(own.missingFields.join(", "))}). <a href="${OWN_DATA_LINK}">Zu meinen Daten</a></p>`;
  }

  wireKundeStep() {
    const form = this.content.querySelector("#kunde-form");
    const search = form.elements.kundeSearch;
    const list = this.content.querySelector("#kunde-list");
    const empty = form.querySelector("#kunde-search-empty");

    const renderOptions = () => {
      const needle = search.value.trim().toLocaleLowerCase("de-AT");
      const matches = this.customers.filter((kunde) => isOwnCustomer(kunde) ||
        [kunde.companyName, kunde.firstName, kunde.lastName, ...Object.values(kunde.address ?? {})]
          .filter(Boolean).join(" ").toLocaleLowerCase("de-AT").includes(needle),
      ).sort((a, b) => Number(isOwnCustomer(b)) - Number(isOwnCustomer(a)));

      list.innerHTML = matches.map((kunde) => {
        const name = customerName(kunde);
        const address = kunde.address ? formatAddress(kunde.address) : "";
        const selected = this.state.kundeId === kunde.id;
        const orderable = isOrderable(kunde);
        // Unconfirmed Endkunden are listed with their status but cannot be chosen.
        const status = notOrderableReason(kunde);
        const text = isOwnCustomer(kunde) ? `Für mich selbst (Eigenbedarf) – ${name}`
          : [name, address].filter(Boolean).join(" – ");
        return `
          <li>
            <button type="button" role="option" class="kunde-list__row${selected ? " is-selected" : ""}"
              data-id="${kunde.id}" aria-selected="${selected}" ${orderable ? "" : 'aria-disabled="true" disabled'}>
              ${escapeHtml(text)}${status ? ` <span class="kunde-list__status">${escapeHtml(status)}</span>` : ""}
            </button>
          </li>`;
      }).join("");

      empty.hidden = matches.length > 0;

      if (this.state.kundeId != null && !matches.some((kunde) => kunde.id === this.state.kundeId)) {
        this.state.kundeId = null;
        this.refreshCheckpointBar();
        this.refreshOrderHeading();
      }
    };

    list.addEventListener("click", (event) => {
      const row = event.target.closest(".kunde-list__row");
      if (!row || row.disabled) return;
      this.state.kundeId = Number(row.dataset.id);
      form.querySelector("#kunde-select-error").hidden = true;
      renderOptions();
      this.refreshCheckpointBar();
      this.refreshOrderHeading();
    });

    renderOptions();
    search.addEventListener("input", renderOptions);

    const newButton = this.content.querySelector("#new-kunde-btn");
    newButton.addEventListener("click", () => this.customerDialog.openCreate(newButton));

    form.addEventListener("submit", (event) => {
      event.preventDefault();
      if (!this.hasConfirmedKunde()) {
        form.querySelector("#kunde-select-error").hidden = false;
        return;
      }
      this.advanceTo("produkte");
    });
  }

  // ---- Step: Artikel wählen ----

  produkteStepHtml() {
    const kundeName = escapeHtml(this.kundeDisplayName());
    return `
      <div class="produkte-step-layout">
        <div class="produkte-catalog-panel">
          ${catalogStepHtml(this.zoneProducts())}
        </div>
        <div class="cart cart--preview">
          <h2 class="cart-preview__heading">Bestellung für ${kundeName}</h2>
          ${this.zoneNoteHtml()}
          <div class="cart-step-body" id="produkte-cart-step-root">${cartStepHtml(this.state.cart, this.showCommission, { showSubmit: false })}</div>
        </div>
      </div>
      <div class="wizard-step__actions">
        <button type="button" class="button-secondary" id="wizard-prev-btn">Zurück</button>
        <button type="button" id="produkte-weiter-btn" class="button-primary" ${this.state.cart.length === 0 || this.hasBlockedLines() ? "disabled" : ""}>
          Weiter
        </button>
      </div>`;
  }

  wireProdukteStep() {
    const catalogRoot = this.content.querySelector(".catalog");
    const cartRoot = this.content.querySelector("#produkte-cart-step-root");

    // Adding a product from the catalog mutates state.cart directly but doesn't
    // go through wireCartStep's own re-render - refresh the preview panel here so
    // the just-added line shows up (wireCartStep's delegated listeners, bound to
    // cartRoot itself rather than its children, keep working after this innerHTML swap).
    const refreshCartPanel = () => {
      cartRoot.innerHTML = cartStepHtml(this.state.cart, this.showCommission, { showSubmit: false });
    };

    wireCatalogStep(catalogRoot, this.zoneProducts(), this.state.cart, () => {
      refreshCartPanel();
      this.updateProdukteWeiterBtn();
    });
    wireCartStep(cartRoot, this.state.cart, this.showCommission, () => this.updateProdukteWeiterBtn(), {
      showSubmit: false,
    });

    this.content.querySelector("#produkte-weiter-btn").addEventListener("click", () => {
      if (this.state.cart.length === 0 || this.hasBlockedLines()) return;
      this.advanceTo("uebersicht");
    });
  }

  updateProdukteWeiterBtn() {
    const weiterBtn = this.content.querySelector("#produkte-weiter-btn");
    if (weiterBtn) weiterBtn.disabled = this.state.cart.length === 0 || this.hasBlockedLines();
    this.refreshCheckpointBar();
  }

  // ---- Step: Übersicht ----

  uebersichtStepHtml() {
    const kunde = this.selectedKunde();
    return `
      <div class="wizard-step--uebersicht">
        <p>Bitte Adresse und Warenkorb überprüfen.</p>
        <div class="uebersicht-layout">
          ${kunde ? kundeDetailsHtml(kunde) : "<div></div>"}
          <div class="cart cart--summary" id="cart-step-root">${this.zoneNoteHtml()}${cartSummaryHtml(this.state.cart, this.showCommission, { showSubmit: false })}</div>
        </div>
        <div class="wizard-step__actions">
          <button type="button" class="button-secondary" id="wizard-prev-btn">Zurück</button>
          ${this.isOwnOrder()
            ? `<button type="button" id="cart-submit-btn" class="button-primary">Bestellung aufgeben</button>`
            : `<button type="button" id="uebersicht-weiter-btn" class="button-primary">Weiter</button>`}
        </div>
      </div>`;
  }

  wireUebersichtStep() {
    // Read-only review - no quantity/remove wiring here (per the "don't edit in
    // place" change); changing anything means going back via the checkpoint bar.
    wireCartSummaryThumbs(this.content.querySelector("#cart-step-root"));
    if (this.isOwnOrder()) {
      this.content.querySelector("#cart-submit-btn").addEventListener("click", () => this.handleSubmit());
      return;
    }
    this.content.querySelector("#uebersicht-weiter-btn").addEventListener("click", () => this.advanceTo("bestaetigung"));
  }

  // ---- Step: Bestätigung ----

  // Own step for the legal confirmation (order-legal-confirmation spec); address and cart were
  // reviewed in the preceding "Übersicht" step. Every render starts unticked (also after going
  // back and returning); only a 409 re-render keeps the first one (keepConfirmation).
  bestaetigungStepHtml() {
    const keep = this.keepConfirmation ?? {};
    this.keepConfirmation = null;
    return `
      <div class="wizard-step--bestaetigung">
        ${confirmationBlockHtml(this.confirmationTexts, keep)}
        <p>Bitte Bestellung überprüfen und kostenpflichtig aufgeben</p>
        <div class="wizard-step__actions">
          <button type="button" class="button-secondary" id="wizard-prev-btn">Zurück</button>
          <button type="button" id="cart-submit-btn" class="button-primary">Bestellung aufgeben</button>
        </div>
      </div>`;
  }

  wireBestaetigungStep() {
    const submit = this.content.querySelector("#cart-submit-btn");
    wireConfirmation(this.content, submit);
    submit.addEventListener("click", () => this.handleSubmit());
  }

  async handleSubmit() {
    if (this.submitting || this.state.cart.length === 0 || this.hasBlockedLines()) return;
    this.submitting = true;
    const submitBtn = this.content.querySelector("#cart-submit-btn");
    if (submitBtn) {
      submitBtn.disabled = true;
      submitBtn.textContent = "Wird gesendet…";
    }

    const payload = {
      kundeId: this.state.kundeId,
      items: this.state.cart.map((i) => ({ productId: i.product.id, quantity: i.quantity })),
      confirmation: this.isOwnOrder() ? null : confirmationPayload(this.content, this.confirmationTexts),
    };

    try {
      const order = await apiFetch("/partner/orders", { method: "POST", body: JSON.stringify(payload) });
      showToast("Bestellung aufgegeben.", "success");
      this.state.order = order;
      this.advanceTo("erfolg");
    } catch (error) {
      showToast(error.message, "error");
      if (isLegalTextsChanged(error)) {
        // New AGB/Widerruf links; the cart and the first tick stay, ticks 2 and 3 must be set again.
        const foreignAddress = this.content.querySelector('[data-order-confirmation] input[name="foreignAddress"]')?.checked;
        try {
          this.confirmationTexts = await loadConfirmationTexts();
        } catch (reloadError) {
          showToast(reloadError.message, "error");
        }
        this.keepConfirmation = { foreignAddress };
        this.renderStep();
      } else if (submitBtn) {
        submitBtn.textContent = "Bestellung aufgeben";
        if (this.isOwnOrder()) submitBtn.disabled = false;
        else wireConfirmation(this.content, submitBtn);
      }
    } finally {
      this.submitting = false;
    }
  }

  // ---- Step: Erfolg ----

  reducedMotion() {
    return window.matchMedia("(prefers-reduced-motion: reduce)").matches;
  }

  // A full-screen burst, not a thin trickle from the top edge: many pieces,
  // randomized size/delay/duration/horizontal drift, falling well past 100vh
  // (not a fixed rem distance, which stopped short on taller screens) so it
  // reads as a proper celebratory pop rather than a few specks sliding down.
  confettiHtml() {
    const pieces = Array.from({ length: 80 }, (_, i) => {
      const left = Math.round(Math.random() * 100);
      const delay = (Math.random() * 0.6).toFixed(2);
      const duration = (1.4 + Math.random() * 1.2).toFixed(2);
      const drift = Math.round((Math.random() - 0.5) * 16);
      const size = (0.4 + Math.random() * 0.5).toFixed(2);
      return `<span
        class="confetti-piece confetti-piece--${i % 5}"
        style="left:${left}%; width:${size}rem; height:${(size * 1.4).toFixed(2)}rem; --confetti-drift:${drift}rem; animation-delay:${delay}s; animation-duration:${duration}s;"
      ></span>`;
    }).join("");
    return `<div class="confetti" aria-hidden="true">${pieces}</div>`;
  }

  erfolgStepHtml() {
    // No separate Endkunde-details card here (unlike "Übersicht") - the
    // confirmation card below already shows the Endkunde on the simulated bill.
    return `
      <div class="wizard-step--erfolg">
        ${renderOrderConfirmationHtml(this.state.order)}
        ${this.reducedMotion() ? "" : this.confettiHtml()}
        <div class="wizard-step__actions">
          <button type="button" class="button-secondary" id="new-order-btn">Neue Bestellung</button>
          <a href="#/partner/orders" class="button-primary">Fertig</a>
        </div>
      </div>`;
  }

  wireErfolgStep() {
    this.content.querySelector("#new-order-btn").addEventListener("click", () => {
      this.resetState();
      this.renderStep();
    });
    if (!this.reducedMotion()) {
      // Longest possible piece lifetime is delay(0.6s) + duration(2.6s); give it
      // a margin so nothing gets cut off mid-fall.
      const confetti = this.content.querySelector(".confetti");
      if (confetti) setTimeout(() => confetti.remove(), 3500);
    }
  }
}

customElements.define("partner-order-new-page", PartnerOrderNewPage);
