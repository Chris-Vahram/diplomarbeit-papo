import { isAuthenticated, getSession, ensureValidSession, logout } from "./auth.js";
import { apiFetch } from "./api.js";
import { escapeHtml } from "./html.js";
import { isLocalDev } from "./config.js";

// Route table: hash path -> { tag, role, title, fullscreen? }
// role: null = public, "company" | "partner" = required realm role for FR-20 deep-link protection.
// fullscreen: no portal sidebar/topbar; the page brings its own way back (shop builder).
const routes = {
  "/login": { tag: "login-page", role: null, title: "Anmeldung" },
  "/company/dashboard": { tag: "company-dashboard-page", role: "company", title: "Firmen-Dashboard" },
  "/company/profile": { tag: "company-profile-page", role: "company", title: "Firmenprofil" },
  "/company/products": { tag: "company-product-list-page", role: "company", title: "Artikelverwaltung" },
  "/company/categories": { tag: "company-category-list-page", role: "company", title: "Artikelkategorien" },
  "/company/partners": { tag: "company-partner-list-page", role: "company", title: "Partnerverwaltung" },
  "/company/orders": { tag: "company-order-list-page", role: "company", title: "Bestellungen" },
  "/company/customers": { tag: "company-customer-list-page", role: "company", title: "Endkunden" },
  "/company/import": { tag: "company-import-page", role: "company", title: "Datenimport" },
  "/company/career": { tag: "company-career-page", role: "company", title: "Karrierestufen" },
  "/company/commission": { tag: "company-commission-page", role: "company", title: "Provision" },
  "/company/shop-reviews": { tag: "company-shop-review-list-page", role: "company", title: "Shop-Prüfungen" },
  "/company/shop-review": { tag: "company-shop-review-page", role: "company", title: "Shop-Prüfung", fullscreen: true },
  "/company/shop-settings": { tag: "company-shop-settings-page", role: "company", title: "Shop-Einstellungen" },
  "/partner/dashboard": { tag: "partner-dashboard-page", role: "partner", title: "Partner-Dashboard" },
  "/partner/products": { tag: "partner-product-list-page", role: "partner", title: "Meine Artikel" },
  "/partner/orders": { tag: "partner-order-list-page", role: "partner", title: "Meine Bestellungen" },
  "/partner/orders/new": { tag: "partner-order-new-page", role: "partner", title: "Neue Bestellung" },
  "/partner/commission": { tag: "partner-commission-page", role: "partner", title: "Meine Provision" },
  "/partner/customers": { tag: "partner-customer-list-page", role: "partner", title: "Meine Endkunden" },
  "/partner/shop": { tag: "partner-shop-page", role: "partner", title: "Mein Webshop" },
  "/partner/shop/inquiries": { tag: "partner-shop-inquiries-page", role: "partner", title: "Anfragen" },
  "/partner/shop/statistics": { tag: "partner-shop-statistics-page", role: "partner", title: "Webshop-Statistik" },
  "/partner/shop/editor": { tag: "partner-shop-editor-page", role: "partner", title: "Shop bearbeiten", fullscreen: true },
  "/partner/profile": { tag: "partner-profile-page", role: "partner", title: "Mein Profil" },
};
// Local pilot (customer-instruction spec): the API answers 404 outside development and test mode.
if (isLocalDev) {
  routes["/company/instructions"] = { tag: "company-instruction-list-page", role: "company", title: "Einschulungen" };
  routes["/partner/instructions"] = { tag: "partner-instruction-list-page", role: "partner", title: "Meine Einschulungen" };
}

