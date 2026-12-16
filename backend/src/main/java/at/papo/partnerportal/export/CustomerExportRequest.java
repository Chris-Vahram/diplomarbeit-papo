package at.papo.partnerportal.export;

import com.fasterxml.jackson.core.JsonParser;
import com.fasterxml.jackson.core.JsonToken;
import com.fasterxml.jackson.databind.DeserializationContext;
import com.fasterxml.jackson.databind.JsonDeserializer;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.io.IOException;
import java.util.List;

public record CustomerExportRequest(
        @NotNull @JsonDeserialize(contentUsing = CustomerId.class) List<@NotNull @Positive Long> customerIds) {

    // Jackson otherwise truncates a fractional ID to a different customer's number.
    public static class CustomerId extends JsonDeserializer<Long> {
        @Override
        public Long deserialize(JsonParser parser, DeserializationContext context) throws IOException {
            if (!parser.hasToken(JsonToken.VALUE_NUMBER_INT)) {
                return context.reportInputMismatch(Long.class, "Ungültige Kundennummer.");
            }
            return parser.getLongValue();
        }
    }
}
