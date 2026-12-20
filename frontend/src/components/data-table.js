import { escapeHtml } from "../lib/html.js";
import { stateHtml } from "../lib/states.js";

// Set .columns = [{ key, label, html?, image? }] and .rows = [{...}] as JS properties (not
// attributes). Cell values are HTML-escaped by default (row data may contain partner/Kunde/
// import-file text); pass `html: true` on a column def for cells that intentionally render
// markup (action buttons, status selects/badges, checkboxes). Pass `image: true` for a
// thumbnail cell — the raw value is treated as a URL, escaped into `src`, never as markup;
// `image` wins over `html` if both are set. Empty value or a failed image load renders a
// neutral `.data-table__thumb--empty` placeholder instead of a broken-image glyph.
// Optional `render: (row) => html` on an `html: true` column builds the cell at every render,
// for state the page holds outside the rows (e.g. a selection checkbox's checked state).
// Optional .emptyMessage = "..." shown when rows is empty (e.g. FR-25 no-enabled-products case).
// Optional .searchKeys = [key, ...] + .pageSize = n opt this table into a client-side search
// input + pager. Search matches raw values at .searchKeys (never rendered cell HTML), so it
// never hits markup like action buttons or status selects. Both unset = identical to before.
// Optional .filters = [{ key, type: "select"|"daterange"|"text", label, options? }] renders
// filter controls next to the search input; predicates compose with search in filteredRows
// (all must match, client-side, consistent with the existing search/pagination — see design.md).
// "select" reads row[key] exactly; "daterange" reads row[key] as an ISO "YYYY-MM-DD" string;
// "text" matches row[key] case-insensitively as a substring, same semantics as search (no
// ASCII folding - umlauts must match themselves). A "Filter zurücksetzen" control is rendered
// automatically whenever search or filters are configured, clearing both in one click.
// Optional .rowKey = "id" makes rows clickable: a click anywhere in a row (that isn't on an
// interactive control already in the row - button/select/a/input) dispatches a bubbling
// "row-click" CustomEvent with detail.id = row[rowKey], for callers to open a details overlay.
// Optional per-row `rowClass` field (e.g. row.rowClass = "data-table__row--unseen") adds that
// class to the <tr> - for row-level state that isn't its own column (e.g. "new" highlighting).
// Optional column `mobile`: "title" | "amount" | "meta" | "status" | "hide" places that cell in
// the compact two-line card below 640px (title + amount on top, meta + status below); columns
// without a slot follow as labelled lines. A unit in the label ("Wert (€)") is appended to amounts.
// On desktop the same slots set the emphasis: bold title, right-aligned bold amount, muted meta.
// States: the table shows "Wird geladen…" until rows are set. Set .error = "message" after a
// failed read and .retry = () => reload() to offer "Erneut laden" (repeats only the read).
// Optional .emptyHint = "..." and .emptyAction = "<a …>" (trusted markup) for the empty state.
// Optional column `sortKey`: row field the column sorts by; its header becomes a button cycling
// ascending -> descending -> original order (phones: a "Sortierung" select in the toolbar).
// Numbers compare numerically, everything else German-collated; empty values always go last.
// "Filter zurücksetzen" also clears the sort.
// Optional row field `_pinned: true`: the row always comes first, unsorted, and ignores the search
// and every filter whose definition has `keepPinned: true` (e.g. the own customer "Eigenbedarf").
const collator = new Intl.Collator("de", { numeric: true, sensitivity: "base" });

class DataTable extends HTMLElement {
  constructor() {
    super();
    this._columns = [];
    this._rows = [];
    this._emptyMessage = "Keine Daten vorhanden.";
    this._searchKeys = null;
    this._pageSize = null;
    this._searchQuery = "";
    this._page = 1;
    this._filterDefs = [];
    this._filterValues = {};
    this._rowKey = null;
    this._loading = true;
    this._error = null;
    this._retry = null;
    this._emptyHint = "";
    this._emptyAction = "";
    this._sort = null; // { key, dir: 1 | -1 }
  }

  set columns(cols) {
    this._columns = cols ?? [];
    this.render();
  }

  set rows(rows) {
    this._rows = rows ?? [];
    this._page = 1;
    this._loading = false;
    this._error = null;
    this.render();
  }

  set error(message) {
    this._error = message;
    this._loading = false;
    this.render();
  }

  set retry(fn) {
    this._retry = fn;
  }

  set emptyHint(hint) {
    this._emptyHint = hint;
    this.render();
  }

  set emptyAction(html) {
    this._emptyAction = html;
    this.render();
  }

  set emptyMessage(message) {
    this._emptyMessage = message;
    this.render();
  }

