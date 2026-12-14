package at.papo.partnerportal.mail;

import io.quarkus.mailer.Mail;

import java.util.List;

// Builds one mail as HTML plus a plain-text alternative from the same blocks, so both always say
// the same. The HTML uses tables and inline styles (mail clients ignore <style> and modern CSS);
// every text passes through escape(), names and company texts come from user input.
final class MailLayout {

    private static final String FONT = "font-family:-apple-system,'Segoe UI',Roboto,Helvetica,Arial,sans-serif;";
    private static final String TEXT_COLOR = "#182019";
    private static final String MUTED = "#52675a";
    private static final String ACCENT = "#456f6d";

    private final StringBuilder text = new StringBuilder();
    private final StringBuilder html = new StringBuilder();
    private String banner;

    // Test redirect note: first line of the text, yellow bar above the card.
    MailLayout banner(String value) {
        banner = value;
        text.append("[").append(value).append("]\n\n");
        return this;
    }

    MailLayout paragraph(String value) {
        text.append(value).append("\n\n");
        html.append("<p style=\"margin:0 0 16px;font-size:15px;line-height:1.6;color:").append(TEXT_COLOR)
                .append(";\">").append(escape(value)).append("</p>");
        return this;
    }

    // Call-to-action button; the text version shows the raw link instead.
    MailLayout button(String label, String url, String caption) {
        text.append(url).append("\n");
        if (caption != null) {
            text.append(caption).append("\n");
        }
        text.append("\n");
        String href = escape(url);
        html.append("<table role=\"presentation\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:8px 0 12px;\"><tr>")
                .append("<td style=\"border-radius:8px;background:").append(ACCENT).append(";\">")
                .append("<a href=\"").append(href).append("\" target=\"_blank\" style=\"display:inline-block;")
                .append("padding:13px 26px;").append(FONT).append("font-size:15px;font-weight:600;color:#ffffff;")
                .append("text-decoration:none;border-radius:8px;\">").append(escape(label)).append("</a></td></tr></table>");
        if (caption != null) {
            html.append("<p style=\"margin:0 0 20px;font-size:13px;line-height:1.5;color:").append(MUTED).append(";\">")
                    .append(escape(caption)).append("</p>");
        }
        html.append("<p style=\"margin:0 0 24px;font-size:12px;line-height:1.5;color:").append(MUTED).append(";\">")
                .append("Falls der Button nicht funktioniert, kopieren Sie diesen Link in Ihren Browser:<br>")
                .append("<a href=\"").append(href).append("\" style=\"color:").append(ACCENT)
                .append(";word-break:break-all;\">").append(href).append("</a></p>");
        return this;
    }

    // Boxed secondary information (privacy, deletion).
    MailLayout note(String heading, String value) {
        return note(heading, value, null, null);
    }

    // Same with a link below the text (text version: the raw URL).
    MailLayout note(String heading, String value, String linkLabel, String url) {
        text.append(heading).append(heading.endsWith("?") ? " " : ": ").append(value).append("\n");
        if (url != null) {
            text.append(linkLabel).append(": ").append(url).append("\n");
        }
        text.append("\n");
        html.append("<div style=\"margin:0 0 16px;padding:14px 16px;border-radius:8px;background:#f0f5f5;\">")
                .append("<p style=\"margin:0 0 4px;font-size:13px;font-weight:600;color:").append(TEXT_COLOR).append(";\">")
                .append(escape(heading)).append("</p>")
                .append("<p style=\"margin:0;font-size:13px;line-height:1.55;color:").append(MUTED).append(";\">")
                .append(escape(value)).append("</p>");
        if (url != null) {
            html.append("<p style=\"margin:8px 0 0;font-size:13px;\"><a href=\"").append(escape(url))
                    .append("\" target=\"_blank\" style=\"color:").append(ACCENT).append(";font-weight:600;\">")
                    .append(escape(linkLabel)).append("</a></p>");
        }
        html.append("</div>");
        return this;
    }

    // One order line; prices are pre-formatted, null in customer mails (no prices for end customers).
    record Item(int quantity, String name, String unitPrice, String total) {
    }

