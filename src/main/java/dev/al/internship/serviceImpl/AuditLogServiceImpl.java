package dev.al.internship.serviceImpl;

import com.fasterxml.jackson.databind.ObjectMapper;
import dev.al.internship.entity.AuditLog;
import dev.al.internship.repository.AuditLogRepository;
import dev.al.internship.security.SecurityUtil;
import dev.al.internship.service.AuditLogService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Map;

@Service
public class AuditLogServiceImpl implements AuditLogService {

    @Autowired
    private AuditLogRepository auditLogRepository;

    @Override
    public void logAction(String action, Long userId, String requestJson) {
        AuditLog log = new AuditLog();
        log.setAction(action);
        log.setUserId(userId);
        log.setRequestJson(requestJson);
        auditLogRepository.save(log);
    }

    //serializimi eshte procesi i kovertimit te nje objekti ne nje format qe mund te ruhet dh etransmetohet lehte ,si
    // string apo byte stream
    //meqe do e perdorim per cdo endpoint qe ta ruaj ne audit log te krijoj ne metode dhe ta perdor
    //object mapper per te serializuar ne nje Json String te gjithe vlerat Java , ne kete rast map , duke qene se si param merr nje objekt
    public void logAudit(String veprimi, Map<String, Object> parametrat){
        try {
            Long userId = SecurityUtil.getCurrentUserId() ;
            if(userId!=null){
                String jsonRequest = new ObjectMapper().writeValueAsString(parametrat);
                logAction(veprimi,userId,jsonRequest);
            }
        }catch(Exception e) {
            e.printStackTrace();
        }
    }

}