  set searchKeys(keys) {
    this._searchKeys = keys ?? null;
    this.render();
  }

  set pageSize(size) {
    this._pageSize = size ?? null;
    this.render();
  }

  set rowKey(key) {
    this._rowKey = key ?? null;
    this.render();
  }

  set filters(defs) {
    this._filterDefs = defs ?? [];
    this._filterValues = {};
    for (const def of this._filterDefs) {
      this._filterValues[def.key] = def.type === "daterange" ? { from: "", to: "" } : "";
    }
    this.render();
  }

  connectedCallback() {
    this.addEventListener("input", (event) => {
      if (event.target.matches("[data-table-search]")) {
        this._searchQuery = event.target.value;
        this._page = 1;
        const caret = event.target.selectionStart;
        this.render();
        const input = this.querySelector("[data-table-search]");
        if (input) {
          input.focus();
          input.setSelectionRange(caret, caret);
        }
        return;
      }
      const textFilter = event.target.closest("[data-table-filter-text]");
      if (textFilter) {
        const key = textFilter.dataset.tableFilterText;
        this._filterValues[key] = textFilter.value;
        this._page = 1;
        const caret = textFilter.selectionStart;
        this.render();
        const input = this.querySelector(`[data-table-filter-text="${key}"]`);
        if (input) {
          input.focus();
          input.setSelectionRange(caret, caret);
        }
        return;
      }
      const dateFilter = event.target.closest("[data-table-filter-from], [data-table-filter-to]");
      if (dateFilter) {
        const key = dateFilter.dataset.tableFilterFrom ?? dateFilter.dataset.tableFilterTo;
        const attr = dateFilter.hasAttribute("data-table-filter-from") ? "data-table-filter-from" : "data-table-filter-to";
        const edge = attr === "data-table-filter-from" ? "from" : "to";
        this._filterValues[key][edge] = dateFilter.value;
        this._page = 1;
        this.render();
        this.querySelector(`[${attr}="${key}"]`)?.focus();
      }
    });
    this.addEventListener("change", (event) => {
      if (event.target.matches("[data-table-sort-select]")) {
        const [key, dir] = event.target.value.split(":");
        this._sort = key ? { key, dir: Number(dir) } : null;
        this._page = 1;
        this.render();
        this.querySelector("[data-table-sort-select]")?.focus();
        return;
      }
      const select = event.target.closest("[data-table-filter]");
      if (select) {
        this._filterValues[select.dataset.tableFilter] = select.value;
        this._page = 1;
        this.render();
      }
    });
    this.addEventListener("click", (event) => {
      if (event.target.closest("[data-table-retry]")) {
        this._loading = true;
        this._error = null;
        this.render();
        this._retry?.();
        return;
      }
      if (event.target.closest("[data-table-reset]")) {
        this._searchQuery = "";
        for (const def of this._filterDefs) {
          this._filterValues[def.key] = def.type === "daterange" ? { from: "", to: "" } : "";
        }
        this._sort = null;
        this._page = 1;
        this.render();
        return;
      }
      const sortButton = event.target.closest("[data-table-sort]");
      if (sortButton) {
        const key = sortButton.dataset.tableSort;
        const dir = this._sort?.key === key ? this._sort.dir : 0;
        this._sort = dir === 0 ? { key, dir: 1 } : dir === 1 ? { key, dir: -1 } : null;
        this._page = 1;
        this.render();
        this.querySelector(`[data-table-sort="${key}"]`)?.focus();
        return;
      }
      if (event.target.closest("[data-table-prev]")) {
        this._page = Math.max(1, this._page - 1);
        this.render();
        return;
      }
      if (event.target.closest("[data-table-next]")) {
        this._page = this._page + 1;
        this.render();
        return;
      }
      if (this._rowKey && !event.target.closest("select, button, a, input, option")) {
        const tr = event.target.closest("tr[data-row-id]");
        if (tr) this.dispatchEvent(new CustomEvent("row-click", { detail: { id: tr.dataset.rowId }, bubbles: true }));
      }
    });
    this.addEventListener(
      "error",
      (event) => {
        const img = event.target;
        if (!(img instanceof HTMLImageElement) || !img.classList.contains("data-table__thumb")) return;
        const placeholder = document.createElement("span");
        placeholder.className = "data-table__thumb data-table__thumb--empty";
        img.replaceWith(placeholder);
      },
      true,
    );
    this.render();
  }