    // Article table (text version: "- 2 × Name à € x = € y").
    MailLayout items(List<Item> items) {
        html.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" ")
                .append("style=\"margin:0 0 20px;border-collapse:collapse;\">");
        for (Item item : items) {
            text.append("- ").append(item.quantity()).append(" × ").append(item.name());
            if (item.total() != null) {
                text.append(" à ").append(item.unitPrice()).append(" = ").append(item.total());
            }
            text.append("\n");
            html.append("<tr><td style=\"padding:10px 12px 10px 0;border-bottom:1px solid #e3ebe6;width:40px;")
                    .append("font-size:14px;color:").append(MUTED).append(";white-space:nowrap;vertical-align:top;\">")
                    .append(item.quantity()).append(" ×</td>")
                    .append("<td style=\"padding:10px 0;border-bottom:1px solid #e3ebe6;font-size:15px;line-height:1.45;color:")
                    .append(TEXT_COLOR).append(";vertical-align:top;\">").append(escape(item.name()));
            if (item.total() != null) {
                html.append("<br><span style=\"font-size:12px;color:").append(MUTED).append(";\">je ")
                        .append(escape(item.unitPrice())).append("</span>");
            }
            html.append("</td>");
            if (item.total() != null) {
                html.append("<td align=\"right\" style=\"padding:10px 0 10px 12px;border-bottom:1px solid #e3ebe6;")
                        .append("font-size:15px;color:").append(TEXT_COLOR).append(";white-space:nowrap;vertical-align:top;\">")
                        .append(escape(item.total())).append("</td>");
            }
            html.append("</tr>");
        }
        html.append("</table>");
        text.append("\n");
        return this;
    }

    // Label/value rows such as order number and totals (text version: "Label: value").
    MailLayout facts(List<String[]> rows) {
        html.append("<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"margin:0 0 20px;\">");
        for (String[] row : rows) {
            text.append(row[0]).append(": ").append(row[1]).append("\n");
            html.append("<tr><td width=\"130\" style=\"width:130px;padding:4px 12px 4px 0;font-size:14px;color:")
                    .append(MUTED).append(";white-space:nowrap;vertical-align:top;\">").append(escape(row[0])).append("</td>")
                    .append("<td style=\"padding:4px 0;font-size:14px;line-height:1.45;color:").append(TEXT_COLOR)
                    .append(";\">").append(escape(row[1])).append("</td></tr>");
        }
        html.append("</table>");
        text.append("\n");
        return this;
    }

    // A heading with several lines, e.g. a delivery address.
    MailLayout lines(String heading, List<String> lines) {
        text.append(heading).append(":\n").append(String.join("\n", lines)).append("\n\n");
        html.append("<p style=\"margin:0 0 4px;font-size:13px;font-weight:600;color:").append(MUTED).append(";\">")
                .append(escape(heading)).append("</p><p style=\"margin:0 0 20px;font-size:15px;line-height:1.55;color:")
                .append(TEXT_COLOR).append(";\">")
                .append(String.join("<br>", lines.stream().map(MailLayout::escape).toList())).append("</p>");
        return this;
    }

    // Boxed list of links ({label, url}) with an optional remark below (text version: "Label: url").
    MailLayout links(String heading, List<String[]> links, String remark) {
        text.append(heading).append(":\n");
        html.append("<div style=\"margin:0 0 20px;padding:14px 16px;border-radius:8px;background:#f0f5f5;\">")
                .append("<p style=\"margin:0 0 6px;font-size:13px;font-weight:600;color:").append(TEXT_COLOR).append(";\">")
                .append(escape(heading)).append("</p>");
        for (String[] link : links) {
            text.append(link[0]).append(": ").append(link[1]).append("\n");
            html.append("<p style=\"margin:0 0 4px;font-size:14px;\"><a href=\"").append(escape(link[1]))
                    .append("\" target=\"_blank\" style=\"color:").append(ACCENT).append(";font-weight:600;\">")
                    .append(escape(link[0])).append("</a></p>");
        }
        if (remark != null) {
            text.append(remark).append("\n");
            html.append("<p style=\"margin:8px 0 0;font-size:13px;line-height:1.5;color:#6b4e00;\">")
                    .append(escape(remark)).append("</p>");
        }
        html.append("</div>");
        text.append("\n");
        return this;
    }

    Mail build(String to, String subject, String sender) {
        text.append("Freundliche Grüße\n").append(sender).append("\n");
        String page = "<!doctype html><html lang=\"de\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\"><title>" + escape(subject)
                + "</title></head><body style=\"margin:0;padding:0;background:#edf2ee;\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"background:#edf2ee;\">"
                + "<tr><td align=\"center\" style=\"padding:32px 16px;" + FONT + "\">"
                + "<table role=\"presentation\" width=\"100%\" cellpadding=\"0\" cellspacing=\"0\" style=\"max-width:560px;\">"
                + (banner == null ? "" : "<tr><td style=\"padding:10px 16px;margin-bottom:12px;border-radius:8px;"
                        + "background:#fff4d6;color:#6b4e00;font-size:13px;" + FONT + "\">" + escape(banner)
                        + "</td></tr><tr><td style=\"height:12px;\"></td></tr>")
                + "<tr><td style=\"padding:0 4px 14px;font-size:14px;font-weight:600;letter-spacing:0.02em;color:"
                + ACCENT + ";" + FONT + "\">" + escape(sender) + "</td></tr>"
                + "<tr><td style=\"padding:32px 32px 16px;border-radius:12px;background:#ffffff;" + FONT + "\">"
                + html
                + "<p style=\"margin:8px 0 16px;font-size:15px;line-height:1.6;color:" + TEXT_COLOR + ";\">"
                + "Freundliche Grüße<br>" + escape(sender) + "</p></td></tr>"
                + "<tr><td style=\"padding:16px 4px 0;font-size:12px;line-height:1.5;color:" + MUTED + ";" + FONT + "\">"
                + "Diese E-Mail wurde automatisch versendet.</td></tr>"
                + "</table></td></tr></table></body></html>";
        return Mail.withHtml(to, subject, page).setText(text.toString());
    }

    static String escape(String value) {
        if (value == null) {
            return "";
        }
        StringBuilder out = new StringBuilder(value.length());
        for (char c : value.toCharArray()) {
            switch (c) {
                case '&' -> out.append("&amp;");
                case '<' -> out.append("&lt;");
                case '>' -> out.append("&gt;");
                case '"' -> out.append("&quot;");
                case '\'' -> out.append("&#39;");
                default -> out.append(c);
            }
        }
        return out.toString();
    }
}
