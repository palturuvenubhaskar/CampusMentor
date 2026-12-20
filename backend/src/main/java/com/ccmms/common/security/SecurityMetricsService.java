package com.ccmms.common.security;

import java.util.concurrent.atomic.AtomicLong;
import org.springframework.stereotype.Service;

/**
 * Runtime counters for security enforcement events (PRD section 9: unauthorized-access incidents).
 * Never stores credentials, tokens, or personal student data.
 */
@Service
public class SecurityMetricsService {

    private final AtomicLong forbiddenAccessCount = new AtomicLong();
    private final AtomicLong rateLimitedLoginCount = new AtomicLong();

    public void recordForbiddenAccess() {
        forbiddenAccessCount.incrementAndGet();
    }

    public void recordRateLimitedLogin() {
        rateLimitedLoginCount.incrementAndGet();
    }

    public long getForbiddenAccessCount() {
        return forbiddenAccessCount.get();
    }

    public long getRateLimitedLoginCount() {
        return rateLimitedLoginCount.get();
    }
}