  _cellAttrs(column) {
    const label = String(column.label ?? "");
    const unit = label.match(/\(([^)]+)\)$/)?.[1];
    return (column.mobile ? ` data-mobile="${column.mobile}"` : "")
      + (label ? ` data-label="${escapeHtml(label.replace(/\s*\([^)]*\)$/, ""))}"` : "")
      + (unit && column.mobile === "amount" ? ` data-unit="${escapeHtml(unit)}"` : "");
  }

  _renderImageCell(value) {
    if (!value) return `<span class="data-table__thumb data-table__thumb--empty"></span>`;
    return `<img class="data-table__thumb" src="${escapeHtml(value)}" alt="" loading="lazy">`;
  }

  _matchesFilters(row) {
    return this._filterDefs.every((def) => {
      if (row._pinned && def.keepPinned) return true;
      const value = this._filterValues[def.key];
      if (def.type === "daterange") {
        const rowValue = row[def.key] ?? "";
        if (value.from && rowValue < value.from) return false;
        if (value.to && rowValue > value.to) return false;
        return true;
      }
      if (def.type === "text") {
        if (!value) return true;
        return String(row[def.key] ?? "").toLowerCase().includes(value.toLowerCase());
      }
      if (!value) return true;
      return String(row[def.key] ?? "") === value;
    });
  }

  get filteredRows() {
    const query = this._searchQuery.trim().toLowerCase();
    const matching = this._rows
      .filter((row) => row._pinned || !query || !this._searchKeys
        || this._searchKeys.some((key) => String(row[key] ?? "").toLowerCase().includes(query)))
      .filter((row) => this._matchesFilters(row));
    const pinned = matching.filter((row) => row._pinned);
    const rows = matching.filter((row) => !row._pinned);
    if (!this._sort) return [...pinned, ...rows];
    const { key, dir } = this._sort;
    return [...pinned, ...rows.sort((a, b) => {
      const x = a[key];
      const y = b[key];
      const xEmpty = x == null || x === "";
      const yEmpty = y == null || y === "";
      if (xEmpty || yEmpty) return xEmpty === yEmpty ? 0 : xEmpty ? 1 : -1;
      const order = typeof x === "number" && typeof y === "number" ? x - y : collator.compare(String(x), String(y));
      return order * dir;
    })];
  }

  _renderSortSelect() {
    const sortable = this._columns.filter((c) => c.sortKey);
    if (!sortable.length) return "";
    const current = this._sort ? `${this._sort.key}:${this._sort.dir}` : "";
    const options = sortable
      .flatMap((c) => [[1, "aufsteigend"], [-1, "absteigend"]].map(([dir, text]) => {
        const value = `${c.sortKey}:${dir}`;
        return `<option value="${escapeHtml(value)}" ${value === current ? "selected" : ""}>${escapeHtml(c.label)} ${text}</option>`;
      }))
      .join("");
    return `
      <div class="data-table__filter data-table__sort-select">
        <span class="data-table__filter-label">Sortierung</span>
        <select data-table-sort-select aria-label="Sortierung">
          <option value="">Standard</option>
          ${options}
        </select>
      </div>`;
  }

  _headCell(c) {
    const label = c.mobile === "amount" ? String(c.label ?? "").replace(/\s*\([^)]*\)$/, "") : c.label;
    const mobile = c.mobile ? ` data-mobile="${c.mobile}"` : "";
    if (!c.sortKey) return `<th${mobile}>${label}</th>`;
    const dir = this._sort?.key === c.sortKey ? this._sort.dir : 0;
    const ariaSort = dir === 1 ? "ascending" : dir === -1 ? "descending" : "none";
    const icon = dir === 1 ? "↑" : dir === -1 ? "↓" : "↕";
    return `<th${mobile} aria-sort="${ariaSort}"><button type="button" class="data-table__sort${dir ? " is-active" : ""}"
      data-table-sort="${escapeHtml(c.sortKey)}">${label}<span class="data-table__sort-icon" aria-hidden="true">${icon}</span></button></th>`;
  }

  _renderFilterControl(def) {
    if (def.type === "text") {
      const value = this._filterValues[def.key] ?? "";
      return `
        <div class="data-table__filter">
          ${def.label ? `<span class="data-table__filter-label">${escapeHtml(def.label)}</span>` : ""}
          <input type="text" data-table-filter-text="${def.key}" placeholder="${escapeHtml(def.label ?? "")}" value="${escapeHtml(value)}" />
        </div>`;
    }
    if (def.type === "daterange") {
      const value = this._filterValues[def.key];
      return `
        <div class="data-table__filter data-table__filter--daterange">
          ${def.label ? `<span class="data-table__filter-label">${escapeHtml(def.label)}</span>` : ""}
          <input type="date" data-table-filter-from="${def.key}" value="${escapeHtml(value.from)}" />
          <span class="data-table__filter-sep">–</span>
          <input type="date" data-table-filter-to="${def.key}" value="${escapeHtml(value.to)}" />
        </div>`;
    }
    const value = this._filterValues[def.key] ?? "";
    const options = (def.options ?? [])
      .map((o) => `<option value="${escapeHtml(o.value)}" ${o.value === value ? "selected" : ""}>${escapeHtml(o.label)}</option>`)
      .join("");
    return `
      <div class="data-table__filter">
        ${def.label ? `<span class="data-table__filter-label">${escapeHtml(def.label)}</span>` : ""}
        <select data-table-filter="${def.key}" aria-label="${escapeHtml(def.label ?? "")}">
          <option value="">Alle</option>
          ${options}
        </select>
      </div>`;
  }

  _renderState(html) {
    this.innerHTML = html;
    window.lucide?.createIcons();
  }

  render() {
    if (this._error) {
      const retry = this._retry ? `<button type="button" class="button-secondary" data-table-retry>Erneut laden</button>` : "";
      this._renderState(stateHtml("error", "Die Liste konnte nicht geladen werden.", { hint: this._error, action: retry }));
      return;
    }
    if (this._loading) {
      this._renderState(stateHtml("loading", "Wird geladen…"));
      return;
    }
    if (this._rows.length === 0) {
      this._renderState(stateHtml("empty", this._emptyMessage, { hint: this._emptyHint, action: this._emptyAction }));
      return;
    }

    const searchHtml = this._searchKeys
      ? `<input type="search" class="data-table__search" data-table-search
          placeholder="Suchen…" value="${escapeHtml(this._searchQuery)}" />`
      : "";
    const sortSelectHtml = this._renderSortSelect();
    const resetHtml = `<button type="button" class="button-ghost" data-table-reset>Filter zurücksetzen</button>`;
    // The reset button sits in the filter row, so it wraps together with the filters.
    const filtersHtml = this._filterDefs.length || sortSelectHtml
      ? `<div class="data-table__filters">${this._filterDefs.map((def) => this._renderFilterControl(def)).join("")}${sortSelectHtml}${resetHtml}</div>`
      : "";
    const toolbarHtml = searchHtml || filtersHtml
      ? `<div class="data-table__toolbar">${searchHtml}${filtersHtml || resetHtml}</div>`
      : "";

    const filtered = this.filteredRows;
    if (filtered.length === 0) {
      this.innerHTML = `${toolbarHtml}${stateHtml("empty", "Keine Treffer.", { hint: "Passen Sie Suche oder Filter an." })}`;
      window.lucide?.createIcons();
      return;
    }

    let pageRows = filtered;
    let totalPages = 1;
    if (this._pageSize) {
      totalPages = Math.max(1, Math.ceil(filtered.length / this._pageSize));
      if (this._page > totalPages) this._page = totalPages;
      const start = (this._page - 1) * this._pageSize;
      pageRows = filtered.slice(start, start + this._pageSize);
    }

    // Amount headers drop their unit; the cells carry it ("129,00 €"), as on phones.
    const head = this._columns.map((c) => this._headCell(c)).join("");
    const body = pageRows
      .map((row) => {
        const cells = this._columns
          .map((c) => {
            const value = c.render ? c.render(row) : row[c.key] ?? "";
            const attrs = this._cellAttrs(c);
            if (c.image) return `<td${attrs}>${this._renderImageCell(value)}</td>`;
            return `<td${attrs}>${c.html ? value : escapeHtml(value)}</td>`;
          })
          .join("");
        const classes = [this._rowKey ? "data-table__row--clickable" : "", row.rowClass ?? ""]
          .filter(Boolean)
          .join(" ");
        const idAttr = this._rowKey ? ` data-row-id="${escapeHtml(String(row[this._rowKey] ?? ""))}"` : "";
        const classAttr = classes ? ` class="${escapeHtml(classes)}"` : "";
        return `<tr${idAttr}${classAttr}>${cells}</tr>`;
      })
      .join("");

    const pagerHtml =
      this._pageSize && totalPages > 1
        ? `<div class="data-table__pager">
            <button type="button" data-table-prev ${this._page <= 1 ? "disabled" : ""}>&laquo; Zurück</button>
            <span>Seite ${this._page} von ${totalPages}</span>
            <button type="button" data-table-next ${this._page >= totalPages ? "disabled" : ""}>Weiter &raquo;</button>
          </div>`
        : "";

    this.innerHTML = `
      ${toolbarHtml}
      <div class="data-table__scroll">
        <table class="data-table">
          <thead><tr>${head}</tr></thead>
          <tbody>${body}</tbody>
        </table>
      </div>
      ${pagerHtml}
    `;
  }
}

customElements.define("data-table", DataTable);
