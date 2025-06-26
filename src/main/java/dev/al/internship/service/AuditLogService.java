package dev.al.internship.service;

import java.util.Map;

public interface   AuditLogService {

    void logAction(String action, Long userId, String requestJson);

    void logAudit(String veprimi, Map<String, Object> parametrat) ;

}
