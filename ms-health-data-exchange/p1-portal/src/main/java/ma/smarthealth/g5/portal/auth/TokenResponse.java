package ma.smarthealth.g5.portal.auth;

public record TokenResponse(String accessToken, String tokenType, long expiresInSeconds, String refreshToken) {
    public TokenResponse(String accessToken, String tokenType, long expiresInSeconds) {
        this(accessToken, tokenType, expiresInSeconds, null);
    }
}