const NAV_ICONS = {
  "/company/dashboard": "layout-dashboard",
  "/company/profile": "building-2",
  "/company/products": "package",
  "/company/categories": "tags",
  "/company/partners": "users",
  "/company/orders": "shopping-cart",
  "/company/customers": "contact",
  "/company/instructions": "graduation-cap",
  "/company/import": "upload",
  "/company/career": "trending-up",
  "/company/commission": "coins",
  "/company/shop-reviews": "clipboard-check",
  "/company/shop-settings": "settings",
  "/partner/dashboard": "layout-dashboard",
  "/partner/products": "package",
  "/partner/orders": "shopping-cart",
  "/partner/commission": "coins",
  "/partner/customers": "contact",
  "/partner/instructions": "graduation-cap",
  "/partner/shop": "store",
  "/partner/shop/inquiries": "inbox",
  "/partner/shop/statistics": "chart-column",
  "/partner/profile": "circle-user",
};

const appShell = document.getElementById("app-shell");
const appRoot = document.getElementById("app-root");
const appNav = document.getElementById("app-nav");
const appUser = document.getElementById("app-user");
const appRole = document.getElementById("app-role");
const appBackdrop = document.getElementById("app-backdrop");
const navToggle = document.getElementById("nav-toggle");

// Off-canvas sidebar (narrow viewports only — see base.css breakpoint). Closing
// on every navigation/backdrop-click/Escape means the mobile state never
// leaks into a desktop resize or the next route.
function closeMobileNav() {
  appShell.classList.remove("nav-open");
  navToggle?.setAttribute("aria-expanded", "false");
}

navToggle?.addEventListener("click", () => {
  const isOpen = appShell.classList.toggle("nav-open");
  navToggle.setAttribute("aria-expanded", String(isOpen));
});
appBackdrop?.addEventListener("click", closeMobileNav);
appNav.addEventListener("click", (event) => {
  if (event.target.closest("a")) closeMobileNav();
});
document.addEventListener("keydown", (event) => {
  if (event.key === "Escape") closeMobileNav();
});

function currentPath() {
  return location.hash.replace(/^#/, "").split("?")[0] || "/login";
}

function resolveDefaultRoute() {
  const session = getSession();
  if (!session) return "/login";
  if (session.isCompany) return "/company/dashboard";
  return "/partner/dashboard";
}

function initials(username) {
  const parts = String(username ?? "").split(/[.\s_-]+/).filter(Boolean);
  if (parts.length === 0) return "?";
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[1][0]).toUpperCase();
}

function closeProfileMenu() {
  const panel = appUser?.querySelector(".profile-menu__panel");
  const button = appUser?.querySelector(".profile-menu__button");
  if (panel) panel.hidden = true;
  if (button) button.setAttribute("aria-expanded", "false");
}

document.addEventListener("click", () => closeProfileMenu());

// Order-document print (add-order-document-print): the button lives inside the
// shared confirmation/details HTML fragments (order-form.js, order-details.js),
// always immediately followed by its .print-document sibling - one delegated
// listener here covers every mount point without per-page wiring. The document
// is often printed from inside a modal-dialog; cloning it into a fresh
// top-level #print-root (removed again afterwards) sidesteps the modal's
// positioning/overflow so a long document paginates correctly (base.css).
let printSource = null;

document.addEventListener("click", (event) => {
  const printButton = event.target.closest("[data-action='print']");
  if (!printButton) return;
  printSource = printButton.previousElementSibling;
  window.print();
});

window.addEventListener("beforeprint", () => {
  if (!printSource) return;
  document.getElementById("print-root")?.remove();
  const printRoot = document.createElement("div");
  printRoot.id = "print-root";
  printRoot.innerHTML = printSource.innerHTML;
  document.body.appendChild(printRoot);
});

window.addEventListener("afterprint", () => {
  document.getElementById("print-root")?.remove();
  printSource = null;
});

// Webshop pages exist for a partner only while the company has enabled the webshop
// (add-shop-enablement). Known from the partner profile; null = not loaded yet, then the
// entries stay hidden until it is known.
let partnerShopEnabled = null;
const SHOP_PATHS = new Set(["/partner/shop", "/partner/shop/inquiries", "/partner/shop/statistics"]);
const isShopPath = (path) => path === "/partner/shop" || path.startsWith("/partner/shop/");

