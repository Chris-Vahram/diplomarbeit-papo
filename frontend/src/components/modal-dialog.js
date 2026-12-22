// <modal-dialog title="Partner anlegen"><form>...</form></modal-dialog>
// Call .open() / .close(); dispatches "modal-close" event on backdrop/×/Escape.
// With the `confirm-discard` attribute, backdrop/×/Escape ask before closing once a field was
// changed since open() ("Eingaben verwerfen?"); a programmatic close() (e.g. after saving) never asks.
// Locks background scroll while any modal-dialog is open (counted, so nested/
// sequential opens across different instances don't unlock each other early).
// Uses position:fixed + a negative top offset (not plain overflow:hidden) so the
// page doesn't visibly snap to the top when opened mid-scroll, and restores the
// exact scroll position on close.
let openModalCount = 0;
let confirmIdCount = 0;
let savedScrollY = 0;

function lockBackgroundScroll() {
  savedScrollY = window.scrollY;
  document.body.classList.add("modal-open");
  document.body.style.top = `-${savedScrollY}px`;
}

function unlockBackgroundScroll() {
  document.body.classList.remove("modal-open");
  document.body.style.top = "";
  window.scrollTo(0, savedScrollY);
}

class ModalDialog extends HTMLElement {
  static get observedAttributes() {
    return ["title"];
  }

  connectedCallback() {
    const content = this.innerHTML;
    const confirmTitleId = `modal-discard-title-${(confirmIdCount += 1)}`;

    this.innerHTML = `
      <div class="modal-dialog__backdrop">
        <div class="modal-dialog__panel" role="dialog" aria-modal="true">
          <header class="modal-dialog__header">
            <h2></h2>
            <button type="button" class="modal-dialog__close" aria-label="Schließen">×</button>
          </header>
          <div class="modal-dialog__body">${content}</div>
        </div>
        <div class="modal-dialog__confirm" role="alertdialog" aria-modal="true" aria-labelledby="${confirmTitleId}" hidden>
          <div class="modal-dialog__confirm-card">
            <h3 id="${confirmTitleId}">Eingaben verwerfen?</h3>
            <p>Sie haben Angaben geändert. Beim Schließen gehen sie verloren.</p>
            <div class="modal-dialog__confirm-actions">
              <button type="button" class="button-secondary" data-discard-cancel>Weiter bearbeiten</button>
              <button type="button" class="button-danger" data-discard-confirm>Verwerfen</button>
            </div>
          </div>
        </div>
      </div>
    `;

    this._titleEl = this.querySelector(".modal-dialog__header h2");
    this._titleEl.textContent = this.getAttribute("title") ?? "";

    this._confirm = this.querySelector(".modal-dialog__confirm");
    this.querySelector(".modal-dialog__backdrop").addEventListener("click", (e) => {
      if (e.target === e.currentTarget) this.requestClose();
    });
    this.querySelector(".modal-dialog__close").addEventListener("click", () => this.requestClose());
    this.querySelector("[data-discard-cancel]").addEventListener("click", () => this.hideConfirm());
    this.querySelector("[data-discard-confirm]").addEventListener("click", () => this.close());
    this._escHandler = (e) => {
      if (e.key !== "Escape") return;
      if (this._confirm.hidden) this.requestClose();
      else this.hideConfirm();
    };
    const markDirty = (e) => {
      if (!this._confirm.contains(e.target)) this._dirty = true;
    };
    this.addEventListener("input", markDirty);
    this.addEventListener("change", markDirty);

    this.hidden = !this.hasAttribute("open");
  }

  attributeChangedCallback(name, oldValue, newValue) {
    if (name === "title" && this._titleEl) {
      this._titleEl.textContent = newValue ?? "";
    }
  }

  // After saving while the dialog stays open: earlier changes no longer count as unsaved.
  markClean() {
    this._dirty = false;
  }

  // User-initiated close (backdrop, ×, Escape): asks first if confirm-discard is set and a
  // field changed since open().
  requestClose() {
    if (this.hasAttribute("confirm-discard") && this._dirty) {
      this._confirm.hidden = false;
      this._confirm.querySelector("[data-discard-cancel]").focus();
    } else {
      this.close();
    }
  }

  hideConfirm() {
    this._confirm.hidden = true;
    this.querySelector(".modal-dialog__close").focus();
  }

  open() {
    if (!this.hidden) return;
    this._dirty = false;
    this._confirm.hidden = true;
    this.hidden = false;
    document.addEventListener("keydown", this._escHandler);
    if (openModalCount === 0) lockBackgroundScroll();
    openModalCount += 1;
  }

  close() {
    if (this.hidden) return;
    this._confirm.hidden = true;
    this.hidden = true;
    document.removeEventListener("keydown", this._escHandler);
    openModalCount = Math.max(0, openModalCount - 1);
    if (openModalCount === 0) unlockBackgroundScroll();
    this.dispatchEvent(new CustomEvent("modal-close", { bubbles: true }));
  }
}

customElements.define("modal-dialog", ModalDialog);
