// Delivery status of outbox mails, shared by the order and instruction details of the company.
export const EMAIL_STATUS = {
  PENDING: "wartet auf Versand",
  SENDING: "wird gesendet",
  SENT: "vom Mailserver angenommen",
  FAILED: "fehlgeschlagen",
  SKIPPED: "nicht gesendet",
};
export const EMAIL_REASONS = {
  DISABLED: "Versand nicht aktiviert",
  INVALID_ADDRESS: "ungültige Adresse",
  CONFIG_CHANGED: "Konfiguration geändert",
  RECIPIENT_CHANGED: "Empfänger geändert",
  NO_RECIPIENT: "keine E-Mail für Bestellhinweise im Firmenprofil",
};