function renderNav() {
  const session = getSession();
  appShell.classList.remove("context-company", "context-partner");
  appNav.innerHTML = "";
  appUser.innerHTML = "";
  appRole.textContent = "";

  if (!session) return;

  appShell.classList.add(session.isCompany ? "context-company" : "context-partner");
  appRole.textContent = "Partnerportal";

  // Sidebar in unnamed sections, separated by space and a thin line.
  const sections = session.isCompany
    ? [
        [["/company/dashboard", "Dashboard"], ["/company/orders", "Bestellungen"]],
        [
          ["/company/partners", "Partnerverwaltung"],
          ["/company/shop-reviews", "Shop-Prüfungen"],
          ["/company/shop-settings", "Shop-Einstellungen"],
          ["/company/customers", "Endkunden"],
          ...(isLocalDev ? [["/company/instructions", "Einschulungen"]] : []),
        ],
        [
          ["/company/products", "Artikelverwaltung"],
          ["/company/import", "Datenimport"],
          ["/company/profile", "Firmenprofil"],
        ],
        [["/company/career", "Karrierestufen"], ["/company/commission", "Provision"]],
      ]
    : [
        [
          ["/partner/dashboard", "Dashboard"],
          ["/partner/orders", "Meine Bestellungen"],
          ["/partner/commission", "Meine Provision"],
        ],
        [
          ["/partner/customers", "Meine Endkunden"],
          ["/partner/products", "Meine Artikel"],
          ...(isLocalDev ? [["/partner/instructions", "Meine Einschulungen"]] : []),
        ],
        // Shop items only once the company enabled the partner's webshop.
        [
          ["/partner/shop", "Mein Webshop"],
          ["/partner/shop/inquiries", "Anfragen"],
          ["/partner/shop/statistics", "Statistik"],
        ].filter(([href]) => partnerShopEnabled === true || !SHOP_PATHS.has(href)),
      ];

  const path = currentPath();
  for (const links of sections) {
    if (!links.length) continue;
    const section = document.createElement("div");
    section.className = "nav-section";
    for (const [href, label] of links) {
      const link = document.createElement("a");
      link.href = `#${href}`;
      if (href === path) link.className = "is-active";
      link.innerHTML = `<i data-lucide="${NAV_ICONS[href]}"></i><span>${label}</span>`;
      section.appendChild(link);
    }
    appNav.appendChild(section);
  }

  const menu = document.createElement("div");
  menu.className = "profile-menu";
  menu.innerHTML = `
    <button type="button" class="profile-menu__button" aria-haspopup="true" aria-expanded="false">
      <span class="profile-menu__avatar" aria-hidden="true">${escapeHtml(initials(session.username))}</span>
      <span class="profile-menu__label">${escapeHtml(session.username)}</span>
      <i data-lucide="ellipsis" class="profile-menu__caret"></i>
    </button>
    <div class="profile-menu__panel" hidden>
      <div class="profile-menu__identity">
        <div class="profile-menu__name">${escapeHtml(session.username)}</div>
        <div class="profile-menu__role">${session.isCompany ? "Firma" : "Partner"}</div>
      </div>
      <button type="button" data-action="profile" class="profile-menu__item">
        <i data-lucide="settings"></i><span>Einstellungen</span>
      </button>
      <button type="button" data-action="logout" class="profile-menu__item profile-menu__item--danger">
        <i data-lucide="log-out"></i><span>Abmelden</span>
      </button>
    </div>
  `;
  appUser.appendChild(menu);

  const button = menu.querySelector(".profile-menu__button");
  const panel = menu.querySelector(".profile-menu__panel");
  button.addEventListener("click", (event) => {
    event.stopPropagation();
    const isOpen = !panel.hidden;
    panel.hidden = isOpen;
    button.setAttribute("aria-expanded", String(!isOpen));
  });
  menu.querySelector('[data-action="logout"]').addEventListener("click", () => {
    ++renderGeneration;
    partnerShopEnabled = null;
    setPartnerPortalLabel();
    logout();
    // Explicit logout leaves the portal for the public landing page; an expired
    // session (api.js, route guard) stays on #/login instead.
    location.assign("/");
  });
  menu.querySelector('[data-action="profile"]').addEventListener("click", () => {
    closeProfileMenu();
    location.hash = session.isCompany ? "#/company/profile" : "#/partner/profile";
  });

  window.lucide?.createIcons();
  if (session.isCompany) loadCompanyName(renderGeneration);
  refreshOrdersBadge();
  refreshInquiriesBadge();
  refreshShopReviewsBadge();
}

