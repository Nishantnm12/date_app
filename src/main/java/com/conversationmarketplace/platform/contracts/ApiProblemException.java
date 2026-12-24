package com.conversationmarketplace.platform.contracts;

/** Domain or application failure mapped to a safe Problem Details response. */
public class ApiProblemException extends RuntimeException {
    private final int status;
    private final String code;
    private final String safeDetail;
    private final Long retryAfterSeconds;

    public ApiProblemException(int status, String code, String safeDetail) {
        this(status, code, safeDetail, null);
    }

    public ApiProblemException(int status, String code, String safeDetail, Long retryAfterSeconds) {
        super(code);
        this.status = status;
        this.code = code;
        this.safeDetail = safeDetail;
        this.retryAfterSeconds = retryAfterSeconds;
    }

    public int status() {
        return status;
    }

    public String code() {
        return code;
    }

    public String safeDetail() {
        return safeDetail;
    }

    public Long retryAfterSeconds() {
        return retryAfterSeconds;
    }
}
