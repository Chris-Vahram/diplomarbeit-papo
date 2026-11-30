package at.papo.partnerportal.mail;

import io.quarkus.mailer.Mail;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MailLayoutTest {

    @Test
    void htmlEscapesUserTextAndTextPartKeepsIt() {
        Mail mail = new MailLayout()
                .paragraph("Guten Tag <b>Max</b> & Co,")
                .button("Bestätigen", "https://papo.test/x#a\"b", "Gültig bis 01.12.2026.")
                .build("to@example.at", "Betreff", "Firma <script>");
        assertFalse(mail.getHtml().contains("<b>Max</b>"), mail.getHtml());
        assertFalse(mail.getHtml().contains("<script>"), mail.getHtml());
        assertTrue(mail.getHtml().contains("Guten Tag &lt;b&gt;Max&lt;/b&gt; &amp; Co,"));
        assertTrue(mail.getHtml().contains("href=\"https://papo.test/x#a&quot;b\""));
        assertTrue(mail.getText().contains("Guten Tag <b>Max</b> & Co,"));
        assertTrue(mail.getText().contains("https://papo.test/x#a\"b"));
    }
}
