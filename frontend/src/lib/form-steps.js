// Step-by-step form inside one <form>. Every step is a <section class="form-step"> that stays in
// the DOM, so values survive any jump; only the current step is shown. Above the steps: a
// progress bar and a clickable step list with a short summary per step. The last step is the
// review: it lists all values, names missing required fields and enables submit only when every
// step is complete.
//
// Markup: <div class="form-steps-progress"></div> <ol class="form-steps"></ol>
//         <section class="form-step" data-step="…" data-title="…">…</section> … (last = review,
//         containing <div class="form-review"></div>)
//         footer with [data-step-back], [data-step-next] and the submit button.
import { escapeHtml } from "./html.js";

const controlsOf = (step) =>
  [...step.querySelectorAll("input, select, textarea")].filter(
    (control) => control.type !== "hidden" && !control.disabled && !control.closest("form-field")?.hidden,
  );

const labelOf = (control) =>
  (control.closest("form-field")?.querySelector(".form-field__label")?.textContent ?? control.closest("label")?.textContent ?? "")
    .replace(/\s*\*$/, "")
    .trim();

function valueOf(control) {
  if (control.type === "checkbox") return control.checked ? "Ja" : "Nein";
  if (control.tagName === "SELECT") return control.value ? control.selectedOptions[0]?.textContent.trim() ?? "" : "";
  return control.value.trim();
}

const missingOf = (step) => controlsOf(step).filter((control) => !control.checkValidity());

export function createFormSteps(form, { summaries = {} } = {}) {
  const steps = [...form.querySelectorAll(".form-step")];
  const inputSteps = steps.slice(0, -1);
  const last = steps.length - 1;
  const list = form.querySelector(".form-steps");
  const progress = form.querySelector(".form-steps-progress");
  const review = form.querySelector(".form-review");
  const back = form.querySelector("[data-step-back]");
  const next = form.querySelector("[data-step-next]");
  const submit = form.querySelector('button[type="submit"]');
  const visited = new Set();
  let current = 0;

  form.noValidate = true; // hidden steps must not trigger the browser's own validation popups
  list.innerHTML = steps
    .map(
      (step, i) => `
      <li><button type="button" class="form-steps__item" data-step-index="${i}">
        <span class="form-steps__marker" aria-hidden="true"></span>
        <span class="form-steps__text">
          <span class="form-steps__title">${escapeHtml(step.dataset.title)}</span>
          <span class="form-steps__summary"></span>
        </span>
      </button></li>`,
    )
    .join("");
  const items = [...list.querySelectorAll(".form-steps__item")];

  function render() {
    const complete = inputSteps.map((step) => missingOf(step).length === 0);
    const allComplete = complete.every(Boolean);
    // Progress counts like the check marks: only steps that were seen and are complete.
    const doneCount = complete.filter((ok, i) => ok && visited.has(i)).length;

    steps.forEach((step, i) => (step.hidden = i !== current));
    items.forEach((item, i) => {
      const isReview = i === last;
      const ok = isReview ? allComplete : complete[i];
      const state = ok && (visited.has(i) || isReview) ? "complete" : visited.has(i) && !isReview ? "incomplete" : "open";
      item.dataset.state = state;
      item.querySelector(".form-steps__marker").textContent = state === "complete" ? "✓" : state === "incomplete" ? "!" : String(i + 1);
      if (i === current) item.setAttribute("aria-current", "step");
      else item.removeAttribute("aria-current");
      const summary = isReview ? (allComplete ? "Bereit" : "Fehlt noch") : summaries[steps[i].dataset.step]?.(form) || "";
      item.querySelector(".form-steps__summary").textContent = summary || (state === "incomplete" ? "Fehlt noch" : "–");
      item.setAttribute("aria-label", `Schritt ${i + 1}: ${steps[i].dataset.title}${state === "incomplete" ? ", unvollständig" : state === "complete" ? ", vollständig" : ""}`);
    });

    progress.innerHTML = `
      <div class="form-steps-progress__bar" role="progressbar" aria-valuemin="0" aria-valuemax="${inputSteps.length}"
        aria-valuenow="${doneCount}" aria-label="Vollständige Schritte">
        <span style="width:${(doneCount / inputSteps.length) * 100}%"></span>
      </div>
      <span class="form-steps-progress__label">${doneCount} von ${inputSteps.length} Schritten vollständig</span>`;

    back.disabled = current === 0;
    next.hidden = current === last;
    submit.hidden = current !== last;
    submit.disabled = !allComplete;

    if (current === last) {
      review.innerHTML = inputSteps
        .map((step, i) => {
          const missing = missingOf(step).map(labelOf);
          const rows = controlsOf(step)
            .map((control) => `<dt>${escapeHtml(labelOf(control))}</dt><dd>${escapeHtml(valueOf(control)) || "–"}</dd>`)
            .join("");
          return `
          <section class="form-review__section${missing.length ? " form-review__section--missing" : ""}">
            <header>
              <h4>${escapeHtml(step.dataset.title)}</h4>
              <button type="button" class="button-ghost" data-step-index="${i}">Ändern</button>
            </header>
            ${missing.length ? `<p class="form-review__missing">Fehlt: ${escapeHtml(missing.join(", "))}</p>` : ""}
            <dl>${rows}</dl>
          </section>`;
        })
        .join("");
    }
  }

  function go(index) {
    visited.add(current);
    current = Math.max(0, Math.min(last, index));
    if (current === last) inputSteps.forEach((_, i) => visited.add(i)); // review judges every step
    render();
    const focusTarget = current === last ? list.querySelector('[aria-current="step"]') : controlsOf(steps[current])[0];
    focusTarget?.focus();
  }

  form.addEventListener("input", render);
  form.addEventListener("change", render);
  form.addEventListener("click", (event) => {
    const target = event.target.closest("[data-step-index]");
    if (target) go(Number(target.dataset.stepIndex));
  });
  // Enter in a field moves to the next step (the disabled submit button would swallow it).
  form.addEventListener("keydown", (event) => {
    if (event.key !== "Enter" || current === last || !event.target.matches("input")) return;
    event.preventDefault();
    go(current + 1);
  });
  back.addEventListener("click", () => go(current - 1));
  next.addEventListener("click", () => go(current + 1));
  // Enter inside a step moves on instead of submitting; submit only from a complete review.
  form.addEventListener(
    "submit",
    (event) => {
      const firstMissing = inputSteps.findIndex((step) => missingOf(step).length > 0);
      if (current === last && firstMissing === -1) return;
      event.preventDefault();
      event.stopImmediatePropagation();
      go(current === last ? firstMissing : current + 1);
    },
    true,
  );

  return {
    // Create: start at step 1, nothing visited. Edit: start on the review, every step judged.
    start(index = 0) {
      visited.clear();
      current = index < 0 ? last : index;
      if (current === last) inputSteps.forEach((_, i) => visited.add(i));
      render();
    },
    refresh: render,
  };
}