function setPartnerPortalLabel(name) {
  appRole.textContent = name ? `Partnerportal der Firma ${name}` : "Partnerportal";
  if (name) setProfileName(name);
}

// Profile entry at the bottom of the sidebar: initials and company name.
function setProfileName(name) {
  const label = appUser.querySelector(".profile-menu__label");
  const avatar = appUser.querySelector(".profile-menu__avatar");
  if (label) label.textContent = name;
  if (avatar) avatar.textContent = initials(name);
}

async function loadCompanyName(generation) {
  try {
    const profile = await apiFetch("/company/profile");
    if (generation === renderGeneration && getSession()?.isCompany && profile.businessName) {
      setProfileName(profile.businessName);
    }
  } catch {
    // The login name stays.
  }
}

function showPartnerPortalRetry() {
  setPartnerPortalLabel();
  const retry = document.createElement("button");
  retry.type = "button";
  retry.className = "portal-label-retry";
  retry.textContent = "Name nicht verfügbar – erneut laden";
  retry.addEventListener("click", () => loadPartnerPortalLabel(renderGeneration));
  appRole.appendChild(retry);
}

// One profile request per partner render: portal label and webshop enablement.
function loadPartnerProfile() {
  return apiFetch("/partner/profile");
}

async function loadPartnerPortalLabel(generation, profileRequest = loadPartnerProfile()) {
  const session = await ensureValidSession();
  if (!session?.isPartner || generation !== renderGeneration) return;
  const accessToken = session.accessToken;
  try {
    const profile = await profileRequest;
    const current = getSession();
    if (generation !== renderGeneration || !current?.isPartner || current.accessToken !== accessToken) return;
    setPartnerPortalLabel(profile.name);
    if (partnerShopEnabled !== Boolean(profile.shopEnabled)) {
      partnerShopEnabled = Boolean(profile.shopEnabled);
      renderNav();
      setPartnerPortalLabel(profile.name);
    }
  } catch {
    const current = getSession();
    if (generation === renderGeneration && current?.isPartner && current.accessToken === accessToken) showPartnerPortalRetry();
  }
}

// Unread-order count for the company sidebar "Bestellungen" nav item
// (order-notifications spec). Fetched from a dedicated count endpoint (not the full
// order list, which this runs on every nav re-render) — no polling/websocket, per design.md.
export async function refreshOrdersBadge() {
  const session = getSession();
  if (!session?.isCompany) return;
  await refreshNavBadge("#/company/orders", "/company/orders/unseen-count", "neue Bestellungen");
}

// Open shop reviews on "Shop-Prüfungen" (shop-change-review "Review queue and counters").
export async function refreshShopReviewsBadge() {
  const session = getSession();
  if (!session?.isCompany) return;
  await refreshNavBadge("#/company/shop-reviews", "/company/shop-reviews/count", "offene Shop-Prüfungen");
}

// Unread shop inquiries on "Anfragen" (shop-inquiries spec), same pattern as above.
export async function refreshInquiriesBadge() {
  const session = getSession();
  if (!session?.isPartner) return;
  await refreshNavBadge("#/partner/shop/inquiries", "/partner/shop/inquiries/unread-count", "ungelesene Anfragen");
}

async function refreshNavBadge(href, countPath, srLabel) {
  const link = appNav.querySelector(`a[href="${href}"]`);
  if (!link) return;
  try {
    const count = await apiFetch(countPath);
    let badge = link.querySelector(".nav-badge");
    if (count > 0) {
      if (!badge) {
        badge = document.createElement("span");
        badge.className = "nav-badge";
        link.appendChild(badge);
      }
      badge.textContent = count > 99 ? "99+" : String(count);
      badge.setAttribute("aria-label", `${count} ${srLabel}`);
    } else {
      badge?.remove();
    }
  } catch {
    // Badge is a non-critical enhancement — a failed fetch just leaves it as-is.
  }
}

