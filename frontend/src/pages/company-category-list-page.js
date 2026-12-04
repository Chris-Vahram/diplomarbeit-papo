import { apiFetch } from "../lib/api.js";
import { showToast } from "../components/toast-notice.js";

class CompanyCategoryListPage extends HTMLElement {
  connectedCallback() {
    this.classList.add("area--company");
    this.innerHTML = `
      <div class="list-header">
        <h1>Artikelkategorien</h1>
        <div class="list-header__actions">
          <a class="button-secondary" href="#/company/products">Zur Artikelverwaltung</a>
          <button type="button" class="button-primary" id="new-category-btn">Neue Artikelkategorie</button>
        </div>
      </div>
      <data-table id="category-table"></data-table>
      <modal-dialog id="category-modal" title="Neue Artikelkategorie">
        <form id="category-form" class="entity-form">
          <input type="hidden" name="id" />
          <form-field label="Name" name="name" required></form-field>
          <label class="checkbox-field"><input type="checkbox" name="active" checked /> Aktiv</label>
          <div class="entity-form__actions"><button type="submit">Speichern</button></div>
        </form>
      </modal-dialog>
      <div class="list-header list-header--section">
        <h2>Fachbereiche</h2>
        <div class="list-header__actions">
          <button type="button" class="button-primary" id="new-area-btn">Neuer Fachbereich</button>
        </div>
      </div>
      <data-table id="area-table"></data-table>
      <modal-dialog id="area-modal" title="Neuer Fachbereich">
        <form id="area-form" class="entity-form">
          <input type="hidden" name="id" />
          <form-field label="Kürzel (1–10 Buchstaben oder Ziffern)" name="code" required maxlength="10"></form-field>
          <form-field label="Name" name="name" required></form-field>
          <label class="checkbox-field"><input type="checkbox" name="active" checked /> Aktiv</label>
          <div class="entity-form__actions"><button type="submit">Speichern</button></div>
        </form>
      </modal-dialog>
    `;
    this.table = this.querySelector("#category-table");
    this.table.columns = [
      { key: "name", label: "Name", mobile: "title" },
      { key: "activeLabel", label: "Status", mobile: "status" },
      { key: "actions", label: "", html: true },
    ];
    this.table.emptyMessage = "Noch keine Artikelkategorien angelegt.";
    this.table.retry = () => this.load();
    this.table.searchKeys = ["name"];
    this.table.pageSize = 20;
    this.table.filters = [{
      key: "activeLabel", type: "select", label: "Status",
      options: [{ value: "Aktiv", label: "Aktiv" }, { value: "Deaktiviert", label: "Deaktiviert" }],
    }];
    this.modal = this.querySelector("#category-modal");
    this.form = this.querySelector("#category-form");
    this.querySelector("#new-category-btn").addEventListener("click", () => this.openCreate());
    this.table.addEventListener("click", (event) => {
      const button = event.target.closest("[data-edit-id]");
      if (button) this.openEdit(button.dataset.editId);
    });
    this.form.addEventListener("submit", (event) => this.handleSubmit(event));
    this.setUpAreas();
    this.load();
  }

  // Fachbereiche (specialist-areas spec): same screen, separate catalog with code and name.
  setUpAreas() {
    this.areaTable = this.querySelector("#area-table");
    this.areaTable.columns = [
      { key: "code", label: "Kürzel", mobile: "meta" },
      { key: "name", label: "Name", mobile: "title" },
      { key: "activeLabel", label: "Status", mobile: "status" },
      { key: "actions", label: "", html: true },
    ];
    this.areaTable.emptyMessage = "Noch keine Fachbereiche angelegt.";
    this.areaTable.retry = () => this.loadAreas();
    this.areaModal = this.querySelector("#area-modal");
    this.areaForm = this.querySelector("#area-form");
    this.querySelector("#new-area-btn").addEventListener("click", () => {
      this.areaForm.reset();
      this.areaForm.elements.id.value = "";
      this.areaForm.elements.active.checked = true;
      this.areaModal.setAttribute("title", "Neuer Fachbereich");
      this.areaModal.open();
    });
    this.areaTable.addEventListener("click", (event) => {
      const button = event.target.closest("[data-edit-id]");
      const area = button && this.areas.find((item) => String(item.id) === button.dataset.editId);
      if (!area) return;
      this.areaForm.elements.id.value = area.id;
      this.areaForm.elements.code.value = area.code;
      this.areaForm.elements.name.value = area.name;
      this.areaForm.elements.active.checked = area.active;
      this.areaModal.setAttribute("title", "Fachbereich bearbeiten");
      this.areaModal.open();
    });
    this.areaForm.addEventListener("submit", (event) => this.saveArea(event));
    this.loadAreas();
  }

  async loadAreas() {
    try {
      this.areas = await apiFetch("/company/specialist-areas");
      this.areaTable.rows = this.areas.map((area) => ({
        code: area.code,
        name: area.name,
        activeLabel: area.active ? "Aktiv" : "Deaktiviert",
        actions: `<button type="button" data-edit-id="${area.id}">Bearbeiten</button>`,
      }));
    } catch (error) {
      this.areas = [];
      this.areaTable.error = error.message;
    }
  }

  async saveArea(event) {
    event.preventDefault();
    const button = this.areaForm.querySelector("button[type='submit']");
    button.disabled = true;
    const el = this.areaForm.elements;
    const id = el.id.value;
    try {
      await apiFetch(id ? `/company/specialist-areas/${id}` : "/company/specialist-areas", {
        method: id ? "PUT" : "POST",
        body: JSON.stringify({ code: el.code.value, name: el.name.value, active: el.active.checked }),
      });
      showToast(id ? "Fachbereich aktualisiert." : "Fachbereich angelegt.", "success");
      this.areaModal.close();
      await this.loadAreas();
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      button.disabled = false;
    }
  }

  async load() {
    try {
      this.categories = await apiFetch("/company/categories");
      this.table.rows = this.categories.map((category) => ({
        name: category.name,
        activeLabel: category.active ? "Aktiv" : "Deaktiviert",
        actions: `<button type="button" data-edit-id="${category.id}">Bearbeiten</button>`,
      }));
    } catch (error) {
      this.categories = [];
      this.table.error = error.message;
    }
  }

  openCreate() {
    this.form.reset();
    this.form.elements.id.value = "";
    this.form.elements.active.checked = true;
    this.modal.setAttribute("title", "Neue Artikelkategorie");
    this.modal.open();
  }

  openEdit(id) {
    const category = this.categories.find((item) => String(item.id) === String(id));
    if (!category) return;
    this.form.elements.id.value = category.id;
    this.form.elements.name.value = category.name;
    this.form.elements.active.checked = category.active;
    this.modal.setAttribute("title", "Artikelkategorie bearbeiten");
    this.modal.open();
  }

  async handleSubmit(event) {
    event.preventDefault();
    const button = this.form.querySelector("button[type='submit']");
    button.disabled = true;
    const id = this.form.elements.id.value;
    const payload = { name: this.form.elements.name.value, active: this.form.elements.active.checked };
    try {
      await apiFetch(id ? `/company/categories/${id}` : "/company/categories", {
        method: id ? "PUT" : "POST",
        body: JSON.stringify(id ? payload : { name: payload.name }),
      });
      showToast(id ? "Artikelkategorie aktualisiert." : "Artikelkategorie angelegt.", "success");
      this.modal.close();
      await this.load();
    } catch (error) {
      showToast(error.message, "error");
    } finally {
      button.disabled = false;
    }
  }
}

customElements.define("company-category-list-page", CompanyCategoryListPage);
