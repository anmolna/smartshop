package com.shopsmart.audit;

import org.springframework.stereotype.Service;

/** Call inside the business transaction, so the change and its audit record commit together. */
@Service
public class AuditService {
    private final AuditRepository entries;

    public AuditService(AuditRepository entries) {
        this.entries = entries;
    }

    /** actorId is null for actions taken by the system. */
    public void record(Long actorId, String action, String target) {
        entries.save(new AuditEntry(actorId, action, target));
    }
}