// render() awaits ensureValidSession(), so a fast second navigation can start before
// the first one's continuation resumes - this token lets a superseded render bail out
// instead of overwriting the DOM with a stale route.
let renderGeneration = 0;

async function render() {
  const myGeneration = ++renderGeneration;
  setPartnerPortalLabel();
  closeMobileNav();
  const path = currentPath();
  const route = routes[path];

  if (!route) {
    location.hash = `#${resolveDefaultRoute()}`;
    return;
  }

  // FR-20: protected views must not be reachable via direct URL without authorization.
  // ensureValidSession() refreshes an expired-but-refreshable access token first, so a
  // partner mid-navigation isn't bounced to login just because the old token lapsed.
  if (route.role) {
    const session = await ensureValidSession();
    if (myGeneration !== renderGeneration) return;
    if (!session) {
      location.hash = "#/login";
      return;
    }
    if (!session.roles.includes(route.role)) {
      location.hash = `#${resolveDefaultRoute()}`;
      return;
    }
  }
  if (path === "/login" && isAuthenticated()) {
    location.hash = `#${resolveDefaultRoute()}`;
    return;
  }

  // Partner: webshop pages only with enablement; a direct link leads to the dashboard.
  let profileRequest = null;
  if (route.role === "partner") {
    profileRequest = loadPartnerProfile();
    profileRequest.catch(() => {});
    if (isShopPath(path)) {
      try {
        const profile = await profileRequest;
        if (myGeneration !== renderGeneration) return;
        partnerShopEnabled = Boolean(profile.shopEnabled);
      } catch {
        // Profile unavailable: the page itself shows the error of its own request.
        if (myGeneration !== renderGeneration) return;
      }
      if (partnerShopEnabled === false) {
        location.hash = "#/partner/dashboard";
        return;
      }
    }
  }

  document.title = `PAPO – ${route.title}`;
  appShell.classList.toggle("app-shell--bare", path === "/login");
  appShell.classList.toggle("app-shell--fullscreen", Boolean(route.fullscreen));
  appRoot.innerHTML = "";
  appRoot.appendChild(document.createElement(route.tag));
  renderNav();
  if (route.role === "partner") loadPartnerPortalLabel(myGeneration, profileRequest);
}

window.addEventListener("DOMContentLoaded", async () => {
  await import("../components/index.js");
  import("../pages/login-page.js");
  import("../pages/company-dashboard-page.js");
  import("../pages/company-profile-page.js");
  import("../pages/company-product-list-page.js");
  import("../pages/company-category-list-page.js");
  import("../pages/company-partner-list-page.js");
  import("../pages/company-order-list-page.js");
  import("../pages/company-customer-list-page.js");
  if (isLocalDev) {
    import("../pages/company-instruction-list-page.js");
    import("../pages/partner-instruction-list-page.js");
  }
  import("../pages/company-import-page.js");
  import("../pages/company-career-page.js");
  import("../pages/company-commission-page.js");
  import("../pages/company-shop-review-list-page.js");
  import("../pages/company-shop-review-page.js");
  import("../pages/company-shop-settings-page.js");
  import("../pages/partner-commission-page.js");
  import("../pages/partner-dashboard-page.js");
  import("../pages/partner-product-list-page.js");
  import("../pages/partner-order-list-page.js");
  import("../pages/partner-order-new-page.js");
  import("../pages/partner-customer-list-page.js");
  import("../pages/partner-profile-page.js");
  import("../pages/partner-shop-page.js");
  import("../pages/partner-shop-inquiries-page.js");
  import("../pages/partner-shop-statistics-page.js");
  import("../pages/partner-shop-editor-page.js");
  window.addEventListener("hashchange", render);
  render();
});
