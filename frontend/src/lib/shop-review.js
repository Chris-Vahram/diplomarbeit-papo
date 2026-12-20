import { escapeHtml } from "./html.js";
import { formatDateTime } from "./format.js";

// Shared by the builder, "Mein Webshop", the "Webshop" dialog and the review pages
// (shop-change-review spec).

// Change entries (ShopDiff.Entry) grouped by page, design last: [{ title, entries }].
export function groupChanges(entries) {
  const groups = new Map();
  for (const entry of entries) {
    const title = entry.area === "THEME" ? "Design" : entry.pageName || "Seiten";
    if (!groups.has(title)) groups.set(title, []);
    groups.get(title).push(entry);
  }
  const design = groups.get("Design");
  groups.delete("Design");
  const result = [...groups].map(([title, list]) => ({ title, entries: list }));
  if (design) result.push({ title: "Design", entries: design });
  return result;
}

// Plain list of labels (also for stored labels of a rejection).
export function changeListHtml(labels) {
  if (!labels?.length) return `<p class="review-changes__empty">Keine Änderungen.</p>`;
  return `<ul class="review-changes">${labels.map((label) => `<li>${escapeHtml(label)}</li>`).join("")}</ul>`;
}

export function groupedChangesHtml(entries) {
  if (!entries?.length) return `<p class="review-changes__empty">Keine Änderungen gegenüber dem öffentlichen Shop.</p>`;
  return groupChanges(entries).map((group) => `<section class="review-changes__group">
      <h3 class="review-changes__title">${escapeHtml(group.title)}</h3>
      ${changeListHtml(group.entries.map((entry) => entry.label))}
    </section>`).join("");
}

export function submittedText(submission) {
  return `Eingereicht am ${formatDateTime(submission.submittedAt)}`;
}

export const REVIEW_KIND = { true: "Vollprüfung", false: "Änderung" };

const EVENT_LABELS = {
  SUBMITTED: "Eingereicht",
  REPLACED: "Einreichung ersetzt",
  WITHDRAWN: "Einreichung zurückgezogen",
  APPROVED: "Freigegeben",
  REJECTED: "Abgelehnt",
  PUBLISHED: "Direkt veröffentlicht",
};

export function eventLabel(type) {
  return EVENT_LABELS[type] ?? type;
}

export function workingDaysText(days) {
  if (days === 0) return "seit heute";
  return days === 1 ? "1 Arbeitstag" : `${days} Arbeitstage`;
}
