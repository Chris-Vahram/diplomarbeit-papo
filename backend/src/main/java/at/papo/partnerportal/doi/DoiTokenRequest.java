package at.papo.partnerportal.doi;

// The token travels in the POST body, never in a URL (design D3).
public record DoiTokenRequest(String token) {
}
