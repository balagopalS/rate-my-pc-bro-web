package com.ratemypcbro.context;

/**
 * Holds the optional {@code requestId} for the active HTTP request so providers can forward it
 * into Spring AI {@code ToolContext} without changing service signatures.
 */
public final class LiveProgressContext {

    private static final ThreadLocal<String> REQUEST_ID = new ThreadLocal<>();

    private LiveProgressContext() {}

    public static void setRequestId(String requestId) {
        if (requestId != null && !requestId.isBlank()) {
            REQUEST_ID.set(requestId.trim());
        } else {
            REQUEST_ID.remove();
        }
    }

    public static String getRequestId() {
        return REQUEST_ID.get();
    }

    public static void clear() {
        REQUEST_ID.remove();
    }
}
