package com.ccmms.audit;

import java.util.LinkedHashMap;
import java.util.Map;

public final class AuditStates {

    private AuditStates() {
    }

    public static Map<String, Object> map(Object... keyValues) {
        if (keyValues.length % 2 != 0) {
            throw new IllegalArgumentException("Key/value pairs must be even");
        }
        Map<String, Object> state = new LinkedHashMap<>();
        for (int i = 0; i < keyValues.length; i += 2) {
            state.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return state;
    }
}
